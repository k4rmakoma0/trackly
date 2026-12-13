package com.trackly.app.util

import java.util.Locale

object SpotifyLinkParser {
  private val spotifyHttpRegex = Regex(
    """https?://(?:open\.spotify\.com/(?:intl-[a-zA-Z-]+/)?(?:track|album|playlist|artist)/[A-Za-z0-9]+[^\s]*|(?:spotify\.link|spoti\.fi)/[A-Za-z0-9]+[^\s]*)""",
  )
  private val spotifyUriRegex = Regex("""spotify:(track|album|playlist|artist):([A-Za-z0-9]+)""")
  private val youtubeRegex = Regex(
    """https?://(?:(?:www\.|m\.|music\.)?youtube\.com/[^\s]+|youtu\.be/[^\s]+)""",
  )

  fun extractShareableQuery(sharedText: String?): String? {
    val text = sharedText?.trim().orEmpty()
    if (text.isEmpty()) return null

    spotifyHttpRegex.find(text)?.value?.let { return it.trimEnd('.', ',', ';', ')', '!', '"', '\'') }
    spotifyUriRegex.find(text)?.let { match ->
      val kind = match.groupValues[1]
      val id = match.groupValues[2]
      return "https://open.spotify.com/$kind/$id"
    }
    youtubeRegex.find(text)?.value?.let { return it.trimEnd('.', ',', ';', ')', '!', '"', '\'') }
    return text
  }

  fun isDirectUrl(input: String): Boolean {
    val trimmed = input.trim()
    return spotifyHttpRegex.containsMatchIn(trimmed) ||
      spotifyUriRegex.containsMatchIn(trimmed) ||
      youtubeRegex.containsMatchIn(trimmed)
  }

  fun detectLinkBadge(input: String): String? {
    val trimmed = input.trim()
    return when {
      trimmed.contains("open.spotify.com") && trimmed.contains("/playlist/") -> "Playlist de Spotify"
      trimmed.contains("open.spotify.com") && trimmed.contains("/album/") -> "Álbum de Spotify"
      trimmed.contains("open.spotify.com") && trimmed.contains("/artist/") -> "Artista de Spotify"
      trimmed.contains("open.spotify.com") && trimmed.contains("/track/") -> "Canción de Spotify"
      trimmed.contains("spotify.link") || trimmed.contains("spoti.fi") -> "Enlace de Spotify"
      spotifyUriRegex.containsMatchIn(trimmed) -> "URI de Spotify"
      youtubeRegex.containsMatchIn(trimmed) -> "Enlace de YouTube"
      else -> null
    }
  }

  fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return "--:--"
    val hours = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) {
      String.format(Locale.getDefault(), "%d:%02d:%02d", hours, mins, secs)
    } else {
      String.format(Locale.getDefault(), "%d:%02d", mins, secs)
    }
  }

  fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.getDefault(), "%.1f MB", mb)
  }

  fun sanitizeFileName(name: String): String =
    name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "trackly_audio" }

  fun sanitizeFolderName(name: String): String =
    name.replace(Regex("""[\\/:*?"<>|.]"""), " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
      .take(64)
      .ifBlank { "Coleccion" }

  fun buildCollectionSubfolder(
    collectionType: String,
    collectionTitle: String,
    primaryArtist: String? = null,
  ): String {
    val cleanTitle = sanitizeFolderName(collectionTitle)
    if (collectionType.equals("album", ignoreCase = true) && !primaryArtist.isNullOrBlank()) {
      val cleanArtist = sanitizeFolderName(primaryArtist)
      if (!cleanTitle.startsWith(cleanArtist, ignoreCase = true)) {
        return sanitizeFolderName("$cleanArtist - $cleanTitle")
      }
    }
    return cleanTitle
  }
}
