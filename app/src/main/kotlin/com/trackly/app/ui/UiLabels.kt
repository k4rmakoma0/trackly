package com.trackly.app.ui

import androidx.annotation.StringRes
import com.trackly.app.R
import com.trackly.app.model.AppLanguage
import com.trackly.app.model.AppThemeMode
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.AudioProviderPreset
import com.trackly.app.model.DuplicatePolicy
import com.trackly.app.model.SearchMode
import com.trackly.app.model.TrackItem
import com.trackly.app.util.SpotifyLinkParser

@get:StringRes
val TracklyTab.labelRes: Int
  get() = when (this) {
    TracklyTab.DISCOVER -> R.string.tab_discover
    TracklyTab.DOWNLOADS -> R.string.tab_downloads
    TracklyTab.SETTINGS -> R.string.tab_settings
  }

@get:StringRes
val DownloadFilter.labelRes: Int
  get() = when (this) {
    DownloadFilter.ALL -> R.string.filter_all
    DownloadFilter.ACTIVE -> R.string.filter_active
    DownloadFilter.COMPLETED -> R.string.filter_completed
    DownloadFilter.FAILED -> R.string.filter_failed
  }

@get:StringRes
val SearchMode.labelRes: Int
  get() = when (this) {
    SearchMode.SONGS -> R.string.search_mode_songs
    SearchMode.ALBUMS -> R.string.search_mode_albums
    SearchMode.PLAYLISTS -> R.string.search_mode_playlists
  }

@get:StringRes
val AudioFormat.descriptionRes: Int
  get() = when (this) {
    AudioFormat.MP3 -> R.string.format_desc_mp3
    AudioFormat.FLAC -> R.string.format_desc_flac
    AudioFormat.OPUS -> R.string.format_desc_opus
    AudioFormat.M4A -> R.string.format_desc_m4a
    AudioFormat.OGG -> R.string.format_desc_ogg
    AudioFormat.WAV -> R.string.format_desc_wav
  }

@get:StringRes
val AudioProviderPreset.labelRes: Int
  get() = when (this) {
    AudioProviderPreset.YTMUSIC_AND_YT -> R.string.provider_ytmusic_and_yt
    AudioProviderPreset.YTMUSIC_ONLY -> R.string.provider_ytmusic_only
    AudioProviderPreset.YOUTUBE_ONLY -> R.string.provider_youtube_only
  }

@get:StringRes
val AppThemeMode.labelRes: Int
  get() = when (this) {
    AppThemeMode.SYSTEM -> R.string.theme_system
    AppThemeMode.LIGHT -> R.string.theme_light
    AppThemeMode.DARK -> R.string.theme_dark
  }

@get:StringRes
val AppLanguage.labelRes: Int
  get() = when (this) {
    AppLanguage.SYSTEM -> R.string.lang_system
    AppLanguage.SPANISH -> R.string.lang_spanish
    AppLanguage.ENGLISH -> R.string.lang_english
  }

@get:StringRes
val DuplicatePolicy.labelRes: Int
  get() = when (this) {
    DuplicatePolicy.SKIP -> R.string.dup_policy_skip
    DuplicatePolicy.OVERWRITE -> R.string.dup_policy_overwrite
    DuplicatePolicy.KEEP_BOTH -> R.string.dup_policy_keep
  }

@get:StringRes
val DuplicatePolicy.descriptionRes: Int
  get() = when (this) {
    DuplicatePolicy.SKIP -> R.string.dup_policy_skip_desc
    DuplicatePolicy.OVERWRITE -> R.string.dup_policy_overwrite_desc
    DuplicatePolicy.KEEP_BOTH -> R.string.dup_policy_keep_desc
  }

@get:StringRes
val SpotifyLinkParser.LinkKind.badgeRes: Int
  get() = when (this) {
    SpotifyLinkParser.LinkKind.SPOTIFY_PLAYLIST -> R.string.link_badge_spotify_playlist
    SpotifyLinkParser.LinkKind.SPOTIFY_ALBUM -> R.string.link_badge_spotify_album
    SpotifyLinkParser.LinkKind.SPOTIFY_ARTIST -> R.string.link_badge_spotify_artist
    SpotifyLinkParser.LinkKind.SPOTIFY_TRACK -> R.string.link_badge_spotify_track
    SpotifyLinkParser.LinkKind.SPOTIFY_SHORT -> R.string.link_badge_spotify_short
    SpotifyLinkParser.LinkKind.SPOTIFY_URI -> R.string.link_badge_spotify_uri
    SpotifyLinkParser.LinkKind.YOUTUBE -> R.string.link_badge_youtube
  }

fun TrackItem.localizedArtists(unknownArtist: String): String =
  artists.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: artist.ifBlank { unknownArtist }
