package com.trackly.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.trackly.app.MainActivity
import com.trackly.app.R
import com.trackly.app.TracklyApplication
import com.trackly.app.model.DownloadStatus
import com.trackly.app.model.DownloadTask
import com.trackly.app.ui.localizedArtists
import com.trackly.app.util.AppLocaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadForegroundService : Service() {

  companion object {
    const val CHANNEL_ID = "trackly_downloads_channel"
    const val NOTIFICATION_ID_PROGRESS = 1001
    const val NOTIFICATION_ID_SUMMARY = 1002
    const val ACTION_START_OR_SYNC = "com.trackly.app.action.START_OR_SYNC"
    const val ACTION_CANCEL_ALL = "com.trackly.app.action.CANCEL_ALL"
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var observerJob: Job? = null
  private var isForegroundStarted = false
  private var sawActiveWork = false

  private val queueManager: DownloadQueueManager
    get() = (application as TracklyApplication).downloadQueueManager

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_CANCEL_ALL) {
      queueManager.cancelAllActive()
      stopForegroundAndSelf()
      return START_NOT_STICKY
    }

    ensureForeground(buildInitialNotification())
    queueManager.scheduleNextIfNeeded()
    startObservingQueue()
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    observerJob?.cancel()
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun startObservingQueue() {
    if (observerJob?.isActive == true) return
    observerJob = serviceScope.launch {
      queueManager.tasks.collectLatest { tasks ->
        val active = tasks.filter { it.status.isActive }
        if (active.isNotEmpty()) {
          sawActiveWork = true
          val notification = buildProgressNotification(active)
          ensureForeground(notification)
          val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
          nm.notify(NOTIFICATION_ID_PROGRESS, notification)
        } else {
          if (sawActiveWork) {
            postCompletionSummary(tasks)
          }
          stopForegroundAndSelf()
        }
      }
    }
  }

  private fun ensureForeground(notification: Notification) {
    if (!isForegroundStarted) {
      val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
      } else {
        0
      }
      ServiceCompat.startForeground(this, NOTIFICATION_ID_PROGRESS, notification, fgType)
      isForegroundStarted = true
    }
  }

  private fun stopForegroundAndSelf() {
    if (isForegroundStarted) {
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
      isForegroundStarted = false
    }
    stopSelf()
  }

  private fun str(@StringRes id: Int, vararg args: Any): String {
    val lang = AppLocaleHelper.readBootLanguage(this)
    return AppLocaleHelper.localizedContext(this, lang).getString(id, *args)
  }

  private fun buildInitialNotification(): Notification {
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.stat_sys_download)
      .setContentTitle("Trackly • spotDL")
      .setContentText(str(R.string.notif_preparing))
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setProgress(100, 0, true)
      .setContentIntent(openAppPendingIntent())
      .build()
  }

  private fun buildProgressNotification(active: List<DownloadTask>): Notification {
    val current = active.firstOrNull { it.status.isRunningNow } ?: active.first()
    val runningCount = active.count { it.status.isRunningNow }
    val queuedCount = active.size - runningCount

    val title = if (active.size == 1) {
      current.track.name
    } else {
      str(R.string.notif_more_title, current.track.name, active.size - 1)
    }
    val subText = buildString {
      append(current.track.localizedArtists(str(R.string.unknown_artist)))
      append(" • ")
      append(current.stageMessage)
      if (queuedCount > 0) append(str(R.string.notif_waiting_suffix, queuedCount))
    }

    val cancelIntent = Intent(this, DownloadForegroundService::class.java).apply {
      action = ACTION_CANCEL_ALL
    }
    val cancelPending = PendingIntent.getService(
      this,
      201,
      cancelIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.stat_sys_download)
      .setContentTitle(title)
      .setContentText(subText)
      .setSubText("spotDL • ${current.format.label}")
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setProgress(100, current.progress, current.progress <= 3)
      .setContentIntent(openAppPendingIntent())
      .addAction(android.R.drawable.ic_menu_close_clear_cancel, str(R.string.notif_cancel_all), cancelPending)
      .build()
  }

  private fun postCompletionSummary(tasks: List<DownloadTask>) {
    val recentCompleted = tasks.count { it.status == DownloadStatus.COMPLETED }
    val failed = tasks.count { it.status == DownloadStatus.FAILED }
    if (recentCompleted == 0 && failed == 0) return

    val title = if (failed == 0) {
      str(R.string.notif_completed_title)
    } else {
      str(R.string.notif_finished_with_errors, failed)
    }
    val body = buildString {
      if (recentCompleted > 0) append(str(R.string.notif_completed_body, recentCompleted))
      if (recentCompleted > 0 && failed > 0) append(" • ")
      if (failed > 0) append(str(R.string.notif_failed_body, failed))
    }

    val notification = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.stat_sys_download_done)
      .setContentTitle(title)
      .setContentText(body)
      .setAutoCancel(true)
      .setContentIntent(openAppPendingIntent())
      .build()

    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    runCatching { nm.notify(NOTIFICATION_ID_SUMMARY, notification) }
  }

  private fun openAppPendingIntent(): PendingIntent {
    val openIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(MainActivity.EXTRA_OPEN_DOWNLOADS, true)
    }
    return PendingIntent.getActivity(
      this,
      100,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        getString(R.string.notif_channel_downloads_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = getString(R.string.notif_channel_downloads_desc)
        setShowBadge(false)
      }
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      nm.createNotificationChannel(channel)
    }
  }
}
