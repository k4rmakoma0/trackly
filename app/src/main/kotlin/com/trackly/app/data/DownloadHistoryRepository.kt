package com.trackly.app.data

import android.content.Context
import com.trackly.app.model.DownloadStatus
import com.trackly.app.model.DownloadTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class DownloadHistoryRepository(context: Context) {
  private val file = File(context.filesDir, "trackly_download_history.json")
  private val mutex = Mutex()
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  suspend fun loadTasks(): List<DownloadTask> = withContext(Dispatchers.IO) {
    mutex.withLock {
      if (!file.exists()) return@withContext emptyList()
      runCatching {
        val loaded = json.decodeFromString<List<DownloadTask>>(file.readText())
        // Any task left in-flight across a hard process kill becomes FAILED so user can retry
        loaded.map { task ->
          if (task.status.isActive) {
            task.copy(
              status = DownloadStatus.FAILED,
              stageMessage = "Interrumpida al cerrar la app",
              errorMessage = "Toca reintentar para continuar la descarga",
            )
          } else {
            task
          }
        }
      }.getOrDefault(emptyList())
    }
  }

  suspend fun saveTasks(tasks: List<DownloadTask>) = withContext(Dispatchers.IO) {
    mutex.withLock {
      runCatching {
        val trimmed = tasks.take(200)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(trimmed))
        tmp.renameTo(file)
      }
    }
  }
}
