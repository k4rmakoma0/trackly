package com.trackly.app

import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.util.SpotifyLinkParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyLinkParserTest {

  @Test
  fun extractsSpotifyTrackUrlFromSpanishShareText() {
    val shared = "Escucha esta canción en Spotify: https://open.spotify.com/intl-es/track/4cOdK2wGLETKBW3PvgPWqT?si=abc123!"
    val extracted = SpotifyLinkParser.extractShareableQuery(shared)
    assertEquals(
      "https://open.spotify.com/intl-es/track/4cOdK2wGLETKBW3PvgPWqT?si=abc123",
      extracted,
    )
    assertTrue(SpotifyLinkParser.isDirectUrl(extracted!!))
    assertEquals("Canción de Spotify", SpotifyLinkParser.detectLinkBadge(extracted))
  }

  @Test
  fun convertsSpotifyUriToHttpsUrl() {
    val extracted = SpotifyLinkParser.extractShareableQuery("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M")
    assertEquals("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M", extracted)
    assertEquals("Playlist de Spotify", SpotifyLinkParser.detectLinkBadge(extracted!!))
  }

  @Test
  fun extractsShortSpotifyLink() {
    val extracted = SpotifyLinkParser.extractShareableQuery("Mira este álbum https://spotify.link/XyZ123AbC")
    assertEquals("https://spotify.link/XyZ123AbC", extracted)
    assertEquals("Enlace de Spotify", SpotifyLinkParser.detectLinkBadge(extracted!!))
  }

  @Test
  fun preservesPlainTextSearchQuery() {
    val extracted = SpotifyLinkParser.extractShareableQuery("  Daft Punk Instant Crush  ")
    assertEquals("Daft Punk Instant Crush", extracted)
    assertFalse(SpotifyLinkParser.isDirectUrl(extracted!!))
    assertNull(SpotifyLinkParser.detectLinkBadge(extracted))
  }

  @Test
  fun formatsDurationsAndFileSizes() {
    assertEquals("3:05", SpotifyLinkParser.formatDuration(185))
    assertEquals("1:02:09", SpotifyLinkParser.formatDuration(3729))
    assertEquals("--:--", SpotifyLinkParser.formatDuration(0))
    assertEquals("512 KB", SpotifyLinkParser.formatFileSize(512L * 1024L))
    assertEquals("8.5 MB", SpotifyLinkParser.formatFileSize((8.5 * 1024 * 1024).toLong()))
  }

  @Test
  fun sanitizesUnsafeFilenameChars() {
    assertEquals("AC_DC - Back_In_Black.mp3", SpotifyLinkParser.sanitizeFileName("AC/DC - Back:In?Black.mp3"))
  }

  @Test
  fun parsesFormatsAndBitratesSafely() {
    assertEquals(AudioFormat.FLAC, AudioFormat.fromExt("FLAC"))
    assertEquals(AudioFormat.MP3, AudioFormat.fromExt("unknown"))
    assertEquals(AudioBitrate.KBPS_320, AudioBitrate.fromCli("320k"))
    assertEquals(AudioBitrate.AUTO, AudioBitrate.fromCli("invalid"))
  }

  @Test
  fun buildsCleanAlbumAndPlaylistSubfolders() {
    assertEquals(
      "Daft Punk - Random Access Memories",
      SpotifyLinkParser.buildCollectionSubfolder(
        collectionType = "album",
        collectionTitle = "Random Access Memories",
        primaryArtist = "Daft Punk",
      ),
    )
    assertEquals(
      "Daft Punk - Discovery",
      SpotifyLinkParser.buildCollectionSubfolder(
        collectionType = "album",
        collectionTitle = "Daft Punk - Discovery",
        primaryArtist = "Daft Punk",
      ),
    )
    assertEquals(
      "Top Hits 2026 Best",
      SpotifyLinkParser.buildCollectionSubfolder(
        collectionType = "playlist",
        collectionTitle = "Top Hits 2026: Best...",
        primaryArtist = "Spotify",
      ),
    )
  }
}
