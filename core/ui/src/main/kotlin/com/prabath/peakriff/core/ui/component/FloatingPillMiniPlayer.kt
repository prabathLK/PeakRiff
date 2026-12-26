package com.prabath.peakriff.core.ui.component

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabath.peakriff.core.designsystem.component.PeakRiffPulseBars
import com.prabath.peakriff.core.designsystem.component.PeakRiffSatinCardBackdrop
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.ui.R
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun FloatingPillMiniPlayer(
    snapshot: PlaybackSnapshot,
    positionMsFlow: StateFlow<Long>,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    streamInfo: ActiveStreamInfo? = null,
    onExpandDragDelta: ((Float) -> Unit)? = null,
    onExpandDragEnd: ((Float) -> Unit)? = null,
) {
    val track = snapshot.currentTrack ?: return
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    val thresholdX = with(density) { 64.dp.toPx() }
    val maxDragX = with(density) { 96.dp.toPx() }
    val velocityThresholdX = with(density) { 380.dp.toPx() }
    val thresholdUpY = with(density) { 42.dp.toPx() }
    val maxDragUpY = with(density) { 78.dp.toPx() }
    val velocityThresholdUpY = with(density) { 320.dp.toPx() }

    val latestOnExpand by rememberUpdatedState(onExpand)
    val latestOnExpandDragDelta by rememberUpdatedState(onExpandDragDelta)
    val latestOnExpandDragEnd by rememberUpdatedState(onExpandDragEnd)
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)

    val baseSurface = if (colors.isDark) {
        lerp(Color(0xFF0C0E14), palette.primaryGlow, if (palette.isDynamic) 0.64f else 0f)
    } else {
        lerp(Color(0xFFFFFFFF), palette.primaryGlow, if (palette.isDynamic) 0.36f else 0f)
    }
    val endSurface = if (colors.isDark) {
        lerp(Color(0xFF0A0C12), palette.secondaryGlow, if (palette.isDynamic) 0.46f else 0f)
    } else {
        lerp(Color(0xFFFAFBFD), palette.secondaryGlow, if (palette.isDynamic) 0.24f else 0f)
    }
    val glowColor = if (palette.isDynamic) {
        palette.accent.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
    } else {
        Color.Transparent
    }
    val borderBrush = remember(palette.isDynamic, palette.accent, palette.secondaryAccent, palette.tertiaryAccent, colors.isDark, colors.outline) {
        if (palette.isDynamic) {
            Brush.horizontalGradient(
                listOf(
                    palette.accent.copy(alpha = if (colors.isDark) 0.50f else 0.36f),
                    palette.secondaryAccent.copy(alpha = if (colors.isDark) 0.40f else 0.28f),
                    palette.tertiaryAccent.copy(alpha = if (colors.isDark) 0.34f else 0.24f),
                ),
            )
        } else {
            Brush.horizontalGradient(listOf(colors.outline, colors.outline))
        }
    }
    val playBrush = remember(palette.accent, palette.secondaryAccent) {
        Brush.linearGradient(listOf(palette.accent, palette.secondaryAccent))
    }

    val playCorner by animateDpAsState(
        targetValue = if (snapshot.isPlaying) 14.dp else 22.dp,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "mini_play_corner",
    )
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale = animateFloatAsState(
        targetValue = if (playPressed) 0.88f else 1f,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "mini_play_scale",
    )
    val artScale = animateFloatAsState(
        targetValue = if (snapshot.isPlaying) 1.0f else 0.93f,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "mini_art_scale",
    )

    val shape = RoundedCornerShape(24.dp)
    val matchedInfo = streamInfo?.takeIf { it.trackId == track.id }
    val subtitleLine = remember(track.artist, matchedInfo?.codecLabel, matchedInfo?.bitrateKbps) {
        val codec = matchedInfo?.codecLabel?.takeIf { it.isNotBlank() }
        val kbps = matchedInfo?.bitrateKbps?.takeIf { it > 0 }
        when {
            codec != null && kbps != null -> "${track.artist} · $codec $kbps"
            else -> track.artist
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val showNextButton = maxWidth >= 280.dp && density.fontScale <= 1.55f
        val showPrevButton = maxWidth >= 360.dp && density.fontScale <= 1.25f
        val showPulseBars = maxWidth >= 320.dp && density.fontScale <= 1.35f

        Surface(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .height(66.dp)
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        val pointerId = down.id
                        var totalX = 0f
                        var totalY = 0f
                        var lockedAxis = 0
                        var expandDragEnded = false
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)

                        try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                if (lockedAxis == 1 || lockedAxis == 2) {
                                    change.consume()
                                }
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val velocity = tracker.calculateVelocity()
                                when (lockedAxis) {
                                    1 -> {
                                        val ox = dragX.value
                                        when {
                                            ox <= -thresholdX || velocity.x <= -velocityThresholdX -> {
                                                haptics.confirm()
                                                latestOnNext()
                                            }
                                            ox >= thresholdX || velocity.x >= velocityThresholdX -> {
                                                haptics.confirm()
                                                latestOnPrevious()
                                            }
                                        }
                                        scope.launch {
                                            dragX.animateTo(0f, animationSpec = PeakRiffMotion.expressiveSpring())
                                        }
                                    }
                                    2 -> {
                                        expandDragEnded = true
                                        val endCb = latestOnExpandDragEnd
                                        if (endCb != null) {
                                            endCb(velocity.y)
                                        } else {
                                            val oy = dragY.value
                                            if (-oy >= thresholdUpY || -velocity.y >= velocityThresholdUpY) {
                                                haptics.confirm()
                                                latestOnExpand()
                                            }
                                            scope.launch {
                                                dragY.animateTo(0f, animationSpec = PeakRiffMotion.expressiveSpring())
                                            }
                                        }
                                    }
                                }
                                break
                            }

                            val delta = change.positionChange()
                            if (delta.x != 0f || delta.y != 0f) {
                                tracker.addPosition(change.uptimeMillis, change.position)
                                totalX += delta.x
                                totalY += delta.y
                            }

                            var justLockedExpand = false
                            if (lockedAxis == 0) {
                                val dist = hypot(totalX.toDouble(), totalY.toDouble()).toFloat()
                                if (dist > touchSlop) {
                                    val ax = abs(totalX)
                                    val ay = abs(totalY)
                                    lockedAxis = when {
                                        totalY < 0f && ay >= ax * 0.85f -> {
                                            justLockedExpand = true
                                            2
                                        }
                                        ax > ay * 1.45f -> 1
                                        else -> -1
                                    }
                                }
                            }

                            when (lockedAxis) {
                                1 -> {
                                    change.consume()
                                    val target = (totalX * 0.72f).coerceIn(-maxDragX, maxDragX)
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        dragX.snapTo(target)
                                    }
                                }
                                2 -> {
                                    change.consume()
                                    val deltaCb = latestOnExpandDragDelta
                                    if (deltaCb != null) {
                                        val step = if (justLockedExpand) totalY else delta.y
                                        if (step != 0f) deltaCb(step)
                                    } else {
                                        val target = (totalY * 0.68f).coerceIn(-maxDragUpY, 0f)
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            dragY.snapTo(target)
                                        }
                                    }
                                }
                            }
                        }
                        } finally {
                            if (lockedAxis == 2 && !expandDragEnded) {
                                latestOnExpandDragEnd?.invoke(0f)
                            }
                            if (dragX.value != 0f) {
                                scope.launch {
                                    dragX.animateTo(0f, animationSpec = PeakRiffMotion.expressiveSpring())
                                }
                            }
                            if (dragY.value != 0f) {
                                scope.launch {
                                    dragY.animateTo(0f, animationSpec = PeakRiffMotion.expressiveSpring())
                                }
                            }
                        }
                    }
                }
                .graphicsLayer {
                    val ox = dragX.value
                    val oy = dragY.value
                    val liftProgress = (-oy / maxDragUpY).coerceIn(0f, 1f)
                    val s = 1f + liftProgress * 0.03f
                    translationX = ox
                    translationY = oy
                    scaleX = s
                    scaleY = s
                    rotationZ = ox * 0.008f
                },
            shape = shape,
            color = baseSurface,
            border = BorderStroke(1.dp, borderBrush),
            tonalElevation = 0.dp,
            shadowElevation = if (colors.isDark) 0.dp else 3.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.player_expand),
                        onClick = {
                            haptics.tap()
                            onExpand()
                        },
                    ),
            ) {
                PeakRiffSatinCardBackdrop(
                    start = baseSurface,
                    end = endSurface,
                    glow = glowColor,
                    isDark = colors.isDark,
                    modifier = Modifier.fillMaxSize(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 10.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnimatedContent(
                        targetState = track,
                        contentKey = { it.id },
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.88f))
                                .togetherWith(fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.88f))
                        },
                        label = "mini_art",
                    ) { active ->
                        TrackArtwork(
                            artworkUri = active.artworkUri,
                            contentUri = active.contentUri,
                            primarySeed = active.primarySeed,
                            secondarySeed = active.secondarySeed,
                            tertiarySeed = active.tertiarySeed,
                            contentDescription = stringResource(R.string.player_artwork_description, active.title),
                            modifier = Modifier
                                .size(46.dp)
                                .graphicsLayer {
                                    val s = artScale.value
                                    scaleX = s
                                    scaleY = s
                                },
                            shape = PeakRiffShapes.ArtworkSmall,
                            iconSize = 18.dp,
                        )
                    }

                    AnimatedContent(
                        targetState = track.title to subtitleLine,
                        contentKey = { track.id },
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 })
                                .togetherWith(fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 3 })
                        },
                        modifier = Modifier.weight(1f),
                        label = "mini_meta",
                    ) { (title, sub) ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (showPulseBars && snapshot.isPlaying) {
                        PeakRiffPulseBars(
                            isPlaying = true,
                            accent = palette.accent,
                            secondary = palette.secondaryAccent,
                            barCount = 4,
                            barWidth = 2.2.dp,
                            barSpacing = 1.6.dp,
                            maxHeight = 14.dp,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (showPrevButton) {
                            MiniTransportIcon(
                                icon = PeakRiffIcons.SkipPrevious,
                                contentDescription = stringResource(R.string.player_previous),
                                onClick = onPrevious,
                            )
                        }

                        val playShape = RoundedCornerShape(playCorner)
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .graphicsLayer {
                                    val s = playScale.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(playShape)
                                .background(playBrush)
                                .clickable(
                                    interactionSource = playInteraction,
                                    indication = ripple(color = palette.onAccent),
                                    role = Role.Button,
                                    onClickLabel = stringResource(
                                        if (snapshot.isPlaying) R.string.player_pause else R.string.player_play,
                                    ),
                                    onClick = {
                                        haptics.tap()
                                        onTogglePlayPause()
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (snapshot.isBuffering) {
                                CircularProgressIndicator(
                                    color = palette.onAccent,
                                    strokeWidth = 2.2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                AnimatedContent(
                                    targetState = snapshot.isPlaying,
                                    transitionSpec = {
                                        (scaleIn(tween(170), initialScale = 0.6f) + fadeIn(tween(150)))
                                            .togetherWith(scaleOut(tween(130), targetScale = 0.6f) + fadeOut(tween(120)))
                                    },
                                    label = "mini_play_icon",
                                ) { playing ->
                                    Icon(
                                        imageVector = if (playing) PeakRiffIcons.Pause else PeakRiffIcons.Play,
                                        contentDescription = stringResource(
                                            if (playing) R.string.player_pause else R.string.player_play,
                                        ),
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        if (showNextButton) {
                            MiniTransportIcon(
                                icon = PeakRiffIcons.SkipNext,
                                contentDescription = stringResource(R.string.player_next),
                                onClick = onNext,
                            )
                        }
                    }
                }

                MiniPlayerProgressBar(
                    positionMsFlow = positionMsFlow,
                    durationMs = track.durationMs,
                    trackColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                    accent = palette.accent,
                    secondary = palette.secondaryAccent,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniTransportIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val haptics = rememberPeakRiffHaptics()
    val colors = PeakRiffTheme.colors
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.textPrimary,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun MiniPlayerProgressBar(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    trackColor: Color,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier,
) {
    val posState = positionMsFlow.collectAsStateWithLifecycle()
    Spacer(
        modifier = modifier
            .height(3.dp)
            .drawWithCache {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                val fillBrush = Brush.horizontalGradient(listOf(accent, secondary))
                onDrawBehind {
                    drawRoundRect(color = trackColor, cornerRadius = radius)
                    if (durationMs > 0L) {
                        val progress = (posState.value.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        if (progress > 0.002f) {
                            drawRoundRect(
                                brush = fillBrush,
                                topLeft = Offset.Zero,
                                size = Size(size.width * progress, size.height),
                                cornerRadius = radius,
                            )
                        }
                    }
                }
            },
    )
}
