package com.prabath.peakriff.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.prabath.peakriff.MainUiEvent
import com.prabath.peakriff.MainUiState
import com.prabath.peakriff.MainViewModel
import com.prabath.peakriff.core.data.scanner.AudioPermissions
import com.prabath.peakriff.core.designsystem.component.LocalAudioEnergyProvider
import com.prabath.peakriff.core.designsystem.component.LocalBottomOverlayPadding
import com.prabath.peakriff.core.designsystem.component.PeakRiffTouchGlowHost
import com.prabath.peakriff.core.designsystem.component.PeakRiffWindowLayout
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffWindowLayout
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.LocalPerformanceClass
import com.prabath.peakriff.core.designsystem.theme.PeakRiffAmbientBackdrop
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.model.AccountSyncState
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogCollectionKind
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.SleepTimerState
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.player.PeakRiffPlaybackService
import com.prabath.peakriff.core.stream.StreamTrackIds
import com.prabath.peakriff.core.ui.R as UiR
import com.prabath.peakriff.core.ui.component.AddToPlaylistSheet
import com.prabath.peakriff.core.ui.component.AudioFxBottomSheet
import com.prabath.peakriff.core.ui.component.DownloadQualitySheet
import com.prabath.peakriff.core.ui.component.FloatingPillBottomBar
import com.prabath.peakriff.core.ui.component.FloatingPillMiniPlayer
import com.prabath.peakriff.core.ui.component.FloatingPillNavigationRail
import com.prabath.peakriff.core.ui.component.FolderFilterSheet
import com.prabath.peakriff.core.ui.component.LyricsBottomSheet
import com.prabath.peakriff.core.ui.component.NowPlayingQuickAction
import com.prabath.peakriff.core.ui.component.NowPlayingSheetShell
import com.prabath.peakriff.core.ui.component.PermissionRationaleSheet
import com.prabath.peakriff.core.ui.component.PlaylistDetailSheet
import com.prabath.peakriff.core.ui.component.PlaylistNameDialog
import com.prabath.peakriff.core.ui.component.QueueBottomSheet
import com.prabath.peakriff.core.ui.component.SideDownloadIndicator
import com.prabath.peakriff.core.ui.component.SleepTimerBottomSheet
import com.prabath.peakriff.core.ui.component.StorageManagerSheet
import com.prabath.peakriff.core.ui.component.StreamInfoBottomSheet
import com.prabath.peakriff.core.ui.component.TastePickerSheet
import com.prabath.peakriff.core.ui.component.TrackOptionsSheet
import com.prabath.peakriff.core.ui.model.TopLevelDestination
import com.prabath.peakriff.feature.explore.ExploreRoute
import com.prabath.peakriff.feature.home.HomeRoute
import com.prabath.peakriff.feature.library.LibraryRoute
import com.prabath.peakriff.feature.settings.AboutPeakRiffScreen
import com.prabath.peakriff.feature.settings.AccountSignInScreen
import com.prabath.peakriff.feature.settings.SettingsRoute
import androidx.navigation.toRoute
import com.prabath.peakriff.navigation.AboutRouteDest
import com.prabath.peakriff.navigation.AccountSignInRouteDest
import com.prabath.peakriff.navigation.ExploreRouteDest
import com.prabath.peakriff.navigation.HomeRouteDest
import com.prabath.peakriff.navigation.LibraryRouteDest
import com.prabath.peakriff.navigation.PlaylistDetailRouteDest
import com.prabath.peakriff.navigation.SettingsRouteDest
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun PeakRiffApp(
    uiState: MainUiState,
    onboardingCompleted: Boolean?,
    positionMsFlow: StateFlow<Long>,
    downloadsFlow: StateFlow<Map<String, DownloadRecord>>,
    sleepTimerFlow: StateFlow<SleepTimerState>,
    syncStateFlow: StateFlow<AccountSyncState>,
    events: SharedFlow<MainUiEvent>,
    versionName: String,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
    if (onboardingCompleted == null) {
        PeakRiffAmbientBackdrop(modifier = modifier.fillMaxSize())
        return
    }
    AnimatedContent(
        targetState = onboardingCompleted,
        transitionSpec = {
            fadeIn(tween(if (isLowPerf) 160 else 320, easing = PeakRiffMotion.PageSlideEasing))
                .togetherWith(fadeOut(tween(if (isLowPerf) 120 else 220)))
        },
        modifier = modifier.fillMaxSize(),
        label = "root_onboarding_gate",
    ) { completed ->
        if (!completed) {
            OnboardingFlow(
                isSignedIn = uiState.isSignedIn,
                accountProfile = uiState.accountProfile,
                initialQuality = uiState.preferences.audioQuality,
                onSaveSessionCookie = viewModel::saveSessionCookie,
                onComplete = viewModel::completeOnboarding,
            )
        } else {
            PeakRiffMainShell(
                uiState = uiState,
                positionMsFlow = positionMsFlow,
                downloadsFlow = downloadsFlow,
                sleepTimerFlow = sleepTimerFlow,
                syncStateFlow = syncStateFlow,
                events = events,
                versionName = versionName,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun PeakRiffMainShell(
    uiState: MainUiState,
    positionMsFlow: StateFlow<Long>,
    downloadsFlow: StateFlow<Map<String, DownloadRecord>>,
    sleepTimerFlow: StateFlow<SleepTimerState>,
    syncStateFlow: StateFlow<AccountSyncState>,
    events: SharedFlow<MainUiEvent>,
    versionName: String,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val windowLayout = rememberPeakRiffWindowLayout()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val navDestination = backStackEntry?.destination
    val isAboutScreen = navDestination?.hasRoute<AboutRouteDest>() == true
    val isAccountSignIn = navDestination?.hasRoute<AccountSignInRouteDest>() == true
    val isPlaylistDetail = navDestination?.hasRoute<PlaylistDetailRouteDest>() == true
    val isSubScreen = isAboutScreen || isAccountSignIn || isPlaylistDetail

    var lastTopLevel by remember { mutableStateOf(TopLevelDestination.HOME) }
    val currentTopLevel = when {
        navDestination?.hasRoute<ExploreRouteDest>() == true -> TopLevelDestination.EXPLORE.also { lastTopLevel = it }
        navDestination?.hasRoute<LibraryRouteDest>() == true -> TopLevelDestination.LIBRARY.also { lastTopLevel = it }
        navDestination?.hasRoute<SettingsRouteDest>() == true || isAboutScreen || isAccountSignIn ->
            TopLevelDestination.SETTINGS.also { lastTopLevel = it }
        navDestination?.hasRoute<HomeRouteDest>() == true -> TopLevelDestination.HOME.also { lastTopLevel = it }
        else -> lastTopLevel
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = remember(snackbarHostState, scope) {
        { message ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    LaunchedEffect(events, context) {
        events.collect { event ->
            val message = when (event) {
                is MainUiEvent.ScanFinished -> {
                    if (event.summary.totalTracks > 0) {
                        context.getString(
                            UiR.string.common_scan_complete,
                            event.summary.totalTracks,
                            event.summary.totalFolders,
                        )
                    } else {
                        context.getString(UiR.string.common_scan_empty)
                    }
                }
                MainUiEvent.AddedPlayNext -> context.getString(UiR.string.common_added_play_next)
                MainUiEvent.AddedToQueue -> context.getString(UiR.string.common_added_to_queue)
                is MainUiEvent.PlayingAllNext -> context.getString(UiR.string.common_playing_all_next, event.count)
                is MainUiEvent.AddedAllToQueue -> context.getString(UiR.string.common_added_all_queue, event.count)
                is MainUiEvent.SavedToLibrary -> context.getString(UiR.string.common_saved_to_library, event.title)
                is MainUiEvent.AddedToPlaylist -> context.getString(
                    UiR.string.common_added_to_playlist,
                    event.playlistName,
                )
                MainUiEvent.PreviewNotSaveable -> context.getString(UiR.string.common_preview_not_saveable)
                MainUiEvent.DownloadStarted -> return@collect
                is MainUiEvent.BatchDownloadStarted -> when {
                    event.blockedWifiOnly -> context.getString(UiR.string.common_download_wifi_only)
                    event.started <= 0 -> context.getString(UiR.string.common_batch_download_none)
                    else -> return@collect
                }
                MainUiEvent.DownloadWifiOnly -> context.getString(UiR.string.common_download_wifi_only)
                MainUiEvent.DownloadAlreadyExists -> context.getString(UiR.string.common_download_exists)
                MainUiEvent.DownloadLocalOnly -> context.getString(UiR.string.common_download_local_only)
                MainUiEvent.DownloadRemoved -> context.getString(UiR.string.common_download_removed)
                MainUiEvent.CacheCleared -> context.getString(UiR.string.common_cache_cleared)
                MainUiEvent.DownloadsCleared -> context.getString(UiR.string.common_downloads_cleared)
                is MainUiEvent.BackupExported -> context.getString(
                    UiR.string.common_backup_exported,
                    event.summary.playlistsCount,
                    event.summary.favoritesCount,
                )
                is MainUiEvent.BackupImported -> context.getString(
                    UiR.string.common_backup_imported,
                    event.summary.playlistsCount,
                    event.summary.importedTracksMatched,
                )
                MainUiEvent.BackupFailed -> context.getString(UiR.string.common_backup_failed)
                is MainUiEvent.M3uImported -> context.getString(UiR.string.common_m3u_imported, event.count)
                is MainUiEvent.M3uExported -> context.getString(UiR.string.common_m3u_exported, event.count)
                MainUiEvent.SignedIn -> context.getString(UiR.string.common_signed_in)
                MainUiEvent.SignedOut -> context.getString(UiR.string.common_signed_out)
                is MainUiEvent.SyncCompleted -> context.getString(
                    UiR.string.common_sync_completed,
                    event.likesCount,
                    event.playlistsCount,
                )
                MainUiEvent.SyncFailed -> context.getString(UiR.string.common_sync_failed)
                is MainUiEvent.DesktopLinked -> "Linked to ${event.desktopName}!"
                is MainUiEvent.PlaybackFailed -> {
                    val label = event.trackTitle.ifBlank { "Track" }
                    val remoteId = StreamTrackIds.toRemoteId(event.trackId)
                    val msg = when {
                        event.httpCode == 403 -> context.getString(UiR.string.common_playback_failed_403, label)
                        event.httpCode != null -> context.getString(UiR.string.common_playback_failed_http, event.httpCode, label)
                        event.isNetworkError -> context.getString(UiR.string.common_playback_failed_network, label)
                        event.trackTitle.isNotBlank() -> context.getString(UiR.string.common_playback_failed, event.trackTitle)
                        else -> context.getString(UiR.string.common_playback_failed_generic)
                    }
                    if (event.httpCode == 403 && remoteId != null) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val res = snackbarHostState.showSnackbar(
                                message = msg,
                                actionLabel = context.getString(UiR.string.common_open_external),
                                duration = SnackbarDuration.Long,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                val uri = "https://music.youtube.com/watch?v=$remoteId".toUri()
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            }
                        }
                        return@collect
                    }
                    msg
                }
            }
            showMessage(message)
        }
    }

    val currentTrackId = uiState.playback.currentTrack?.id
    LaunchedEffect(uiState.isLyricsOpen, currentTrackId) {
        if (
            uiState.isLyricsOpen &&
            currentTrackId != null &&
            !uiState.isLoadingLyrics &&
            uiState.lyricsDocument?.trackId != currentTrackId
        ) {
            viewModel.openLyrics()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.scanLocalLibrary(showToast = true)
        } else {
            showMessage(context.getString(UiR.string.common_permission_needed))
        }
    }

    var askedNotifications by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            PeakRiffPlaybackService.requestNotificationRefresh(context)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    val exportM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri ->
        if (uri != null) viewModel.exportPendingPlaylistM3u(uri)
    }

    val importM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importPlaylistM3u(uri)
    }

    val maybeRequestNotifications: (Track?) -> Unit = { _ -> }

    val requestScan: () -> Unit = {
        if (AudioPermissions.hasReadAudioPermission(context)) {
            viewModel.scanLocalLibrary(showToast = true)
        } else {
            viewModel.openAudioPermissionRationale()
        }
    }

    val onPlayTrack: (Track, List<Track>) -> Unit = { track, queue ->
        maybeRequestNotifications(track)
        viewModel.playTracks(track, queue)
    }

    val onShuffleTracks: (List<Track>) -> Unit = { tracks ->
        maybeRequestNotifications(tracks.firstOrNull())
        viewModel.shuffleTracks(tracks)
    }

    val onExportBackup: () -> Unit = {
        exportBackupLauncher.launch("peakriff-backup.zip")
    }

    val onImportBackup: () -> Unit = {
        importBackupLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
    }

    val onImportM3u: () -> Unit = {
        importM3uLauncher.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "text/plain", "*/*"))
    }

    val density = LocalDensity.current
    val haptics = com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics()
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
    val defaultContainerHeightPx = with(density) { 800.dp.toPx() }
    val expandFlingVelocityPx = with(density) { 420.dp.toPx() }
    val collapseFlingVelocityPx = with(density) { 520.dp.toPx() }
    var containerHeightPx by remember { mutableFloatStateOf(defaultContainerHeightPx) }
    var bottomOverlayHeight by remember { mutableStateOf(0.dp) }
    val hasCurrentTrack = uiState.playback.currentTrack != null
    val isPlayerVisible = uiState.isPlayerExpanded && hasCurrentTrack
    val showRail = windowLayout.useNavigationRail && !isAccountSignIn
    val showBottomBar = !windowLayout.useNavigationRail && !isSubScreen
    val showMiniPlayer = hasCurrentTrack && !isAccountSignIn && !isAboutScreen
    val hasBottomOverlay = showBottomBar || showMiniPlayer

    val playerExpand = remember { Animatable(if (isPlayerVisible) 1f else 0f) }
    var isDraggingPlayer by remember { mutableStateOf(false) }
    var playerWarmedUp by remember { mutableStateOf(false) }
    var playerAnimJob by remember { mutableStateOf<Job?>(null) }
    var playerAnimTarget by remember { mutableStateOf(isPlayerVisible) }
    val latestIsPlayerVisible by rememberUpdatedState(isPlayerVisible)
    val isSheetMoving by remember { derivedStateOf { isDraggingPlayer || playerExpand.value > 0.001f } }
    val sheetActive = isPlayerVisible || isSheetMoving

    LaunchedEffect(hasCurrentTrack, isLowPerf) {
        if (hasCurrentTrack && !isLowPerf && !playerWarmedUp) {
            delay(380L)
            playerWarmedUp = true
        } else if (!hasCurrentTrack) {
            playerWarmedUp = false
        }
    }

    val animatePlayerTo: (Boolean, Float) -> Unit = remember(isLowPerf, scope) {
        { expand, initialVelocity ->
            playerAnimJob?.cancel()
            playerAnimTarget = expand
            playerAnimJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                if (expand) {
                    if (playerExpand.value < 0.01f && !playerWarmedUp) {
                        withFrameNanos { }
                        if (!isLowPerf) playerWarmedUp = true
                    }
                    val spec = if (isLowPerf) {
                        tween<Float>(durationMillis = 280, easing = PeakRiffMotion.EmphasizedDecelerate)
                    } else {
                        spring(dampingRatio = 0.86f, stiffness = 310f, visibilityThreshold = 0.001f)
                    }
                    playerExpand.animateTo(1f, animationSpec = spec, initialVelocity = initialVelocity)
                } else {
                    val spec = if (isLowPerf) {
                        tween<Float>(durationMillis = 220, easing = PeakRiffMotion.EmphasizedAccelerate)
                    } else {
                        spring(dampingRatio = 0.94f, stiffness = 380f, visibilityThreshold = 0.001f)
                    }
                    playerExpand.animateTo(0f, animationSpec = spec, initialVelocity = initialVelocity)
                }
            }
        }
    }

    LaunchedEffect(isPlayerVisible, hasCurrentTrack) {
        if (!hasCurrentTrack) {
            isDraggingPlayer = false
            playerAnimJob?.cancel()
            playerExpand.snapTo(0f)
            return@LaunchedEffect
        }
        if (!isDraggingPlayer) {
            val target = if (isPlayerVisible) 1f else 0f
            val needsAnim = abs(playerExpand.value - target) > 0.001f
            val alreadyHeadingThere = playerAnimJob?.isActive == true && playerAnimTarget == isPlayerVisible
            if (needsAnim && !alreadyHeadingThere) {
                animatePlayerTo(isPlayerVisible, 0f)
            }
        }
    }

    val onPlayerDragDelta: (Float) -> Unit = remember(scope) {
        { deltaY ->
            if (!isDraggingPlayer) {
                isDraggingPlayer = true
                playerAnimJob?.cancel()
            }
            val h = containerHeightPx.coerceAtLeast(1f)
            val next = (playerExpand.value - deltaY / h).coerceIn(0f, 1f)
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                playerExpand.snapTo(next)
            }
        }
    }

    val onExpandDragEnd: (Float) -> Unit = remember(animatePlayerTo, expandFlingVelocityPx, haptics, viewModel) {
        { velocityY ->
            isDraggingPlayer = false
            val h = containerHeightPx.coerceAtLeast(1f)
            val shouldExpand = playerExpand.value >= 0.16f || -velocityY >= expandFlingVelocityPx
            val initialVel = (-velocityY / h).coerceIn(-10f, 10f)
            if (shouldExpand && !latestIsPlayerVisible) {
                haptics.confirm()
                viewModel.expandPlayer()
            } else if (!shouldExpand && latestIsPlayerVisible) {
                viewModel.collapsePlayer()
            }
            animatePlayerTo(shouldExpand, initialVel)
        }
    }

    val onCollapseDragEnd: (Float) -> Unit = remember(animatePlayerTo, collapseFlingVelocityPx, haptics, viewModel) {
        { velocityY ->
            isDraggingPlayer = false
            val h = containerHeightPx.coerceAtLeast(1f)
            val shouldCollapse = playerExpand.value <= 0.80f || velocityY >= collapseFlingVelocityPx
            val initialVel = (-velocityY / h).coerceIn(-10f, 10f)
            if (shouldCollapse && latestIsPlayerVisible) {
                haptics.tap()
                viewModel.collapsePlayer()
            } else if (!shouldCollapse && !latestIsPlayerVisible) {
                viewModel.expandPlayer()
            }
            animatePlayerTo(!shouldCollapse, initialVel)
        }
    }

    var lastBackPressMs by remember { mutableStateOf(0L) }
    BackHandler(enabled = !isSubScreen && !isPlayerVisible) {
        if (currentTopLevel != TopLevelDestination.HOME) {
            navController.navigateTopLevel(TopLevelDestination.HOME)
        } else {
            val now = SystemClock.uptimeMillis()
            if (now - lastBackPressMs <= 2_000L) {
                (context as? Activity)?.finish()
            } else {
                lastBackPressMs = now
                showMessage(context.getString(UiR.string.common_press_back_exit))
            }
        }
    }

    val openPlaylistPage: (PlaylistSummary) -> Unit = remember(navController) {
        { playlist ->
            navController.navigate(
                PlaylistDetailRouteDest(
                    playlistId = playlist.id,
                    title = playlist.name,
                    coverArtworkUri = playlist.coverArtworkUri,
                    primarySeed = playlist.primarySeed,
                    secondarySeed = playlist.secondarySeed,
                ),
            )
        }
    }

    val openCollectionPage: (CatalogCollection) -> Unit = remember(navController) {
        { col ->
            navController.navigate(
                PlaylistDetailRouteDest(
                    browseId = col.browseId,
                    remotePlaylistId = col.playlistId,
                    title = col.title,
                    subtitle = col.subtitle,
                    coverArtworkUri = col.coverArtworkUri,
                    isMix = col.kind == CatalogCollectionKind.MIX,
                    primarySeed = col.primarySeed,
                    secondarySeed = col.secondarySeed,
                ),
            )
        }
    }

    val energyProvider = remember(viewModel) { { viewModel.sampleAudioEnergy() } }

    CompositionLocalProvider(LocalAudioEnergyProvider provides energyProvider) {
    PeakRiffTouchGlowHost(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { if (it.height > 0) containerHeightPx = it.height.toFloat() },
    ) {
        PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())

        CompositionLocalProvider(
            LocalBottomOverlayPadding provides if (hasBottomOverlay) bottomOverlayHeight else 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                if (showRail) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        FloatingPillNavigationRail(
                            currentDestination = currentTopLevel,
                            expanded = windowLayout.isExpandedWidth,
                            onSelect = { dest -> navController.navigateTopLevel(dest) },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val pc = playerExpand.value.coerceIn(0f, 1f)
                                if (pc > 0.001f && !isLowPerf) {
                                    val s = 1f - pc * 0.05f
                                    scaleX = s
                                    scaleY = s
                                    translationY = -pc * 14.dp.toPx()
                                }
                            },
                    ) {
                    PeakRiffNavHost(
                        navController = navController,
                        windowLayout = windowLayout,
                        uiState = uiState,
                        syncStateFlow = syncStateFlow,
                        versionName = versionName,
                        onSelectTrack = onPlayTrack,
                        onShuffleTracks = onShuffleTracks,
                        onDownloadTracks = viewModel::requestDownloadTracks,
                        onCancelDownload = viewModel::cancelDownload,
                        onOpenTrackOptions = viewModel::openTrackOptions,
                        onOpenPlayer = viewModel::expandPlayer,
                        onRequestScan = requestScan,
                        onTogglePlayPause = {
                            maybeRequestNotifications(uiState.playback.currentTrack)
                            viewModel.togglePlayPause()
                        },
                        onOpenFolders = viewModel::openFolders,
                        onCreatePlaylist = viewModel::openCreatePlaylistDialog,
                        onImportM3u = onImportM3u,
                        onOpenPlaylist = openPlaylistPage,
                        onOpenCollection = openCollectionPage,
                        onPlayTracksAt = { tracks, idx, shuffle ->
                            maybeRequestNotifications(tracks.getOrNull(idx))
                            viewModel.playTracksAt(tracks, idx, shuffle)
                        },
                        onPlayTracksNext = viewModel::playTracksNext,
                        onAddTracksToQueue = viewModel::addTracksToQueue,
                        onSaveCollectionToLibrary = viewModel::saveCollectionToLibrary,
                        onExportPlaylistM3u = { playlistId, title ->
                            viewModel.prepareExportPlaylistM3u(playlistId)
                            val safeName = title
                                .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                                .trim('_')
                                .ifBlank { "playlist" }
                            exportM3uLauncher.launch("$safeName.m3u")
                        },
                        onRenamePlaylist = viewModel::startRenamingPlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onOpenAudioFx = viewModel::openAudioFx,
                        onOpenSleepTimer = viewModel::openSleepTimer,
                        onOpenStorage = viewModel::openStorage,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup,
                        onSignOutPurge = viewModel::signOutAndPurge,
                        onSaveSessionCookie = viewModel::saveSessionCookie,
                        onSyncNow = viewModel::syncAccountNow,
                        onOpenTastePicker = viewModel::openTastePicker,
                        onOpenLinkDesktop = viewModel::openLinkDesktop,
                    )
                    }

                    if (hasBottomOverlay) {
                        val canvasColor = PeakRiffTheme.colors.canvas
                        val overlayBrush = remember(canvasColor) {
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.20f to canvasColor.copy(alpha = 0.88f),
                                    0.45f to canvasColor.copy(alpha = 0.98f),
                                    1.0f to canvasColor,
                                ),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val pc = playerExpand.value.coerceIn(0f, 1f)
                                    if (pc > 0.001f) {
                                        alpha = (1f - pc * 2.4f).coerceIn(0f, 1f)
                                    }
                                }
                                .background(overlayBrush)
                                .onSizeChanged { size ->
                                    val measured = with(density) { size.height.toDp() }
                                    if (bottomOverlayHeight != measured) {
                                        bottomOverlayHeight = measured
                                    }
                                }
                                .navigationBarsPadding()
                                .padding(
                                    start = if (windowLayout.useNavigationRail) 24.dp else 14.dp,
                                    end = if (windowLayout.useNavigationRail) 24.dp else 14.dp,
                                    top = 20.dp,
                                    bottom = 10.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AnimatedVisibility(
                                visible = showMiniPlayer,
                                enter = fadeIn(tween(180)) + slideInVertically(
                                    animationSpec = tween(220, easing = PeakRiffMotion.EmphasizedEasing),
                                    initialOffsetY = { it / 2 },
                                ),
                                exit = fadeOut(tween(140)) + slideOutVertically(
                                    animationSpec = tween(160, easing = PeakRiffMotion.EmphasizedEasing),
                                    targetOffsetY = { it / 2 },
                                ),
                            ) {
                                FloatingPillMiniPlayer(
                                    snapshot = uiState.playback,
                                    positionMsFlow = positionMsFlow,
                                    streamInfo = uiState.activeStreamInfo,
                                    onExpand = viewModel::expandPlayer,
                                    onExpandDragDelta = onPlayerDragDelta,
                                    onExpandDragEnd = onExpandDragEnd,
                                    onTogglePlayPause = {
                                        maybeRequestNotifications(uiState.playback.currentTrack)
                                        viewModel.togglePlayPause()
                                    },
                                    onNext = viewModel::skipNext,
                                    onPrevious = viewModel::skipPrevious,
                                )
                            }

                            AnimatedVisibility(
                                visible = showBottomBar,
                                enter = fadeIn(tween(160)) + slideInVertically(
                                    animationSpec = tween(200, easing = PeakRiffMotion.EmphasizedEasing),
                                    initialOffsetY = { it / 2 },
                                ),
                                exit = fadeOut(tween(140)) + slideOutVertically(
                                    animationSpec = tween(160, easing = PeakRiffMotion.EmphasizedEasing),
                                    targetOffsetY = { it / 2 },
                                ),
                            ) {
                                FloatingPillBottomBar(
                                    currentDestination = currentTopLevel,
                                    onSelect = { dest -> navController.navigateTopLevel(dest) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (sheetActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = playerExpand.value.coerceIn(0f, 1f) * 0.62f
                    }
                    .background(Color.Black),
            )
        }

        if (hasCurrentTrack && (sheetActive || playerWarmedUp)) {
            val fxActive = uiState.audioFx.enabled ||
                uiState.audioFx.speed != 1f ||
                uiState.audioFx.pitch != 1f
            NowPlayingSheetShell(
                snapshot = uiState.playback,
                positionMsFlow = positionMsFlow,
                sleepTimerFlow = sleepTimerFlow,
                fxEnabled = fxActive,
                downloadsFlow = downloadsFlow,
                streamInfo = uiState.activeStreamInfo,
                lyrics = uiState.lyricsDocument,
                isLoadingLyrics = uiState.isLoadingLyrics,
                lyricsFontScale = uiState.preferences.lyricsFontScale,
                onRequestInlineLyrics = viewModel::preloadLyricsForCurrent,
                onRefreshLyrics = viewModel::refreshLyrics,
                onSeekMs = viewModel::seekToMs,
                onOpenStreamInfo = viewModel::openStreamInfo,
                onCollapse = viewModel::collapsePlayer,
                isExpanded = isPlayerVisible,
                isActive = sheetActive,
                expandProgress = { playerExpand.value },
                onCollapseDragDelta = onPlayerDragDelta,
                onCollapseDragEnd = onCollapseDragEnd,
                onTogglePlayPause = {
                    maybeRequestNotifications(uiState.playback.currentTrack)
                    viewModel.togglePlayPause()
                },
                onNext = viewModel::skipNext,
                onPrevious = viewModel::skipPrevious,
                onSeek = viewModel::seekToFraction,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeat,
                onToggleFavorite = viewModel::toggleCurrentFavorite,
                onQuickAction = { action ->
                    when (action) {
                        NowPlayingQuickAction.LYRICS -> viewModel.openLyrics()
                        NowPlayingQuickAction.QUEUE -> viewModel.openQueue()
                        NowPlayingQuickAction.PLAYLIST -> {
                            uiState.playback.currentTrack?.let(viewModel::openAddToPlaylist)
                        }
                        NowPlayingQuickAction.AUDIO_FX -> viewModel.openAudioFx()
                        NowPlayingQuickAction.SLEEP_TIMER -> viewModel.openSleepTimer()
                        NowPlayingQuickAction.DOWNLOAD -> {
                            uiState.playback.currentTrack?.let(viewModel::toggleDownload)
                        }
                    }
                },
                onOpenTrackOptions = viewModel::openTrackOptions,
            )
        }

        val sideDownloadBottom = when {
            uiState.isPlayerExpanded -> 84.dp
            hasBottomOverlay -> bottomOverlayHeight + 10.dp
            else -> 18.dp
        }
        SideDownloadIndicator(
            downloadsFlow = downloadsFlow,
            onCancelDownload = viewModel::cancelDownload,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(
                    if (uiState.isPlayerExpanded || !hasBottomOverlay) {
                        Modifier.navigationBarsPadding()
                    } else {
                        Modifier
                    },
                )
                .padding(end = 14.dp, bottom = sideDownloadBottom),
        )

        val colors = PeakRiffTheme.colors
        val snackbarBottom = when {
            uiState.isPlayerExpanded -> 88.dp
            hasBottomOverlay -> bottomOverlayHeight + 14.dp
            else -> 24.dp
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (uiState.isPlayerExpanded || !hasBottomOverlay) {
                        Modifier.navigationBarsPadding()
                    } else {
                        Modifier
                    },
                )
                .padding(start = 20.dp, end = 20.dp, bottom = snackbarBottom),
        ) { data ->
            Surface(
                shape = CircleShape,
                color = colors.floatingBar,
                border = if (!colors.isDark) BorderStroke(0.5.dp, colors.outlineSubtle) else null,
                tonalElevation = 0.dp,
                shadowElevation = if (colors.isDark) 4.dp else 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = data.visuals.message,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    data.visuals.actionLabel?.let { actionText ->
                        Text(
                            text = actionText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = PeakRiffTheme.palette.onAccent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(PeakRiffTheme.palette.accent)
                                .clickable { data.performAction() }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
    }

    if (uiState.isQueueOpen) {
        QueueBottomSheet(
            snapshot = uiState.playback,
            onDismiss = viewModel::closeQueue,
            onJumpToIndex = viewModel::playTrackAtQueueIndex,
            onMoveItem = viewModel::moveQueueItem,
            onRemoveItem = viewModel::removeQueueItem,
            onClearUpcoming = viewModel::clearUpcomingQueue,
            autoplayEnabled = uiState.preferences.autoplayEnabled,
            onToggleAutoplay = viewModel::setAutoplayEnabled,
        )
    }

    if (uiState.isLyricsOpen) {
        uiState.playback.currentTrack?.let { track ->
            LyricsBottomSheet(
                track = track,
                lyrics = uiState.lyricsDocument,
                isLoading = uiState.isLoadingLyrics,
                fontScale = uiState.preferences.lyricsFontScale,
                positionMsFlow = positionMsFlow,
                isPlaying = uiState.playback.isPlaying,
                onDismiss = viewModel::closeLyrics,
                onRefresh = viewModel::refreshLyrics,
                onSeekMs = viewModel::seekToMs,
                onChangeFontScale = viewModel::setLyricsFontScale,
            )
        }
    }

    if (uiState.isAudioFxOpen) {
        AudioFxBottomSheet(
            fx = uiState.audioFx,
            onDismiss = viewModel::closeAudioFx,
            onSetEnabled = viewModel::setFxEnabled,
            onSelectVibe = viewModel::applyVibe,
            onSelectEqPreset = viewModel::applyEqPreset,
            onSetBandDb = viewModel::setEqBandDb,
            onSetBassBoost = viewModel::setBassBoost,
            onSetReverbPreset = viewModel::setReverbPreset,
            onSetSpeed = viewModel::setSpeed,
            onSetPitch = viewModel::setPitch,
            onReset = viewModel::resetFx,
        )
    }

    if (uiState.isSleepTimerOpen) {
        SleepTimerSheetHost(
            sleepTimerFlow = sleepTimerFlow,
            onDismiss = viewModel::closeSleepTimer,
            onStartMinutes = viewModel::startSleepTimerMinutes,
            onStartEndOfTrack = viewModel::startSleepTimerEndOfTrack,
            onCancel = viewModel::cancelSleepTimer,
        )
    }

    if (uiState.isStorageOpen) {
        StorageManagerSheet(
            stats = uiState.storageStats,
            maxImageCacheMb = uiState.preferences.maxImageCacheMb,
            maxAudioCacheMb = uiState.preferences.maxAudioCacheMb,
            onDismiss = viewModel::closeStorage,
            onSetMaxImageMb = viewModel::setMaxImageCacheMb,
            onSetMaxAudioMb = viewModel::setMaxAudioCacheMb,
            onClearImageCache = viewModel::clearImageCache,
            onDeleteAllDownloads = viewModel::deleteAllDownloads,
        )
    }

    if (uiState.isStreamInfoOpen) {
        uiState.playback.currentTrack?.let { track ->
            StreamInfoBottomSheet(
                track = track,
                streamInfo = uiState.activeStreamInfo,
                onDismiss = viewModel::closeStreamInfo,
            )
        }
    }

    uiState.optionsTrack?.let { track ->
        TrackOptionsSheetHost(
            track = track,
            downloadsFlow = downloadsFlow,
            streamInfo = uiState.activeStreamInfo,
            onDismiss = viewModel::closeTrackOptions,
            onPlayNext = viewModel::playNext,
            onAddToQueue = viewModel::addToQueue,
            onAddToPlaylist = viewModel::openAddToPlaylist,
            onToggleFavorite = viewModel::toggleFavorite,
            onToggleDownload = viewModel::toggleDownload,
        )
    }

    if (uiState.addToPlaylistTrack != null && !uiState.showCreatePlaylistDialog) {
        AddToPlaylistSheet(
            playlists = uiState.playlists,
            onDismiss = viewModel::closeAddToPlaylist,
            onSelectPlaylist = viewModel::addPendingTrackToPlaylist,
            onCreateNew = viewModel::openCreatePlaylistDialog,
        )
    }

    if (uiState.showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = stringResource(UiR.string.playlist_new),
            initialName = "",
            confirmLabel = stringResource(UiR.string.common_create),
            onDismiss = viewModel::closeCreatePlaylistDialog,
            onConfirm = viewModel::createPlaylist,
        )
    }

    uiState.renamingPlaylist?.let { playlist ->
        PlaylistNameDialog(
            title = stringResource(UiR.string.playlist_rename_title),
            initialName = playlist.name,
            confirmLabel = stringResource(UiR.string.common_save),
            onDismiss = viewModel::cancelRenamingPlaylist,
            onConfirm = viewModel::confirmRenamePlaylist,
        )
    }

    uiState.activePlaylist?.let { playlist ->
        PlaylistDetailSheet(
            playlist = playlist,
            tracks = uiState.activePlaylistTracks,
            activeTrackId = uiState.playback.currentTrack?.id,
            isPlaying = uiState.playback.isPlaying,
            onDismiss = viewModel::closePlaylistDetail,
            onPlayAll = { shuffle ->
                if (uiState.activePlaylistTracks.isNotEmpty()) {
                    maybeRequestNotifications(uiState.activePlaylistTracks.first())
                    viewModel.playTracksAt(uiState.activePlaylistTracks, 0, shuffle)
                }
            },
            onPlayTrack = { track, idx ->
                maybeRequestNotifications(track)
                viewModel.playTracksAt(uiState.activePlaylistTracks, idx, shuffle = false)
            },
            onMoveTrack = viewModel::moveTrackInActivePlaylist,
            onRemoveTrack = viewModel::removeTrackFromActivePlaylist,
            onExportM3u = {
                viewModel.prepareExportPlaylistM3u(playlist.id)
                val safeName = playlist.name
                    .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                    .trim('_')
                    .ifBlank { "playlist" }
                exportM3uLauncher.launch("$safeName.m3u")
            },
            onRename = { viewModel.startRenamingPlaylist(playlist) },
            onDelete = { viewModel.deletePlaylist(playlist) },
            onDownloadAll = {
                viewModel.requestDownloadTracks(playlist.name, uiState.activePlaylistTracks)
            },
        )
    }

    if (uiState.isFoldersOpen) {
        FolderFilterSheet(
            folders = uiState.folders,
            onDismiss = viewModel::closeFolders,
            onToggleFolder = viewModel::setFolderExcluded,
            onShowAll = viewModel::showAllFolders,
        )
    }

    uiState.pendingDownload?.let { request ->
        DownloadQualitySheet(
            title = request.title,
            trackCount = request.tracks.size,
            totalDurationMs = request.totalDurationMs,
            defaultQuality = uiState.preferences.audioQuality,
            onDismiss = viewModel::dismissDownloadSheet,
            onConfirm = viewModel::confirmDownload,
        )
    }

    if (uiState.isTastePickerOpen) {
        TastePickerSheet(
            initialGenres = uiState.preferences.preferredGenres,
            onDismiss = viewModel::closeTastePicker,
            onSave = viewModel::updatePreferredGenres,
        )
    }

    if (uiState.showAudioPermissionRationale) {
        PermissionRationaleSheet(
            icon = PeakRiffIcons.Folder,
            title = stringResource(UiR.string.perm_audio_title),
            description = stringResource(UiR.string.perm_audio_desc),
            privacyNote = stringResource(UiR.string.perm_audio_privacy),
            allowLabel = stringResource(UiR.string.perm_audio_allow),
            skipLabel = stringResource(UiR.string.common_not_now),
            onAllow = {
                viewModel.closeAudioPermissionRationale()
                audioPermissionLauncher.launch(AudioPermissions.readAudioPermission)
            },
            onDismiss = viewModel::closeAudioPermissionRationale,
        )
    }

    if (uiState.linkDesktop.isOpen) {
        LinkDesktopBottomSheet(
            state = uiState.linkDesktop,
            onRescan = viewModel::scanDesktopsOnLan,
            onLink = viewModel::linkDesktopWithPin,
            onClearError = viewModel::clearLinkDesktopError,
            onDismiss = viewModel::closeLinkDesktop,
        )
    }
}

@Composable
private fun SleepTimerSheetHost(
    sleepTimerFlow: StateFlow<SleepTimerState>,
    onDismiss: () -> Unit,
    onStartMinutes: (Int) -> Unit,
    onStartEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
) {
    val state by sleepTimerFlow.collectAsStateWithLifecycle()
    SleepTimerBottomSheet(
        state = state,
        onDismiss = onDismiss,
        onStartMinutes = onStartMinutes,
        onStartEndOfTrack = onStartEndOfTrack,
        onCancel = onCancel,
    )
}

@Composable
private fun TrackOptionsSheetHost(
    track: Track,
    downloadsFlow: StateFlow<Map<String, DownloadRecord>>,
    streamInfo: com.prabath.peakriff.core.model.ActiveStreamInfo?,
    onDismiss: () -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
) {
    val downloads by downloadsFlow.collectAsStateWithLifecycle()
    TrackOptionsSheet(
        track = track,
        downloadStatus = downloads[track.id]?.status,
        streamInfo = streamInfo,
        onDismiss = onDismiss,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onAddToPlaylist = onAddToPlaylist,
        onToggleFavorite = onToggleFavorite,
        onToggleDownload = onToggleDownload,
    )
}

@Composable
private fun PeakRiffNavHost(
    navController: NavHostController,
    windowLayout: PeakRiffWindowLayout,
    uiState: MainUiState,
    syncStateFlow: StateFlow<AccountSyncState>,
    versionName: String,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onShuffleTracks: (List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onCancelDownload: (String) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenPlayer: () -> Unit,
    onRequestScan: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenFolders: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportM3u: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenCollection: (CatalogCollection) -> Unit,
    onPlayTracksAt: (List<Track>, Int, Boolean) -> Unit,
    onPlayTracksNext: (List<Track>) -> Unit,
    onAddTracksToQueue: (List<Track>) -> Unit,
    onSaveCollectionToLibrary: (String, List<Track>) -> Unit,
    onExportPlaylistM3u: (String, String) -> Unit,
    onRenamePlaylist: (PlaylistSummary) -> Unit,
    onDeletePlaylist: (PlaylistSummary) -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenStorage: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSignOutPurge: () -> Unit,
    onSaveSessionCookie: (String) -> Boolean,
    onSyncNow: () -> Unit,
    onOpenTastePicker: () -> Unit,
    onOpenLinkDesktop: () -> Unit,
) {
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
    val tabSlideSpec = tween<IntOffset>(
        durationMillis = if (isLowPerf) 210 else 290,
        easing = PeakRiffMotion.PageSlideEasing,
    )
    val pageEnterSpec = tween<IntOffset>(
        durationMillis = if (isLowPerf) 240 else 360,
        easing = PeakRiffMotion.PageSlideEasing,
    )
    val pageExitSpec = tween<IntOffset>(
        durationMillis = if (isLowPerf) 230 else 340,
        easing = PeakRiffMotion.PageSlideEasing,
    )
    val tabFadeIn = tween<Float>(durationMillis = if (isLowPerf) 170 else 230)
    val tabFadeOut = tween<Float>(durationMillis = if (isLowPerf) 140 else 190)

    NavHost(
        navController = navController,
        startDestination = HomeRouteDest,
        enterTransition = {
            when {
                isSubRoute(targetState) ->
                    slideInHorizontally(pageEnterSpec) { it }
                isSubRoute(initialState) ->
                    slideInHorizontally(pageExitSpec) { -(it * 0.26f).toInt() } +
                        fadeIn(tween(if (isLowPerf) 180 else 280), initialAlpha = 0.60f)
                else -> {
                    val dir = transitionDirection()
                    val frac = if (isLowPerf) 0.08f else 0.14f
                    slideInHorizontally(tabSlideSpec) { (it * frac).toInt() * dir } + fadeIn(tabFadeIn)
                }
            }
        },
        exitTransition = {
            when {
                isSubRoute(targetState) ->
                    slideOutHorizontally(pageEnterSpec) { -(it * 0.26f).toInt() } +
                        fadeOut(tween(if (isLowPerf) 190 else 300), targetAlpha = 0.60f)
                isSubRoute(initialState) ->
                    slideOutHorizontally(pageExitSpec) { it }
                else -> {
                    val dir = transitionDirection()
                    val frac = if (isLowPerf) 0.08f else 0.14f
                    slideOutHorizontally(tabSlideSpec) { -(it * frac).toInt() * dir } + fadeOut(tabFadeOut)
                }
            }
        },
        popEnterTransition = {
            when {
                isSubRoute(initialState) ->
                    slideInHorizontally(pageExitSpec) { -(it * 0.26f).toInt() } +
                        fadeIn(tween(if (isLowPerf) 180 else 280), initialAlpha = 0.60f)
                else -> {
                    val dir = transitionDirection()
                    val frac = if (isLowPerf) 0.08f else 0.14f
                    slideInHorizontally(tabSlideSpec) { (it * frac).toInt() * dir } + fadeIn(tabFadeIn)
                }
            }
        },
        popExitTransition = {
            when {
                isSubRoute(initialState) ->
                    slideOutHorizontally(pageExitSpec) { it }
                else -> {
                    val dir = transitionDirection()
                    val frac = if (isLowPerf) 0.07f else 0.14f
                    slideOutHorizontally(tabSlideSpec) { -(it * frac).toInt() * dir } + fadeOut(tabFadeOut)
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        composable<HomeRouteDest> {
            HomeRoute(
                windowLayout = windowLayout,
                playback = uiState.playback,
                onSelectTrack = onSelectTrack,
                onShuffleTracks = onShuffleTracks,
                onDownloadTracks = onDownloadTracks,
                onOpenTrackOptions = onOpenTrackOptions,
                onOpenPlayer = onOpenPlayer,
                onOpenExplore = { navController.navigateTopLevel(TopLevelDestination.EXPLORE) },
                onRequestScan = onRequestScan,
                onOpenPlaylist = onOpenPlaylist,
                onOpenCollection = onOpenCollection,
                isSignedIn = uiState.isSignedIn,
                accountProfile = uiState.accountProfile,
                activeStreamInfo = uiState.activeStreamInfo,
                onTogglePlayPause = onTogglePlayPause,
                onOpenAccount = { navController.navigateTopLevel(TopLevelDestination.SETTINGS) },
            )
        }

        composable<ExploreRouteDest> {
            ExploreRoute(
                windowLayout = windowLayout,
                playback = uiState.playback,
                onSelectTrack = onSelectTrack,
                onDownloadTracks = onDownloadTracks,
                onOpenTrackOptions = onOpenTrackOptions,
                onOpenCollection = onOpenCollection,
                isSignedIn = uiState.isSignedIn,
                accountProfile = uiState.accountProfile,
                onOpenAccount = { navController.navigateTopLevel(TopLevelDestination.SETTINGS) },
            )
        }

        composable<LibraryRouteDest> {
            LibraryRoute(
                windowLayout = windowLayout,
                playback = uiState.playback,
                onSelectTrack = onSelectTrack,
                onShuffleTracks = onShuffleTracks,
                onDownloadTracks = onDownloadTracks,
                onCancelDownload = onCancelDownload,
                onOpenTrackOptions = onOpenTrackOptions,
                onRequestScan = onRequestScan,
                onOpenFolders = onOpenFolders,
                onCreatePlaylist = onCreatePlaylist,
                onImportM3u = onImportM3u,
                onOpenPlaylist = onOpenPlaylist,
                isSignedIn = uiState.isSignedIn,
                accountProfile = uiState.accountProfile,
                onOpenAccount = { navController.navigateTopLevel(TopLevelDestination.SETTINGS) },
            )
        }

        composable<SettingsRouteDest> {
            SettingsRoute(
                windowLayout = windowLayout,
                onOpenAbout = { navController.navigate(AboutRouteDest) },
                onOpenFolders = onOpenFolders,
                onRequestScan = onRequestScan,
                onOpenAudioFx = onOpenAudioFx,
                onOpenSleepTimer = onOpenSleepTimer,
                onOpenStorage = onOpenStorage,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onImportM3u = onImportM3u,
                onOpenSignIn = { navController.navigate(AccountSignInRouteDest) },
                onSignOutPurge = onSignOutPurge,
                syncStateFlow = syncStateFlow,
                onSyncNow = onSyncNow,
                onOpenTastePicker = onOpenTastePicker,
                onOpenLinkDesktop = onOpenLinkDesktop,
            )
        }

        composable<PlaylistDetailRouteDest> { entry ->
            val dest = entry.toRoute<PlaylistDetailRouteDest>()
            val popEntry: () -> Unit = {
                if (navController.currentBackStackEntry?.id == entry.id) {
                    navController.popBackStack()
                }
            }
            BackHandler(onBack = popEntry)
            PlaylistDetailScreen(
                dest = dest,
                windowLayout = windowLayout,
                playback = uiState.playback,
                onBack = popEntry,
                onPlayTracks = onPlayTracksAt,
                onPlayTracksNext = onPlayTracksNext,
                onAddTracksToQueue = onAddTracksToQueue,
                onDownloadTracks = onDownloadTracks,
                onOpenTrackOptions = onOpenTrackOptions,
                onSaveToLibrary = onSaveCollectionToLibrary,
                onExportM3u = onExportPlaylistM3u,
                onRenamePlaylist = onRenamePlaylist,
                onDeletePlaylist = onDeletePlaylist,
            )
        }

        composable<AboutRouteDest> { entry ->
            val popEntry: () -> Unit = {
                if (navController.currentBackStackEntry?.id == entry.id) {
                    navController.popBackStack()
                }
            }
            BackHandler(onBack = popEntry)
            AboutPeakRiffScreen(
                versionName = versionName,
                windowLayout = windowLayout,
                onBack = popEntry,
            )
        }

        composable<AccountSignInRouteDest> { entry ->
            val popEntry: () -> Unit = {
                if (navController.currentBackStackEntry?.id == entry.id) {
                    navController.popBackStack()
                }
            }
            Box(modifier = Modifier.fillMaxSize()) {
                PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())
                AccountSignInScreen(
                    onBack = popEntry,
                    onSaveSessionCookie = onSaveSessionCookie,
                )
            }
        }
    }
}

private fun isSubRoute(entry: NavBackStackEntry): Boolean =
    entry.destination.hasRoute<PlaylistDetailRouteDest>() ||
        entry.destination.hasRoute<AboutRouteDest>() ||
        entry.destination.hasRoute<AccountSignInRouteDest>()

private fun AnimatedContentTransitionScope<NavBackStackEntry>.transitionDirection(): Int {
    val from = routeOrder(initialState)
    val to = routeOrder(targetState)
    return if (to >= from) 1 else -1
}

private fun routeOrder(entry: NavBackStackEntry): Int = when {
    entry.destination.hasRoute<HomeRouteDest>() -> 0
    entry.destination.hasRoute<ExploreRouteDest>() -> 1
    entry.destination.hasRoute<LibraryRouteDest>() -> 2
    entry.destination.hasRoute<SettingsRouteDest>() -> 3
    entry.destination.hasRoute<PlaylistDetailRouteDest>() -> 4
    entry.destination.hasRoute<AboutRouteDest>() -> 5
    entry.destination.hasRoute<AccountSignInRouteDest>() -> 6
    else -> 0
}

private fun NavHostController.navigateTopLevel(destination: TopLevelDestination) {
    val route: Any = when (destination) {
        TopLevelDestination.HOME -> HomeRouteDest
        TopLevelDestination.EXPLORE -> ExploreRouteDest
        TopLevelDestination.LIBRARY -> LibraryRouteDest
        TopLevelDestination.SETTINGS -> SettingsRouteDest
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
