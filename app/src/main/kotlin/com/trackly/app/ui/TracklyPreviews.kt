package com.trackly.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.trackly.app.model.AppThemeMode
import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.CollectionInfo
import com.trackly.app.model.DownloadStatus
import com.trackly.app.model.DownloadTask
import com.trackly.app.model.EngineInfo
import com.trackly.app.model.EngineState
import com.trackly.app.model.ResolveResponse
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.model.TrackItem
import com.trackly.app.ui.discover.DiscoverScreen
import com.trackly.app.ui.downloads.DownloadsScreen
import com.trackly.app.ui.settings.SettingsScreen
import com.trackly.app.ui.theme.TracklyTheme

private val sampleEngineReady = EngineState.Ready(
  EngineInfo(
    ready = true,
    spotdlVersion = "4.6.0",
    ytDlpVersion = "2026.12.06",
    mutagenVersion = "1.48.1",
    pythonVersion = "3.14.8",
    ffmpegVersion = "ffmpeg version 7.1",
    ffmpegOk = true,
    spotifyMode = "free",
  ),
)

private val sampleTracks = listOf(
  TrackItem(
    songId = "1",
    name = "Instant Crush",
    artist = "Daft Punk",
    artists = listOf("Daft Punk", "Julian Casablancas"),
    albumName = "Random Access Memories",
    duration = 337,
    year = 2013,
  ),
  TrackItem(
    songId = "2",
    name = "Get Lucky",
    artist = "Daft Punk",
    artists = listOf("Daft Punk", "Pharrell Williams"),
    albumName = "Random Access Memories",
    duration = 248,
    year = 2013,
  ),
)

@Preview(showBackground = true, name = "Explorar (Claro)")
@Composable
fun DiscoverScreenPreview() {
  TracklyTheme(themeMode = AppThemeMode.LIGHT, dynamicColor = false) {
    DiscoverScreen(
      state = DiscoverUiState(
        query = "https://open.spotify.com/album/4m2880jivSbbyEGAKfITCa",
        resolved = ResolveResponse(
          kind = "album",
          source = "spotdl_free",
          collection = CollectionInfo(
            type = "album",
            title = "Random Access Memories",
            subtitle = "Daft Punk • 13 canciones",
            trackCount = 13,
          ),
          tracks = sampleTracks,
        ),
      ),
      engineState = sampleEngineReady,
      settings = SpotDlSettings(),
      recentQueries = listOf("Daft Punk", "Bad Bunny"),
      tasks = emptyList(),
      onQueryChange = {},
      onSelectSearchMode = {},
      onSubmitSearch = {},
      onClearSearch = {},
      onReturnToSearchResults = {},
      onOpenCollection = {},
      onDownloadCollectionDirect = { _, _ -> },
      onToggleTrackSelection = {},
      onSelectAllTracks = {},
      onClearSelection = {},
      onDownloadTrack = { _, _ -> },
      onDownloadAll = {},
      onDownloadSelected = {},
      onClearRecent = {},
      onRetryEngine = {},
      onOpenSettings = {},
    )
  }
}

@Preview(showBackground = true, name = "Descargas (Oscuro)")
@Composable
fun DownloadsScreenPreview() {
  TracklyTheme(themeMode = AppThemeMode.DARK, dynamicColor = false) {
    DownloadsScreen(
      tasks = listOf(
        DownloadTask(
          id = "a",
          track = sampleTracks[0],
          format = AudioFormat.FLAC,
          bitrate = AudioBitrate.AUTO,
          generateLrc = true,
          status = DownloadStatus.DOWNLOADING,
          progress = 64,
          stageMessage = "Descargando audio (64%) • 1.8 MB/s",
        ),
        DownloadTask(
          id = "b",
          track = sampleTracks[1],
          format = AudioFormat.MP3,
          bitrate = AudioBitrate.KBPS_320,
          generateLrc = true,
          status = DownloadStatus.COMPLETED,
          progress = 100,
          stageMessage = "Guardada + letra .lrc",
          outputUri = "content://media/external/audio/media/1",
          outputDisplayPath = "Music/Trackly/Daft Punk - Get Lucky.mp3",
          fileSizeBytes = 9_400_000L,
          hasLrc = true,
        ),
      ),
      filter = DownloadFilter.ALL,
      onSelectFilter = {},
      onCancelTask = {},
      onCancelCollection = {},
      onRetryCollection = {},
      onCancelAllActive = {},
      onRetryTask = {},
      onRetryAllFailed = {},
      onRemoveTask = {},
      onClearCompleted = {},
      onGoToDiscover = {},
    )
  }
}

@Preview(showBackground = true, name = "Ajustes")
@Composable
fun SettingsScreenPreview() {
  TracklyTheme(themeMode = AppThemeMode.LIGHT, dynamicColor = false) {
    SettingsScreen(
      settings = SpotDlSettings(),
      engineState = sampleEngineReady,
      onUpdateFormat = {},
      onUpdateBitrate = {},
      onUpdateGenerateLrc = {},
      onUpdateSkipAlbumArt = {},
      onUpdateOrganizeCollections = {},
      onUpdateNumberCollectionTracks = {},
      onUpdateDuplicatePolicy = {},
      onUpdateAudioProvider = {},
      onUpdateConcurrentDownloads = {},
      onUpdateOutputSubfolder = {},
      onUpdateCustomFolder = { _, _ -> },
      onUpdateSpotifyCredentials = { _, _, _ -> },
      onUpdateDynamicColor = {},
      onUpdateThemeMode = {},
      onUpdateLanguage = {},
      onReinitializeEngine = {},
    )
  }
}
