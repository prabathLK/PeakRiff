package com.prabath.peakriff.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.AccountSyncState
import com.prabath.peakriff.core.model.RepeatMode
import com.prabath.peakriff.desktop.audio.formatDuration
import com.prabath.peakriff.desktop.data.AppErrorReport
import com.prabath.peakriff.desktop.data.DesktopPlatform
import com.prabath.peakriff.desktop.theme.DesktopPaletteEngine
import com.prabath.peakriff.desktop.theme.LocalAudioEnergyProvider
import com.prabath.peakriff.desktop.theme.PeakRiffAccountAvatar
import com.prabath.peakriff.desktop.theme.PeakRiffAmbientBackdrop
import com.prabath.peakriff.desktop.theme.PeakRiffDesktopTheme
import com.prabath.peakriff.desktop.theme.PeakRiffDynamicPalette
import com.prabath.peakriff.desktop.theme.PeakRiffIcons
import com.prabath.peakriff.desktop.theme.PeakRiffLogoMark
import com.prabath.peakriff.desktop.theme.PeakRiffMotion
import com.prabath.peakriff.desktop.theme.PeakRiffPillIconButton
import com.prabath.peakriff.desktop.theme.PeakRiffPillSlider
import com.prabath.peakriff.desktop.theme.PeakRiffSatinCardBackdrop
import com.prabath.peakriff.desktop.theme.PeakRiffTheme
import com.prabath.peakriff.desktop.theme.PeakRiffTouchGlowHost
import com.prabath.peakriff.desktop.theme.TabularNumberStyle
import com.prabath.peakriff.desktop.theme.TrackArtwork
import com.prabath.peakriff.desktop.theme.shouldUseDarkTheme

private sealed interface DesktopViewRoute {
    data class Tab(val tab: DesktopTab) : DesktopViewRoute
    data class Playlist(val target: PlaylistViewTarget) : DesktopViewRoute
    data object About : DesktopViewRoute
}

@Composable
fun PeakRiffDesktopApp(
    state: DesktopAppState,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onCloseApp: () -> Unit = {},
) {
    val prefs by state.preferences.collectAsState()
    val playback by state.playback.collectAsState()
    val isSignedIn by state.isSignedIn.collectAsState()
    val accountProfile by state.accountProfile.collectAsState()
    val isSignInOpen by state.isSignInDialogOpen.collectAsState()
    val errorBanner by state.latestErrorBanner.collectAsState()
    val inspectedError by state.inspectedError.collectAsState()
    val isErrorLogOpen by state.isErrorLogOpen.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state) {
        state.messages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }
    val isDark = shouldUseDarkTheme(prefs.themeMode)
    val activeTrack = playback.currentTrack

    val paletteCache = remember { DesktopPaletteEngine.sharedCache }
    var dynamicPalette by remember(activeTrack?.id, activeTrack?.artworkUri, isDark, prefs.dynamicGradients) {
        val initial = when {
            !prefs.dynamicGradients -> DesktopPaletteEngine.neutralPalette(isDark)
            activeTrack == null -> DesktopPaletteEngine.defaultPalette(isDark)
            else -> {
                val key = "${activeTrack.id}_${activeTrack.artworkUri.orEmpty()}_$isDark"
                synchronized(paletteCache) { paletteCache[key] } ?: DesktopPaletteEngine.defaultPalette(isDark)
            }
        }
        mutableStateOf(initial)
    }

    LaunchedEffect(activeTrack?.id, activeTrack?.artworkUri, isDark, prefs.dynamicGradients) {
        if (!prefs.dynamicGradients) {
            dynamicPalette = DesktopPaletteEngine.neutralPalette(isDark)
            return@LaunchedEffect
        }
        if (activeTrack == null) {
            dynamicPalette = DesktopPaletteEngine.defaultPalette(isDark)
            return@LaunchedEffect
        }
        val key = "${activeTrack.id}_${activeTrack.artworkUri.orEmpty()}_$isDark"
        synchronized(paletteCache) { paletteCache[key] }?.let { dynamicPalette = it; return@LaunchedEffect }
        val extracted = DesktopPaletteEngine.extractFromUrl(
            okHttpClient = state.imageOkHttpClient,
            url = activeTrack.artworkUri,
            fallbackPrimary = Color(activeTrack.primarySeed),
            fallbackSecondary = Color(activeTrack.secondarySeed),
            fallbackTertiary = Color(activeTrack.tertiarySeed),
            isDark = isDark,
        )
        synchronized(paletteCache) {
            if (paletteCache.size >= 48) {
                paletteCache.remove(paletteCache.keys.first())
            }
            paletteCache[key] = extracted
        }
        dynamicPalette = extracted
    }

    val energyProvider = remember(state) { { state.audioPlayer.sampleAudioEnergy() } }

    PeakRiffDesktopTheme(themeMode = prefs.themeMode, dynamicPalette = dynamicPalette) {
        val rootColors = PeakRiffTheme.colors
        val rootPalette = PeakRiffTheme.palette
        CompositionLocalProvider(LocalAudioEnergyProvider provides energyProvider) {
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = prefs.onboardingCompleted,
                    transitionSpec = {
                        (fadeIn(tween(340, easing = PeakRiffMotion.PageSlideEasing)) + scaleIn(PeakRiffMotion.fluidSpring(), initialScale = 0.97f))
                            .togetherWith(fadeOut(tween(200)))
                    },
                    label = "desktop_onboarding_gate",
                    modifier = Modifier.fillMaxSize(),
                ) { completed ->
                    if (!completed) {
                        DesktopOnboardingScreen(
                            initialQuality = prefs.audioQuality,
                            isSignedIn = isSignedIn,
                            accountProfile = accountProfile,
                            onOpenSignIn = state::openSignInDialog,
                            onOpenMobileSite = { state.openExternalUrl(DesktopPlatform.MOBILE_SITE_URL) },
                            onComplete = state::completeOnboarding,
                        )
                    } else {
                        DesktopMainShell(
                            state = state,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = onToggleFullscreen,
                            onCloseApp = onCloseApp,
                        )
                    }
                }

                if (isSignInOpen) {
                    DesktopSignInDialog(state = state, onDismiss = state::closeSignInDialog)
                }

                // Dismissible Sanitized Error Banner sits ABOVE standard dialogs so Details / Copy / Dismiss are ALWAYS clickable
                androidx.compose.animation.AnimatedVisibility(
                    visible = errorBanner != null && inspectedError == null,
                    enter = fadeIn(tween(220)) + slideInVertically(PeakRiffMotion.bouncySpring()) { -it },
                    exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp, start = 24.dp, end = 24.dp),
                ) {
                    errorBanner?.let { err ->
                        ErrorNotificationPill(
                            report = err,
                            onInspect = { state.inspectError(err) },
                            onCopy = {
                                if (DesktopPlatform.copyToClipboard(err.toCopyableText())) {
                                    state.showToast("Error report copied")
                                }
                            },
                            onDismiss = state::dismissErrorBanner,
                        )
                    }
                }

                // Error inspection dialogs sit at the very top layer
                inspectedError?.let { report ->
                    DesktopErrorDetailsDialog(
                        report = report,
                        onCopy = {
                            if (DesktopPlatform.copyToClipboard(report.toCopyableText())) {
                                state.showToast("Error report copied to clipboard")
                            }
                        },
                        onDismiss = state::closeInspectedError,
                    )
                }
                if (isErrorLogOpen) {
                    DesktopErrorLogDialog(state = state, onDismiss = state::closeErrorLog)
                }

                // Non-overlapping Top-Right Toast Pill stays visible above all layers
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 18.dp, end = 24.dp),
                ) { data ->
                    Surface(
                        shape = CircleShape,
                        color = rootColors.floatingBar.copy(alpha = if (rootColors.isDark) 0.96f else 0.98f),
                        border = if (!rootColors.isDark) BorderStroke(0.5.dp, rootColors.outlineSubtle) else BorderStroke(0.8.dp, rootPalette.accent.copy(alpha = 0.28f)),
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp,
                    ) {
                        Text(
                            text = data.visuals.message,
                            style = MaterialTheme.typography.labelLarge,
                            color = rootColors.textPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopMainShell(
    state: DesktopAppState,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onCloseApp: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val selectedTab by state.selectedTab.collectAsState()
    val playlistTarget by state.activePlaylistView.collectAsState()
    val showAbout by state.showAbout.collectAsState()
    val playback by state.playback.collectAsState()
    val isPlayerExpanded by state.isPlayerExpanded.collectAsState()
    val insights by state.insights.collectAsState()
    val prefs by state.preferences.collectAsState()
    val isSignedIn by state.isSignedIn.collectAsState()
    val accountProfile by state.accountProfile.collectAsState()
    val syncState by state.syncState.collectAsState()
    val isQueueOpen by state.isQueueOpen.collectAsState()
    val isLyricsOpen by state.isLyricsOpen.collectAsState()
    val isAudioFxOpen by state.isAudioFxOpen.collectAsState()
    val isSleepTimerOpen by state.isSleepTimerOpen.collectAsState()
    val isTasteOpen by state.isTastePickerOpen.collectAsState()
    val optionsTrack by state.optionsTrack.collectAsState()
    val addToPlTrack by state.addToPlaylistTrack.collectAsState()
    val showCreatePl by state.showCreatePlaylist.collectAsState()
    val renamingPl by state.renamingPlaylist.collectAsState()
    val pendingDownload by state.pendingDownload.collectAsState()
    val playlists by state.playlists.collectAsState()

    val hasCurrentTrack = playback.currentTrack != null
    val playerVisible = isPlayerExpanded && hasCurrentTrack
    val playerExpand = remember { Animatable(if (playerVisible) 1f else 0f) }
    val sheetActive by remember { derivedStateOf { playerVisible || playerExpand.value > 0.01f } }

    LaunchedEffect(playerVisible, hasCurrentTrack) {
        try {
            if (!hasCurrentTrack) {
                playerExpand.snapTo(0f)
            } else if (playerVisible) {
                playerExpand.animateTo(1f, PeakRiffMotion.fluidSpring())
            } else {
                playerExpand.animateTo(0f, PeakRiffMotion.snappySpring())
                playerExpand.snapTo(0f)
            }
        } finally {
            if (!playerVisible) {
                playerExpand.snapTo(0f)
            }
        }
    }

    val currentRoute: DesktopViewRoute = when {
        playlistTarget != null -> DesktopViewRoute.Playlist(playlistTarget!!)
        showAbout -> DesktopViewRoute.About
        else -> DesktopViewRoute.Tab(selectedTab)
    }
    val bottomOverlayDp = if (hasCurrentTrack) 96 else 12

    PeakRiffTouchGlowHost(modifier = Modifier.fillMaxSize()) {
        PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())

        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = playerExpand.value.coerceIn(0f, 1f)
                    if (p > 0.001f) {
                        val s = 1f - p * 0.04f
                        scaleX = s
                        scaleY = s
                        translationY = -p * 12.dp.toPx()
                    }
                },
        ) {
            // Left Floating Pill Navigation Rail
            DesktopNavigationRail(
                selectedTab = selectedTab,
                lifetimePlays = insights.lifetimePlays,
                isSignedIn = isSignedIn,
                accountProfile = accountProfile,
                syncState = syncState,
                isFullscreen = isFullscreen,
                onSelect = state::selectTab,
                onOpenAccount = {
                    if (isSignedIn) state.selectTab(DesktopTab.SETTINGS) else state.openSignInDialog()
                },
                onToggleFullscreen = onToggleFullscreen,
                onCloseApp = onCloseApp,
                onOpenInsights = {
                    state.selectTab(DesktopTab.LIBRARY)
                    state.selectLibraryTab(DesktopLibraryTab.INSIGHTS)
                },
            )

            // Main Content + Bottom Floating Player Bar
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = {
                        val targetSub = targetState !is DesktopViewRoute.Tab
                        val initSub = initialState !is DesktopViewRoute.Tab
                        when {
                            targetSub -> {
                                (slideInHorizontally(PeakRiffMotion.fluidSpring()) { it } + fadeIn(tween(220)))
                                    .togetherWith(
                                        slideOutHorizontally(PeakRiffMotion.fluidSpring()) { -(it * 0.22f).toInt() } +
                                            fadeOut(tween(200), targetAlpha = 0.55f) +
                                            scaleOut(tween(240), targetScale = 0.975f),
                                    )
                            }
                            initSub -> {
                                (slideInHorizontally(PeakRiffMotion.fluidSpring()) { -(it * 0.22f).toInt() } +
                                    fadeIn(tween(220), initialAlpha = 0.55f) +
                                    scaleIn(PeakRiffMotion.fluidSpring(), initialScale = 0.975f))
                                    .togetherWith(
                                        slideOutHorizontally(PeakRiffMotion.snappySpring()) { it },
                                    )
                            }
                            else -> {
                                val from = (initialState as DesktopViewRoute.Tab).tab.ordinal
                                val to = (targetState as DesktopViewRoute.Tab).tab.ordinal
                                val dir = if (to >= from) 1 else -1
                                (slideInHorizontally(PeakRiffMotion.fluidSpring()) { (it * 0.08f).toInt() * dir } +
                                    fadeIn(tween(200)) +
                                    scaleIn(PeakRiffMotion.fluidSpring(), initialScale = 0.985f))
                                    .togetherWith(
                                        slideOutHorizontally(tween(210, easing = PeakRiffMotion.PageSlideEasing)) { -(it * 0.08f).toInt() * dir } +
                                            fadeOut(tween(150)),
                                    )
                            }
                        }
                    },
                    label = "desktop_main_route",
                    modifier = Modifier.fillMaxSize(),
                ) { route ->
                    when (route) {
                        is DesktopViewRoute.Tab -> when (route.tab) {
                            DesktopTab.HOME -> DesktopHomeScreen(
                                state = state,
                                bottomPaddingDp = bottomOverlayDp,
                                isFullscreen = isFullscreen,
                                onToggleFullscreen = onToggleFullscreen,
                            )
                            DesktopTab.EXPLORE -> DesktopExploreScreen(state, bottomOverlayDp)
                            DesktopTab.LIBRARY -> DesktopLibraryScreen(state, bottomOverlayDp)
                            DesktopTab.SETTINGS -> DesktopSettingsScreen(state, bottomOverlayDp)
                        }
                        is DesktopViewRoute.Playlist -> DesktopPlaylistDetailScreen(route.target, state, bottomOverlayDp)
                        DesktopViewRoute.About -> DesktopAboutScreen(
                            onBack = state::closeAbout,
                            onOpenMobileSite = { state.openExternalUrl(DesktopPlatform.MOBILE_SITE_URL) },
                            bottomPaddingDp = bottomOverlayDp,
                        )
                    }
                }

                // Bottom Floating Pill Player Bar
                androidx.compose.animation.AnimatedVisibility(
                    visible = hasCurrentTrack,
                    enter = fadeIn(tween(200)) + slideInVertically(tween(260, easing = PeakRiffMotion.PageSlideEasing)) { it / 2 },
                    exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 24.dp, bottom = 14.dp)
                        .graphicsLayer {
                            val p = playerExpand.value.coerceIn(0f, 1f)
                            if (p > 0.001f) alpha = (1f - p * 2.5f).coerceIn(0f, 1f)
                        },
                ) {
                    DesktopBottomPlayerBar(state = state)
                }
            }
        }

        // Scrim + Full-Screen Now Playing Overlay
        if (sheetActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = playerExpand.value.coerceIn(0f, 1f) * 0.65f }
                    .background(Color.Black),
            )
            DesktopNowPlayingOverlay(
                state = state,
                expandProgress = { playerExpand.value },
                isExpanded = playerVisible,
                isFullscreen = isFullscreen,
                onToggleFullscreen = onToggleFullscreen,
            )
        }

        // Single Live Side Download Indicator (KB / MB) — positioned cleanly above bottom controls
        DesktopSideDownloadIndicator(
            downloadsFlow = state.downloads,
            onCancel = state.downloadManager::cancel,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = if (playerVisible) 80.dp else (bottomOverlayDp + 14).dp),
        )

        // In-window Dialog Overlays (sit cleanly below root ErrorNotificationPill & SnackbarHost)
        if (isQueueOpen) DesktopQueueDialog(state, state::closeQueue)
        if (isLyricsOpen) DesktopLyricsDialog(state, state::closeLyricsDialog)
        if (isAudioFxOpen) DesktopAudioFxDialog(state, state::closeAudioFx)
        if (isSleepTimerOpen) DesktopSleepTimerDialog(state, state::closeSleepTimer)
        if (isTasteOpen) DesktopTastePickerDialog(prefs.preferredGenres, state::closeTastePicker, state::updatePreferredGenres)
        optionsTrack?.let { t -> DesktopTrackOptionsDialog(t, state, state::closeTrackOptions) }
        if (addToPlTrack != null && !showCreatePl) {
            DesktopAddToPlaylistDialog(playlists, state::closeAddToPlaylist, state::addPendingTrackToPlaylist, state::openCreatePlaylist)
        }
        if (showCreatePl) DesktopPlaylistNameDialog("New Playlist", "", "Create", state::closeCreatePlaylist, state::createPlaylist)
        renamingPl?.let { pl -> DesktopPlaylistNameDialog("Rename Playlist", pl.name, "Save", state::cancelRenamingPlaylist, state::confirmRenamePlaylist) }
        pendingDownload?.let { req -> DesktopDownloadQualityDialog(req, prefs.audioQuality, state::cancelPendingDownload, state::confirmPendingDownload) }
    }
}

@Composable
private fun ErrorNotificationPill(
    report: AppErrorReport,
    onInspect: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val errColor = Color(0xFFFF5C72)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.floatingBar,
        border = BorderStroke(1.dp, errColor.copy(alpha = 0.65f)),
        tonalElevation = 0.dp,
        modifier = Modifier.widthIn(min = 280.dp, max = 580.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(role = Role.Button, onClick = onInspect)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(PeakRiffIcons.Error, null, tint = errColor, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(report.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(report.summary, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = "Details",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = errColor,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(errColor.copy(alpha = 0.14f))
                    .clickable(role = Role.Button, onClick = onInspect)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
            PeakRiffPillIconButton(PeakRiffIcons.Copy, "Copy error", onCopy, size = 28.dp, iconSize = 15.dp, containerColor = colors.pillSurface, borderColor = null)
            PeakRiffPillIconButton(PeakRiffIcons.Close, "Dismiss", onDismiss, size = 28.dp, iconSize = 15.dp, containerColor = Color.Transparent, borderColor = null)
        }
    }
}

@Composable
private fun DesktopNavigationRail(
    selectedTab: DesktopTab,
    lifetimePlays: Int,
    isSignedIn: Boolean,
    accountProfile: AccountProfile?,
    syncState: AccountSyncState,
    isFullscreen: Boolean,
    onSelect: (DesktopTab) -> Unit,
    onOpenAccount: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onCloseApp: () -> Unit,
    onOpenInsights: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val railBg = if (colors.isDark) lerp(Color(0xFF0A0B10), palette.primaryGlow, if (palette.isDynamic) 0.22f else 0f) else colors.floatingBar

    Surface(
        modifier = Modifier
            .width(232.dp)
            .fillMaxHeight()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = railBg,
        border = if (!colors.isDark) BorderStroke(0.5.dp, colors.outlineSubtle) else null,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PeakRiffLogoMark(size = 32.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PeakRiff",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                    )
                    Text(
                        text = "Desktop",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PeakRiffPillIconButton(
                        icon = if (isFullscreen) PeakRiffIcons.FullscreenExit else PeakRiffIcons.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen (F11)",
                        onClick = onToggleFullscreen,
                        size = 26.dp,
                        iconSize = 15.dp,
                        containerColor = Color.Transparent,
                        contentColor = if (isFullscreen) palette.accent else colors.textSecondary,
                        borderColor = null,
                    )
                    if (isFullscreen) {
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Close,
                            contentDescription = "Close PeakRiff",
                            onClick = onCloseApp,
                            size = 26.dp,
                            iconSize = 15.dp,
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.error,
                            borderColor = null,
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            DesktopTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val icon = when (tab) {
                    DesktopTab.HOME -> if (selected) PeakRiffIcons.HomeFilled else PeakRiffIcons.HomeOutlined
                    DesktopTab.EXPLORE -> if (selected) PeakRiffIcons.ExploreFilled else PeakRiffIcons.ExploreOutlined
                    DesktopTab.LIBRARY -> if (selected) PeakRiffIcons.LibraryFilled else PeakRiffIcons.LibraryOutlined
                    DesktopTab.SETTINGS -> if (selected) PeakRiffIcons.SettingsFilled else PeakRiffIcons.SettingsOutlined
                }
                val tabInteraction = remember { MutableInteractionSource() }
                val tabPressed by tabInteraction.collectIsPressedAsState()
                val tabHovered by tabInteraction.collectIsHoveredAsState()
                val tabScale = animateFloatAsState(
                    targetValue = when {
                        tabPressed -> 0.94f
                        tabHovered -> 1.025f
                        else -> 1f
                    },
                    animationSpec = PeakRiffMotion.bouncySpring(),
                    label = "nav_s",
                )
                val tabBg by animateColorAsState(
                    targetValue = when {
                        selected -> palette.pillTint
                        tabHovered -> colors.cardElevated.copy(alpha = 0.72f)
                        else -> Color.Transparent
                    },
                    animationSpec = tween(160),
                    label = "nav_bg",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(interactionSource = tabInteraction, indication = null, role = Role.Tab) { onSelect(tab) }
                        .graphicsLayer { scaleX = tabScale.value; scaleY = tabScale.value }
                        .clip(CircleShape)
                        .background(tabBg)
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(icon, null, tint = if (selected) palette.accent else colors.textSecondary, modifier = Modifier.size(20.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            if (lifetimePlays > 0) {
                RailFooterCard(onClick = onOpenInsights) {
                    Icon(PeakRiffIcons.Insights, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("$lifetimePlays local plays", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("View stats", style = MaterialTheme.typography.labelSmall, color = colors.textMuted, maxLines = 1)
                    }
                }
            }

            // Account / Sync card
            RailFooterCard(
                borderColor = if (isSignedIn) palette.accent.copy(alpha = 0.42f) else colors.outlineSubtle,
                onClick = onOpenAccount,
            ) {
                if (isSignedIn) {
                    PeakRiffAccountAvatar(profile = accountProfile, size = 30.dp, showOnlineDot = true)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = accountProfile?.displayName?.ifBlank { "Signed in" } ?: "Signed in",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                syncState.isSyncing -> "Syncing…"
                                syncState.hasError -> "Sync issue"
                                else -> "Account synced"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (syncState.hasError) Color(0xFFFF5C72) else colors.textMuted,
                            maxLines = 1,
                        )
                    }
                } else {
                    Icon(PeakRiffIcons.Account, null, tint = palette.accent, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sign in", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary, maxLines = 1)
                        Text("Sync with mobile", style = MaterialTheme.typography.labelSmall, color = colors.textMuted, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun RailFooterCard(
    borderColor: Color = PeakRiffTheme.colors.outlineSubtle,
    onClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 0.95f
            hovered -> 1.02f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.bouncySpring(),
        label = "rf_s",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
            shape = RoundedCornerShape(16.dp),
            color = colors.cardElevated.copy(alpha = if (hovered) 0.92f else 0.72f),
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun DesktopBottomPlayerBar(state: DesktopAppState) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val playback by state.playback.collectAsState()
    val track = playback.currentTrack ?: return
    val streamInfo by state.activeStreamInfo.collectAsState()
    val volume by state.volume.collectAsState()
    val isMuted by state.isMuted.collectAsState()
    val fx by state.audioFx.collectAsState()
    val sleep by state.sleepTimer.collectAsState()

    val barInteraction = remember { MutableInteractionSource() }
    val barHovered by barInteraction.collectIsHoveredAsState()
    val barPressed by barInteraction.collectIsPressedAsState()
    val barScale = animateFloatAsState(
        targetValue = when {
            barPressed -> 0.992f
            barHovered -> 1.004f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.gentleBounceSpring(),
        label = "bar_s",
    )

    val baseSurface = if (colors.isDark) lerp(Color(0xFF0C0E14), palette.primaryGlow, if (palette.isDynamic) 0.56f else 0f) else colors.floatingBar
    val endSurface = if (colors.isDark) lerp(Color(0xFF0A0C12), palette.secondaryGlow, if (palette.isDynamic) 0.42f else 0f) else colors.floatingBar
    val borderAlpha = if (barHovered) 0.72f else 0.48f
    val borderBrush = remember(palette.isDynamic, palette.accent, palette.secondaryAccent, colors.outline, borderAlpha) {
        if (palette.isDynamic) Brush.horizontalGradient(listOf(palette.accent.copy(alpha = borderAlpha), palette.secondaryAccent.copy(alpha = borderAlpha * 0.8f)))
        else Brush.horizontalGradient(listOf(colors.outline, colors.outline))
    }
    val playCorner by animateDpAsState(if (playback.isPlaying) 13.dp else 22.dp, PeakRiffMotion.bouncySpring(), label = "bar_pc")
    val playBrush = remember(palette.accent, palette.secondaryAccent) { Brush.linearGradient(listOf(palette.accent, palette.secondaryAccent)) }
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playHovered by playInteraction.collectIsHoveredAsState()
    val playScale = animateFloatAsState(
        targetValue = when {
            playPressed -> 0.86f
            playHovered -> 1.09f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.bouncySpring(),
        label = "bar_ps",
    )

    val matchedInfo = streamInfo?.takeIf { it.trackId == track.id }
    val subLine = remember(track.artist, matchedInfo?.codecLabel, matchedInfo?.bitrateKbps) {
        val c = matchedInfo?.codecLabel?.takeIf { it.isNotBlank() }
        val b = matchedInfo?.bitrateKbps?.takeIf { it > 0 }
        if (c != null && b != null) "${track.artist} · $c $b" else track.artist
    }

    // Un-scaled outer hit target; visual Surface scales subtly inside without shifting click bounds
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .clip(RoundedCornerShape(24.dp))
            .clickable(interactionSource = barInteraction, indication = null, role = Role.Button, onClick = state::expandPlayer),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = barScale.value; scaleY = barScale.value },
            shape = RoundedCornerShape(24.dp),
            color = baseSurface,
            border = BorderStroke(1.dp, borderBrush),
            tonalElevation = 0.dp,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wideBar = maxWidth >= 820.dp
            PeakRiffSatinCardBackdrop(
                start = baseSurface,
                end = endSurface,
                glow = if (palette.isDynamic) palette.accent.copy(alpha = if (barHovered) 0.24f else 0.18f) else Color.Transparent,
                isDark = colors.isDark,
                modifier = Modifier.fillMaxSize(),
            )

            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Left: Track Info
                Row(
                    modifier = Modifier
                        .weight(if (wideBar) 0.29f else 0.34f)
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TrackArtwork(
                        artworkUri = track.artworkUri,
                        primarySeed = track.primarySeed,
                        secondarySeed = track.secondarySeed,
                        tertiarySeed = track.tertiarySeed,
                        contentDescription = track.title,
                        modifier = Modifier.size(50.dp),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subLine, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    PeakRiffPillIconButton(
                        icon = if (track.isFavorite) PeakRiffIcons.Favorite else PeakRiffIcons.FavoriteBorder,
                        contentDescription = "Favorite",
                        onClick = { state.toggleFavorite(track) },
                        size = 32.dp,
                        iconSize = 17.dp,
                        containerColor = Color.Transparent,
                        contentColor = if (track.isFavorite) palette.accent else colors.textSecondary,
                        borderColor = null,
                    )
                }

                // Center: Transport + Isolated Scrub bar (prevents 5Hz recomposition of the whole player bar!)
                Column(
                    modifier = Modifier.weight(if (wideBar) 0.41f else 0.42f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Shuffle,
                            contentDescription = "Shuffle",
                            onClick = state.audioPlayer::toggleShuffle,
                            size = 30.dp,
                            iconSize = 16.dp,
                            containerColor = Color.Transparent,
                            contentColor = if (playback.shuffleEnabled) palette.accent else colors.textMuted,
                            borderColor = null,
                        )
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.SkipPrevious,
                            contentDescription = "Previous",
                            onClick = state.audioPlayer::skipPrevious,
                            size = 34.dp,
                            iconSize = 20.dp,
                            containerColor = Color.Transparent,
                            borderColor = null,
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable(interactionSource = playInteraction, indication = null, role = Role.Button) { state.audioPlayer.togglePlayPause() }
                                .graphicsLayer { scaleX = playScale.value; scaleY = playScale.value }
                                .clip(RoundedCornerShape(playCorner))
                                .background(playBrush),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (playback.isBuffering) {
                                CircularProgressIndicator(color = palette.onAccent, strokeWidth = 2.2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(
                                    imageVector = if (playback.isPlaying) PeakRiffIcons.Pause else PeakRiffIcons.Play,
                                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.SkipNext,
                            contentDescription = "Next",
                            onClick = state.audioPlayer::skipNext,
                            size = 34.dp,
                            iconSize = 20.dp,
                            containerColor = Color.Transparent,
                            borderColor = null,
                        )
                        PeakRiffPillIconButton(
                            icon = if (playback.repeatMode == RepeatMode.ONE) PeakRiffIcons.RepeatOne else PeakRiffIcons.Repeat,
                            contentDescription = "Repeat",
                            onClick = state.audioPlayer::cycleRepeatMode,
                            size = 30.dp,
                            iconSize = 16.dp,
                            containerColor = Color.Transparent,
                            contentColor = if (playback.repeatMode != RepeatMode.OFF) palette.accent else colors.textMuted,
                            borderColor = null,
                        )
                    }

                    BottomBarSeekRow(
                        trackId = track.id,
                        durationMs = track.durationMs,
                        positionFlow = state.playbackPositionMs,
                        onSeekFraction = state.audioPlayer::seekToFraction,
                    )
                }

                // Right: Lyrics, Queue, FX, Sleep, Volume, Expand (adapts cleanly to compact laptop widths)
                Row(
                    modifier = Modifier.weight(if (wideBar) 0.30f else 0.24f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.End),
                ) {
                    if (wideBar) {
                        PeakRiffPillIconButton(PeakRiffIcons.Lyrics, "Lyrics", state::openLyricsDialog, size = 32.dp, iconSize = 17.dp, containerColor = Color.Transparent, borderColor = null)
                    }
                    PeakRiffPillIconButton(PeakRiffIcons.Queue, "Queue", state::openQueue, size = 32.dp, iconSize = 17.dp, containerColor = Color.Transparent, borderColor = null)
                    if (wideBar) {
                        PeakRiffPillIconButton(
                            PeakRiffIcons.Equalizer,
                            "Audio FX",
                            state::openAudioFx,
                            size = 32.dp,
                            iconSize = 17.dp,
                            containerColor = Color.Transparent,
                            contentColor = if (fx.enabled) palette.accent else colors.textPrimary,
                            borderColor = null,
                        )
                        PeakRiffPillIconButton(
                            PeakRiffIcons.SleepTimer,
                            "Sleep timer",
                            state::openSleepTimer,
                            size = 32.dp,
                            iconSize = 17.dp,
                            containerColor = Color.Transparent,
                            contentColor = if (sleep.isActive) palette.accent else colors.textPrimary,
                            borderColor = null,
                        )
                    }
                    PeakRiffPillIconButton(
                        if (isMuted || volume <= 0.01f) PeakRiffIcons.VolumeOff else PeakRiffIcons.VolumeUp,
                        "Mute",
                        state.audioPlayer::toggleMute,
                        size = 32.dp,
                        iconSize = 17.dp,
                        containerColor = Color.Transparent,
                        borderColor = null,
                    )
                    PeakRiffPillSlider(
                        value = if (isMuted) 0f else volume,
                        onValueChange = state.audioPlayer::setVolume,
                        touchHeight = 22.dp,
                        restTrackHeight = 4.dp,
                        activeTrackHeight = 7.dp,
                        modifier = Modifier.width(if (wideBar) 74.dp else 62.dp),
                    )
                    PeakRiffPillIconButton(PeakRiffIcons.Expand, "Expand player", state::expandPlayer, size = 32.dp, iconSize = 16.dp, containerColor = colors.pillSurface, borderColor = null)
                }
            }
            }
        }
    }
}

@Composable
private fun BottomBarSeekRow(
    trackId: String,
    durationMs: Long,
    positionFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    onSeekFraction: (Float) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val livePos by positionFlow.collectAsState()
    val dur = durationMs.coerceAtLeast(1L)
    var scrubbing by remember(trackId) { mutableStateOf(false) }
    var scrubVal by remember(trackId) { mutableFloatStateOf(0f) }
    val frac = if (scrubbing) scrubVal else (livePos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth().height(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(formatDuration(if (scrubbing) (scrubVal * dur).toLong() else livePos), style = TabularNumberStyle, color = colors.textMuted)
        PeakRiffPillSlider(
            value = frac,
            onValueChange = { scrubbing = true; scrubVal = it },
            onValueChangeFinished = { onSeekFraction(scrubVal); scrubbing = false },
            touchHeight = 18.dp,
            restTrackHeight = 4.dp,
            activeTrackHeight = 7.dp,
            modifier = Modifier.weight(1f),
        )
        Text(formatDuration(durationMs), style = TabularNumberStyle, color = colors.textMuted)
    }
}
