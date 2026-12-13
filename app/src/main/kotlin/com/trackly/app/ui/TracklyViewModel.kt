package com.trackly.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trackly.app.TracklyApplication
import com.trackly.app.model.AppThemeMode
import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.AudioProviderPreset
import com.trackly.app.model.DownloadTask
import com.trackly.app.model.EngineState
import com.trackly.app.model.ResolveResponse
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.model.TrackItem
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
  val isLoading: Boolean = false,
  val resolved: ResolveResponse? = null,
  val errorMessage: String? = null,
  val selectedTrackKeys: Set<String> = emptySet(),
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

  fun selectTab(tab: TracklyTab) {
    _selectedTab.value = tab
  }

  fun selectDownloadFilter(filter: DownloadFilter) {
    _downloadFilter.value = filter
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
    _discoverState.value = DiscoverUiState()
  }

  fun handleSharedText(rawText: String?) {
    val extracted = SpotifyLinkParser.extractShareableQuery(rawText) ?: return
    _selectedTab.value = TracklyTab.DISCOVER
    _discoverState.update {
      it.copy(
        query = extracted,
        lastSharedBanner = "Enlace recibido desde Compartir",
        errorMessage = null,
      )
    }
    submitSearch(extracted)
  }

  fun submitSearch(explicitQuery: String? = null) {
    val raw = (explicitQuery ?: _discoverState.value.query).trim()
    if (raw.isEmpty()) {
      _snackbarEvents.tryEmit("Escribe una canción o pega un enlace de Spotify")
      return
    }
    val cleaned = SpotifyLinkParser.extractShareableQuery(raw) ?: raw
    searchJob?.cancel()
    searchJob = viewModelScope.launch {
      _discoverState.update {
        it.copy(
          query = cleaned,
          isLoading = true,
          errorMessage = null,
          selectedTrackKeys = emptySet(),
        )
      }
      settingsRepo.addRecentQuery(cleaned)
      try {
        val currentSettings = settingsRepo.getCurrentSettings()
        val result = engine.resolveQuery(cleaned, currentSettings)
        _discoverState.update {
          it.copy(
            isLoading = false,
            resolved = result,
            errorMessage = if (result.tracks.isEmpty()) {
              "No se encontraron resultados para \"$cleaned\"."
            } else {
              null
            },
          )
        }
      } catch (t: Throwable) {
        val msg = t.message?.lineSequence()?.lastOrNull { it.isNotBlank() }
          ?.removePrefix("RuntimeError: ")
          ?: "No se pudo consultar la búsqueda"
        _discoverState.update {
          it.copy(
            isLoading = false,
            errorMessage = msg,
          )
        }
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
    queueManager.enqueue(listOf(track), formatOverride = formatOverride)
    val fmtLabel = (formatOverride ?: settings.value.format).label
    _snackbarEvents.tryEmit("En cola: ${track.name} ($fmtLabel)")
  }

  fun downloadAllResolved(formatOverride: AudioFormat? = null) {
    val tracks = _discoverState.value.resolved?.tracks.orEmpty()
    if (tracks.isEmpty()) return
    queueManager.enqueue(tracks, formatOverride = formatOverride)
    val fmtLabel = (formatOverride ?: settings.value.format).label
    _snackbarEvents.tryEmit("${tracks.size} canciones añadidas a la cola ($fmtLabel)")
    _discoverState.update { it.copy(selectedTrackKeys = emptySet()) }
  }

  fun downloadSelectedTracks(formatOverride: AudioFormat? = null) {
    val state = _discoverState.value
    val tracks = state.resolved?.tracks?.filter { it.stableKey in state.selectedTrackKeys }.orEmpty()
    if (tracks.isEmpty()) return
    queueManager.enqueue(tracks, formatOverride = formatOverride)
    val fmtLabel = (formatOverride ?: settings.value.format).label
    _snackbarEvents.tryEmit("${tracks.size} canciones seleccionadas en cola ($fmtLabel)")
    _discoverState.update { it.copy(selectedTrackKeys = emptySet()) }
  }

  fun cancelTask(taskId: String) = queueManager.cancelTask(taskId)
  fun cancelAllActive() {
    queueManager.cancelAllActive()
    _snackbarEvents.tryEmit("Descargas activas canceladas")
  }

  fun retryTask(taskId: String) {
    queueManager.retryTask(taskId)
    _snackbarEvents.tryEmit("Reintentando descarga…")
  }

  fun retryAllFailed() {
    queueManager.retryAllFailed()
    _snackbarEvents.tryEmit("Reintentando descargas fallidas…")
  }

  fun removeTask(taskId: String) = queueManager.removeTask(taskId)
  fun clearCompleted() {
    queueManager.clearCompleted()
    _snackbarEvents.tryEmit("Historial completado limpiado")
  }

  fun clearRecentQueries() {
    viewModelScope.launch { settingsRepo.clearRecentQueries() }
  }

  fun reinitializeEngine() {
    viewModelScope.launch {
      runCatching {
        engine.reinitialize(settingsRepo.getCurrentSettings())
        _snackbarEvents.tryEmit("Motor spotDL recargado correctamente")
      }.onFailure {
        _snackbarEvents.tryEmit("Error al recargar motor: ${it.message}")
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

  fun updateAudioProvider(preset: AudioProviderPreset) {
    viewModelScope.launch { settingsRepo.updateAudioProvider(preset) }
  }

  fun updateConcurrentDownloads(count: Int) {
    viewModelScope.launch { settingsRepo.updateConcurrentDownloads(count) }
  }

  fun updateOutputSubfolder(subfolder: String) {
    viewModelScope.launch {
      settingsRepo.updateOutputSubfolder(subfolder)
      _snackbarEvents.tryEmit("Carpeta de salida: Music/${subfolder.ifBlank { "Trackly" }}")
    }
  }

  fun updateCustomFolder(uri: String?, label: String?) {
    viewModelScope.launch {
      settingsRepo.updateCustomFolder(uri, label)
      _snackbarEvents.tryEmit(
        if (uri.isNullOrBlank()) {
          "Restaurado a Music/${settings.value.outputSubfolder}"
        } else {
          "Carpeta elegida: ${label ?: "Carpeta personalizada"}"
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
          "API oficial de Spotify activada"
        } else {
          "Modo automático sin credenciales activado"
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
}
