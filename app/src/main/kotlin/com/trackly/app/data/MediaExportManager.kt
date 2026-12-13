package com.trackly.app.data

import android.content.ContentUris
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
import com.trackly.app.model.DuplicatePolicy
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.model.TrackItem
import com.trackly.app.util.SpotifyLinkParser
import com.trackly.app.util.TrackDeduplicator
import com.trackly.app.util.TrackFingerprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class ExportedMedia(
  val uriString: String,
  val displayPath: String,
  val fileName: String,
  val fileSizeBytes: Long,
  val exportedLrc: Boolean,
)

data class LibraryFileEntry(
  val displayName: String,
  val ext: String,
  val folderPath: String,
  val uriString: String,
  val metadataFingerprint: TrackFingerprint?,
)

class LibraryIndex(
  val entries: List<LibraryFileEntry>,
) {
  fun matches(
    track: TrackItem,
    formatFilter: AudioFormat? = null,
    targetSubfolder: String? = null,
  ): LibraryFileEntry? {
    val trackFp = TrackDeduplicator.fingerprint(track)
    val cleanTargetSub = targetSubfolder
      ?.takeIf { it.isNotBlank() }
      ?.let { SpotifyLinkParser.sanitizeFolderName(it).lowercase(Locale.ROOT) }

    return entries.firstOrNull { entry ->
      if (formatFilter != null && !entry.ext.equals(formatFilter.ext, ignoreCase = true)) {
        return@firstOrNull false
      }
      val metaMatch = entry.metadataFingerprint?.matches(trackFp) == true
      if (metaMatch) return@firstOrNull true

      val inSameSub = cleanTargetSub != null &&
        entry.folderPath.lowercase(Locale.ROOT).trimEnd('/').endsWith("/$cleanTargetSub")
      TrackDeduplicator.matchesFileName(
        track = track,
        fileName = entry.displayName,
        sameCollectionFolder = inSameSub,
      )
    }
  }
}

class MediaExportManager(private val context: Context) {

  suspend fun uriExists(uriString: String?): Boolean = withContext(Dispatchers.IO) {
    if (uriString.isNullOrBlank()) return@withContext false
    runCatching {
      val uri = Uri.parse(uriString)
      when (uri.scheme) {
        "file" -> File(uri.path.orEmpty()).exists()
        "content" -> {
          context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            afd.length != 0L
          } ?: false
        }
        else -> false
      }
    }.getOrDefault(false)
  }

  suspend fun scanLibraryIndex(
    settings: SpotDlSettings,
    collectionSubfolder: String? = null,
  ): LibraryIndex = withContext(Dispatchers.IO) {
    val results = mutableListOf<LibraryFileEntry>()

    // 1. Scan custom SAF folder if configured
    val customTree = settings.customFolderUri?.let { Uri.parse(it) }
    if (customTree != null) {
      runCatching {
        val root = DocumentFile.fromTreeUri(context, customTree)
        if (root != null && root.canRead()) {
          val baseLabel = settings.customFolderLabel?.ifBlank { "SAF" } ?: "SAF"
          collectDocumentFiles(root, baseLabel, results, depth = 0, maxDepth = 1)
          val cleanSub = collectionSubfolder
            ?.takeIf { it.isNotBlank() }
            ?.let { SpotifyLinkParser.sanitizeFolderName(it) }
          if (!cleanSub.isNullOrBlank()) {
            val subDir = root.findFile(cleanSub)?.takeIf { it.isDirectory }
            if (subDir != null) {
              collectDocumentFiles(subDir, "$baseLabel/$cleanSub", results, depth = 1, maxDepth = 1)
            }
          }
        }
      }
    }

    // 2. Scan public MediaStore (or legacy Music/<subfolder>)
    val cleanSub = settings.outputSubfolder
      .replace(Regex("""[^a-zA-Z0-9_\- ]"""), "")
      .trim()
      .ifBlank { "Trackly" }
    scanMediaStoreLibrary(cleanSub, results)

    LibraryIndex(results)
  }

  private fun collectDocumentFiles(
    dir: DocumentFile,
    folderPath: String,
    out: MutableList<LibraryFileEntry>,
    depth: Int,
    maxDepth: Int,
  ) {
    for (child in dir.listFiles()) {
      val name = child.name ?: continue
      if (child.isDirectory && depth < maxDepth) {
        collectDocumentFiles(child, "$folderPath/$name", out, depth + 1, maxDepth)
      } else if (child.isFile) {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext in AUDIO_EXTENSIONS) {
          out.add(
            LibraryFileEntry(
              displayName = name,
              ext = ext,
              folderPath = folderPath,
              uriString = child.uri.toString(),
              metadataFingerprint = null,
            ),
          )
        }
      }
    }
  }

  private fun scanMediaStoreLibrary(
    baseSubfolder: String,
    out: MutableList<LibraryFileEntry>,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      runCatching {
        val prefix = "${Environment.DIRECTORY_MUSIC}/$baseSubfolder/"
        val projection = arrayOf(
          MediaStore.Audio.Media._ID,
          MediaStore.Audio.Media.DISPLAY_NAME,
          MediaStore.Audio.Media.TITLE,
          MediaStore.Audio.Media.ARTIST,
          MediaStore.Audio.Media.DURATION,
          MediaStore.Audio.Media.RELATIVE_PATH,
        )
        val selection = "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("$prefix%")
        context.contentResolver.query(
          MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
          projection,
          selection,
          selectionArgs,
          null,
        )?.use { cursor ->
          val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
          val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
          val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
          val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
          val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
          val relCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
          while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val displayName = cursor.getString(nameCol).orEmpty()
            if (displayName.isBlank()) continue
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val title = cursor.getString(titleCol)
            val artist = cursor.getString(artistCol)
            val durSec = (cursor.getLong(durCol) / 1000L).toInt().coerceAtLeast(0)
            val relPath = cursor.getString(relCol).orEmpty().trimEnd('/')
            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
            out.add(
              LibraryFileEntry(
                displayName = displayName,
                ext = ext,
                folderPath = relPath,
                uriString = uri.toString(),
                metadataFingerprint = TrackDeduplicator.fingerprintFromMetadata(title, artist, durSec),
              ),
            )
          }
        }
      }
    } else {
      @Suppress("DEPRECATION")
      val baseDir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
        baseSubfolder,
      )
      if (baseDir.exists() && baseDir.isDirectory) {
        baseDir.walkTopDown().maxDepth(2).filter { it.isFile }.forEach { file ->
          val ext = file.extension.lowercase(Locale.ROOT)
          if (ext in AUDIO_EXTENSIONS) {
            out.add(
              LibraryFileEntry(
                displayName = file.name,
                ext = ext,
                folderPath = file.parentFile?.absolutePath.orEmpty(),
                uriString = Uri.fromFile(file).toString(),
                metadataFingerprint = null,
              ),
            )
          }
        }
      }
    }
  }

  suspend fun exportTrack(
    stagedAudioFile: File,
    stagedLrcFile: File?,
    format: AudioFormat,
    settings: SpotDlSettings,
    collectionSubfolder: String? = null,
    duplicatePolicy: DuplicatePolicy = settings.duplicatePolicy,
  ): ExportedMedia = withContext(Dispatchers.IO) {
    val safeName = SpotifyLinkParser.sanitizeFileName(stagedAudioFile.name)
    val cleanCollectionSub = collectionSubfolder
      ?.takeIf { it.isNotBlank() }
      ?.let { SpotifyLinkParser.sanitizeFolderName(it) }
    val customTree = settings.customFolderUri?.let { Uri.parse(it) }

    if (customTree != null) {
      val safExport = exportToDocumentTree(
        treeUri = customTree,
        treeLabel = settings.customFolderLabel ?: "Custom folder",
        stagedAudioFile = stagedAudioFile,
        stagedLrcFile = stagedLrcFile,
        fileName = safeName,
        format = format,
        collectionSubfolder = cleanCollectionSub,
        duplicatePolicy = duplicatePolicy,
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
      duplicatePolicy = duplicatePolicy,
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
    duplicatePolicy: DuplicatePolicy,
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

      val finalName = if (duplicatePolicy == DuplicatePolicy.KEEP_BOTH) {
        uniqueDocumentName(targetFolder, fileName)
      } else {
        targetFolder.findFile(fileName)?.delete()
        fileName
      }

      val targetDoc = targetFolder.createFile(format.mimeType, finalName) ?: return@runCatching null
      context.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
        stagedAudioFile.inputStream().use { input -> input.copyTo(out) }
      } ?: return@runCatching null

      var lrcSaved = false
      if (stagedLrcFile != null && stagedLrcFile.exists()) {
        val lrcName = finalName.substringBeforeLast('.') + ".lrc"
        if (duplicatePolicy != DuplicatePolicy.KEEP_BOTH) {
          targetFolder.findFile(lrcName)?.delete()
        }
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
        displayPath = "$displayPrefix/$finalName",
        fileName = finalName,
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
    duplicatePolicy: DuplicatePolicy,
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

      // Remove exact existing audio file owned by Trackly so Android never creates "Song (1).mp3"
      if (duplicatePolicy != DuplicatePolicy.KEEP_BOTH) {
        deleteExistingMediaStoreEntries(
          collectionUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
          displayName = fileName,
          relativePath = relativePath,
        )
      }

      val values = ContentValues().apply {
        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Audio.Media.MIME_TYPE, format.mimeType)
        put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
        put(MediaStore.Audio.Media.IS_MUSIC, 1)
        put(MediaStore.Audio.Media.IS_PENDING, 1)
      }
      val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IllegalStateException("Could not create MediaStore entry")

      try {
        resolver.openOutputStream(uri)?.use { out ->
          stagedAudioFile.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("Could not write MediaStore audio file")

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
        val lrcRelativePath = "${Environment.DIRECTORY_DOWNLOADS}/$nestedSub/"
        if (duplicatePolicy != DuplicatePolicy.KEEP_BOTH) {
          deleteExistingMediaStoreEntries(
            collectionUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            displayName = lrcName,
            relativePath = lrcRelativePath,
          )
        }
        val lrcValues = ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, lrcName)
          put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
          put(MediaStore.Downloads.RELATIVE_PATH, lrcRelativePath)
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
      val destFile = if (duplicatePolicy == DuplicatePolicy.KEEP_BOTH) {
        uniqueFile(targetDir, fileName)
      } else {
        File(targetDir, fileName)
      }
      stagedAudioFile.copyTo(destFile, overwrite = true)

      var lrcSaved = false
      if (stagedLrcFile != null && stagedLrcFile.exists()) {
        val lrcDest = File(targetDir, destFile.name.substringBeforeLast('.') + ".lrc")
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
        displayPath = "Music/$nestedSub/${destFile.name}",
        fileName = destFile.name,
        fileSizeBytes = destFile.length(),
        exportedLrc = lrcSaved,
      )
    }
  }

  private fun deleteExistingMediaStoreEntries(
    collectionUri: Uri,
    displayName: String,
    relativePath: String,
  ) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    runCatching {
      val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
      val args = arrayOf(displayName, relativePath)
      context.contentResolver.delete(collectionUri, selection, args)
    }
  }

  private fun uniqueDocumentName(folder: DocumentFile, originalName: String): String {
    if (folder.findFile(originalName) == null) return originalName
    val base = originalName.substringBeforeLast('.')
    val ext = originalName.substringAfterLast('.', "")
    var counter = 2
    while (counter < 100) {
      val candidate = if (ext.isNotEmpty()) "$base ($counter).$ext" else "$base ($counter)"
      if (folder.findFile(candidate) == null) return candidate
      counter++
    }
    return originalName
  }

  private fun uniqueFile(dir: File, originalName: String): File {
    val first = File(dir, originalName)
    if (!first.exists()) return first
    val base = originalName.substringBeforeLast('.')
    val ext = originalName.substringAfterLast('.', "")
    var counter = 2
    while (counter < 100) {
      val candidate = File(dir, if (ext.isNotEmpty()) "$base ($counter).$ext" else "$base ($counter)")
      if (!candidate.exists()) return candidate
      counter++
    }
    return first
  }

  companion object {
    private val AUDIO_EXTENSIONS = setOf("mp3", "flac", "opus", "m4a", "ogg", "wav")
  }
}
