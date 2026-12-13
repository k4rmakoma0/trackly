package com.trackly.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.util.SpotifyLinkParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ExportedMedia(
  val uriString: String,
  val displayPath: String,
  val fileName: String,
  val fileSizeBytes: Long,
  val exportedLrc: Boolean,
)

class MediaExportManager(private val context: Context) {

  suspend fun exportTrack(
    stagedAudioFile: File,
    stagedLrcFile: File?,
    format: AudioFormat,
    settings: SpotDlSettings,
    collectionSubfolder: String? = null,
  ): ExportedMedia = withContext(Dispatchers.IO) {
    val safeName = SpotifyLinkParser.sanitizeFileName(stagedAudioFile.name)
    val cleanCollectionSub = collectionSubfolder
      ?.takeIf { it.isNotBlank() }
      ?.let { SpotifyLinkParser.sanitizeFolderName(it) }
    val customTree = settings.customFolderUri?.let { Uri.parse(it) }

    if (customTree != null) {
      val safExport = exportToDocumentTree(
        treeUri = customTree,
        treeLabel = settings.customFolderLabel ?: "Carpeta elegida",
        stagedAudioFile = stagedAudioFile,
        stagedLrcFile = stagedLrcFile,
        fileName = safeName,
        format = format,
        collectionSubfolder = cleanCollectionSub,
      )
      if (safExport != null) return@withContext safExport
    }

    exportToPublicMusic(
      stagedAudioFile = stagedAudioFile,
      stagedLrcFile = stagedLrcFile,
      fileName = safeName,
      format = format,
      subfolder = settings.outputSubfolder.ifBlank { "Trackly" },
      collectionSubfolder = cleanCollectionSub,
    )
  }

  private fun exportToDocumentTree(
    treeUri: Uri,
    treeLabel: String,
    stagedAudioFile: File,
    stagedLrcFile: File?,
    fileName: String,
    format: AudioFormat,
    collectionSubfolder: String?,
  ): ExportedMedia? {
    return runCatching {
      val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching null
      if (!root.canWrite()) return@runCatching null

      val targetFolder = if (!collectionSubfolder.isNullOrBlank()) {
        root.findFile(collectionSubfolder)?.takeIf { it.isDirectory }
          ?: root.createDirectory(collectionSubfolder)
          ?: root
      } else {
        root
      }

      targetFolder.findFile(fileName)?.delete()
      val targetDoc = targetFolder.createFile(format.mimeType, fileName) ?: return@runCatching null
      context.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
        stagedAudioFile.inputStream().use { input -> input.copyTo(out) }
      } ?: return@runCatching null

      var lrcSaved = false
      if (stagedLrcFile != null && stagedLrcFile.exists()) {
        val lrcName = fileName.substringBeforeLast('.') + ".lrc"
        targetFolder.findFile(lrcName)?.delete()
        val lrcDoc = targetFolder.createFile("application/octet-stream", lrcName)
        if (lrcDoc != null) {
          context.contentResolver.openOutputStream(lrcDoc.uri)?.use { out ->
            stagedLrcFile.inputStream().use { input -> input.copyTo(out) }
          }
          lrcSaved = true
        }
      }

      val displayPrefix = if (!collectionSubfolder.isNullOrBlank() && targetFolder != root) {
        "$treeLabel/$collectionSubfolder"
      } else {
        treeLabel
      }

      ExportedMedia(
        uriString = targetDoc.uri.toString(),
        displayPath = "$displayPrefix/$fileName",
        fileName = fileName,
        fileSizeBytes = stagedAudioFile.length(),
        exportedLrc = lrcSaved,
      )
    }.getOrNull()
  }

  private fun exportToPublicMusic(
    stagedAudioFile: File,
    stagedLrcFile: File?,
    fileName: String,
    format: AudioFormat,
    subfolder: String,
    collectionSubfolder: String?,
  ): ExportedMedia {
    val cleanSub = subfolder.replace(Regex("""[^a-zA-Z0-9_\- ]"""), "").trim().ifBlank { "Trackly" }
    val nestedSub = if (!collectionSubfolder.isNullOrBlank()) {
      "$cleanSub/$collectionSubfolder"
    } else {
      cleanSub
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val relativePath = "${Environment.DIRECTORY_MUSIC}/$nestedSub/"
      val resolver = context.contentResolver
      val values = ContentValues().apply {
        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Audio.Media.MIME_TYPE, format.mimeType)
        put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
        put(MediaStore.Audio.Media.IS_MUSIC, 1)
        put(MediaStore.Audio.Media.IS_PENDING, 1)
      }
      val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IllegalStateException("No se pudo crear el archivo en MediaStore")

      try {
        resolver.openOutputStream(uri)?.use { out ->
          stagedAudioFile.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("No se pudo escribir el archivo en MediaStore")

        val doneValues = ContentValues().apply {
          put(MediaStore.Audio.Media.IS_PENDING, 0)
        }
        resolver.update(uri, doneValues, null, null)
      } catch (t: Throwable) {
        resolver.delete(uri, null, null)
        throw t
      }

      var lrcSaved = false
      if (stagedLrcFile != null && stagedLrcFile.exists()) {
        val lrcName = fileName.substringBeforeLast('.') + ".lrc"
        val lrcValues = ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, lrcName)
          put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
          put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$nestedSub/")
          put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val lrcUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, lrcValues)
        if (lrcUri != null) {
          runCatching {
            resolver.openOutputStream(lrcUri)?.use { out ->
              stagedLrcFile.inputStream().use { input -> input.copyTo(out) }
            }
            resolver.update(
              lrcUri,
              ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
              null,
              null,
            )
            lrcSaved = true
          }
        }
      }

      return ExportedMedia(
        uriString = uri.toString(),
        displayPath = "Music/$nestedSub/$fileName",
        fileName = fileName,
        fileSizeBytes = stagedAudioFile.length(),
        exportedLrc = lrcSaved,
      )
    } else {
      @Suppress("DEPRECATION")
      val musicDir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
        nestedSub,
      )
      val targetDir = if (musicDir.exists() || musicDir.mkdirs()) {
        musicDir
      } else {
        File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir, nestedSub)
          .apply { mkdirs() }
      }
      val destFile = File(targetDir, fileName)
      stagedAudioFile.copyTo(destFile, overwrite = true)

      var lrcSaved = false
      if (stagedLrcFile != null && stagedLrcFile.exists()) {
        val lrcDest = File(targetDir, fileName.substringBeforeLast('.') + ".lrc")
        runCatching {
          stagedLrcFile.copyTo(lrcDest, overwrite = true)
          lrcSaved = true
        }
      }

      MediaScannerConnection.scanFile(
        context,
        arrayOf(destFile.absolutePath),
        arrayOf(format.mimeType),
        null,
      )

      val contentUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        destFile,
      )

      return ExportedMedia(
        uriString = contentUri.toString(),
        displayPath = "Music/$nestedSub/$fileName",
        fileName = fileName,
        fileSizeBytes = destFile.length(),
        exportedLrc = lrcSaved,
      )
    }
  }
}
