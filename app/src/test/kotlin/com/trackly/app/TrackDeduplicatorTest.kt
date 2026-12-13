package com.trackly.app

import com.trackly.app.model.TrackItem
import com.trackly.app.util.TrackDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackDeduplicatorTest {

  @Test
  fun matchesSameSongAcrossSpotifyAndYoutubeMusic() {
    val spotifyTrack = TrackItem(
      songId = "sp_12345",
      name = "Get Lucky (feat. Pharrell Williams and Nile Rodgers)",
      artist = "Daft Punk",
      artists = listOf("Daft Punk", "Pharrell Williams", "Nile Rodgers"),
      duration = 369,
      isrc = "USQX91300108",
    )
    val ytTrack = TrackItem(
      songId = "yt_abcde",
      name = "Get Lucky (Official Audio)",
      artist = "Daft Punk",
      artists = listOf("Daft Punk"),
      duration = 371,
      isrc = "",
    )

    val fp1 = TrackDeduplicator.fingerprint(spotifyTrack)
    val fp2 = TrackDeduplicator.fingerprint(ytTrack)
    assertTrue(fp1.matches(fp2))
  }

  @Test
  fun matchesByIsrcEvenWhenTitleDiffers() {
    val a = TrackItem(songId = "a", name = "Instant Crush - Radio Edit", artist = "Daft Punk", isrc = "USQX91300105")
    val b = TrackItem(songId = "b", name = "Instant Crush (Album)", artist = "Daft Punk", isrc = "usqx91300105")
    assertTrue(TrackDeduplicator.fingerprint(a).matches(TrackDeduplicator.fingerprint(b)))
  }

  @Test
  fun doesNotMergeRemixOrAcousticWithOriginal() {
    val original = TrackItem(songId = "1", name = "Get Lucky", artist = "Daft Punk", duration = 248)
    val remix = TrackItem(songId = "2", name = "Get Lucky (Daft Punk Remix)", artist = "Daft Punk", duration = 633)
    val acoustic = TrackItem(songId = "3", name = "Get Lucky (Acoustic)", artist = "Daft Punk", duration = 245)

    assertFalse(TrackDeduplicator.fingerprint(original).matches(TrackDeduplicator.fingerprint(remix)))
    assertFalse(TrackDeduplicator.fingerprint(original).matches(TrackDeduplicator.fingerprint(acoustic)))
  }

  @Test
  fun matchesNormalizedAccentsAndRemasterNoise() {
    val a = TrackItem(songId = "a", name = "Canción Animal (Remastered 2007)", artist = "Soda Stereo", duration = 246)
    val b = TrackItem(songId = "b", name = "Cancion Animal", artist = "Soda Stereo", duration = 247)
    assertTrue(TrackDeduplicator.fingerprint(a).matches(TrackDeduplicator.fingerprint(b)))
  }

  @Test
  fun matchesDownloadedFilenamesAcrossNamingPatterns() {
    val track = TrackItem(
      songId = "1",
      name = "Give Life Back to Music",
      artist = "Daft Punk",
      artists = listOf("Daft Punk"),
      duration = 276,
    )
    assertTrue(TrackDeduplicator.matchesFileName(track, "Daft Punk - Give Life Back to Music.mp3"))
    assertTrue(TrackDeduplicator.matchesFileName(track, "01 - Daft Punk - Give Life Back to Music.flac"))
    assertTrue(
      TrackDeduplicator.matchesFileName(
        track = track,
        fileName = "01 - Give Life Back to Music.mp3",
        sameCollectionFolder = true,
      ),
    )
    assertFalse(
      TrackDeduplicator.matchesFileName(
        track = track,
        fileName = "01 - Give Life Back to Music.mp3",
        sameCollectionFolder = false,
      ),
    )
    assertFalse(TrackDeduplicator.matchesFileName(track, "Daft Punk - Instant Crush.mp3"))
  }

  @Test
  fun deduplicatesRepeatedTracksInsideSamePlaylist() {
    val t1 = TrackItem(songId = "1", name = "Instant Crush", artist = "Daft Punk", duration = 337)
    val t2 = TrackItem(songId = "2", name = "Get Lucky", artist = "Daft Punk", duration = 248)
    val t1Dup = TrackItem(songId = "yt_999", name = "Instant Crush (Official Video)", artist = "Daft Punk", duration = 339)

    val result = TrackDeduplicator.deduplicateBatch(listOf(t1, t2, t1Dup))
    assertEquals(2, result.uniqueTracks.size)
    assertEquals(1, result.removedCount)
    assertEquals("Instant Crush", result.uniqueTracks[0].name)
    assertEquals("Get Lucky", result.uniqueTracks[1].name)
  }
}
