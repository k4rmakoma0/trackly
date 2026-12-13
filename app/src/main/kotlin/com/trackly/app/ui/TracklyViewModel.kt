package com.trackly.app.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trackly.app.R
import com.trackly.app.TracklyApplication
import com.trackly.app.model.AppLanguage
import com.trackly.app.model.AppThemeMode
import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.AudioProviderPreset
import com.trackly.app.model.CollectionInfo
import com.trackly.app.model.DownloadStatus
import com.trackly.app.model.DownloadTask
import com.trackly.app.model.DuplicatePolicy
import com.trackly.app.model.EngineState
import com.trackly.app.model.ResolveResponse
import com.trackly.app.model.SearchMode
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.model.TrackItem
import com.trackly.app.util.AppLocaleHelper
import com.trackly.app.util.SpotifyLinkParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TracklyTab(val label: String) {
  DISCOVER("Explorar"),
  DOWNLOADS("Descargas"),
  SETTINGS("Ajustes"),
}

enum class DownloadFilter(val label: String) {
  ALL("Todas"),
  ACTIVE("Activas"),
  COMPLETED("Listas"),
  FAILED("Error"),
}

data class DiscoverUiState(
  val query: String = "",
  val searchMode: SearchMode = SearchMode.SONGS,
  val isLoading: Boolean = false,
  val loadingLabel: String? = null,
  val resolved: ResolveResponse? = null,
  val previousSearchResults: ResolveResponse? = null,
  val errorMessage: String? = null,
  val selectedTrackKeys: Set<String> = emptySet(),
  val libraryTrackKeys: Set<String> = emptySet(),
  val downloadingCollectionKey: String? = null,
  val lastSharedBanner: String? = null,
)

class TracklyViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as TracklyApplication
  private val settingsRepo = app.settingsRepository
  private val engine = app.spotDlEngine
  private val queueManager = app.downloadQueueManager

  val engineState: StateFlow<EngineState> = engine.state
  val tasks: StateFlow<List<DownloadTask>> = queueManager.tasks

  val settings: StateFlow<SpotDlSettings> = settingsRepo.settingsFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = SpotDlSettings(),
  )

  val recentQueries: StateFlow<List<String>> = settingsRepo.recentQueriesFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = emptyList(),
  )

  private val _selectedTab = MutableStateFlow(TracklyTab.DISCOVER)
  val selectedTab: StateFlow<TracklyTab> = _selectedTab.asStateFlow()

  private val _downloadFilter = MutableStateFlow(DownloadFilter.ALL)
  val downloadFilter: StateFlow<DownloadFilter> = _downloadFilter.asStateFlow()

  private val _discoverState = MutableStateFlow(DiscoverUiState())
  val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

  private var searchJob: Job? = null
  private var lastCompletedCount = -1

  init {
    viewModelScope.launch {
      tasks.collect { currentTasks ->
        val completedCount = currentTasks.count { it.status == DownloadStatus.COMPLETED }
        if (completedCount != lastCompletedCount) {
          lastCompletedCount = completedCount
          refreshLibraryMarkers()
        }
      }
    }
  }

  private fun refreshLibraryMarkers() {
    val resolved = _discoverState.value.resolved ?: return
    if (resolved.tracks.isEmpty()) return
    viewModelScope.launch {
      val present = queueManager.findExistingInLibrary(resolved.tracks, resolved.collection)
      _discoverState.update { state ->
        if (state.resolved === resolved) {
          state.copy(libraryTrackKeys = present)
        } else {
          state
        }
      }
    }
  }

  private fun str(@StringRes id: Int, vararg args: Any): String =
    AppLocaleHelper.localizedContext(app, settings.value.language).getString(id, *args)

  private fun dupSkippedPhrase(count: Int): String =
    AppLocaleHelper.localizedContext(app, settings.value.language)
      .resources
      .getQuantityString(R.plurals.duplicates_skipped_phrase, count, count)

  fun selectTab(tab: TracklyTab) {
    _selectedTab.value = tab
  }

  fun selectDownloadFilter(filter: DownloadFilter) {
    _downloadFilter.value = filter
  }

  fun selectSearchMode(mode: SearchMode) {
    val current = _discoverState.value
    if (current.searchMode == mode) return
    _discoverState.update { it.copy(searchMode = mode, errorMessage = null) }
    val q = current.query.trim()
    if (q.isNotEmpty() && !SpotifyLinkParser.isDirectUrl(q)) {
      submitSearch(q, modeOverride = mode)
    }
  }

  fun onQueryChange(newQuery: String) {
    _discoverState.update {
      it.copy(
        query = newQuery,
        errorMessage = null,
        lastSharedBanner = null,
      )
    }
  }

  fun clearSearch() {
    searchJob?.cancel()
    _discoverState.update { DiscoverUiState(searchMode = it.searchMode) }
  }

  fun returnToSearchResults() {
    _discoverState.update { state ->
      val prev = state.previousSearchResults ?: return@update state
      state.copy(
        resolved = prev,
        previousSearchResults = null,
        selectedTrackKeys = emptySet(),
        errorMessage = null,
      )
    }
  }

  fun handleSharedText(rawText: String?) {
    val extracted = SpotifyLinkParser.extractShareableQuery(rawText) ?: return
    _selectedTab.value = TracklyTab.DISCOVER
    _discoverState.update {
      it.copy(
        query = extracted,
        lastSharedBanner = str(R.string.shared_link_banner),
        errorMessage = null,
      )
    }
    submitSearch(extracted)
  }

  fun submitSearch(explicitQuery: String? = null, modeOverride: SearchMode? = null) {
    val raw = (explicitQuery ?: _discoverState.value.query).trim()
    if (raw.isEmpty()) {
      _snackbarEvents.tryEmit(str(R.string.snackbar_empty_query))
      return
    }
    val cleaned = SpotifyLinkParser.extractShareableQuery(raw) ?: raw
    val activeMode = modeOverride ?: _discoverState.value.searchMode
    searchJob?.cancel()
    searchJob = viewModelScope.launch {
      _discoverState.update {
        it.copy(
          query = cleaned,
          searchMode = activeMode,
          isLoading = true,
          loadingLabel = when {
            SpotifyLinkParser.isDirectUrl(cleaned) -> str(R.string.loading_analyzing_link)
            activeMode == SearchMode.ALBUMS -> str(R.string.loading_searching_albums)
            activeMode == SearchMode.PLAYLISTS -> str(R.string.loading_searching_playlists)
            else -> str(R.string.loading_searching_songs)
          },
          errorMessage = null,
          previousSearchResults = null,
          selectedTrackKeys = emptySet(),
        )
      }
      settingsRepo.addRecentQuery(cleaned)
      try {
        val currentSettings = settingsRepo.getCurrentSettings()
        val result = engine.resolveQuery(cleaned, currentSettings, searchMode = activeMode)
        val hasItems = result.tracks.isNotEmpty() || result.collections.isNotEmpty()
        val inLibrary = if (result.tracks.isNotEmpty()) {
          queueManager.findExistingInLibrary(result.tracks, result.collection)
        } else {
          emptySet()
        }
        _discoverState.update {
          it.copy(
            isLoading = false,
            loadingLabel = null,
            resolved = result,
            libraryTrackKeys = inLibrary,
            errorMessage = if (!hasItems) {
              str(R.string.error_no_results, cleaned)
            } else {
              null
            },
          )
        }
      } catch (t: Throwable) {
        val msg = t.message?.lineSequence()?.lastOrNull { it.isNotBlank() }
          ?.removePrefix("RuntimeError: ")
          ?: str(R.string.error_search_failed)
        _discoverState.update {
          it.copy(
            isLoading = false,
            loadingLabel = null,
            errorMessage = msg,
          )
        }
      }
    }
  }

  fun openCollection(collection: CollectionInfo) {
    searchJob?.cancel()
    val previousList = _discoverState.value.resolved?.takeIf { it.collections.isNotEmpty() }
    searchJob = viewModelScope.launch {
      _discoverState.update {
        it.copy(
          isLoading = true,
          loadingLabel = if (collection.type == "album") {
            str(R.string.loading_album_tracks, collection.title)
          } else {
            str(R.string.loading_playlist_tracks, collection.title)
          },
          errorMessage = null,
          selectedTrackKeys = emptySet(),
        )
      }
      try {
        val currentSettings = settingsRepo.getCurrentSettings()
        val result = engine.resolveCollection(collection, currentSettings)
        val inLibrary = if (result.tracks.isNotEmpty()) {
          queueManager.findExistingInLibrary(result.tracks, result.collection ?: collection)
        } else {
          emptySet()
        }
        _discoverState.update {
          it.copy(
            isLoading = false,
            loadingLabel = null,
            resolved = result,
            libraryTrackKeys = inLibrary,
            previousSearchResults = previousList ?: it.previousSearchResults,
            errorMessage = if (result.tracks.isEmpty()) {
              str(R.string.error_collection_empty)
            } else {
              null
            },
          )
        }
      } catch (t: Throwable) {
        val msg = t.message?.lineSequence()?.lastOrNull { it.isNotBlank() }
          ?.removePrefix("RuntimeError: ")
          ?: str(R.string.error_collection_failed)
        _discoverState.update {
          it.copy(
            isLoading = false,
            loadingLabel = null,
            errorMessage = msg,
          )
        }
      }
    }
  }

  fun downloadCollectionDirect(collection: CollectionInfo, formatOverride: AudioFormat? = null) {
    viewModelScope.launch {
      _discoverState.update { it.copy(downloadingCollectionKey = collection.stableKey) }
      try {
        val currentSettings = settingsRepo.getCurrentSettings()
        val result = engine.resolveCollection(collection, currentSettings)
        if (result.tracks.isEmpty()) {
          _snackbarEvents.tryEmit(str(R.string.snackbar_collection_no_tracks, collection.title))
        } else {
          val enq = queueManager.enqueue(
            tracks = result.tracks,
            formatOverride = formatOverride,
            collection = result.collection ?: collection,
          )
          val fmtLabel = (formatOverride ?: currentSettings.format).label
          val kindLabel = if (collection.type == "album") {
            str(R.string.kind_album_cap)
          } else {
            str(R.string.kind_playlist_cap)
          }
          val msg = when {
            enq.queuedCount == 0 && enq.skippedDuplicatesCount > 0 ->
              str(R.string.snackbar_all_already_in_library, result.tracks.size)
            enq.queuedCount == 0 ->
              str(R.string.snackbar_track_already_active, collection.title)
            enq.skippedDuplicatesCount > 0 ->
              str(
                R.string.snackbar_collection_queued_with_skipped,
                kindLabel,
                collection.title,
                enq.queuedCount,
                dupSkippedPhrase(enq.skippedDuplicatesCount),
                fmtLabel,
              )
            else ->
              str(R.string.snackbar_collection_queued, kindLabel, collection.title, enq.queuedCount, fmtLabel)
          }
          _snackbarEvents.tryEmit(msg)
        }
      } catch (t: Throwable) {
        val msg = t.message?.lineSequence()?.lastOrNull { it.isNotBlank() }
          ?.removePrefix("RuntimeError: ")
          ?: str(R.string.error_preparing_collection)
        _snackbarEvents.tryEmit(msg)
      } finally {
        _discoverState.update { it.copy(downloadingCollectionKey = null) }
      }
    }
  }

  fun toggleTrackSelection(track: TrackItem) {
    _discoverState.update { state ->
      val key = track.stableKey
      val next = if (key in state.selectedTrackKeys) {
        state.selectedTrackKeys - key
      } else {
        state.selectedTrackKeys + key
      }
      state.copy(selectedTrackKeys = next)
    }
  }

  fun selectAllResolvedTracks() {
    _discoverState.update { state ->
      val allKeys = state.resolved?.tracks?.map { it.stableKey }?.toSet().orEmpty()
      val next = if (state.selectedTrackKeys.size == allKeys.size && allKeys.isNotEmpty()) {
        emptySet()
      } else {
        allKeys
      }
      state.copy(selectedTrackKeys = next)
    }
  }

  fun clearTrackSelection() {
    _discoverState.update { it.copy(selectedTrackKeys = emptySet()) }
  }

  fun downloadTrack(track: TrackItem, formatOverride: AudioFormat? = null) {
    val activeCollection = _discoverState.value.resolved?.collection
    viewModelScope.launch {
      val enq = queueManager.enqueue(
        tracks = listOf(track),
        formatOverride = formatOverride,
        collection = activeCollection,
      )
      val fmtLabel = (formatOverride ?: settings.value.format).label
      val msg = when {
        enq.queuedCount > 0 -> str(R.string.snackbar_track_queued, track.name, fmtLabel)
        enq.skippedActiveCount > 0 -> str(R.string.snackbar_track_already_active, track.name)
        else -> str(R.string.snackbar_track_already_in_library, track.name)
      }
      _snackbarEvents.tryEmit(msg)
    }
  }

  fun downloadAllResolved(formatOverride: AudioFormat? = null) {
    val resolved = _discoverState.value.resolved ?: return
    val tracks = resolved.tracks
    if (tracks.isEmpty()) return
    viewModelScope.launch {
      val enq = queueManager.enqueue(
        tracks = tracks,
        formatOverride = formatOverride,
        collection = resolved.collection,
      )
      val fmtLabel = (formatOverride ?: settings.value.format).label
      val colTitle = resolved.collection?.title
      val msg = when {
        enq.queuedCount == 0 && enq.skippedDuplicatesCount > 0 ->
          str(R.string.snackbar_all_already_in_library, tracks.size)
        enq.queuedCount == 0 ->
          str(R.string.snackbar_track_already_active, colTitle ?: tracks.first().name)
        enq.skippedDuplicatesCount > 0 && !colTitle.isNullOrBlank() ->
          str(
            R.string.snackbar_collection_all_queued_with_skipped,
            colTitle,
            enq.queuedCount,
            dupSkippedPhrase(enq.skippedDuplicatesCount),
            fmtLabel,
          )
        enq.skippedDuplicatesCount > 0 ->
          str(
            R.string.snackbar_tracks_queued_with_skipped,
            enq.queuedCount,
            dupSkippedPhrase(enq.skippedDuplicatesCount),
            fmtLabel,
          )
        !colTitle.isNullOrBlank() ->
          str(R.string.snackbar_collection_all_queued, colTitle, enq.queuedCount, fmtLabel)
        else ->
          str(R.string.snackbar_tracks_queued, enq.queuedCount, fmtLabel)
      }
      _snackbarEvents.tryEmit(msg)
      _discoverState.update { it.copy(selectedTrackKeys = emptySet()) }
    }
  }

  fun downloadSelectedTracks(formatOverride: AudioFormat? = null) {
    val state = _discoverState.value
    val resolved = state.resolved ?: return
    val tracks = resolved.tracks.filter { it.stableKey in state.selectedTrackKeys }
    if (tracks.isEmpty()) return
    viewModelScope.launch {
      val enq = queueManager.enqueue(
        tracks = tracks,
        formatOverride = formatOverride,
        collection = resolved.collection,
      )
      val fmtLabel = (formatOverride ?: settings.value.format).label
      val msg = when {
        enq.queuedCount == 0 && enq.skippedDuplicatesCount > 0 ->
          str(R.string.snackbar_all_already_in_library, tracks.size)
        enq.queuedCount == 0 ->
          str(R.string.snackbar_track_already_active, tracks.first().name)
        enq.skippedDuplicatesCount > 0 ->
          str(
            R.string.snackbar_selected_queued_with_skipped,
            enq.queuedCount,
            dupSkippedPhrase(enq.skippedDuplicatesCount),
            fmtLabel,
          )
        else ->
          str(R.string.snackbar_selected_queued, enq.queuedCount, fmtLabel)
      }
      _snackbarEvents.tryEmit(msg)
      _discoverState.update { it.copy(selectedTrackKeys = emptySet()) }
    }
  }

  fun cancelTask(taskId: String) = queueManager.cancelTask(taskId)
  fun cancelCollection(collectionId: String) {
    queueManager.cancelCollection(collectionId)
    _snackbarEvents.tryEmit(str(R.string.snackbar_collection_cancelled))
  }

  fun retryCollection(collectionId: String) {
    queueManager.retryCollection(collectionId)
    _snackbarEvents.tryEmit(str(R.string.snackbar_collection_retrying))
  }

  fun cancelAllActive() {
    queueManager.cancelAllActive()
    _snackbarEvents.tryEmit(str(R.string.snackbar_active_cancelled))
  }

  fun retryTask(taskId: String) {
    queueManager.retryTask(taskId)
    _snackbarEvents.tryEmit(str(R.string.snackbar_retrying_task))
  }

  fun retryAllFailed() {
    queueManager.retryAllFailed()
    _snackbarEvents.tryEmit(str(R.string.snackbar_retrying_failed))
  }

  fun removeTask(taskId: String) = queueManager.removeTask(taskId)
  fun clearCompleted() {
    queueManager.clearCompleted()
    _snackbarEvents.tryEmit(str(R.string.snackbar_history_cleared))
  }

  fun clearRecentQueries() {
    viewModelScope.launch { settingsRepo.clearRecentQueries() }
  }

  fun reinitializeEngine() {
    viewModelScope.launch {
      runCatching {
        engine.reinitialize(settingsRepo.getCurrentSettings())
        _snackbarEvents.tryEmit(str(R.string.snackbar_engine_reloaded))
      }.onFailure {
        _snackbarEvents.tryEmit(str(R.string.snackbar_engine_reload_error, it.message.orEmpty()))
      }
    }
  }

  fun updateFormat(format: AudioFormat) {
    viewModelScope.launch { settingsRepo.updateFormat(format) }
  }

  fun updateBitrate(bitrate: AudioBitrate) {
    viewModelScope.launch { settingsRepo.updateBitrate(bitrate) }
  }

  fun updateGenerateLrc(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.updateGenerateLrc(enabled) }
  }

  fun updateSkipAlbumArt(skip: Boolean) {
    viewModelScope.launch { settingsRepo.updateSkipAlbumArt(skip) }
  }

  fun updateOrganizeCollections(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.updateOrganizeCollections(enabled) }
  }

  fun updateNumberCollectionTracks(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.updateNumberCollectionTracks(enabled) }
  }

  fun updateDuplicatePolicy(policy: DuplicatePolicy) {
    viewModelScope.launch { settingsRepo.updateDuplicatePolicy(policy) }
  }

  fun updateAudioProvider(preset: AudioProviderPreset) {
    viewModelScope.launch { settingsRepo.updateAudioProvider(preset) }
  }

  fun updateConcurrentDownloads(count: Int) {
    viewModelScope.launch { settingsRepo.updateConcurrentDownloads(count) }
  }

  fun updateOutputSubfolder(subfolder: String) {
    viewModelScope.launch {
      settingsRepo.updateOutputSubfolder(subfolder)
      _snackbarEvents.tryEmit(str(R.string.snackbar_output_folder, subfolder.ifBlank { "Trackly" }))
    }
  }

  fun updateCustomFolder(uri: String?, label: String?) {
    viewModelScope.launch {
      settingsRepo.updateCustomFolder(uri, label)
      _snackbarEvents.tryEmit(
        if (uri.isNullOrBlank()) {
          str(R.string.snackbar_restored_folder, settings.value.outputSubfolder)
        } else {
          str(R.string.snackbar_chosen_folder, label ?: str(R.string.custom_folder_fallback))
        },
      )
    }
  }

  fun updateSpotifyCredentials(useOfficial: Boolean, clientId: String, clientSecret: String) {
    viewModelScope.launch {
      settingsRepo.updateSpotifyCredentials(useOfficial, clientId, clientSecret)
      engine.reconfigureSpotify(settingsRepo.getCurrentSettings())
      _snackbarEvents.tryEmit(
        if (useOfficial && clientId.isNotBlank()) {
          str(R.string.snackbar_spotify_official_on)
        } else {
          str(R.string.snackbar_spotify_free_on)
        },
      )
    }
  }

  fun updateDynamicColor(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.updateDynamicColor(enabled) }
  }

  fun updateThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { settingsRepo.updateThemeMode(mode) }
  }

  fun updateLanguage(language: AppLanguage) {
    viewModelScope.launch {
      settingsRepo.updateLanguage(language)
      AppLocaleHelper.applySystemPerAppLocale(app, language)
      engine.updateLanguage(language)
    }
  }
}
