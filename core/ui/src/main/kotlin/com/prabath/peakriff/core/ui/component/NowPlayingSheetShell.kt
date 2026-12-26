package com.prabath.peakriff.core.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabath.peakriff.core.common.formatDuration
import com.prabath.peakriff.core.designsystem.component.PeakRiffArtworkAura
import com.prabath.peakriff.core.designsystem.component.PeakRiffBadgePill
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillSlider
import com.prabath.peakriff.core.designsystem.component.PeakRiffPulseBars
import com.prabath.peakriff.core.designsystem.component.horizontalFadeEdge
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.LocalPerformanceClass
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffNowPlayingBackdrop
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.model.LyricsDocument
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.RepeatMode
import com.prabath.peakriff.core.model.SleepTimerState
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.ui.R
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SheetCornerShapes = List(15) {
    RoundedCornerShape(topStart = (it * 2).dp, topEnd = (it * 2).dp)
}

enum class NowPlayingQuickAction {
    LYRICS,
    QUEUE,
    PLAYLIST,
    AUDIO_FX,
    SLEEP_TIMER,
    DOWNLOAD,
}

@Composable
fun NowPlayingSheetShell(
    snapshot: PlaybackSnapshot,
    positionMsFlow: StateFlow<Long>,
    sleepTimerFlow: StateFlow<SleepTimerState>,
    fxEnabled: Boolean,
    downloadsFlow: StateFlow<Map<String, DownloadRecord>>,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onQuickAction: (NowPlayingQuickAction) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    modifier: Modifier = Modifier,
    streamInfo: ActiveStreamInfo? = null,
    lyrics: LyricsDocument? = null,
    isLoadingLyrics: Boolean = false,
    lyricsFontScale: Float = 1.0f,
    onRequestInlineLyrics: () -> Unit = {},
    onRefreshLyrics: () -> Unit = {},
    onSeekMs: (Long) -> Unit = {},
    onOpenStreamInfo: () -> Unit = {},
    isExpanded: Boolean = true,
    isActive: Boolean = true,
    expandProgress: (() -> Float)? = null,
    onCollapseDragDelta: ((Float) -> Unit)? = null,
    onCollapseDragEnd: ((Float) -> Unit)? = null,
) {
    val track = snapshot.currentTrack ?: return
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = rememberPeakRiffHaptics()
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW

    var showInlineLyrics by remember { mutableStateOf(false) }

    LaunchedEffect(isActive) {
        if (!isActive) showInlineLyrics = false
    }

    LaunchedEffect(showInlineLyrics, track.id, isActive) {
        if (isActive && showInlineLyrics && lyrics?.trackId != track.id) {
            onRequestInlineLyrics()
        }
    }

    val dismissOffset = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 104.dp.toPx() }
    val dismissVelocityPx = with(density) { 540.dp.toPx() }
    val latestOnCollapse by rememberUpdatedState(onCollapse)
    val latestExpandProgress by rememberUpdatedState(expandProgress)
    val latestCollapseDragDelta by rememberUpdatedState(onCollapseDragDelta)
    val latestCollapseDragEnd by rememberUpdatedState(onCollapseDragEnd)

    val finishDismissDrag: (Float) -> Unit = remember(dismissThresholdPx, dismissVelocityPx) {
        { velocityY ->
            val externalEnd = latestCollapseDragEnd
            if (externalEnd != null) {
                externalEnd(velocityY)
            } else if (dismissOffset.value >= dismissThresholdPx || velocityY >= dismissVelocityPx) {
                haptics.tap()
                latestOnCollapse()
            } else if (dismissOffset.value > 0f) {
                scope.launch {
                    dismissOffset.animateTo(0f, animationSpec = PeakRiffMotion.expressiveSpring())
                }
            }
        }
    }

    val dragState = rememberDraggableState { delta ->
        val externalDelta = latestCollapseDragDelta
        if (externalDelta != null) {
            externalDelta(delta)
        } else {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                dismissOffset.snapTo((dismissOffset.value + delta).coerceAtLeast(0f))
            }
        }
    }

    val dismissNestedScroll = remember(finishDismissDrag) {
        object : NestedScrollConnection {
            private fun isPulledDown(): Boolean {
                val ext = latestExpandProgress
                return if (ext != null) ext() < 0.9999f else dismissOffset.value > 0f
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f && isPulledDown()) {
                    val externalDelta = latestCollapseDragDelta
                    if (externalDelta != null) {
                        externalDelta(available.y)
                        return Offset(0f, available.y)
                    }
                    val current = dismissOffset.value
                    val next = (current + available.y).coerceAtLeast(0f)
                    val consumedY = next - current
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        dismissOffset.snapTo(next)
                    }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f) {
                    val externalDelta = latestCollapseDragDelta
                    if (externalDelta != null) {
                        externalDelta(available.y)
                    } else {
                        val next = (dismissOffset.value + available.y).coerceAtLeast(0f)
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            dismissOffset.snapTo(next)
                        }
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (isPulledDown()) {
                    finishDismissDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (isPulledDown()) {
                    finishDismissDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    BackHandler(enabled = isExpanded) {
        if (showInlineLyrics) {
            showInlineLyrics = false
        } else {
            latestOnCollapse()
        }
    }

    val matchedStreamInfo = streamInfo?.takeIf { it.trackId == track.id }
    val isDark = PeakRiffTheme.colors.isDark
    val backdropInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isExpanded) {
                    Modifier
                        .nestedScroll(dismissNestedScroll)
                        .draggable(
                            state = dragState,
                            orientation = Orientation.Vertical,
                            onDragStopped = { velocity -> finishDismissDrag(velocity) },
                        )
                        .clickable(
                            interactionSource = backdropInteraction,
                            indication = null,
                            onClick = {},
                        )
                } else {
                    Modifier
                },
            )
            .graphicsLayer {
                val ext = expandProgress
                if (ext != null) {
                    val h = size.height.coerceAtLeast(1f)
                    val p = ext()
                    val pc = p.coerceIn(0f, 1f)
                    if (!isActive && p <= 0.001f) {
                        translationY = h + 64f
                        alpha = 0f
                        clip = false
                    } else {
                        val s = if (isLowPerf) 1f else 0.955f + pc * 0.045f
                        translationY = (1f - p) * h
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0.25f)
                        alpha = (pc * 4.5f).coerceIn(0f, 1f)
                        val cornerIdx = ((1f - pc) * 14f).roundToInt().coerceIn(0, 14)
                        if (cornerIdx > 0) {
                            shape = SheetCornerShapes[cornerIdx]
                            clip = true
                        } else {
                            clip = false
                        }
                    }
                } else {
                    val offset = dismissOffset.value
                    val progress = (offset / (dismissThresholdPx * 3f)).coerceIn(0f, 1f)
                    val s = if (isLowPerf) 1f else 1f - progress * 0.06f
                    translationY = offset
                    scaleX = s
                    scaleY = s
                    val cornerIdx = (progress * 14f).roundToInt().coerceIn(0, 14)
                    if (cornerIdx > 0) {
                        shape = SheetCornerShapes[cornerIdx]
                        clip = true
                    } else {
                        clip = false
                    }
                }
            },
    ) {
        PeakRiffNowPlayingBackdrop(modifier = Modifier.fillMaxSize())

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            val availableWidth = maxWidth
            val availableHeight = maxHeight
            val useTwoPane = (availableWidth >= 600.dp && availableWidth > availableHeight) ||
                (availableWidth >= 840.dp) ||
                (availableHeight < 480.dp && availableWidth >= 480.dp)

            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 8.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.16f),
                        ),
                )
                NowPlayingHeader(
                    track = track,
                    streamInfo = matchedStreamInfo,
                    onCollapse = onCollapse,
                    onOpenStreamInfo = onOpenStreamInfo,
                    onOpenOptions = { onOpenTrackOptions(track) },
                )

                Spacer(modifier = Modifier.height(if (useTwoPane) 12.dp else 14.dp))

                if (useTwoPane) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            val artSize = min(availableWidth * 0.38f, availableHeight - 88.dp)
                                .coerceIn(132.dp, 380.dp)
                            InteractiveArtworkStage(
                                track = track,
                                isPlaying = isActive && snapshot.isPlaying,
                                showInlineLyrics = isActive && showInlineLyrics,
                                lyrics = lyrics?.takeIf { it.trackId == track.id },
                                isLoadingLyrics = isLoadingLyrics,
                                lyricsFontScale = lyricsFontScale,
                                positionMsFlow = positionMsFlow,
                                onToggleInlineLyrics = {
                                    haptics.tap()
                                    showInlineLyrics = !showInlineLyrics
                                },
                                onExpandFullLyrics = { onQuickAction(NowPlayingQuickAction.LYRICS) },
                                onRefreshLyrics = onRefreshLyrics,
                                onSeekMs = onSeekMs,
                                onSwipeNext = onNext,
                                onSwipePrevious = onPrevious,
                                modifier = Modifier.size(artSize),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            NowPlayingControlsColumn(
                                track = track,
                                snapshot = snapshot,
                                isActive = isActive,
                                positionMsFlow = positionMsFlow,
                                sleepTimerFlow = sleepTimerFlow,
                                fxEnabled = fxEnabled,
                                downloadsFlow = downloadsFlow,
                                onTogglePlayPause = onTogglePlayPause,
                                onNext = onNext,
                                onPrevious = onPrevious,
                                onSeek = onSeek,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                                onToggleFavorite = onToggleFavorite,
                                onQuickAction = onQuickAction,
                            )
                        }
                    }
                } else {
                    val artSize = min(availableWidth - 16.dp, availableHeight * 0.43f)
                        .coerceIn(160.dp, 370.dp)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            InteractiveArtworkStage(
                                track = track,
                                isPlaying = isActive && snapshot.isPlaying,
                                showInlineLyrics = isActive && showInlineLyrics,
                                lyrics = lyrics?.takeIf { it.trackId == track.id },
                                isLoadingLyrics = isLoadingLyrics,
                                lyricsFontScale = lyricsFontScale,
                                positionMsFlow = positionMsFlow,
                                onToggleInlineLyrics = {
                                    haptics.tap()
                                    showInlineLyrics = !showInlineLyrics
                                },
                                onExpandFullLyrics = { onQuickAction(NowPlayingQuickAction.LYRICS) },
                                onRefreshLyrics = onRefreshLyrics,
                                onSeekMs = onSeekMs,
                                onSwipeNext = onNext,
                                onSwipePrevious = onPrevious,
                                modifier = Modifier
                                    .size(artSize)
                                    .aspectRatio(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        NowPlayingControlsColumn(
                            track = track,
                            snapshot = snapshot,
                            isActive = isActive,
                            positionMsFlow = positionMsFlow,
                            sleepTimerFlow = sleepTimerFlow,
                            fxEnabled = fxEnabled,
                            downloadsFlow = downloadsFlow,
                            onTogglePlayPause = onTogglePlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeek = onSeek,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleFavorite = onToggleFavorite,
                            onQuickAction = onQuickAction,
                            modifier = Modifier.widthIn(max = 520.dp),
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveArtworkStage(
    track: Track,
    isPlaying: Boolean,
    showInlineLyrics: Boolean,
    lyrics: LyricsDocument?,
    isLoadingLyrics: Boolean,
    lyricsFontScale: Float,
    positionMsFlow: StateFlow<Long>,
    onToggleInlineLyrics: () -> Unit,
    onExpandFullLyrics: () -> Unit,
    onRefreshLyrics: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val swipeX = remember { Animatable(0f) }
    val swipeThreshold = with(density) { 80.dp.toPx() }
    val maxSwipe = with(density) { 120.dp.toPx() }

    PeakRiffArtworkAura(
        isPlaying = isPlaying && !showInlineLyrics,
        modifier = modifier,
    ) {
        AnimatedContent(
            targetState = showInlineLyrics,
            transitionSpec = {
                (fadeIn(tween(240, easing = PeakRiffMotion.EmphasizedDecelerate)) +
                    scaleIn(PeakRiffMotion.expressiveSpring(), initialScale = 0.94f))
                    .togetherWith(
                        fadeOut(tween(170, easing = PeakRiffMotion.EmphasizedAccelerate)) +
                            scaleOut(tween(170), targetScale = 0.95f),
                    )
            },
            modifier = Modifier.fillMaxSize(),
            label = "art_lyrics_toggle",
        ) { showingLyrics ->
            if (!showingLyrics) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = swipeX.value
                            rotationZ = swipeX.value * 0.025f
                        }
                        .draggable(
                            state = rememberDraggableState { delta ->
                                scope.launch {
                                    swipeX.snapTo((swipeX.value + delta * 0.75f).coerceIn(-maxSwipe, maxSwipe))
                                }
                            },
                            orientation = Orientation.Horizontal,
                            onDragStopped = { velocity ->
                                when {
                                    swipeX.value <= -swipeThreshold || velocity <= -480f -> {
                                        haptics.confirm()
                                        onSwipeNext()
                                    }
                                    swipeX.value >= swipeThreshold || velocity >= 480f -> {
                                        haptics.confirm()
                                        onSwipePrevious()
                                    }
                                }
                                scope.launch {
                                    swipeX.animateTo(0f, PeakRiffMotion.expressiveSpring())
                                }
                            },
                        )
                        .clip(PeakRiffShapes.ArtworkLarge)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.player_tap_art_lyrics),
                            onClick = onToggleInlineLyrics,
                        ),
                ) {
                    AnimatedContent(
                        targetState = track,
                        contentKey = { it.id },
                        transitionSpec = {
                            (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.93f))
                                .togetherWith(fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.95f))
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "np_art_track",
                    ) { active ->
                        TrackArtwork(
                            artworkUri = active.artworkUri,
                            contentUri = active.contentUri,
                            primarySeed = active.primarySeed,
                            secondarySeed = active.secondarySeed,
                            tertiarySeed = active.tertiarySeed,
                            contentDescription = stringResource(R.string.player_artwork_description, active.title),
                            modifier = Modifier.fillMaxSize(),
                            shape = PeakRiffShapes.ArtworkLarge,
                            iconSize = 62.dp,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = PeakRiffIcons.Lyrics,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.player_action_lyrics),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                val panelBg = if (colors.isDark) {
                    Color(0xFF0A0B10).copy(alpha = 0.88f)
                } else {
                    Color.White.copy(alpha = 0.90f)
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(PeakRiffShapes.ArtworkLarge)
                        .background(panelBg)
                        .border(1.dp, palette.accent.copy(alpha = 0.38f), PeakRiffShapes.ArtworkLarge)
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = lyrics?.source?.ifBlank { null } ?: stringResource(R.string.lyrics_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp),
                        )
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.OpenInNew,
                            contentDescription = stringResource(R.string.player_expand_lyrics),
                            onClick = onExpandFullLyrics,
                            size = 34.dp,
                            iconSize = 16.dp,
                            containerColor = colors.cardElevated,
                        )
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Close,
                            contentDescription = stringResource(R.string.player_tap_for_artwork),
                            onClick = onToggleInlineLyrics,
                            size = 34.dp,
                            iconSize = 16.dp,
                            containerColor = colors.cardElevated,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            isLoadingLyrics -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        strokeWidth = 2.6.dp,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.lyrics_loading),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                            lyrics == null || lyrics.isEmpty -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(12.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.lyrics_not_found),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                    PeakRiffPillButton(
                                        text = stringResource(R.string.lyrics_retry),
                                        icon = PeakRiffIcons.Refresh,
                                        onClick = onRefreshLyrics,
                                    )
                                }
                            }
                            lyrics.isSynced -> {
                                SmoothSyncedLyrics(
                                    lines = lyrics.syncedLines,
                                    fontScale = lyricsFontScale,
                                    positionMsFlow = positionMsFlow,
                                    onSeekMs = { ms ->
                                        haptics.tap()
                                        onSeekMs(ms)
                                    },
                                    isPlaying = isPlaying,
                                    centered = false,
                                    baseFontSp = 19f,
                                    fadeBackgroundColor = panelBg,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            else -> {
                                val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalFadeEdge(
                                            fadeBackgroundColor = panelBg,
                                            isLowPerf = isLowPerf,
                                            edgeFraction = 0.14f,
                                        )
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 6.dp, vertical = 20.dp),
                                ) {
                                    Text(
                                        text = lyrics.plainText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = (15f * lyricsFontScale).sp,
                                            lineHeight = (23f * lyricsFontScale).sp,
                                        ),
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingHeader(
    track: Track,
    streamInfo: ActiveStreamInfo?,
    onCollapse: () -> Unit,
    onOpenStreamInfo: () -> Unit,
    onOpenOptions: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val badgeText = when {
        !streamInfo?.compactBadge.isNullOrBlank() -> streamInfo.compactBadge.orEmpty()
        track.bitrateKbps > 0 -> stringResource(R.string.player_format_bitrate, track.formatLabel, track.bitrateKbps)
        track.source == TrackSource.OFFLINE_DOWNLOAD -> stringResource(R.string.player_source_offline)
        track.source == TrackSource.ONLINE -> stringResource(R.string.player_source_online)
        else -> track.formatLabel.ifBlank { trackSourceLabel(track.source) }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PeakRiffPillIconButton(
            icon = PeakRiffIcons.ChevronDown,
            contentDescription = stringResource(R.string.player_collapse),
            onClick = onCollapse,
            size = 44.dp,
            containerColor = colors.cardElevated.copy(alpha = if (colors.isDark) 0.78f else 0.88f),
        )

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            PeakRiffBadgePill(
                text = badgeText,
                leadingIcon = PeakRiffIcons.GraphicEq,
                containerColor = colors.cardElevated.copy(alpha = if (colors.isDark) 0.78f else 0.88f),
                contentColor = colors.textPrimary,
                borderColor = palette.accent.copy(alpha = 0.34f),
                onClick = onOpenStreamInfo,
            )
        }

        PeakRiffPillIconButton(
            icon = PeakRiffIcons.MoreVert,
            contentDescription = stringResource(R.string.common_more_options),
            onClick = onOpenOptions,
            size = 44.dp,
            containerColor = colors.cardElevated.copy(alpha = if (colors.isDark) 0.78f else 0.88f),
        )
    }
}

@Composable
private fun NowPlayingScrubSection(
    trackId: String,
    durationMs: Long,
    isActive: Boolean,
    positionMsFlow: StateFlow<Long>,
    onSeek: (Float) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val livePos = if (isActive) positionMsFlow.collectAsStateWithLifecycle().value else 0L
    val liveProgress = if (durationMs > 0L) (livePos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    var isScrubbing by remember(trackId) { mutableStateOf(false) }
    var scrubValue by remember(trackId) { mutableFloatStateOf(liveProgress) }
    val displayedProgress = if (isScrubbing) scrubValue else liveProgress
    val displayedPositionMs = if (isScrubbing) (scrubValue * durationMs).toLong() else livePos
    val seekDescription = stringResource(R.string.player_seek_description)

    Column(modifier = Modifier.fillMaxWidth()) {
        PeakRiffPillSlider(
            value = displayedProgress,
            onValueChange = { value ->
                isScrubbing = true
                scrubValue = value
            },
            onValueChangeFinished = { value ->
                onSeek(value)
                isScrubbing = false
            },
            contentDescription = seekDescription,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(displayedPositionMs),
                style = TabularNumberStyle,
                color = colors.textSecondary,
            )
            Text(
                text = formatDuration(durationMs),
                style = TabularNumberStyle,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun NowPlayingControlsColumn(
    track: Track,
    snapshot: PlaybackSnapshot,
    isActive: Boolean,
    positionMsFlow: StateFlow<Long>,
    sleepTimerFlow: StateFlow<SleepTimerState>,
    fxEnabled: Boolean,
    downloadsFlow: StateFlow<Map<String, DownloadRecord>>,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onQuickAction: (NowPlayingQuickAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    val favPop = remember { Animatable(1f) }
    LaunchedEffect(track.id, track.isFavorite) {
        if (track.isFavorite) {
            favPop.animateTo(1.24f, spring(dampingRatio = 0.45f, stiffness = 620f))
            favPop.animateTo(1f, spring(dampingRatio = 0.70f, stiffness = 420f))
        } else {
            favPop.snapTo(1f)
        }
    }

    val playCorner by animateDpAsState(
        targetValue = if (snapshot.isPlaying) 24.dp else 37.dp,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "np_play_corner",
    )
    val playBrush = remember(palette.accent, palette.secondaryAccent) {
        Brush.linearGradient(listOf(palette.accent, palette.secondaryAccent))
    }
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale = animateFloatAsState(
        targetValue = if (playPressed) 0.90f else 1f,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "np_play_scale",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            PeakRiffPulseBars(
                isPlaying = snapshot.isPlaying,
                accent = palette.accent,
                secondary = palette.secondaryAccent,
                barCount = 9,
                barWidth = 3.dp,
                barSpacing = 3.dp,
                maxHeight = 16.dp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedContent(
                targetState = track.title to if (track.album.isNotBlank()) "${track.artist} · ${track.album}" else track.artist,
                contentKey = { track.id },
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 4 })
                        .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(160)) { -it / 4 })
                },
                modifier = Modifier.weight(1f),
                label = "np_meta",
            ) { (title, sub) ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            PeakRiffPillIconButton(
                icon = if (track.isFavorite) PeakRiffIcons.Favorite else PeakRiffIcons.FavoriteBorder,
                contentDescription = stringResource(R.string.player_favorite),
                onClick = onToggleFavorite,
                size = 46.dp,
                containerColor = if (track.isFavorite) palette.pillTint else colors.cardElevated.copy(alpha = 0.84f),
                contentColor = if (track.isFavorite) palette.accent else colors.textPrimary,
                borderColor = if (track.isFavorite) palette.accent.copy(alpha = 0.55f) else colors.outline,
                modifier = Modifier.graphicsLayer {
                    scaleX = favPop.value
                    scaleY = favPop.value
                },
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        NowPlayingScrubSection(
            trackId = track.id,
            durationMs = track.durationMs,
            isActive = isActive,
            positionMsFlow = positionMsFlow,
            onSeek = onSeek,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            PeakRiffPillIconButton(
                icon = PeakRiffIcons.Shuffle,
                contentDescription = stringResource(R.string.player_shuffle),
                onClick = onToggleShuffle,
                size = 46.dp,
                iconSize = 20.dp,
                containerColor = if (snapshot.shuffleEnabled) palette.pillTint else Color.Transparent,
                contentColor = if (snapshot.shuffleEnabled) palette.accent else colors.textSecondary,
                borderColor = null,
            )

            PeakRiffPillIconButton(
                icon = PeakRiffIcons.SkipPrevious,
                contentDescription = stringResource(R.string.player_previous),
                onClick = onPrevious,
                size = 56.dp,
                iconSize = 28.dp,
                containerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.cardElevated.copy(alpha = 0.86f),
                contentColor = colors.textPrimary,
                borderColor = null,
            )

            val playShape = RoundedCornerShape(playCorner)
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .graphicsLayer {
                        val s = playScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(playShape)
                    .background(playBrush)
                    .border(1.2.dp, Color.White.copy(alpha = 0.28f), playShape)
                    .clickable(
                        interactionSource = playInteraction,
                        indication = ripple(color = palette.onAccent),
                        role = Role.Button,
                        onClickLabel = stringResource(
                            if (snapshot.isPlaying) R.string.player_pause else R.string.player_play,
                        ),
                        onClick = {
                            haptics.confirm()
                            onTogglePlayPause()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (snapshot.isBuffering) {
                    CircularProgressIndicator(
                        color = palette.onAccent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(30.dp),
                    )
                } else {
                    AnimatedContent(
                        targetState = snapshot.isPlaying,
                        transitionSpec = {
                            (scaleIn(tween(180), initialScale = 0.55f) + fadeIn(tween(150)))
                                .togetherWith(scaleOut(tween(140), targetScale = 0.55f) + fadeOut(tween(120)))
                        },
                        label = "np_play_icon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) PeakRiffIcons.Pause else PeakRiffIcons.Play,
                            contentDescription = stringResource(
                                if (playing) R.string.player_pause else R.string.player_play,
                            ),
                            tint = palette.onAccent,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
            }

            PeakRiffPillIconButton(
                icon = PeakRiffIcons.SkipNext,
                contentDescription = stringResource(R.string.player_next),
                onClick = onNext,
                size = 56.dp,
                iconSize = 28.dp,
                containerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.cardElevated.copy(alpha = 0.86f),
                contentColor = colors.textPrimary,
                borderColor = null,
            )

            val repeatActive = snapshot.repeatMode != RepeatMode.OFF
            PeakRiffPillIconButton(
                icon = if (snapshot.repeatMode == RepeatMode.ONE) {
                    PeakRiffIcons.RepeatOne
                } else {
                    PeakRiffIcons.Repeat
                },
                contentDescription = stringResource(R.string.player_repeat),
                onClick = onCycleRepeat,
                size = 46.dp,
                iconSize = 20.dp,
                containerColor = if (repeatActive) palette.pillTint else Color.Transparent,
                contentColor = if (repeatActive) palette.accent else colors.textSecondary,
                borderColor = null,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        val quickActionsScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadeEdge(quickActionsScroll, edgeWidth = 30.dp)
                .horizontalScroll(quickActionsScroll),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickActionPill(
                icon = PeakRiffIcons.Lyrics,
                label = stringResource(R.string.player_action_lyrics),
                onClick = { onQuickAction(NowPlayingQuickAction.LYRICS) },
            )
            QuickActionPill(
                icon = PeakRiffIcons.Queue,
                label = if (snapshot.queue.isNotEmpty()) {
                    "${stringResource(R.string.player_action_queue)} (${snapshot.queue.size})"
                } else {
                    stringResource(R.string.player_action_queue)
                },
                onClick = { onQuickAction(NowPlayingQuickAction.QUEUE) },
            )
            QuickActionPill(
                icon = PeakRiffIcons.Equalizer,
                label = stringResource(R.string.player_action_fx),
                highlighted = fxEnabled,
                onClick = { onQuickAction(NowPlayingQuickAction.AUDIO_FX) },
            )
            SleepTimerQuickActionPill(
                sleepTimerFlow = sleepTimerFlow,
                onClick = { onQuickAction(NowPlayingQuickAction.SLEEP_TIMER) },
            )
            DownloadQuickActionPill(
                track = track,
                downloadsFlow = downloadsFlow,
                onClick = { onQuickAction(NowPlayingQuickAction.DOWNLOAD) },
            )
            QuickActionPill(
                icon = PeakRiffIcons.PlaylistAdd,
                label = stringResource(R.string.player_action_playlist),
                onClick = { onQuickAction(NowPlayingQuickAction.PLAYLIST) },
            )
        }
    }
}

@Composable
private fun SleepTimerQuickActionPill(
    sleepTimerFlow: StateFlow<SleepTimerState>,
    onClick: () -> Unit,
) {
    val sleepTimer by sleepTimerFlow.collectAsStateWithLifecycle()
    val sleepLabel = when {
        !sleepTimer.isActive -> stringResource(R.string.player_action_sleep)
        sleepTimer.stopAtEndOfTrack -> stringResource(R.string.sleep_eot_short)
        else -> formatDuration(sleepTimer.remainingMs)
    }
    QuickActionPill(
        icon = PeakRiffIcons.SleepTimer,
        label = sleepLabel,
        highlighted = sleepTimer.isActive,
        onClick = onClick,
    )
}

@Composable
private fun DownloadQuickActionPill(
    track: Track,
    downloadsFlow: StateFlow<Map<String, DownloadRecord>>,
    onClick: () -> Unit,
) {
    val downloads by downloadsFlow.collectAsStateWithLifecycle()
    val downloadStatus = downloads[track.id]?.status
    val isDownloaded = track.source == TrackSource.OFFLINE_DOWNLOAD || downloadStatus == DownloadStatus.COMPLETED
    val isDownloading = downloadStatus == DownloadStatus.QUEUED || downloadStatus == DownloadStatus.DOWNLOADING
    val downloadLabel = when {
        isDownloaded -> stringResource(R.string.player_action_saved)
        isDownloading -> stringResource(R.string.player_action_saving)
        else -> stringResource(R.string.player_action_download)
    }
    val downloadIcon = when {
        isDownloaded -> PeakRiffIcons.DownloadDone
        isDownloading -> PeakRiffIcons.Downloading
        else -> PeakRiffIcons.Download
    }
    QuickActionPill(
        icon = downloadIcon,
        label = downloadLabel,
        highlighted = isDownloaded || isDownloading,
        onClick = onClick,
    )
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val containerColor = when {
        highlighted -> palette.pillTint
        pressed -> if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val contentTint = if (highlighted) palette.accent else colors.textPrimary.copy(alpha = 0.88f)

    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = palette.accent),
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            )
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentTint,
            maxLines = 1,
            softWrap = false,
        )
    }
}
