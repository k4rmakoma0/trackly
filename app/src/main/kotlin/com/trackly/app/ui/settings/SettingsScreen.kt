package com.trackly.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.trackly.app.model.AppThemeMode
import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.AudioProviderPreset
import com.trackly.app.model.EngineState
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.ui.components.ExpressiveConnectedToggleRow
import com.trackly.app.ui.components.ExpressivePillBadge
import com.trackly.app.ui.components.ExpressivePolygonBadge
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
  settings: SpotDlSettings,
  engineState: EngineState,
  onUpdateFormat: (AudioFormat) -> Unit,
  onUpdateBitrate: (AudioBitrate) -> Unit,
  onUpdateGenerateLrc: (Boolean) -> Unit,
  onUpdateSkipAlbumArt: (Boolean) -> Unit,
  onUpdateOrganizeCollections: (Boolean) -> Unit,
  onUpdateNumberCollectionTracks: (Boolean) -> Unit,
  onUpdateAudioProvider: (AudioProviderPreset) -> Unit,
  onUpdateConcurrentDownloads: (Int) -> Unit,
  onUpdateOutputSubfolder: (String) -> Unit,
  onUpdateCustomFolder: (String?, String?) -> Unit,
  onUpdateSpotifyCredentials: (Boolean, String, String) -> Unit,
  onUpdateDynamicColor: (Boolean) -> Unit,
  onUpdateThemeMode: (AppThemeMode) -> Unit,
  onReinitializeEngine: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showSubfolderDialog by remember { mutableStateOf(false) }
  var showSpotifyCredsDialog by remember { mutableStateOf(false) }

  val folderPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree(),
  ) { treeUri: Uri? ->
    if (treeUri != null) {
      val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
      runCatching { context.contentResolver.takePersistableUriPermission(treeUri, takeFlags) }
      val label = DocumentFile.fromTreeUri(context, treeUri)?.name
        ?: treeUri.lastPathSegment
        ?: "Carpeta elegida"
      onUpdateCustomFolder(treeUri.toString(), label)
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "settings_header") {
      Column(
        modifier = Modifier.padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = "Ajustes de spotDL",
          style = MaterialTheme.typography.headlineMedium,
        )
        Text(
          text = "Personaliza formato de audio, letras sincronizadas, carpeta y motor embebido",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // 1. Embedded spotDL + FFmpeg Engine Health Card
    item(key = "engine_card") {
      EngineHealthCard(
        engineState = engineState,
        onReinitialize = onReinitializeEngine,
      )
    }

    // 2. Audio Format & Bitrate Card
    item(key = "audio_format_card") {
      SettingsSectionCard(
        icon = Icons.Rounded.GraphicEq,
        title = "Formato y calidad de audio",
        subtitle = "${settings.format.label} — ${settings.format.description}",
      ) {
        Text(
          text = "Formato de salida",
          style = MaterialTheme.typography.labelLarge,
        )
        ExpressiveConnectedToggleRow(
          options = listOf(AudioFormat.MP3, AudioFormat.FLAC, AudioFormat.OPUS),
          selected = settings.format,
          labelFor = { it.label },
          onSelect = onUpdateFormat,
        )
        ExpressiveConnectedToggleRow(
          options = listOf(AudioFormat.M4A, AudioFormat.OGG, AudioFormat.WAV),
          selected = settings.format,
          labelFor = { it.label },
          onSelect = onUpdateFormat,
        )

        Spacer(Modifier.size(4.dp))
        Text(
          text = if (settings.format == AudioFormat.FLAC || settings.format == AudioFormat.WAV) {
            "Tasa de bits (sin pérdida usa calidad original)"
          } else {
            "Tasa de bits (bitrate)"
          },
          style = MaterialTheme.typography.labelLarge,
        )
        ExpressiveConnectedToggleRow(
          options = AudioBitrate.entries,
          selected = settings.bitrate,
          labelFor = { it.label },
          onSelect = onUpdateBitrate,
        )
      }
    }

    // 3. Metadata & Synced Lyrics (.lrc) Card
    item(key = "metadata_card") {
      SettingsSectionCard(
        icon = Icons.Rounded.Lyrics,
        title = "Letras y metadatos",
        subtitle = "Etiquetas ID3, carátula HD y archivos .lrc",
      ) {
        SettingsSwitchRow(
          title = "Generar letras sincronizadas (.lrc)",
          subtitle = "Guarda un archivo .lrc sincronizado para reproductores compatibles",
          checked = settings.generateLrc,
          onCheckedChange = onUpdateGenerateLrc,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SettingsSwitchRow(
          title = "Incrustar carátula del álbum",
          subtitle = "Añade la portada en alta resolución dentro del archivo de audio",
          checked = !settings.skipAlbumArt,
          onCheckedChange = { embed -> onUpdateSkipAlbumArt(!embed) },
        )
      }
    }

    // 4. Output Folder Card
    item(key = "folder_card") {
      SettingsSectionCard(
        icon = Icons.Rounded.Folder,
        title = "Carpeta de salida",
        subtitle = settings.outputDisplayLabel,
      ) {
        Text(
          text = if (settings.customFolderUri != null) {
            "Guardando en tu carpeta personalizada con permiso de Android."
          } else {
            "Guardando directo en la biblioteca pública del teléfono (visible automáticamente en todos los reproductores)."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = { folderPickerLauncher.launch(null) },
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Rounded.CreateNewFolder,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Elegir carpeta")
          }
          OutlinedButton(
            onClick = { showSubfolderDialog = true },
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Rounded.Restore,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Subcarpeta")
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SettingsSwitchRow(
          title = "Subcarpeta por álbum o playlist",
          subtitle = "Organiza descargas completas dentro de su propia carpeta",
          checked = settings.organizeCollectionsInSubfolders,
          onCheckedChange = onUpdateOrganizeCollections,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SettingsSwitchRow(
          title = "Numerar pistas (01, 02…)",
          subtitle = "Conserva el orden original de álbumes y playlists en el nombre del archivo",
          checked = settings.numberCollectionTracks,
          onCheckedChange = onUpdateNumberCollectionTracks,
        )
      }
    }

    // 5. Audio Providers & Concurrency Card
    item(key = "providers_card") {
      SettingsSectionCard(
        icon = Icons.Rounded.Speed,
        title = "Fuentes de audio y velocidad",
        subtitle = "Proveedores de spotDL y descargas paralelas",
      ) {
        Text(
          text = "Proveedor de descarga",
          style = MaterialTheme.typography.labelLarge,
        )
        ExpressiveConnectedToggleRow(
          options = AudioProviderPreset.entries,
          selected = settings.audioProviderPreset,
          labelFor = { it.label },
          onSelect = onUpdateAudioProvider,
        )

        Spacer(Modifier.size(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Descargas simultáneas",
            style = MaterialTheme.typography.labelLarge,
          )
          ExpressivePillBadge(text = "${settings.concurrentDownloads} hilo(s)")
        }
        Slider(
          value = settings.concurrentDownloads.toFloat(),
          onValueChange = { onUpdateConcurrentDownloads(it.roundToInt()) },
          valueRange = 1f..3f,
          steps = 1,
        )
      }
    }

    // 6. Optional Spotify Developer Credentials Card
    item(key = "spotify_api_card") {
      SettingsSectionCard(
        icon = Icons.Rounded.Key,
        title = "API de Spotify (opcional)",
        subtitle = if (settings.useOfficialSpotifyApi && settings.spotifyClientId.isNotBlank()) {
          "Usando tus credenciales oficiales de Spotify"
        } else {
          "Modo automático sin credenciales (recomendado)"
        },
      ) {
        Text(
          text = "Trackly funciona sin configurar llaves gracias a SpotipyFree y resolución pública. Si descargas playlists enormes, puedes usar tu propio Client ID y Secret.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(
          onClick = { showSpotifyCredsDialog = true },
        ) {
          Icon(
            imageVector = Icons.Rounded.CloudQueue,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text("Configurar credenciales")
        }
      }
    }

    // 7. Appearance (Material 3 Expressive) Card
    item(key = "appearance_card") {
      SettingsSectionCard(
        icon = Icons.Rounded.Palette,
        title = "Apariencia Material 3 Expressive",
        subtitle = "Tema adaptativo y colores dinámicos",
      ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          SettingsSwitchRow(
            title = "Color dinámico (Material You)",
            subtitle = "Adapta la paleta de Trackly al fondo de pantalla de tu teléfono",
            checked = settings.dynamicColor,
            onCheckedChange = onUpdateDynamicColor,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
        Text(
          text = "Tema",
          style = MaterialTheme.typography.labelLarge,
        )
        ExpressiveConnectedToggleRow(
          options = AppThemeMode.entries,
          selected = settings.themeMode,
          labelFor = { it.label },
          onSelect = onUpdateThemeMode,
        )
      }
    }
  }

  if (showSubfolderDialog) {
    SubfolderDialog(
      initialSubfolder = settings.outputSubfolder,
      onDismiss = { showSubfolderDialog = false },
      onSave = { name ->
        showSubfolderDialog = false
        onUpdateOutputSubfolder(name)
      },
    )
  }

  if (showSpotifyCredsDialog) {
    SpotifyCredentialsDialog(
      initialUseOfficial = settings.useOfficialSpotifyApi,
      initialClientId = settings.spotifyClientId,
      initialClientSecret = settings.spotifyClientSecret,
      onDismiss = { showSpotifyCredsDialog = false },
      onSave = { useOfficial, cid, csec ->
        showSpotifyCredsDialog = false
        onUpdateSpotifyCredentials(useOfficial, cid, csec)
      },
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EngineHealthCard(
  engineState: EngineState,
  onReinitialize: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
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
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          when (engineState) {
            is EngineState.Initializing -> ContainedLoadingIndicator(modifier = Modifier.size(44.dp))
            is EngineState.Ready -> ExpressivePolygonBadge(
              icon = Icons.Rounded.CheckCircle,
              size = 44.dp,
              iconSize = 22.dp,
              shape = MaterialShapes.Cookie9Sided.toShape(),
            )
            is EngineState.Error -> ExpressivePolygonBadge(
              icon = Icons.Rounded.ErrorOutline,
              size = 44.dp,
              iconSize = 22.dp,
              containerColor = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
              shape = MaterialShapes.Clover4Leaf.toShape(),
            )
          }
          Column {
            Text(
              text = "Motor spotDL embebido",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = when (engineState) {
                is EngineState.Initializing -> "Inicializando runtime en el dispositivo…"
                is EngineState.Ready -> "100% local en tu Android • sin PC ni Termux"
                is EngineState.Error -> engineState.message
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(onClick = onReinitialize) {
          Icon(Icons.Rounded.Refresh, contentDescription = "Recargar motor")
        }
      }

      if (engineState is EngineState.Ready) {
        val info = engineState.info
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ExpressivePillBadge(
            text = "spotDL ${info.spotdlVersion}",
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
          )
          ExpressivePillBadge(
            text = "Python ${info.pythonVersion}",
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
          )
          ExpressivePillBadge(
            text = if (info.ffmpegOk) "FFmpeg OK" else "FFmpeg?",
            containerColor = if (info.ffmpegOk) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.errorContainer
            },
            contentColor = if (info.ffmpegOk) {
              MaterialTheme.colorScheme.onPrimary
            } else {
              MaterialTheme.colorScheme.onErrorContainer
            },
          )
        }
        Text(
          text = "yt-dlp ${info.ytDlpVersion} • mutagen ${info.mutagenVersion}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        )
      }
    }
  }
}

@Composable
private fun SettingsSectionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.size(40.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(9.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      content()
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
    )
  }
}

@Composable
private fun SubfolderDialog(
  initialSubfolder: String,
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  var subfolder by remember { mutableStateOf(initialSubfolder) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Subcarpeta dentro de Music/") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Las descargas se guardarán en Music/${subfolder.ifBlank { "Trackly" }}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = subfolder,
          onValueChange = { subfolder = it },
          label = { Text("Nombre de subcarpeta") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = { onSave(subfolder) }) {
        Text("Guardar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancelar")
      }
    },
  )
}

@Composable
private fun SpotifyCredentialsDialog(
  initialUseOfficial: Boolean,
  initialClientId: String,
  initialClientSecret: String,
  onDismiss: () -> Unit,
  onSave: (Boolean, String, String) -> Unit,
) {
  var useOfficial by remember { mutableStateOf(initialUseOfficial) }
  var clientId by remember { mutableStateOf(initialClientId) }
  var clientSecret by remember { mutableStateOf(initialClientSecret) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Credenciales Spotify Web API") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsSwitchRow(
          title = "Usar API oficial",
          subtitle = "Desactívalo para usar modo automático sin llaves",
          checked = useOfficial,
          onCheckedChange = { useOfficial = it },
        )
        OutlinedTextField(
          value = clientId,
          onValueChange = { clientId = it },
          label = { Text("Client ID") },
          singleLine = true,
          enabled = useOfficial,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = clientSecret,
          onValueChange = { clientSecret = it },
          label = { Text("Client Secret") },
          singleLine = true,
          enabled = useOfficial,
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = { onSave(useOfficial, clientId, clientSecret) }) {
        Text("Aplicar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancelar")
      }
    },
  )
}
