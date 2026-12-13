package com.trackly.app.ui.discover

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackly.app.R
import com.trackly.app.model.AudioFormat
import com.trackly.app.model.CollectionInfo
import com.trackly.app.model.DownloadStatus
import com.trackly.app.model.DownloadTask
import com.trackly.app.model.EngineState
import com.trackly.app.model.SearchMode
import com.trackly.app.model.SpotDlSettings
import com.trackly.app.model.TrackItem
import com.trackly.app.ui.DiscoverUiState
import com.trackly.app.ui.badgeRes
import com.trackly.app.ui.components.ExpressiveConnectedToggleRow
import com.trackly.app.ui.components.ExpressiveEmptyHero
import com.trackly.app.ui.components.ExpressiveFormatSplitButton
import com.trackly.app.ui.components.ExpressiveLoadingCard
import com.trackly.app.ui.components.ExpressivePillBadge
import com.trackly.app.ui.components.ExpressivePolygonBadge
import com.trackly.app.ui.components.TrackArtwork
import com.trackly.app.ui.labelRes
import com.trackly.app.ui.localizedArtists
import com.trackly.app.util.SpotifyLinkParser

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
  state: DiscoverUiState,
  engineState: EngineState,
  settings: SpotDlSettings,
  recentQueries: List<String>,
  tasks: List<DownloadTask>,
  onQueryChange: (String) -> Unit,
  onSelectSearchMode: (SearchMode) -> Unit,
  onSubmitSearch: (String?) -> Unit,
  onClearSearch: () -> Unit,
  onReturnToSearchResults: () -> Unit,
  onOpenCollection: (CollectionInfo) -> Unit,
  onDownloadCollectionDirect: (CollectionInfo, AudioFormat?) -> Unit,
  onToggleTrackSelection: (TrackItem) -> Unit,
  onSelectAllTracks: () -> Unit,
  onClearSelection: () -> Unit,
  onDownloadTrack: (TrackItem, AudioFormat?) -> Unit,
  onDownloadAll: (AudioFormat?) -> Unit,
  onDownloadSelected: (AudioFormat?) -> Unit,
  onClearRecent: () -> Unit,
  onRetryEngine: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  @Suppress("DEPRECATION")
  val clipboardManager = LocalClipboardManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val taskByKey = tasks.associateBy { it.track.stableKey }

  Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 12.dp,
        bottom = if (state.selectedTrackKeys.isNotEmpty()) 112.dp else 28.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Expressive editorial top header
      item(key = "header") {
        DiscoverHeader(
          engineState = engineState,
          settings = settings,
          onRetryEngine = onRetryEngine,
          onOpenSettings = onOpenSettings,
        )
      }

      // Expressive Search / Spotify URL input box + SearchMode connected pills
      item(key = "search_bar") {
        SearchInputCard(
          query = state.query,
          searchMode = state.searchMode,
          isLoading = state.isLoading,
          sharedBanner = state.lastSharedBanner,
          onQueryChange = onQueryChange,
          onSelectSearchMode = onSelectSearchMode,
          onSearch = {
            keyboardController?.hide()
            onSubmitSearch(null)
          },
          onClear = onClearSearch,
          onPaste = {
            val clip = clipboardManager.getText()?.text?.trim().orEmpty()
            if (clip.isNotEmpty()) {
              keyboardController?.hide()
              onQueryChange(clip)
              onSubmitSearch(clip)
            }
          },
        )
      }

      // Engine initializing indicator (non-blocking)
      if (engineState is EngineState.Initializing) {
        item(key = "engine_warming") {
          ExpressiveLoadingCard(
            title = stringResource(R.string.engine_warming_title),
            subtitle = stringResource(R.string.engine_warming_subtitle),
          )
        }
      }

      // Query / Collection resolution loading
      if (state.isLoading) {
        item(key = "resolving") {
          ExpressiveLoadingCard(
            title = state.loadingLabel ?: stringResource(R.string.resolving_default_title),
            subtitle = stringResource(R.string.resolving_subtitle),
          )
        }
      }

      // Error surface
      if (!state.errorMessage.isNullOrBlank() && !state.isLoading) {
        item(key = "error") {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.search_error_title),
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = state.errorMessage,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              TextButton(onClick = { onSubmitSearch(null) }) {
                Text(stringResource(R.string.action_retry))
              }
            }
          }
        }
      }

      val resolved = state.resolved
      val hasCollections = resolved != null && resolved.collections.isNotEmpty()
      val hasTracks = resolved != null && resolved.tracks.isNotEmpty()

      if (!state.isLoading && hasCollections) {
        item(key = "collections_header") {
          Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            val headerText = if (resolved.kind == "search_albums") {
              stringResource(R.string.search_albums_found, resolved.collections.size)
            } else {
              stringResource(R.string.search_playlists_found, resolved.collections.size)
            }
            Text(
              text = headerText,
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(R.string.search_collections_hint),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        items(
          items = resolved.collections,
          key = { "${it.type}_${it.stableKey}" },
        ) { col ->
          CollectionSearchCard(
            collection = col,
            isDownloading = state.downloadingCollectionKey == col.stableKey,
            onOpen = { onOpenCollection(col) },
            onDownloadDirect = { onDownloadCollectionDirect(col, null) },
          )
        }
      } else if (!state.isLoading && hasTracks) {
        // Breadcrumb back to album/playlist search list if opened from search
        if (state.previousSearchResults != null) {
          item(key = "back_to_results") {
            AssistChip(
              onClick = onReturnToSearchResults,
              label = { Text(stringResource(R.string.back_to_results)) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              },
            )
          }
        }

        // Collection hero card for playlists, albums, artists
        val collection = resolved.collection
        if (collection != null) {
          item(key = "collection_hero") {
            val primaryArtist = resolved.tracks.firstOrNull()?.albumArtist
              ?.ifBlank { resolved.tracks.firstOrNull()?.artist }
            val folderPreview = if (settings.organizeCollectionsInSubfolders) {
              val sub = SpotifyLinkParser.buildCollectionSubfolder(
                collectionType = collection.type,
                collectionTitle = collection.title,
                primaryArtist = primaryArtist,
              )
              "${settings.outputDisplayLabel}/$sub"
            } else {
              settings.outputDisplayLabel
            }
            val inLibraryCount = resolved.tracks.count { it.stableKey in state.libraryTrackKeys }
            CollectionHeroCard(
              collection = collection,
              folderPreview = folderPreview,
              selectedFormat = settings.format,
              selectedCount = state.selectedTrackKeys.size,
              totalCount = resolved.tracks.size,
              inLibraryCount = inLibraryCount,
              onDownloadAll = { onDownloadAll(null) },
              onDownloadAllWithFormat = { fmt -> onDownloadAll(fmt) },
              onToggleSelectAll = onSelectAllTracks,
            )
          }
        } else if (resolved.tracks.size == 1) {
          item(key = "single_spotlight") {
            val firstTrack = resolved.tracks.first()
            SingleTrackSpotlightCard(
              track = firstTrack,
              task = taskByKey[firstTrack.stableKey],
              isInLibrary = firstTrack.stableKey in state.libraryTrackKeys,
              selectedFormat = settings.format,
              onDownload = { fmt -> onDownloadTrack(firstTrack, fmt) },
            )
          }
        } else {
          item(key = "results_header") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text(
                  text = stringResource(R.string.songs_count, resolved.tracks.size),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = when {
                    resolved.source.startsWith("spotdl") -> stringResource(R.string.source_spotdl)
                    resolved.source == "spotify_embed" -> stringResource(R.string.source_spotify)
                    else -> stringResource(R.string.source_ytmusic)
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              TextButton(onClick = onSelectAllTracks) {
                Icon(
                  imageVector = Icons.Rounded.SelectAll,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  if (state.selectedTrackKeys.size == resolved.tracks.size) {
                    stringResource(R.string.action_select_none)
                  } else {
                    stringResource(R.string.action_select)
                  },
                )
              }
            }
          }
        }

        val showTrackList = resolved.collection != null || resolved.tracks.size > 1
        if (showTrackList) {
          items(
            items = resolved.tracks,
            key = { "${it.stableKey}_${it.trackNumber}" },
          ) { track ->
            val isSelected = track.stableKey in state.selectedTrackKeys
            val selectionMode = state.selectedTrackKeys.isNotEmpty()
            val isInLibrary = track.stableKey in state.libraryTrackKeys
            TrackResultCard(
              track = track,
              task = taskByKey[track.stableKey],
              isInLibrary = isInLibrary,
              showTrackNumber = resolved.collection != null,
              isSelected = isSelected,
              selectionMode = selectionMode,
              onToggleSelect = { onToggleTrackSelection(track) },
              onDownload = { onDownloadTrack(track, null) },
            )
          }
        }
      } else if (!state.isLoading && state.errorMessage.isNullOrBlank()) {
        if (recentQueries.isNotEmpty()) {
          item(key = "recent_queries") {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.History,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = stringResource(R.string.recent_searches),
                      style = MaterialTheme.typography.titleSmall,
                    )
                  }
                  IconButton(
                    onClick = onClearRecent,
                    modifier = Modifier.size(32.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DeleteOutline,
                      contentDescription = stringResource(R.string.clear_history_cd),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  recentQueries.forEach { recent ->
                    AssistChip(
                      onClick = { onSubmitSearch(recent) },
                      label = {
                        Text(
                          text = recent.removePrefix("https://open.spotify.com/"),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      },
                      leadingIcon = {
                        Icon(
                          imageVector = if (SpotifyLinkParser.isDirectUrl(recent)) {
                            Icons.Rounded.Link
                          } else {
                            Icons.Rounded.Search
                          },
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                      },
                    )
                  }
                }
              }
            }
          }
        }

        item(key = "welcome_hero") {
          ExpressiveEmptyHero(
            icon = Icons.Rounded.GraphicEq,
            shape = MaterialShapes.Sunny.toShape(),
            title = stringResource(R.string.welcome_title),
            subtitle = stringResource(R.string.welcome_subtitle),
          )
        }

        item(key = "quick_tips") {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            QuickFeatureTile(
              icon = Icons.Rounded.Album,
              title = stringResource(R.string.tip_collections_title),
              description = stringResource(R.string.tip_collections_desc),
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            )
            QuickFeatureTile(
              icon = Icons.Rounded.Share,
              title = stringResource(R.string.tip_share_title),
              description = stringResource(R.string.tip_share_desc),
              containerColor = MaterialTheme.colorScheme.tertiaryContainer,
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            )
          }
        }
      }
    }

    // Material 3 Expressive HorizontalFloatingToolbar when tracks are selected!
    AnimatedVisibility(
      visible = state.selectedTrackKeys.isNotEmpty(),
      enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
        scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.85f),
      exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
        scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.85f),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 16.dp),
    ) {
      HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        floatingActionButton = {
          FloatingToolbarDefaults.VibrantFloatingActionButton(
            onClick = { onDownloadSelected(null) },
          ) {
            Icon(
              imageVector = Icons.Rounded.Download,
              contentDescription = stringResource(R.string.download_selection_cd),
            )
          }
        },
      ) {
        IconButton(onClick = onClearSelection) {
          Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel_selection_cd))
        }
        Text(
          text = stringResource(R.string.selected_count_short, state.selectedTrackKeys.size),
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.padding(horizontal = 8.dp),
        )
        IconButton(onClick = onSelectAllTracks) {
          Icon(Icons.Rounded.SelectAll, contentDescription = stringResource(R.string.select_all_cd))
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiscoverHeader(
  engineState: EngineState,
  settings: SpotDlSettings,
  onRetryEngine: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 6.dp, bottom = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      ExpressivePolygonBadge(
        icon = Icons.Rounded.GraphicEq,
        size = 48.dp,
        iconSize = 24.dp,
        shape = MaterialShapes.Cookie9Sided.toShape(),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Trackly",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
        )
        when (engineState) {
          is EngineState.Ready -> {
            Text(
              text = "spotDL ${engineState.info.spotdlVersion}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          is EngineState.Initializing -> {
            Text(
              text = stringResource(R.string.engine_starting_short),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
          is EngineState.Error -> {
            Text(
              text = stringResource(R.string.engine_retry_short),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.error,
              maxLines = 1,
              modifier = Modifier.clickable { onRetryEngine() },
            )
          }
        }
      }
    }

    Surface(
      onClick = onOpenSettings,
      shape = RoundedCornerShape(999.dp),
      color = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
      val badgeText = buildString {
        append(settings.format.label)
        append(" • ")
        append(settings.bitrate.label)
        if (settings.generateLrc) append(" • LRC")
      }
      Text(
        text = badgeText,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      )
    }
  }
}

@Composable
private fun SearchInputCard(
  query: String,
  searchMode: SearchMode,
  isLoading: Boolean,
  sharedBanner: String?,
  onQueryChange: (String) -> Unit,
  onSelectSearchMode: (SearchMode) -> Unit,
  onSearch: () -> Unit,
  onClear: () -> Unit,
  onPaste: () -> Unit,
) {
  val detectedKind = SpotifyLinkParser.detectLinkKind(query)
  val detectedBadge = detectedKind?.let { stringResource(it.badgeRes) }
  val searchModeLabels = SearchMode.entries.associateWith { stringResource(it.labelRes) }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (!sharedBanner.isNullOrBlank()) {
        ExpressivePillBadge(
          text = sharedBanner,
          containerColor = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }

      OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
          Text(
            text = when (searchMode) {
              SearchMode.SONGS -> stringResource(R.string.search_placeholder_songs)
              SearchMode.ALBUMS -> stringResource(R.string.search_placeholder_albums)
              SearchMode.PLAYLISTS -> stringResource(R.string.search_placeholder_playlists)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = if (detectedBadge != null) Icons.Rounded.Link else Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
        },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = onClear) {
              Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
          unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
          focusedBorderColor = MaterialTheme.colorScheme.primary,
          unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
      )

      // Search mode selector (Songs / Albums / Playlists) hidden automatically when a direct URL is detected
      if (detectedBadge == null) {
        ExpressiveConnectedToggleRow(
          options = SearchMode.entries,
          selected = searchMode,
          labelFor = { searchModeLabels[it] ?: it.label },
          onSelect = onSelectSearchMode,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        if (detectedBadge != null) {
          ExpressivePillBadge(
            text = detectedBadge,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        } else {
          FilledTonalButton(
            onClick = onPaste,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ContentPaste,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_paste_link))
          }
        }

        Button(
          onClick = onSearch,
          enabled = query.isNotBlank() && !isLoading,
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        ) {
          Icon(
            imageVector = if (detectedBadge != null) Icons.Rounded.AutoAwesome else Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            if (detectedBadge != null) {
              stringResource(R.string.action_analyze)
            } else {
              stringResource(R.string.action_search)
            },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollectionSearchCard(
  collection: CollectionInfo,
  isDownloading: Boolean,
  onOpen: () -> Unit,
  onDownloadDirect: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick = onOpen,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TrackArtwork(
        coverUrl = collection.coverUrl,
        contentDescription = collection.title,
        size = 64.dp,
        shape = RoundedCornerShape(16.dp),
        placeholderIcon = if (collection.type == "album") {
          Icons.Rounded.Album
        } else {
          Icons.AutoMirrored.Rounded.QueueMusic
        },
      )

      Spacer(Modifier.width(12.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        ExpressivePillBadge(
          text = if (collection.type == "album") {
            stringResource(R.string.badge_album)
          } else {
            stringResource(R.string.badge_playlist)
          },
          containerColor = if (collection.type == "album") {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.tertiaryContainer
          },
          contentColor = if (collection.type == "album") {
            MaterialTheme.colorScheme.onPrimaryContainer
          } else {
            MaterialTheme.colorScheme.onTertiaryContainer
          },
        )
        Text(
          text = collection.title,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (collection.subtitle.isNotBlank()) {
          Text(
            text = collection.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.width(8.dp))

      if (isDownloading) {
        CircularWavyProgressIndicator(modifier = Modifier.size(34.dp))
      } else {
        FilledTonalIconButton(
          onClick = onDownloadDirect,
          shape = CircleShape,
        ) {
          Icon(
            imageVector = Icons.Rounded.Download,
            contentDescription = stringResource(R.string.download_collection_full_cd, collection.title),
          )
        }
        Icon(
          imageVector = Icons.Rounded.ChevronRight,
          contentDescription = stringResource(R.string.view_tracks_cd),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun CollectionHeroCard(
  collection: CollectionInfo,
  folderPreview: String,
  selectedFormat: AudioFormat,
  selectedCount: Int,
  totalCount: Int,
  inLibraryCount: Int,
  onDownloadAll: () -> Unit,
  onDownloadAllWithFormat: (AudioFormat) -> Unit,
  onToggleSelectAll: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        TrackArtwork(
          coverUrl = collection.coverUrl,
          contentDescription = collection.title,
          size = 86.dp,
          shape = RoundedCornerShape(22.dp),
          placeholderIcon = if (collection.type == "album") {
            Icons.Rounded.Album
          } else {
            Icons.AutoMirrored.Rounded.QueueMusic
          },
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ExpressivePillBadge(
            text = when (collection.type) {
              "album" -> stringResource(R.string.badge_album)
              "artist" -> stringResource(R.string.badge_artist)
              else -> stringResource(R.string.badge_playlist)
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          )
          Text(
            text = collection.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = collection.subtitle.ifBlank { stringResource(R.string.songs_count, totalCount) },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Destination subfolder preview pill
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Folder,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = folderPreview,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (inLibraryCount > 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.collection_in_library_summary, inLibraryCount, totalCount),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      val resolvedNote = if (collection.isTruncated) {
        stringResource(R.string.collection_spotify_limit_note)
      } else {
        collection.note
      }
      if (!resolvedNote.isNullOrBlank()) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.75f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = resolvedNote,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val actionLabel = when (collection.type) {
          "album" -> stringResource(R.string.download_album_count, totalCount)
          "playlist" -> stringResource(R.string.download_playlist_count, totalCount)
          else -> stringResource(R.string.download_all_count, totalCount)
        }
        ExpressiveFormatSplitButton(
          primaryLabel = actionLabel,
          selectedFormat = selectedFormat,
          onPrimaryDownload = onDownloadAll,
          onFormatDownload = onDownloadAllWithFormat,
        )

        FilledTonalIconButton(onClick = onToggleSelectAll) {
          Icon(
            imageVector = Icons.Rounded.SelectAll,
            contentDescription = if (selectedCount == totalCount) {
              stringResource(R.string.deselect_all_cd)
            } else {
              stringResource(R.string.select_all_cd)
            },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SingleTrackSpotlightCard(
  track: TrackItem,
  task: DownloadTask?,
  isInLibrary: Boolean,
  selectedFormat: AudioFormat,
  onDownload: (AudioFormat?) -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      TrackArtwork(
        coverUrl = track.coverUrl,
        contentDescription = track.name,
        size = 172.dp,
        shape = RoundedCornerShape(30.dp),
      )

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = track.name,
          style = MaterialTheme.typography.headlineSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = track.localizedArtists(stringResource(R.string.unknown_artist)),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val meta = buildList {
          if (track.albumName.isNotBlank() && track.albumName != track.name) add(track.albumName)
          if (track.year > 0) add(track.year.toString())
          if (track.duration > 0) add(SpotifyLinkParser.formatDuration(track.duration))
        }.joinToString(" • ")
        if (meta.isNotBlank()) {
          Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (task?.status?.isActive == true) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CircularWavyProgressIndicator(
            progress = { (task.progress / 100f).coerceIn(0.05f, 1f) },
            modifier = Modifier.size(28.dp),
          )
          Text(
            text = "${task.stageMessage} (${task.progress}%)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      } else {
        ExpressiveFormatSplitButton(
          primaryLabel = if (isInLibrary || task?.status == DownloadStatus.COMPLETED) {
            stringResource(R.string.download_again_format, selectedFormat.label)
          } else {
            stringResource(R.string.download_in_format, selectedFormat.label)
          },
          selectedFormat = selectedFormat,
          onPrimaryDownload = { onDownload(null) },
          onFormatDownload = { fmt -> onDownload(fmt) },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TrackResultCard(
  track: TrackItem,
  task: DownloadTask?,
  isInLibrary: Boolean,
  showTrackNumber: Boolean,
  isSelected: Boolean,
  selectionMode: Boolean,
  onToggleSelect: () -> Unit,
  onDownload: () -> Unit,
) {
  val containerColor by animateColorAsState(
    targetValue = if (isSelected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "track_card_bg",
  )

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = containerColor,
    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
    onClick = onToggleSelect,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (selectionMode) {
        Checkbox(
          checked = isSelected,
          onCheckedChange = { onToggleSelect() },
        )
        Spacer(Modifier.width(4.dp))
      } else if (showTrackNumber && track.trackNumber > 0) {
        Text(
          text = track.trackNumber.toString().padStart(2, '0'),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.width(24.dp),
        )
        Spacer(Modifier.width(6.dp))
      }

      TrackArtwork(
        coverUrl = track.coverUrl,
        contentDescription = track.name,
        size = 52.dp,
        shape = RoundedCornerShape(14.dp),
      )

      Spacer(Modifier.width(12.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = track.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (track.explicit) {
            Surface(
              shape = RoundedCornerShape(4.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
              Text(
                text = "E",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
              )
            }
          }
        }
        Text(
          text = track.localizedArtists(stringResource(R.string.unknown_artist)),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val detail = buildList {
          if (!showTrackNumber && track.albumName.isNotBlank() && track.albumName != track.name) {
            add(track.albumName)
          }
          if (track.duration > 0) add(SpotifyLinkParser.formatDuration(track.duration))
        }.joinToString(" • ")
        if (detail.isNotBlank() || isInLibrary) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (detail.isNotBlank()) {
              Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
            }
            if (isInLibrary) {
              ExpressivePillBadge(
                text = stringResource(R.string.in_library_badge),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      Spacer(Modifier.width(8.dp))

      when {
        task?.status?.isActive == true -> {
          Box(
            modifier = Modifier.size(42.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularWavyProgressIndicator(
              progress = { (task.progress / 100f).coerceIn(0.08f, 1f) },
              modifier = Modifier.size(34.dp),
            )
            Text(
              text = "${task.progress}",
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
        isInLibrary || task?.status == DownloadStatus.COMPLETED -> {
          FilledTonalIconButton(
            onClick = onDownload,
            shape = CircleShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.primary,
            ),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = stringResource(R.string.downloaded_redownload_cd),
            )
          }
        }
        else -> {
          FilledIconButton(
            onClick = onDownload,
            shape = CircleShape,
          ) {
            Icon(
              imageVector = Icons.Rounded.Download,
              contentDescription = stringResource(R.string.download_track_cd, track.name),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun QuickFeatureTile(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  description: String,
  containerColor: androidx.compose.ui.graphics.Color,
  contentColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    color = containerColor,
    contentColor = contentColor,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(24.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = contentColor.copy(alpha = 0.85f),
      )
    }
  }
}
