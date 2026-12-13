package com.trackly.app

import android.app.Application
import com.trackly.app.data.DownloadHistoryRepository
import com.trackly.app.data.MediaExportManager
import com.trackly.app.data.SettingsRepository
import com.trackly.app.engine.SpotDlEngine
import com.trackly.app.service.DownloadQueueManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TracklyApplication : Application() {
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  lateinit var settingsRepository: SettingsRepository
    private set
  lateinit var historyRepository: DownloadHistoryRepository
    private set
  lateinit var mediaExportManager: MediaExportManager
    private set
  lateinit var spotDlEngine: SpotDlEngine
    private set
  lateinit var downloadQueueManager: DownloadQueueManager
    private set

  override fun onCreate() {
    super.onCreate()
    settingsRepository = SettingsRepository(this)
    historyRepository = DownloadHistoryRepository(this)
    mediaExportManager = MediaExportManager(this)
    spotDlEngine = SpotDlEngine(this)
    downloadQueueManager = DownloadQueueManager(
      context = this,
      engine = spotDlEngine,
      settingsRepository = settingsRepository,
      historyRepository = historyRepository,
      mediaExportManager = mediaExportManager,
    )

    // Warm up embedded Python 3.14 + spotDL 4.6.0 + native FFmpeg immediately in background
    appScope.launch {
      runCatching {
        val settings = settingsRepository.getCurrentSettings()
        spotDlEngine.ensureInitialized(settings)
      }
    }
  }
}
