package com.trackly.app.ui.downloads

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackly.app.model.DownloadStatus
import com.trackly.app.model.DownloadTask
import com.trackly.app.ui.DownloadFilter
import com.trackly.app.ui.components.ExpressiveConnectedToggleRow
import com.trackly.app.ui.components.ExpressiveEmptyHero
import com.trackly.app.ui.components.ExpressivePillBadge
import com.trackly.app.ui.components.ExpressivePolygonBadge
import com.trackly.app.ui.components.TrackArtwork
import com.trackly.app.util.SpotifyLinkParser

private data class CollectionBatchSummary(
  val collectionId: String,
  val title: String,
  val type: String,
  val subfolder: String?,
  val total: Int,
  val completed: Int,
  val active: Int,
  val failed: Int,
  val averageProgress: Float,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DownloadsScreen(
  tasks: List<DownloadTask>,
  filter: DownloadFilter,
  onSelectFilter: (DownloadFilter) -> Unit,
  onCancelTask: (String) -> Unit,
  onCancelCollection: (String) -> Unit,
  onRetryCollection: (String) -> Unit,
  onCancelAllActive: () -> Unit,
  onRetryTask: (String) -> Unit,
  onRetryAllFailed: () -> Unit,
  onRemoveTask: (String) -> Unit,
  onClearCompleted: () -> Unit,
  onGoToDiscover: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  val activeCount = tasks.count { it.status.isActive }
  val completedCount = tasks.count { it.status == DownloadStatus.COMPLETED }
  val failedCount = tasks.count {
    it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED
  }

  val collectionBatches = remember(tasks) {
    tasks
      .filter { !it.collectionId.isNullOrBlank() && !it.collectionTitle.isNullOrBlank() }
      .groupBy { it.collectionId!! }
      .mapNotNull { (colId, group) ->
        if (group.size < 2) return@mapNotNull null
        val first = group.first()
        val done = group.count { it.status == DownloadStatus.COMPLETED }
        val act = group.count { it.status.isActive }
        val err = group.count {
          it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED
        }
        val avg = group.sumOf {
          when (it.status) {
            DownloadStatus.COMPLETED -> 100
            else -> it.progress.coerceIn(0, 99)
          }
        }.toFloat() / (group.size * 100f)
        CollectionBatchSummary(
          collectionId = colId,
          title = first.collectionTitle ?: "Colección",
          type = first.collectionType ?: "playlist",
          subfolder = first.collectionSubfolder,
          total = group.size,
          completed = done,
          active = act,
          failed = err,
          averageProgress = avg.coerceIn(0f, 1f),
        )
      }
      .filter { it.active > 0 || it.failed > 0 }
  }

  val filteredTasks = when (filter) {
    DownloadFilter.ALL -> tasks
    DownloadFilter.ACTIVE -> tasks.filter { it.status.isActive }
    DownloadFilter.COMPLETED -> tasks.filter { it.status == DownloadStatus.COMPLETED }
    DownloadFilter.FAILED -> tasks.filter {
      it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED
    }
  }

  val showBulkToolbar = activeCount > 0 || failedCount > 0 || completedCount > 0

  Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 12.dp,
        bottom = if (showBulkToolbar) 108.dp else 28.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "downloads_header") {
        Column(
          modifier = Modifier.padding(top = 6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Cola de descargas",
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = if (activeCount > 0) {
              "$activeCount descarga(s) activas en segundo plano"
            } else {
              "Servicio en segundo plano listo para spotDL"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Expressive sculpted stats row
      item(key = "stats_row") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StatTile(
            count = activeCount,
            label = "Activas",
            icon = Icons.Rounded.Downloading,
            shape = MaterialShapes.SoftBurst.toShape(),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
          StatTile(
            count = completedCount,
            label = "Listas",
            icon = Icons.Rounded.DownloadDone,
            shape = MaterialShapes.Cookie9Sided.toShape(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
          )
          StatTile(
            count = failedCount,
            label = "Error",
            icon = Icons.Rounded.ErrorOutline,
            shape = MaterialShapes.Clover4Leaf.toShape(),
            containerColor = if (failedCount > 0) {
              MaterialTheme.colorScheme.errorContainer
            } else {
              MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (failedCount > 0) {
              MaterialTheme.colorScheme.onErrorContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f),
          )
        }
      }

      // Active album / playlist batch progress banners
      if (collectionBatches.isNotEmpty()) {
        items(items = collectionBatches, key = { "batch_${it.collectionId}" }) { batch ->
          CollectionBatchCard(
            batch = batch,
            onCancelBatch = { onCancelCollection(batch.collectionId) },
            onRetryBatch = { onRetryCollection(batch.collectionId) },
          )
        }
      }

      // Material 3 Expressive connected ToggleButton filter bar
      if (tasks.isNotEmpty()) {
        item(key = "filter_bar") {
          ExpressiveConnectedToggleRow(
            options = DownloadFilter.entries,
            selected = filter,
            labelFor = { it.label },
            onSelect = onSelectFilter,
          )
        }
      }

      if (filteredTasks.isEmpty()) {
        item(key = "empty_queue") {
          ExpressiveEmptyHero(
            icon = Icons.Rounded.MusicNote,
            shape = MaterialShapes.Clover4Leaf.toShape(),
            title = if (tasks.isEmpty()) "Tu cola está vacía" else "Sin canciones en esta vista",
            subtitle = if (tasks.isEmpty()) {
              "Busca una canción, álbum o playlist —o comparte un enlace de Spotify— para descargar en segundo plano."
            } else {
              "Cambia el filtro superior para ver otras descargas."
            },
            action = if (tasks.isEmpty()) {
              {
                Button(onClick = onGoToDiscover) {
                  Text("Explorar música")
                }
              }
            } else {
              null
            },
          )
        }
      } else {
        items(items = filteredTasks, key = { it.id }) { task ->
          DownloadTaskCard(
            task = task,
            onCancel = { onCancelTask(task.id) },
            onRetry = { onRetryTask(task.id) },
            onRemove = { onRemoveTask(task.id) },
            onOpen = {
              task.outputUri?.let { rawUri ->
                val openIntent = Intent(Intent.ACTION_VIEW).apply {
                  setDataAndType(Uri.parse(rawUri), task.format.mimeType)
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(Intent.createChooser(openIntent, "Reproducir con…")) }
              }
            },
            onShare = {
              task.outputUri?.let { rawUri ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = task.format.mimeType
                  putExtra(Intent.EXTRA_STREAM, Uri.parse(rawUri))
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(Intent.createChooser(shareIntent, "Compartir canción")) }
              }
            },
          )
        }
      }
    }

    // Material 3 Expressive HorizontalFloatingToolbar for quick queue actions!
    AnimatedVisibility(
      visible = showBulkToolbar,
      enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
        scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.88f),
      exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
        scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.88f),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 16.dp),
    ) {
      HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
      ) {
        if (failedCount > 0) {
          IconButton(onClick = onRetryAllFailed) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Reintentar fallidas",
            )
          }
        }
        if (activeCount > 0) {
          IconButton(onClick = onCancelAllActive) {
            Icon(
              imageVector = Icons.Rounded.StopCircle,
              contentDescription = "Cancelar activas",
            )
          }
        }
        if (completedCount > 0) {
          IconButton(onClick = onClearCompleted) {
            Icon(
              imageVector = Icons.Rounded.DeleteSweep,
              contentDescription = "Limpiar completadas",
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollectionBatchCard(
  batch: CollectionBatchSummary,
  onCancelBatch: () -> Unit,
  onRetryBatch: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ExpressivePolygonBadge(
            icon = if (batch.type == "album") {
              Icons.Rounded.Album
            } else {
              Icons.AutoMirrored.Rounded.QueueMusic
            },
            size = 42.dp,
            iconSize = 20.dp,
            shape = MaterialShapes.Cookie9Sided.toShape(),
          )
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ExpressivePillBadge(
                text = if (batch.type == "album") "ÁLBUM" else "PLAYLIST",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              )
              Text(
                text = "${batch.completed}/${batch.total} listas",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            Text(
              text = batch.title,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (batch.failed > 0) {
            FilledTonalIconButton(
              onClick = onRetryBatch,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Reintentar colección",
                modifier = Modifier.size(18.dp),
              )
            }
          }
          if (batch.active > 0) {
            IconButton(
              onClick = onCancelBatch,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cancelar colección",
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      LinearWavyProgressIndicator(
        progress = { batch.averageProgress.coerceIn(0.02f, 1f) },
        modifier = Modifier.fillMaxWidth(),
      )

      if (!batch.subfolder.isNullOrBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = "Subcarpeta: ${batch.subfolder}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun StatTile(
  count: Int,
  label: String,
  icon: ImageVector,
  shape: Shape,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    color = containerColor.copy(alpha = 0.5f),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      ExpressivePolygonBadge(
        icon = icon,
        size = 38.dp,
        iconSize = 20.dp,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
      )
      Text(
        text = count.toString(),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadTaskCard(
  task: DownloadTask,
  onCancel: () -> Unit,
  onRetry: () -> Unit,
  onRemove: () -> Unit,
  onOpen: () -> Unit,
  onShare: () -> Unit,
) {
  val cardColor = when (task.status) {
    DownloadStatus.FAILED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
    DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.surfaceContainerLow
    else -> MaterialTheme.colorScheme.surfaceContainerHigh
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    color = cardColor,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TrackArtwork(
          coverUrl = task.track.coverUrl,
          contentDescription = task.track.name,
          size = 56.dp,
          shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = task.track.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = task.track.artistsDisplay,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ExpressivePillBadge(
              text = "${task.format.label} • ${task.bitrate.label}",
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (task.hasLrc || (task.status.isActive && task.generateLrc)) {
              ExpressivePillBadge(
                text = "LRC",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
            if (task.fileSizeBytes > 0L) {
              Text(
                text = SpotifyLinkParser.formatFileSize(task.fileSizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (task.status.isActive) {
          IconButton(onClick = onCancel) {
            Icon(Icons.Rounded.Close, contentDescription = "Cancelar")
          }
        } else {
          IconButton(onClick = onRemove) {
            Icon(
              Icons.Rounded.Close,
              contentDescription = "Quitar de la lista",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (task.status.isActive) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (task.progress <= 3 || task.status == DownloadStatus.QUEUED) {
            LinearWavyProgressIndicator(
              modifier = Modifier.fillMaxWidth(),
            )
          } else {
            LinearWavyProgressIndicator(
              progress = { (task.progress / 100f).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = task.stageMessage,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "${task.progress}%",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      if (task.status == DownloadStatus.COMPLETED) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = task.outputDisplayPath ?: task.stageMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!task.outputUri.isNullOrBlank()) {
              FilledTonalIconButton(
                onClick = onShare,
                modifier = Modifier.size(36.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Share,
                  contentDescription = "Compartir archivo",
                  modifier = Modifier.size(18.dp),
                )
              }
              FilledTonalButton(
                onClick = onOpen,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Abrir", style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }

      if (task.status == DownloadStatus.FAILED || task.status == DownloadStatus.CANCELLED) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = task.errorMessage ?: task.stageMessage,
            style = MaterialTheme.typography.bodySmall,
            color = if (task.status == DownloadStatus.FAILED) {
              MaterialTheme.colorScheme.error
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(Modifier.width(8.dp))
          FilledTonalButton(
            onClick = onRetry,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Reintentar")
          }
        }
      }
    }
  }
}
