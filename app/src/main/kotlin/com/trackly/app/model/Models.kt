package com.trackly.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class AudioFormat(
  val ext: String,
  val label: String,
  val mimeType: String,
  val description: String,
) {
  MP3("mp3", "MP3", "audio/mpeg", "Compatible con todo"),
  FLAC("flac", "FLAC", "audio/flac", "Sin pérdida (Hi-Res)"),
  OPUS("opus", "OPUS", "audio/opus", "Alta eficiencia"),
  M4A("m4a", "M4A", "audio/mp4", "AAC optimizado"),
  OGG("ogg", "OGG", "audio/ogg", "Vorbis abierto"),
  WAV("wav", "WAV", "audio/wav", "Audio PCM puro"),
  ;

  companion object {
    fun fromExt(value: String): AudioFormat =
      entries.firstOrNull { it.ext.equals(value, ignoreCase = true) } ?: MP3
  }
}

@Serializable
enum class AudioBitrate(
  val cliValue: String,
  val label: String,
) {
  AUTO("auto", "Auto"),
  KBPS_128("128k", "128k"),
  KBPS_192("192k", "192k"),
  KBPS_256("256k", "256k"),
  KBPS_320("320k", "320k"),
  ;

  companion object {
    fun fromCli(value: String): AudioBitrate =
      entries.firstOrNull { it.cliValue.equals(value, ignoreCase = true) } ?: AUTO
  }
}

@Serializable
enum class AudioProviderPreset(
  val label: String,
  val providers: List<String>,
) {
  YTMUSIC_AND_YT("YT Music + YT", listOf("youtube-music", "youtube")),
  YTMUSIC_ONLY("Solo YT Music", listOf("youtube-music")),
  YOUTUBE_ONLY("Solo YouTube", listOf("youtube")),
  ;

  companion object {
    fun fromName(name: String): AudioProviderPreset =
      entries.firstOrNull { it.name == name } ?: YTMUSIC_AND_YT
  }
}

@Serializable
enum class AppThemeMode(val label: String) {
  SYSTEM("Auto"),
  LIGHT("Claro"),
  DARK("Oscuro"),
  ;

  companion object {
    fun fromName(name: String): AppThemeMode =
      entries.firstOrNull { it.name == name } ?: SYSTEM
  }
}

@Serializable
enum class AppLanguage(val tag: String) {
  SYSTEM(""),
  SPANISH("es"),
  ENGLISH("en"),
  ;

  companion object {
    fun fromName(name: String): AppLanguage =
      entries.firstOrNull { it.name == name } ?: SYSTEM
  }
}

@Serializable
enum class DuplicatePolicy {
  SKIP,
  OVERWRITE,
  KEEP_BOTH,
  ;

  companion object {
    fun fromName(name: String): DuplicatePolicy =
      entries.firstOrNull { it.name == name } ?: SKIP
  }
}

@Serializable
enum class SearchMode(val apiValue: String, val label: String) {
  SONGS("songs", "Canciones"),
  ALBUMS("albums", "Álbumes"),
  PLAYLISTS("playlists", "Playlists"),
}

@Serializable
data class SpotDlSettings(
  val format: AudioFormat = AudioFormat.MP3,
  val bitrate: AudioBitrate = AudioBitrate.KBPS_320,
  val generateLrc: Boolean = true,
  val skipAlbumArt: Boolean = false,
  val organizeCollectionsInSubfolders: Boolean = true,
  val numberCollectionTracks: Boolean = true,
  val duplicatePolicy: DuplicatePolicy = DuplicatePolicy.SKIP,
  val audioProviderPreset: AudioProviderPreset = AudioProviderPreset.YTMUSIC_AND_YT,
  val outputSubfolder: String = "Trackly",
  val customFolderUri: String? = null,
  val customFolderLabel: String? = null,
  val concurrentDownloads: Int = 2,
  val useOfficialSpotifyApi: Boolean = false,
  val spotifyClientId: String = "",
  val spotifyClientSecret: String = "",
  val dynamicColor: Boolean = true,
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val language: AppLanguage = AppLanguage.SYSTEM,
) {
  val outputDisplayLabel: String
    get() = customFolderLabel?.takeIf { it.isNotBlank() && !customFolderUri.isNullOrBlank() }
      ?: "Music/${outputSubfolder.ifBlank { "Trackly" }}"
}

@Serializable
data class TrackItem(
  @SerialName("song_id") val songId: String = "",
  val name: String = "",
  val artist: String = "",
  val artists: List<String> = emptyList(),
  @SerialName("album_name") val albumName: String = "",
  @SerialName("album_artist") val albumArtist: String = "",
  @SerialName("album_id") val albumId: String = "",
  @SerialName("artist_id") val artistId: String = "",
  val duration: Int = 0,
  val year: Int = 0,
  val date: String = "",
  @SerialName("track_number") val trackNumber: Int = 1,
  @SerialName("tracks_count") val tracksCount: Int = 1,
  @SerialName("disc_number") val discNumber: Int = 1,
  @SerialName("disc_count") val discCount: Int = 1,
  val explicit: Boolean = false,
  val url: String = "",
  @SerialName("cover_url") val coverUrl: String? = null,
  val isrc: String? = null,
  val publisher: String = "",
  val genres: List<String> = emptyList(),
  @SerialName("copyright_text") val copyrightText: String? = null,
  @SerialName("download_url") val downloadUrl: String? = null,
  @SerialName("list_name") val listName: String? = null,
  @SerialName("list_url") val listUrl: String? = null,
  @SerialName("list_position") val listPosition: Int? = null,
  @SerialName("list_length") val listLength: Int? = null,
) {
  val artistsDisplay: String
    get() = artists.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: artist.ifBlank { "Artista desconocido" }

  val stableKey: String
    get() = songId.ifBlank { url.ifBlank { "$artist-$name" } }
}

@Serializable
data class CollectionInfo(
  val id: String = "",
  val type: String = "playlist",
  val title: String = "",
  val subtitle: String = "",
  @SerialName("cover_url") val coverUrl: String? = null,
  @SerialName("source_url") val sourceUrl: String = "",
  @SerialName("track_count") val trackCount: Int = 0,
  val year: String = "",
  @SerialName("is_truncated") val isTruncated: Boolean = false,
  val note: String? = null,
) {
  val stableKey: String
    get() = id.ifBlank { sourceUrl.ifBlank { "$type-$title" } }
}

@Serializable
data class ResolveResponse(
  val kind: String = "search",
  val source: String = "spotdl",
  val collection: CollectionInfo? = null,
  val collections: List<CollectionInfo> = emptyList(),
  val tracks: List<TrackItem> = emptyList(),
)

@Serializable
enum class DownloadStatus {
  QUEUED,
  SEARCHING,
  DOWNLOADING,
  CONVERTING,
  TAGGING,
  EXPORTING,
  COMPLETED,
  FAILED,
  CANCELLED,
  ;

  val isActive: Boolean
    get() = this == QUEUED ||
      this == SEARCHING ||
      this == DOWNLOADING ||
      this == CONVERTING ||
      this == TAGGING ||
      this == EXPORTING

  val isRunningNow: Boolean
    get() = this == SEARCHING ||
      this == DOWNLOADING ||
      this == CONVERTING ||
      this == TAGGING ||
      this == EXPORTING
}

@Serializable
data class DownloadTask(
  val id: String,
  val track: TrackItem,
  val format: AudioFormat,
  val bitrate: AudioBitrate,
  val generateLrc: Boolean,
  val collectionId: String? = null,
  val collectionTitle: String? = null,
  val collectionType: String? = null,
  val collectionSubfolder: String? = null,
  val numberInCollection: Boolean = false,
  val status: DownloadStatus = DownloadStatus.QUEUED,
  val progress: Int = 0,
  val stageMessage: String = "En cola…",
  val outputUri: String? = null,
  val outputDisplayPath: String? = null,
  val fileName: String? = null,
  val fileSizeBytes: Long = 0L,
  val hasLrc: Boolean = false,
  val errorMessage: String? = null,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Serializable
data class EngineInfo(
  val ready: Boolean = false,
  @SerialName("spotdl_version") val spotdlVersion: String = "",
  @SerialName("yt_dlp_version") val ytDlpVersion: String = "",
  @SerialName("mutagen_version") val mutagenVersion: String = "",
  @SerialName("python_version") val pythonVersion: String = "",
  @SerialName("ffmpeg_version") val ffmpegVersion: String = "",
  @SerialName("ffmpeg_ok") val ffmpegOk: Boolean = false,
  @SerialName("spotify_mode") val spotifyMode: String = "uninitialized",
)

sealed interface EngineState {
  data object Initializing : EngineState
  data class Ready(val info: EngineInfo) : EngineState
  data class Error(val message: String) : EngineState
}
