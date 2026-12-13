package com.trackly.app.engine

import android.content.Context
import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.ReturnCode
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.trackly.app.R
import com.trackly.app.model.AppLanguage
import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.CollectionInfo
import com.trackly.app.model.EngineInfo
import com.trackly.app.model.EngineState
import com.trackly.app.model.ResolveResponse
import com.trackly.app.model.SearchMode
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.model.TrackItem
import com.trackly.app.util.AppLocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

interface TrackProgressCallback {
  fun onProgress(percent: Int, stage: String, message: String)
}

interface DownloadCancelChecker {
  fun isCancelled(): Boolean
}

interface InProcessFFmpegBridge {
  fun getVersion(): String
  fun execute(args: Array<String>): String
}

@Serializable
private data class FFmpegExecResponse(
  @SerialName("return_code") val returnCode: Int,
  val success: Boolean,
  val output: String,
)

@Serializable
data class StagedDownloadResult(
  @SerialName("audio_path") val audioPath: String,
  @SerialName("lrc_path") val lrcPath: String? = null,
  @SerialName("file_name") val fileName: String,
  @SerialName("file_size") val fileSize: Long = 0L,
  val format: String = "mp3",
)

@Serializable
private data class PythonDownloadConfig(
  val format: String,
  val bitrate: String,
  @SerialName("generate_lrc") val generateLrc: Boolean,
  @SerialName("skip_album_art") val skipAlbumArt: Boolean,
  @SerialName("audio_providers") val audioProviders: List<String>,
  @SerialName("number_tracks") val numberTracks: Boolean = false,
  @SerialName("collection_type") val collectionType: String = "",
)

class SpotDlEngine(private val context: Context) {
  companion object {
    private const val TAG = "SpotDlEngine"
  }

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val initMutex = Mutex()
  private var bridgeModule: PyObject? = null

  private val _state = MutableStateFlow<EngineState>(EngineState.Initializing)
  val state: StateFlow<EngineState> = _state.asStateFlow()

  private val ffmpegBridge = object : InProcessFFmpegBridge {
    override fun getVersion(): String {
      return runCatching {
        val ver = FFmpegKitConfig.getFFmpegVersion().orEmpty().ifBlank { "6.0" }
        "ffmpeg version $ver (FFmpegKit 16KB)"
      }.getOrElse { exc ->
        "unavailable: ${exc.message}"
      }
    }

    override fun execute(args: Array<String>): String {
      val session = FFmpegKit.executeWithArguments(args)
      val rc = session.returnCode
      val success = ReturnCode.isSuccess(rc)
      val codeInt = rc?.value ?: -1
      val output = session.allLogsAsString.orEmpty().takeLast(2000)
      if (!success) {
        Log.w(TAG, "FFmpegKit failed (rc=$codeInt): ${output.takeLast(400)}")
      }
      return json.encodeToString(
        FFmpegExecResponse(
          returnCode = codeInt,
          success = success,
          output = output,
        ),
      )
    }
  }

  suspend fun ensureInitialized(settings: SpotDlSettings): EngineInfo = withContext(Dispatchers.IO) {
    initMutex.withLock {
      val current = _state.value
      if (current is EngineState.Ready && bridgeModule != null) {
        return@withContext current.info
      }

      _state.value = EngineState.Initializing
      try {
        // 1. Start embedded Chaquopy Python 3.14 interpreter (16KB page aligned)
        if (!Python.isStarted()) {
          Python.start(AndroidPlatform(context))
        }

        val py = Python.getInstance()
        val module = py.getModule("trackly_bridge")

        val homeDir = File(context.filesDir, "spotdl_home").apply { mkdirs() }.absolutePath
        val cacheDir = File(context.cacheDir, "spotdl_cache").apply { mkdirs() }.absolutePath
        val qjsBin = File(context.applicationInfo.nativeLibraryDir, "libqjs.so").absolutePath

        val rawResult = module.callAttr(
          "initialize",
          homeDir,
          cacheDir,
          ffmpegBridge,
          qjsBin,
          settings.spotifyClientId,
          settings.spotifyClientSecret,
          settings.useOfficialSpotifyApi,
        ).toString()

        runCatching {
          module.callAttr("set_language", AppLocaleHelper.effectiveLanguageCode(settings.language))
        }

        val info = json.decodeFromString<EngineInfo>(rawResult)
        bridgeModule = module
        _state.value = EngineState.Ready(info)
        Log.i(
          TAG,
          "Initialized spotDL ${info.spotdlVersion}, yt-dlp ${info.ytDlpVersion}, " +
            "Python ${info.pythonVersion}, FFmpeg ok=${info.ffmpegOk} (${info.ffmpegVersion}), mode=${info.spotifyMode}",
        )
        info
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to initialize spotDL engine", t)
        val localized = AppLocaleHelper.localizedContext(context, settings.language)
        val msg = t.message ?: localized.getString(R.string.error_engine_init)
        _state.value = EngineState.Error(msg)
        throw t
      }
    }
  }

  suspend fun updateLanguage(language: AppLanguage) = withContext(Dispatchers.IO) {
    val module = bridgeModule ?: return@withContext
    runCatching {
      module.callAttr("set_language", AppLocaleHelper.effectiveLanguageCode(language))
    }
  }

  suspend fun reinitialize(settings: SpotDlSettings): EngineInfo {
    initMutex.withLock {
      bridgeModule = null
      _state.value = EngineState.Initializing
    }
    return ensureInitialized(settings)
  }

  suspend fun reconfigureSpotify(settings: SpotDlSettings) = withContext(Dispatchers.IO) {
    val module = bridgeModule ?: run {
      ensureInitialized(settings)
      bridgeModule!!
    }
    runCatching {
      module.callAttr(
        "reconfigure_spotify",
        settings.spotifyClientId,
        settings.spotifyClientSecret,
        settings.useOfficialSpotifyApi,
      )
      val current = _state.value
      if (current is EngineState.Ready) {
        val newMode = if (settings.useOfficialSpotifyApi && settings.spotifyClientId.isNotBlank()) {
          "official"
        } else {
          "free"
        }
        _state.value = EngineState.Ready(current.info.copy(spotifyMode = newMode))
      }
    }
  }

  suspend fun resolveQuery(
    query: String,
    settings: SpotDlSettings,
    searchMode: SearchMode = SearchMode.SONGS,
    limit: Int = 15,
  ): ResolveResponse = withContext(Dispatchers.IO) {
    ensureInitialized(settings)
    val localized = AppLocaleHelper.localizedContext(context, settings.language)
    val module = bridgeModule ?: error(localized.getString(R.string.error_engine_unavailable))
    runCatching { module.callAttr("set_language", AppLocaleHelper.effectiveLanguageCode(settings.language)) }
    val raw = module.callAttr("resolve_query", query, limit, searchMode.apiValue).toString()
    json.decodeFromString<ResolveResponse>(raw)
  }

  suspend fun resolveCollection(
    collection: CollectionInfo,
    settings: SpotDlSettings,
  ): ResolveResponse = withContext(Dispatchers.IO) {
    ensureInitialized(settings)
    val localized = AppLocaleHelper.localizedContext(context, settings.language)
    val module = bridgeModule ?: error(localized.getString(R.string.error_engine_unavailable))
    runCatching { module.callAttr("set_language", AppLocaleHelper.effectiveLanguageCode(settings.language)) }
    val target = if (collection.sourceUrl.contains("open.spotify.com")) {
      collection.sourceUrl
    } else {
      collection.id.ifBlank { collection.sourceUrl }
    }
    val raw = module.callAttr("resolve_collection", collection.type, target).toString()
    json.decodeFromString<ResolveResponse>(raw)
  }

  suspend fun downloadTrackToStaging(
    track: TrackItem,
    format: AudioFormat,
    bitrate: AudioBitrate,
    generateLrc: Boolean,
    settings: SpotDlSettings,
    stagingDir: File,
    collectionType: String? = null,
    numberTracks: Boolean = false,
    onProgress: (percent: Int, stage: String, message: String) -> Unit,
    isCancelled: () -> Boolean,
  ): StagedDownloadResult = withContext(Dispatchers.IO) {
    ensureInitialized(settings)
    val localized = AppLocaleHelper.localizedContext(context, settings.language)
    val module = bridgeModule ?: error(localized.getString(R.string.error_engine_unavailable))
    runCatching { module.callAttr("set_language", AppLocaleHelper.effectiveLanguageCode(settings.language)) }

    val trackJson = json.encodeToString(track)
    val cfgJson = json.encodeToString(
      PythonDownloadConfig(
        format = format.ext,
        bitrate = bitrate.cliValue,
        generateLrc = generateLrc,
        skipAlbumArt = settings.skipAlbumArt,
        audioProviders = settings.audioProviderPreset.providers,
        numberTracks = numberTracks,
        collectionType = collectionType.orEmpty(),
      ),
    )

    val callback = object : TrackProgressCallback {
      override fun onProgress(percent: Int, stage: String, message: String) {
        onProgress(percent, stage, message)
      }
    }
    val cancelChecker = object : DownloadCancelChecker {
      override fun isCancelled(): Boolean = isCancelled()
    }

    val raw = module.callAttr(
      "download_track",
      trackJson,
      cfgJson,
      stagingDir.absolutePath,
      callback,
      cancelChecker,
    ).toString()

    json.decodeFromString<StagedDownloadResult>(raw)
  }
}
