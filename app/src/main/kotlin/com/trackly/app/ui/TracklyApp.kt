package com.trackly.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trackly.app.ui.discover.DiscoverScreen
import com.trackly.app.ui.downloads.DownloadsScreen
import com.trackly.app.ui.settings.SettingsScreen
import com.trackly.app.ui.theme.TracklyTheme
import com.trackly.app.util.AppLocaleHelper

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TracklyApp(
  viewModel: TracklyViewModel,
) {
  val context = LocalContext.current
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val engineState by viewModel.engineState.collectAsStateWithLifecycle()
  val tasks by viewModel.tasks.collectAsStateWithLifecycle()
  val recentQueries by viewModel.recentQueries.collectAsStateWithLifecycle()
  val discoverState by viewModel.discoverState.collectAsStateWithLifecycle()
  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val downloadFilter by viewModel.downloadFilter.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  // Request notification permission cleanly on Android 13+ when starting downloads
  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { /* granted or declined; service still runs smoothly */ }

  fun requestNotifPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  LaunchedEffect(Unit) {
    viewModel.snackbarEvents.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  val activeDownloadsCount = tasks.count { it.status.isActive }
  val localizedContext = remember(context, settings.language) {
    AppLocaleHelper.localizedContext(context, settings.language)
  }

  CompositionLocalProvider(
    LocalResources provides localizedContext.resources,
    LocalConfiguration provides localizedContext.resources.configuration,
  ) {
    TracklyTheme(
      themeMode = settings.themeMode,
      dynamicColor = settings.dynamicColor,
    ) {
      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          ShortNavigationBar {
            TracklyTab.entries.forEach { tab ->
              val selected = tab == selectedTab
              val tabLabel = stringResource(tab.labelRes)
              ShortNavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                label = { Text(tabLabel) },
                icon = {
                  val icon = when (tab) {
                    TracklyTab.DISCOVER -> if (selected) Icons.Rounded.Explore else Icons.Outlined.Explore
                    TracklyTab.DOWNLOADS -> if (selected) Icons.Rounded.Download else Icons.Outlined.Download
                    TracklyTab.SETTINGS -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
                  }
                  if (tab == TracklyTab.DOWNLOADS && activeDownloadsCount > 0) {
                    BadgedBox(
                      badge = {
                        Badge { Text(activeDownloadsCount.toString()) }
                      },
                    ) {
                      Icon(imageVector = icon, contentDescription = tabLabel)
                    }
                  } else {
                    Icon(imageVector = icon, contentDescription = tabLabel)
                  }
                },
              )
            }
          }
        },
      ) { innerPadding ->
        val motionScheme = MaterialTheme.motionScheme
        AnimatedContent(
          targetState = selectedTab,
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
          transitionSpec = {
            fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
              fadeOut(motionScheme.fastEffectsSpec())
          },
          label = "tab_content",
        ) { tab ->
          when (tab) {
            TracklyTab.DISCOVER -> DiscoverScreen(
              state = discoverState,
              engineState = engineState,
              settings = settings,
              recentQueries = recentQueries,
              tasks = tasks,
              onQueryChange = viewModel::onQueryChange,
              onSelectSearchMode = viewModel::selectSearchMode,
              onSubmitSearch = { q -> viewModel.submitSearch(q) },
              onClearSearch = viewModel::clearSearch,
              onReturnToSearchResults = viewModel::returnToSearchResults,
              onOpenCollection = viewModel::openCollection,
              onDownloadCollectionDirect = { col, fmt ->
                requestNotifPermissionIfNeeded()
                viewModel.downloadCollectionDirect(col, fmt)
              },
              onToggleTrackSelection = viewModel::toggleTrackSelection,
              onSelectAllTracks = viewModel::selectAllResolvedTracks,
              onClearSelection = viewModel::clearTrackSelection,
              onDownloadTrack = { track, fmt ->
                requestNotifPermissionIfNeeded()
                viewModel.downloadTrack(track, fmt)
              },
              onDownloadAll = { fmt ->
                requestNotifPermissionIfNeeded()
                viewModel.downloadAllResolved(fmt)
              },
              onDownloadSelected = { fmt ->
                requestNotifPermissionIfNeeded()
                viewModel.downloadSelectedTracks(fmt)
              },
              onClearRecent = viewModel::clearRecentQueries,
              onRetryEngine = viewModel::reinitializeEngine,
              onOpenSettings = { viewModel.selectTab(TracklyTab.SETTINGS) },
            )

            TracklyTab.DOWNLOADS -> DownloadsScreen(
              tasks = tasks,
              filter = downloadFilter,
              onSelectFilter = viewModel::selectDownloadFilter,
              onCancelTask = viewModel::cancelTask,
              onCancelCollection = viewModel::cancelCollection,
              onRetryCollection = { colId ->
                requestNotifPermissionIfNeeded()
                viewModel.retryCollection(colId)
              },
              onCancelAllActive = viewModel::cancelAllActive,
              onRetryTask = { id ->
                requestNotifPermissionIfNeeded()
                viewModel.retryTask(id)
              },
              onRetryAllFailed = {
                requestNotifPermissionIfNeeded()
                viewModel.retryAllFailed()
              },
              onRemoveTask = viewModel::removeTask,
              onClearCompleted = viewModel::clearCompleted,
              onGoToDiscover = { viewModel.selectTab(TracklyTab.DISCOVER) },
            )

            TracklyTab.SETTINGS -> SettingsScreen(
              settings = settings,
              engineState = engineState,
              onUpdateFormat = viewModel::updateFormat,
              onUpdateBitrate = viewModel::updateBitrate,
              onUpdateGenerateLrc = viewModel::updateGenerateLrc,
              onUpdateSkipAlbumArt = viewModel::updateSkipAlbumArt,
              onUpdateOrganizeCollections = viewModel::updateOrganizeCollections,
              onUpdateNumberCollectionTracks = viewModel::updateNumberCollectionTracks,
              onUpdateDuplicatePolicy = viewModel::updateDuplicatePolicy,
              onUpdateAudioProvider = viewModel::updateAudioProvider,
              onUpdateConcurrentDownloads = viewModel::updateConcurrentDownloads,
              onUpdateOutputSubfolder = viewModel::updateOutputSubfolder,
              onUpdateCustomFolder = viewModel::updateCustomFolder,
              onUpdateSpotifyCredentials = viewModel::updateSpotifyCredentials,
              onUpdateDynamicColor = viewModel::updateDynamicColor,
              onUpdateThemeMode = viewModel::updateThemeMode,
              onUpdateLanguage = viewModel::updateLanguage,
              onReinitializeEngine = viewModel::reinitializeEngine,
            )
          }
        }
      }
    }
  }
}
