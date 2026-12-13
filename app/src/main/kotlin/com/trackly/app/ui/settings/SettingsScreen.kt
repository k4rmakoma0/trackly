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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.trackly.app.R
import com.trackly.app.model.AppLanguage
import com.trackly.app.model.AppThemeMode
import com.trackly.app.model.AudioBitrate
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.AudioProviderPreset
import com.trackly.app.model.DuplicatePolicy
import com.trackly.app.model.EngineState
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.ui.components.ExpressiveConnectedToggleRow
import com.trackly.app.ui.components.ExpressivePillBadge
import com.trackly.app.ui.components.ExpressivePolygonBadge
import com.trackly.app.ui.descriptionRes
import com.trackly.app.ui.labelRes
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
  onUpdateDuplicatePolicy: (DuplicatePolicy) -> Unit,
  onUpdateAudioProvider: (AudioProviderPreset) -> Unit,
  onUpdateConcurrentDownloads: (Int) -> Unit,
  onUpdateOutputSubfolder: (String) -> Unit,
  onUpdateCustomFolder: (String?, String?) -> Unit,
  onUpdateSpotifyCredentials: (Boolean, String, String) -> Unit,
  onUpdateDynamicColor: (Boolean) -> Unit,
  onUpdateThemeMode: (AppThemeMode) -> Unit,
  onUpdateLanguage: (AppLanguage) -> Unit,
  onReinitializeEngine: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val selectedFolderFallback = stringResource(R.string.selected_folder_fallback)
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
        ?: selectedFolderFallback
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
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineMedium,
        )
        Text(
          text = stringResource(R.string.settings_subtitle),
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
        title = stringResource(R.string.settings_audio_title),
        subtitle = "${settings.format.label} — ${stringResource(settings.format.descriptionRes)}",
      ) {
        Text(
          text = stringResource(R.string.settings_output_format),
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
            stringResource(R.string.settings_bitrate_lossless)
          } else {
            stringResource(R.string.settings_bitrate)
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
        title = stringResource(R.string.settings_metadata_title),
        subtitle = stringResource(R.string.settings_metadata_subtitle),
      ) {
        SettingsSwitchRow(
          title = stringResource(R.string.settings_lrc_title),
          subtitle = stringResource(R.string.settings_lrc_subtitle),
          checked = settings.generateLrc,
          onCheckedChange = onUpdateGenerateLrc,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SettingsSwitchRow(
          title = stringResource(R.string.settings_art_title),
          subtitle = stringResource(R.string.settings_art_subtitle),
          checked = !settings.skipAlbumArt,
          onCheckedChange = { embed -> onUpdateSkipAlbumArt(!embed) },
        )
      }
    }

    // 4. Output Folder Card
    item(key = "folder_card") {
      SettingsSectionCard(
        icon = Icons.Rounded.Folder,
        title = stringResource(R.string.settings_folder_title),
        subtitle = settings.outputDisplayLabel,
      ) {
        Text(
          text = if (settings.customFolderUri != null) {
            stringResource(R.string.settings_folder_custom_desc)
          } else {
            stringResource(R.string.settings_folder_mediastore_desc)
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
            Text(stringResource(R.string.settings_choose_folder))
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
            Text(stringResource(R.string.settings_subfolder))
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SettingsSwitchRow(
          title = stringResource(R.string.settings_organize_title),
          subtitle = stringResource(R.string.settings_organize_subtitle),
          checked = settings.organizeCollectionsInSubfolders,
          onCheckedChange = onUpdateOrganizeCollections,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SettingsSwitchRow(
          title = stringResource(R.string.settings_number_title),
          subtitle = stringResource(R.string.settings_number_subtitle),
          checked = settings.numberCollectionTracks,
          onCheckedChange = onUpdateNumberCollectionTracks,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        val dupLabels = DuplicatePolicy.entries.associateWith { stringResource(it.labelRes) }
        Text(
          text = stringResource(R.string.settings_duplicates_label),
          style = MaterialTheme.typography.labelLarge,
        )
        ExpressiveConnectedToggleRow(
          options = DuplicatePolicy.entries,
          selected = settings.duplicatePolicy,
          labelFor = { dupLabels[it] ?: it.name },
          onSelect = onUpdateDuplicatePolicy,
        )
        Text(
          text = stringResource(settings.duplicatePolicy.descriptionRes),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // 5. Audio Providers & Concurrency Card
    item(key = "providers_card") {
      val providerLabels = AudioProviderPreset.entries.associateWith { stringResource(it.labelRes) }
      SettingsSectionCard(
        icon = Icons.Rounded.Speed,
        title = stringResource(R.string.settings_providers_title),
        subtitle = stringResource(R.string.settings_providers_subtitle),
      ) {
        Text(
          text = stringResource(R.string.settings_provider_label),
          style = MaterialTheme.typography.labelLarge,
        )
        ExpressiveConnectedToggleRow(
          options = AudioProviderPreset.entries,
          selected = settings.audioProviderPreset,
          labelFor = { providerLabels[it] ?: it.label },
          onSelect = onUpdateAudioProvider,
        )

        Spacer(Modifier.size(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.settings_concurrent_label),
            style = MaterialTheme.typography.labelLarge,
          )
          ExpressivePillBadge(text = stringResource(R.string.settings_threads_badge, settings.concurrentDownloads))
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
        title = stringResource(R.string.settings_spotify_title),
        subtitle = if (settings.useOfficialSpotifyApi && settings.spotifyClientId.isNotBlank()) {
          stringResource(R.string.settings_spotify_official_sub)
        } else {
          stringResource(R.string.settings_spotify_free_sub)
        },
      ) {
        Text(
          text = stringResource(R.string.settings_spotify_desc),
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
          Text(stringResource(R.string.settings_spotify_configure))
        }
      }
    }

    // 7. Appearance (Material 3 Expressive) & Language Card
    item(key = "appearance_card") {
      val themeLabels = AppThemeMode.entries.associateWith { stringResource(it.labelRes) }
      val languageLabels = AppLanguage.entries.associateWith { stringResource(it.labelRes) }
      SettingsSectionCard(
        icon = Icons.Rounded.Palette,
        title = stringResource(R.string.settings_appearance_title),
        subtitle = stringResource(R.string.settings_appearance_subtitle),
      ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          SettingsSwitchRow(
            title = stringResource(R.string.settings_dynamic_color_title),
            subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
            checked = settings.dynamicColor,
            onCheckedChange = onUpdateDynamicColor,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
        Text(
          text = stringResource(R.string.settings_theme_label),
          style = MaterialTheme.typography.labelLarge,
        )
        ExpressiveConnectedToggleRow(
          options = AppThemeMode.entries,
          selected = settings.themeMode,
          labelFor = { themeLabels[it] ?: it.label },
          onSelect = onUpdateThemeMode,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Text(
          text = stringResource(R.string.settings_language_label),
          style = MaterialTheme.typography.labelLarge,
        )
        ExpressiveConnectedToggleRow(
          options = AppLanguage.entries,
          selected = settings.language,
          labelFor = { languageLabels[it] ?: it.name },
          onSelect = onUpdateLanguage,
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
              text = stringResource(R.string.engine_card_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = when (engineState) {
                is EngineState.Initializing -> stringResource(R.string.engine_card_initializing)
                is EngineState.Ready -> stringResource(R.string.engine_card_ready)
                is EngineState.Error -> engineState.message
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(onClick = onReinitialize) {
          Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.engine_reload_cd))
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
    title = { Text(stringResource(R.string.dialog_subfolder_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.dialog_subfolder_desc, subfolder.ifBlank { "Trackly" }),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = subfolder,
          onValueChange = { subfolder = it },
          label = { Text(stringResource(R.string.dialog_subfolder_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = { onSave(subfolder) }) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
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
    title = { Text(stringResource(R.string.dialog_spotify_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsSwitchRow(
          title = stringResource(R.string.dialog_spotify_use_official),
          subtitle = stringResource(R.string.dialog_spotify_use_official_sub),
          checked = useOfficial,
          onCheckedChange = { useOfficial = it },
        )
        OutlinedTextField(
          value = clientId,
          onValueChange = { clientId = it },
          label = { Text(stringResource(R.string.dialog_client_id)) },
          singleLine = true,
          enabled = useOfficial,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = clientSecret,
          onValueChange = { clientSecret = it },
          label = { Text(stringResource(R.string.dialog_client_secret)) },
          singleLine = true,
          enabled = useOfficial,
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = { onSave(useOfficial, clientId, clientSecret) }) {
        Text(stringResource(R.string.action_apply))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}
