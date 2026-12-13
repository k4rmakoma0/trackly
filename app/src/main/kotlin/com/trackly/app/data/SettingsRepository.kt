package com.trackly.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.trackly.app.model.AppLanguage
import com.trackly.app.model.AppThemeMode
import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.AudioProviderPreset
import com.trackly.app.model.DuplicatePolicy
import com.trackly.app.model.SpotDlSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tracklyDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "trackly_settings",
)

class SettingsRepository(private val context: Context) {

  private object Keys {
    val FORMAT = stringPreferencesKey("format")
    val BITRATE = stringPreferencesKey("bitrate")
    val GENERATE_LRC = booleanPreferencesKey("generate_lrc")
    val SKIP_ALBUM_ART = booleanPreferencesKey("skip_album_art")
    val ORGANIZE_COLLECTIONS = booleanPreferencesKey("organize_collections")
    val NUMBER_COLLECTION_TRACKS = booleanPreferencesKey("number_collection_tracks")
    val DUPLICATE_POLICY = stringPreferencesKey("duplicate_policy")
    val AUDIO_PROVIDER = stringPreferencesKey("audio_provider")
    val OUTPUT_SUBFOLDER = stringPreferencesKey("output_subfolder")
    val CUSTOM_FOLDER_URI = stringPreferencesKey("custom_folder_uri")
    val CUSTOM_FOLDER_LABEL = stringPreferencesKey("custom_folder_label")
    val CONCURRENT_DOWNLOADS = intPreferencesKey("concurrent_downloads")
    val USE_OFFICIAL_API = booleanPreferencesKey("use_official_api")
    val SPOTIFY_CLIENT_ID = stringPreferencesKey("spotify_client_id")
    val SPOTIFY_CLIENT_SECRET = stringPreferencesKey("spotify_client_secret")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val RECENT_QUERIES = stringPreferencesKey("recent_queries")
  }

  val settingsFlow: Flow<SpotDlSettings> = context.tracklyDataStore.data.map { prefs ->
    SpotDlSettings(
      format = AudioFormat.fromExt(prefs[Keys.FORMAT] ?: AudioFormat.MP3.ext),
      bitrate = AudioBitrate.fromCli(prefs[Keys.BITRATE] ?: AudioBitrate.KBPS_320.cliValue),
      generateLrc = prefs[Keys.GENERATE_LRC] ?: true,
      skipAlbumArt = prefs[Keys.SKIP_ALBUM_ART] ?: false,
      organizeCollectionsInSubfolders = prefs[Keys.ORGANIZE_COLLECTIONS] ?: true,
      numberCollectionTracks = prefs[Keys.NUMBER_COLLECTION_TRACKS] ?: true,
      duplicatePolicy = DuplicatePolicy.fromName(prefs[Keys.DUPLICATE_POLICY] ?: DuplicatePolicy.SKIP.name),
      audioProviderPreset = AudioProviderPreset.fromName(
        prefs[Keys.AUDIO_PROVIDER] ?: AudioProviderPreset.YTMUSIC_AND_YT.name,
      ),
      outputSubfolder = prefs[Keys.OUTPUT_SUBFOLDER]?.ifBlank { "Trackly" } ?: "Trackly",
      customFolderUri = prefs[Keys.CUSTOM_FOLDER_URI]?.takeIf { it.isNotBlank() },
      customFolderLabel = prefs[Keys.CUSTOM_FOLDER_LABEL]?.takeIf { it.isNotBlank() },
      concurrentDownloads = (prefs[Keys.CONCURRENT_DOWNLOADS] ?: 2).coerceIn(1, 3),
      useOfficialSpotifyApi = prefs[Keys.USE_OFFICIAL_API] ?: false,
      spotifyClientId = prefs[Keys.SPOTIFY_CLIENT_ID] ?: "",
      spotifyClientSecret = prefs[Keys.SPOTIFY_CLIENT_SECRET] ?: "",
      dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
      themeMode = AppThemeMode.fromName(prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name),
      language = AppLanguage.fromName(prefs[Keys.APP_LANGUAGE] ?: AppLanguage.SYSTEM.name),
    )
  }

  val recentQueriesFlow: Flow<List<String>> = context.tracklyDataStore.data.map { prefs ->
    prefs[Keys.RECENT_QUERIES]
      ?.split("\n")
      ?.map { it.trim() }
      ?.filter { it.isNotEmpty() }
      ?.take(8)
      ?: emptyList()
  }

  suspend fun getCurrentSettings(): SpotDlSettings = settingsFlow.first()

  suspend fun updateFormat(format: AudioFormat) {
    context.tracklyDataStore.edit { it[Keys.FORMAT] = format.ext }
  }

  suspend fun updateBitrate(bitrate: AudioBitrate) {
    context.tracklyDataStore.edit { it[Keys.BITRATE] = bitrate.cliValue }
  }

  suspend fun updateGenerateLrc(enabled: Boolean) {
    context.tracklyDataStore.edit { it[Keys.GENERATE_LRC] = enabled }
  }

  suspend fun updateSkipAlbumArt(skip: Boolean) {
    context.tracklyDataStore.edit { it[Keys.SKIP_ALBUM_ART] = skip }
  }

  suspend fun updateOrganizeCollections(enabled: Boolean) {
    context.tracklyDataStore.edit { it[Keys.ORGANIZE_COLLECTIONS] = enabled }
  }

  suspend fun updateNumberCollectionTracks(enabled: Boolean) {
    context.tracklyDataStore.edit { it[Keys.NUMBER_COLLECTION_TRACKS] = enabled }
  }

  suspend fun updateDuplicatePolicy(policy: DuplicatePolicy) {
    context.tracklyDataStore.edit { it[Keys.DUPLICATE_POLICY] = policy.name }
  }

  suspend fun updateAudioProvider(preset: AudioProviderPreset) {
    context.tracklyDataStore.edit { it[Keys.AUDIO_PROVIDER] = preset.name }
  }

  suspend fun updateOutputSubfolder(subfolder: String) {
    val clean = subfolder.replace(Regex("""[^a-zA-Z0-9_\- ]"""), "").trim().ifBlank { "Trackly" }
    context.tracklyDataStore.edit {
      it[Keys.OUTPUT_SUBFOLDER] = clean
      it.remove(Keys.CUSTOM_FOLDER_URI)
      it.remove(Keys.CUSTOM_FOLDER_LABEL)
    }
  }

  suspend fun updateCustomFolder(uri: String?, label: String?) {
    context.tracklyDataStore.edit {
      if (uri.isNullOrBlank()) {
        it.remove(Keys.CUSTOM_FOLDER_URI)
        it.remove(Keys.CUSTOM_FOLDER_LABEL)
      } else {
        it[Keys.CUSTOM_FOLDER_URI] = uri
        it[Keys.CUSTOM_FOLDER_LABEL] = label ?: "Carpeta personalizada"
      }
    }
  }

  suspend fun updateConcurrentDownloads(count: Int) {
    context.tracklyDataStore.edit { it[Keys.CONCURRENT_DOWNLOADS] = count.coerceIn(1, 3) }
  }

  suspend fun updateSpotifyCredentials(
    useOfficial: Boolean,
    clientId: String,
    clientSecret: String,
  ) {
    context.tracklyDataStore.edit {
      it[Keys.USE_OFFICIAL_API] = useOfficial
      it[Keys.SPOTIFY_CLIENT_ID] = clientId.trim()
      it[Keys.SPOTIFY_CLIENT_SECRET] = clientSecret.trim()
    }
  }

  suspend fun updateDynamicColor(enabled: Boolean) {
    context.tracklyDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
  }

  suspend fun updateThemeMode(mode: AppThemeMode) {
    context.tracklyDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun updateLanguage(language: AppLanguage) {
    context.tracklyDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
  }

  suspend fun addRecentQuery(query: String) {
    val clean = query.trim()
    if (clean.length < 2) return
    context.tracklyDataStore.edit { prefs ->
      val current = prefs[Keys.RECENT_QUERIES]
        ?.split("\n")
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
        ?: emptyList()
      prefs[Keys.RECENT_QUERIES] = (listOf(clean) + current).take(8).joinToString("\n")
    }
  }

  suspend fun clearRecentQueries() {
    context.tracklyDataStore.edit { it.remove(Keys.RECENT_QUERIES) }
  }
}
