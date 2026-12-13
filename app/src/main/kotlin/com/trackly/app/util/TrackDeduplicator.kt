package com.trackly.app.util

import com.trackly.app.model.TrackItem
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

data class TrackFingerprint(
  val isrc: String?,
  val songId: String?,
  val artistTitleKey: String,
  val normalizedTitle: String,
  val normalizedArtist: String,
  val durationSec: Int,
) {
  fun matches(other: TrackFingerprint): Boolean {
    if (!isrc.isNullOrBlank() && !other.isrc.isNullOrBlank() && isrc.equals(other.isrc, ignoreCase = true)) {
      return true
    }
    if (!songId.isNullOrBlank() && !other.songId.isNullOrBlank() && songId == other.songId) {
      return true
    }
    if (artistTitleKey.isNotBlank() && artistTitleKey == other.artistTitleKey) {
      if (durationSec > 0 && other.durationSec > 0) {
        return abs(durationSec - other.durationSec) <= 8
      }
      return true
    }
    return false
  }
}

data class DeduplicationResult(
  val uniqueTracks: List<TrackItem>,
  val removedCount: Int,
)

object TrackDeduplicator {
  private val combiningMarksRegex = Regex("""\p{InCombiningDiacriticalMarks}+""")
  private val featSuffixRegex = Regex(
    """\s*[\(\[]\s*(?:feat\.?|ft\.?|featuring|with)\s+[^\)\]]+[\)\]]""",
    RegexOption.IGNORE_CASE,
  )
  private val noisyBracketRegex = Regex(
    """\s*[\(\[]\s*(?:official\s*(?:music\s*)?(?:video|audio|visualizer|lyric\s*video)?|lyrics?|lyric\s*video|audio|hd|hq|4k|explicit|clean|album\s*version|single\s*version|radio\s*edit|remaster(?:ed)?(?:\s*\d{4})?|\d{4}\s*remaster(?:ed)?)\s*[\)\]]""",
    RegexOption.IGNORE_CASE,
  )
  private val noisyDashRegex = Regex(
    """\s*-\s*(?:remaster(?:ed)?(?:\s*\d{4})?|\d{4}\s*remaster(?:ed)?|official\s*(?:audio|video)|radio\s*edit|single\s*version|album\s*version)\s*$""",
    RegexOption.IGNORE_CASE,
  )
  private val leadingTrackNumRegex = Regex("""^\d{1,3}\s*[-._)]\s*""")
  private val nonAlphaNumRegex = Regex("""[^a-z0-9]+""")

  fun normalizeTitle(raw: String): String {
    var cleaned = stripAccents(raw).lowercase(Locale.ROOT)
    cleaned = featSuffixRegex.replace(cleaned, " ")
    cleaned = noisyBracketRegex.replace(cleaned, " ")
    cleaned = noisyDashRegex.replace(cleaned, " ")
    return collapseAlphaNum(cleaned)
  }

  fun normalizeArtist(raw: String): String {
    val first = raw.split(",", "&", " feat.", " ft.", " x ", " X ", ignoreCase = true)
      .firstOrNull()
      .orEmpty()
    return collapseAlphaNum(stripAccents(first).lowercase(Locale.ROOT))
  }

  fun normalizeRaw(raw: String): String =
    collapseAlphaNum(stripAccents(raw).lowercase(Locale.ROOT))

  fun fingerprint(track: TrackItem): TrackFingerprint {
    val normTitle = normalizeTitle(track.name)
    val rawArtist = track.artists.firstOrNull()?.takeIf { it.isNotBlank() } ?: track.artist
    val normArtist = normalizeArtist(rawArtist)
    val key = if (normArtist.isNotBlank() && normTitle.isNotBlank()) {
      "$normArtist|$normTitle"
    } else {
      ""
    }
    return TrackFingerprint(
      isrc = track.isrc?.trim()?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT),
      songId = track.songId.trim().takeIf { it.isNotBlank() },
      artistTitleKey = key,
      normalizedTitle = normTitle,
      normalizedArtist = normArtist,
      durationSec = track.duration,
    )
  }

  fun fingerprintFromMetadata(
    title: String?,
    artist: String?,
    durationSec: Int = 0,
  ): TrackFingerprint? {
    val normTitle = normalizeTitle(title.orEmpty())
    val normArtist = normalizeArtist(artist.orEmpty())
    if (normTitle.isBlank() || normArtist.isBlank()) return null
    return TrackFingerprint(
      isrc = null,
      songId = null,
      artistTitleKey = "$normArtist|$normTitle",
      normalizedTitle = normTitle,
      normalizedArtist = normArtist,
      durationSec = durationSec,
    )
  }

  /**
   * Matches a track against an existing audio filename (e.g.
   * "Daft Punk - Instant Crush.mp3", "01 - Give Life Back to Music.mp3",
   * or "01 - Daft Punk - One More Time.mp3").
   */
  fun matchesFileName(
    track: TrackItem,
    fileName: String,
    sameCollectionFolder: Boolean = false,
  ): Boolean {
    val fp = fingerprint(track)
    if (fp.normalizedTitle.isBlank()) return false

    val baseName = fileName.substringBeforeLast('.')
    val withoutTrackNum = leadingTrackNumRegex.replace(baseName, "").trim()
    val normFile = normalizeTitle(withoutTrackNum)
    if (normFile.isBlank()) return false

    // Exact "artist title" match (covers "Artist - Title.mp3" and "01 - Artist - Title.mp3")
    if (fp.normalizedArtist.isNotBlank()) {
      val artistAndTitle = "${fp.normalizedArtist} ${fp.normalizedTitle}"
      if (normFile == artistAndTitle) return true

      // Handle multi-artist prefix like "Daft Punk, Julian Casablancas - Instant Crush"
      val parts = withoutTrackNum.split(" - ", limit = 2)
      if (parts.size == 2) {
        val fileArtist = normalizeArtist(parts[0])
        val fileTitle = normalizeTitle(parts[1])
        if (fileArtist == fp.normalizedArtist && fileTitle == fp.normalizedTitle) {
          return true
        }
      }
    }

    // Inside an album subfolder, files are named "01 - Title.mp3" (title only)
    if (sameCollectionFolder && normFile == fp.normalizedTitle) {
      return true
    }

    return false
  }

  /**
   * Removes duplicate songs inside a single batch (e.g. a playlist containing the same song twice)
   * while preserving original order.
   */
  fun deduplicateBatch(tracks: List<TrackItem>): DeduplicationResult {
    val kept = mutableListOf<TrackItem>()
    val seen = mutableListOf<TrackFingerprint>()
    var removed = 0
    for (track in tracks) {
      val fp = fingerprint(track)
      if (seen.any { it.matches(fp) }) {
        removed++
      } else {
        seen.add(fp)
        kept.add(track)
      }
    }
    return DeduplicationResult(uniqueTracks = kept, removedCount = removed)
  }

  private fun stripAccents(input: String): String {
    val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
    return combiningMarksRegex.replace(normalized, "")
  }

  private fun collapseAlphaNum(input: String): String =
    nonAlphaNumRegex.replace(input, " ").trim()
}
