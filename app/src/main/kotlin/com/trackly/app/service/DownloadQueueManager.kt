package com.trackly.app.service

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.trackly.app.R
import com.trackly.app.data.DownloadHistoryRepository
import com.trackly.app.data.MediaExportManager
import com.trackly.app.data.SettingsRepository
import com.trackly.app.engine.SpotDlEngine
import com.trackly.app.model.AppLanguage
import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.CollectionInfo
import com.trackly.app.model.DownloadStatus
import com.trackly.app.model.DownloadTask
import com.trackly.app.model.DuplicatePolicy
import com.trackly.app.model.TrackItem
import com.trackly.app.util.AppLocaleHelper
import com.trackly.app.util.SpotifyLinkParser
import com.trackly.app.util.TrackDeduplicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class EnqueueResult(
  val queuedCount: Int = 0,
  val skippedDuplicatesCount: Int = 0,
  val skippedActiveCount: Int = 0,
)

class DownloadQueueManager(
  private val context: Context,
  private val engine: SpotDlEngine,
  private val settingsRepository: SettingsRepository,
  private val historyRepository: DownloadHistoryRepository,
  private val mediaExportManager: MediaExportManager,
) {
  companion object {
    private const val TAG = "DownloadQueueManager"
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
  val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

  private val runningJobs = ConcurrentHashMap<String, Job>()
  private val cancelFlags = ConcurrentHashMap<String, AtomicBoolean>()
  private val schedulingLock = Any()

  init {
    scope.launch {
      val saved = historyRepository.loadTasks()
      if (saved.isNotEmpty()) {
        _tasks.value = saved
      }
    }
  }

  private fun str(language: AppLanguage, @StringRes id: Int, vararg args: Any): String =
    AppLocaleHelper.localizedContext(context, language).getString(id, *args)

  private fun strCurrent(@StringRes id: Int, vararg args: Any): String =
    str(AppLocaleHelper.readBootLanguage(context), id, *args)

  suspend fun findExistingInLibrary(
    tracks: List<TrackItem>,
    collection: CollectionInfo? = null,
  ): Set<String> = withContext(Dispatchers.IO) {
    if (tracks.isEmpty()) return@withContext emptySet()
    val settings = settingsRepository.getCurrentSettings()
    val collectionFolder = if (collection != null && settings.organizeCollectionsInSubfolders) {
      val primaryArtist = tracks.firstOrNull()?.albumArtist?.ifBlank { tracks.firstOrNull()?.artist }
      SpotifyLinkParser.buildCollectionSubfolder(
        collectionType = collection.type,
        collectionTitle = collection.title,
        primaryArtist = primaryArtist,
      )
    } else {
      null
    }

    val libraryIndex = mediaExportManager.scanLibraryIndex(settings, collectionFolder)
    val completedTasks = _tasks.value.filter { it.status == DownloadStatus.COMPLETED && !it.outputUri.isNullOrBlank() }
    val uriAliveCache = HashMap<String, Boolean>()
    val existingCompletedFingerprints = completedTasks.mapNotNull { t ->
      val uri = t.outputUri ?: return@mapNotNull null
      val alive = uriAliveCache.getOrPut(uri) { mediaExportManager.uriExists(uri) }
      if (alive) TrackDeduplicator.fingerprint(t.track) else null
    }

    val presentKeys = HashSet<String>()
    for (track in tracks) {
      val fp = TrackDeduplicator.fingerprint(track)
      val inHistory = existingCompletedFingerprints.any { it.matches(fp) }
      val inStorage = !inHistory && libraryIndex.matches(
        track = track,
        formatFilter = null,
        targetSubfolder = collectionFolder,
      ) != null
      if (inHistory || inStorage) {
        presentKeys.add(track.stableKey)
      }
    }
    presentKeys
  }

  suspend fun enqueue(
    tracks: List<TrackItem>,
    formatOverride: AudioFormat? = null,
    bitrateOverride: AudioBitrate? = null,
    collection: CollectionInfo? = null,
    forceRedownload: Boolean = false,
  ): EnqueueResult = withContext(Dispatchers.IO) {
    if (tracks.isEmpty()) return@withContext EnqueueResult()

    val settings = settingsRepository.getCurrentSettings()
    val fmt = formatOverride ?: settings.format
    val br = bitrateOverride ?: settings.bitrate
    val policy = settings.duplicatePolicy

    val batchId = collection?.let { "${it.type}:${it.stableKey}:${System.currentTimeMillis()}" }
    val collectionFolder = if (collection != null && settings.organizeCollectionsInSubfolders) {
      val primaryArtist = tracks.firstOrNull()?.albumArtist?.ifBlank { tracks.firstOrNull()?.artist }
      SpotifyLinkParser.buildCollectionSubfolder(
        collectionType = collection.type,
        collectionTitle = collection.title,
        primaryArtist = primaryArtist,
      )
    } else {
      null
    }

    // 1. Deduplicate repeats inside the same batch (unless policy is KEEP_BOTH)
    val (candidateTracks, internalDups) = if (policy == DuplicatePolicy.KEEP_BOTH && !forceRedownload) {
      tracks to 0
    } else {
      val dedup = TrackDeduplicator.deduplicateBatch(tracks)
      dedup.uniqueTracks to dedup.removedCount
    }

    // 2. Skip tracks already actively downloading/queued right now
    val activeFingerprints = _tasks.value
      .filter { it.status.isActive }
      .map { TrackDeduplicator.fingerprint(it.track) }

    var skippedActive = 0
    val notActiveTracks = mutableListOf<TrackItem>()
    for (track in candidateTracks) {
      val fp = TrackDeduplicator.fingerprint(track)
      if (activeFingerprints.any { it.matches(fp) }) {
        skippedActive++
      } else {
        notActiveTracks.add(track)
      }
    }

    // 3. When policy == SKIP (and not explicit force re-download), check both confirmed history & real storage
    var skippedDuplicates = internalDups
    val tracksToEnqueue = if (policy == DuplicatePolicy.SKIP && !forceRedownload && notActiveTracks.isNotEmpty()) {
      val libraryIndex = mediaExportManager.scanLibraryIndex(settings, collectionFolder)
      val formatFilter = formatOverride // Allow downloading same song in a NEW explicitly chosen format (e.g. FLAC)
      val completedTasks = _tasks.value.filter { it.status == DownloadStatus.COMPLETED && !it.outputUri.isNullOrBlank() }
      val uriAliveCache = HashMap<String, Boolean>()
      val confirmedHistory = completedTasks.mapNotNull { t ->
        if (formatFilter != null && t.format != formatFilter) return@mapNotNull null
        val uri = t.outputUri ?: return@mapNotNull null
        val alive = uriAliveCache.getOrPut(uri) { mediaExportManager.uriExists(uri) }
        if (alive) TrackDeduplicator.fingerprint(t.track) else null
      }

      val filtered = mutableListOf<TrackItem>()
      for (track in notActiveTracks) {
        val fp = TrackDeduplicator.fingerprint(track)
        val inHistory = confirmedHistory.any { it.matches(fp) }
        val inStorage = !inHistory && libraryIndex.matches(
          track = track,
          formatFilter = formatFilter,
          targetSubfolder = collectionFolder,
        ) != null
        if (inHistory || inStorage) {
          skippedDuplicates++
        } else {
          filtered.add(track)
        }
      }
      filtered
    } else {
      notActiveTracks
    }

    // Preserve track order in the visual list while keeping track 1 first in FIFO execution
    val newTasks = tracksToEnqueue.map { track ->
      DownloadTask(
        id = UUID.randomUUID().toString(),
        track = track,
        format = fmt,
        bitrate = br,
        generateLrc = settings.generateLrc,
        collectionId = batchId,
        collectionTitle = collection?.title,
        collectionType = collection?.type,
        collectionSubfolder = collectionFolder,
        numberInCollection = collection != null && settings.numberCollectionTracks,
        status = DownloadStatus.QUEUED,
        progress = 0,
        stageMessage = str(settings.language, R.string.stage_queued),
      )
    }

    if (newTasks.isNotEmpty()) {
      // Prepend newest batch at the top while keeping track 1..N top-to-bottom
      _tasks.update { current -> newTasks + current }
      persistSnapshot()
      startServiceAndSchedule()
    }

    EnqueueResult(
      queuedCount = newTasks.size,
      skippedDuplicatesCount = skippedDuplicates,
      skippedActiveCount = skippedActive,
    )
  }

  fun cancelCollection(collectionId: String) {
    val ids = _tasks.value.filter { it.collectionId == collectionId && it.status.isActive }.map { it.id }
    ids.forEach { id ->
      cancelFlags.computeIfAbsent(id) { AtomicBoolean(false) }.set(true)
      runningJobs.remove(id)?.cancel()
    }
    _tasks.update { list ->
      list.map { task ->
        if (task.collectionId == collectionId && task.status.isActive) {
          task.copy(
            status = DownloadStatus.CANCELLED,
            stageMessage = strCurrent(R.string.stage_cancelled),
            updatedAtMillis = System.currentTimeMillis(),
          )
        } else {
          task
        }
      }
    }
    scope.launch {
      persistSnapshot()
      scheduleNextIfNeeded()
    }
  }

  fun retryCollection(collectionId: String) {
    scope.launch {
      val lang = settingsRepository.getCurrentSettings().language
      var changed = false
      _tasks.update { list ->
        list.map { task ->
          if (task.collectionId == collectionId &&
            (task.status == DownloadStatus.FAILED || task.status == DownloadStatus.CANCELLED)
          ) {
            changed = true
            cancelFlags.remove(task.id)
            task.copy(
              status = DownloadStatus.QUEUED,
              progress = 0,
              stageMessage = str(lang, R.string.stage_retry_queued),
              errorMessage = null,
              updatedAtMillis = System.currentTimeMillis(),
            )
          } else {
            task
          }
        }
      }
      if (changed) {
        persistSnapshot()
        startServiceAndSchedule()
      }
    }
  }

  fun retryTask(taskId: String) {
    scope.launch {
      val lang = settingsRepository.getCurrentSettings().language
      cancelFlags.remove(taskId)
      updateTask(taskId) { task ->
        task.copy(
          status = DownloadStatus.QUEUED,
          progress = 0,
          stageMessage = str(lang, R.string.stage_retry_queued),
          errorMessage = null,
          updatedAtMillis = System.currentTimeMillis(),
        )
      }
      persistSnapshot()
      startServiceAndSchedule()
    }
  }

  fun retryAllFailed() {
    scope.launch {
      val lang = settingsRepository.getCurrentSettings().language
      var changed = false
      _tasks.update { list ->
        list.map { task ->
          if (task.status == DownloadStatus.FAILED || task.status == DownloadStatus.CANCELLED) {
            changed = true
            cancelFlags.remove(task.id)
            task.copy(
              status = DownloadStatus.QUEUED,
              progress = 0,
              stageMessage = str(lang, R.string.stage_retry_queued),
              errorMessage = null,
              updatedAtMillis = System.currentTimeMillis(),
            )
          } else {
            task
          }
        }
      }
      if (changed) {
        persistSnapshot()
        startServiceAndSchedule()
      }
    }
  }

  fun cancelTask(taskId: String) {
    cancelFlags.computeIfAbsent(taskId) { AtomicBoolean(false) }.set(true)
    runningJobs.remove(taskId)?.cancel()
    updateTask(taskId) { task ->
      if (task.status.isActive) {
        task.copy(
          status = DownloadStatus.CANCELLED,
          stageMessage = strCurrent(R.string.stage_cancelled),
          updatedAtMillis = System.currentTimeMillis(),
        )
      } else {
        task
      }
    }
    scope.launch {
      persistSnapshot()
      scheduleNextIfNeeded()
    }
  }

  fun cancelAllActive() {
    val activeIds = _tasks.value.filter { it.status.isActive }.map { it.id }
    activeIds.forEach { id ->
      cancelFlags.computeIfAbsent(id) { AtomicBoolean(false) }.set(true)
      runningJobs.remove(id)?.cancel()
    }
    val cancelledLabel = strCurrent(R.string.stage_cancelled)
    _tasks.update { list ->
      list.map { task ->
        if (task.status.isActive) {
          task.copy(
            status = DownloadStatus.CANCELLED,
            stageMessage = cancelledLabel,
            updatedAtMillis = System.currentTimeMillis(),
          )
        } else {
          task
        }
      }
    }
    scope.launch { persistSnapshot() }
  }

  fun removeTask(taskId: String) {
    cancelTask(taskId)
    _tasks.update { list -> list.filterNot { it.id == taskId } }
    scope.launch { persistSnapshot() }
  }

  fun clearCompleted() {
    _tasks.update { list -> list.filterNot { it.status == DownloadStatus.COMPLETED } }
    scope.launch { persistSnapshot() }
  }

  fun hasActiveWork(): Boolean = _tasks.value.any { it.status.isActive }

  internal fun scheduleNextIfNeeded() {
    scope.launch {
      val maxConcurrent = settingsRepository.getCurrentSettings().concurrentDownloads.coerceIn(1, 3)
      synchronized(schedulingLock) {
        val currentlyRunning = runningJobs.size
        val availableSlots = (maxConcurrent - currentlyRunning).coerceAtLeast(0)
        if (availableSlots == 0) return@synchronized

        val nextQueued = _tasks.value
          .filter { it.status == DownloadStatus.QUEUED && !runningJobs.containsKey(it.id) }
          .take(availableSlots)

        nextQueued.forEach { task ->
          val flag = AtomicBoolean(false)
          cancelFlags[task.id] = flag
          val job = scope.launch {
            runDownloadTask(task.id, flag)
          }
          runningJobs[task.id] = job
        }
      }
    }
  }

  private fun startServiceAndSchedule() {
    val intent = Intent(context, DownloadForegroundService::class.java).apply {
      action = DownloadForegroundService.ACTION_START_OR_SYNC
    }
    runCatching {
      ContextCompat.startForegroundService(context, intent)
    }.onFailure { err ->
      // Fallback: still process queue even if background start restriction applies
      Log.w(TAG, "startForegroundService fallback: ${err.message}")
    }
    scheduleNextIfNeeded()
  }

  private suspend fun runDownloadTask(taskId: String, cancelled: AtomicBoolean) {
    val stagingDir = File(context.cacheDir, "staging/$taskId").apply {
      deleteRecursively()
      mkdirs()
    }
    try {
      val task = _tasks.value.firstOrNull { it.id == taskId } ?: return
      val settings = settingsRepository.getCurrentSettings()

      updateTask(taskId) {
        it.copy(
          status = DownloadStatus.SEARCHING,
          progress = 2,
          stageMessage = str(settings.language, R.string.stage_starting_engine),
          errorMessage = null,
          updatedAtMillis = System.currentTimeMillis(),
        )
      }

      val staged = engine.downloadTrackToStaging(
        track = task.track,
        format = task.format,
        bitrate = task.bitrate,
        generateLrc = task.generateLrc,
        settings = settings,
        stagingDir = stagingDir,
        collectionType = task.collectionType,
        numberTracks = task.numberInCollection,
        onProgress = { percent, stage, message ->
          if (!cancelled.get()) {
            val mappedStatus = when (stage) {
              "searching" -> DownloadStatus.SEARCHING
              "downloading" -> DownloadStatus.DOWNLOADING
              "converting" -> DownloadStatus.CONVERTING
              "tagging" -> DownloadStatus.TAGGING
              "exporting" -> DownloadStatus.EXPORTING
              else -> DownloadStatus.DOWNLOADING
            }
            updateTask(taskId) { current ->
              if (current.status.isActive) {
                current.copy(
                  status = mappedStatus,
                  progress = percent.coerceIn(0, 99),
                  stageMessage = message,
                  updatedAtMillis = System.currentTimeMillis(),
                )
              } else {
                current
              }
            }
          }
        },
        isCancelled = { cancelled.get() },
      )

      if (cancelled.get()) {
        throw CancellationException("Cancelled by user")
      }

      val destLabel = if (!task.collectionSubfolder.isNullOrBlank()) {
        "${settings.outputDisplayLabel}/${task.collectionSubfolder}"
      } else {
        settings.outputDisplayLabel
      }
      updateTask(taskId) {
        it.copy(
          status = DownloadStatus.EXPORTING,
          progress = 96,
          stageMessage = str(settings.language, R.string.stage_saving_to, destLabel),
          updatedAtMillis = System.currentTimeMillis(),
        )
      }

      val audioFile = File(staged.audioPath)
      val lrcFile = staged.lrcPath?.let(::File)?.takeIf { it.exists() }
      val exported = mediaExportManager.exportTrack(
        stagedAudioFile = audioFile,
        stagedLrcFile = lrcFile,
        format = task.format,
        settings = settings,
        collectionSubfolder = task.collectionSubfolder,
        duplicatePolicy = settings.duplicatePolicy,
      )

      updateTask(taskId) {
        it.copy(
          status = DownloadStatus.COMPLETED,
          progress = 100,
          stageMessage = if (exported.exportedLrc) {
            str(settings.language, R.string.stage_saved_with_lrc)
          } else {
            str(settings.language, R.string.stage_saved)
          },
          outputUri = exported.uriString,
          outputDisplayPath = exported.displayPath,
          fileName = exported.fileName,
          fileSizeBytes = exported.fileSizeBytes,
          hasLrc = exported.exportedLrc,
          errorMessage = null,
          updatedAtMillis = System.currentTimeMillis(),
        )
      }
    } catch (ce: CancellationException) {
      updateTask(taskId) {
        it.copy(
          status = DownloadStatus.CANCELLED,
          stageMessage = strCurrent(R.string.stage_cancelled),
          updatedAtMillis = System.currentTimeMillis(),
        )
      }
    } catch (t: Throwable) {
      val msg = t.message?.trim().orEmpty()
      if (cancelled.get() || msg.contains("CancelledDownloadError", ignoreCase = true)) {
        updateTask(taskId) {
          it.copy(
            status = DownloadStatus.CANCELLED,
            stageMessage = strCurrent(R.string.stage_cancelled),
            updatedAtMillis = System.currentTimeMillis(),
          )
        }
      } else {
        Log.e(TAG, "Download failed for task $taskId", t)
        val friendly = cleanErrorMessage(msg)
        updateTask(taskId) {
          it.copy(
            status = DownloadStatus.FAILED,
            stageMessage = strCurrent(R.string.stage_failed),
            errorMessage = friendly,
            updatedAtMillis = System.currentTimeMillis(),
          )
        }
      }
    } finally {
      stagingDir.deleteRecursively()
      runningJobs.remove(taskId)
      cancelFlags.remove(taskId)
      persistSnapshot()
      scheduleNextIfNeeded()
    }
  }

  private fun updateTask(taskId: String, transform: (DownloadTask) -> DownloadTask) {
    _tasks.update { list ->
      list.map { if (it.id == taskId) transform(it) else it }
    }
  }

  private suspend fun persistSnapshot() {
    historyRepository.saveTasks(_tasks.value)
  }

  private fun cleanErrorMessage(raw: String): String {
    if (raw.isBlank()) return strCurrent(R.string.error_download_generic)
    // Strip verbose Python traceback prefixes while keeping the final meaningful message
    val lastLine = raw.lineSequence()
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .lastOrNull()
      ?: raw
    return lastLine.removePrefix("RuntimeError: ").removePrefix("AudioProviderError: ").take(180)
  }
}
