package com.prabath.peakriff.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = PeakRiffTheme.palette.onAccent,
    barCount: Int = 3,
    barWidth: Dp = 2.8.dp,
    maxHeight: Dp = 14.dp,
    spacing: Dp = 2.2.dp,
) {
    val totalWidth = barWidth * barCount + spacing * (barCount - 1)
    if (!isPlaying) {
        Canvas(modifier = modifier.size(totalWidth, maxHeight).graphicsLayer { }) {
            val bw = barWidth.toPx()
            val sp = spacing.toPx()
            val r = CornerRadius(bw / 2f, bw / 2f)
            val idle = floatArrayOf(0.38f, 0.72f, 0.48f, 0.34f)
            for (i in 0 until barCount) {
                val h = size.height * idle[i % idle.size]
                drawRoundRect(
                    color = color,
                    topLeft = Offset(i * (bw + sp), size.height - h),
                    size = Size(bw, h),
                    cornerRadius = r,
                )
            }
        }
        return
    }

    val infinite = rememberInfiniteTransition(label = "eq")
    val phase = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eq_phase",
    )

    Canvas(modifier = modifier.size(totalWidth, maxHeight).graphicsLayer { }) {
        val bw = barWidth.toPx()
        val sp = spacing.toPx()
        val r = CornerRadius(bw / 2f, bw / 2f)
        val p = phase.value
        for (i in 0 until barCount) {
            val wave = abs(sin(p * (1f + i * 0.28f) + i * 1.15f))
            val fraction = 0.24f + 0.76f * wave
            val h = size.height * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (bw + sp), size.height - h),
                size = Size(bw, h),
                cornerRadius = r,
            )
        }
    }
}

@Composable
fun PeakRiffArtworkAura(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = PeakRiffTheme.palette
    val isDark = PeakRiffTheme.colors.isDark
    val activeScale = animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.93f,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "art_scale",
    )

    Box(
        modifier = modifier
            .drawWithCache {
                val radius = (size.maxDimension * 0.62f).coerceAtLeast(1f)
                val halo = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to palette.accent.copy(alpha = if (isDark) 0.22f else 0.14f),
                        0.65f to palette.secondaryAccent.copy(alpha = if (isDark) 0.08f else 0.05f),
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = radius,
                )
                onDrawBehind {
                    if (palette.isDynamic) {
                        drawCircle(brush = halo, radius = radius)
                    }
                }
            }
            .graphicsLayer {
                val s = activeScale.value
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Smoothly dissolves the start and/or end edges of a horizontally scrollable container into the
 * underlying backdrop using an alpha mask ([BlendMode.DstOut]) rather than a painted color or
 * shadow. Each edge only fades while scrollable content extends past it.
 *
 * Apply this modifier before `horizontalScroll(...)` or directly on a `LazyRow`.
 */
@Composable
fun Modifier.horizontalFadeEdge(
    scrollState: ScrollState,
    edgeWidth: Dp = 28.dp,
): Modifier {
    val fadeStart by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    val fadeEnd by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    return horizontalFadeEdge(fadeStart = fadeStart, fadeEnd = fadeEnd, edgeWidth = edgeWidth)
}

@Composable
fun Modifier.horizontalFadeEdge(
    listState: LazyListState,
    edgeWidth: Dp = 28.dp,
): Modifier {
    val fadeStart by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val fadeEnd by remember(listState) { derivedStateOf { listState.canScrollForward } }
    return horizontalFadeEdge(fadeStart = fadeStart, fadeEnd = fadeEnd, edgeWidth = edgeWidth)
}

@Composable
fun Modifier.horizontalFadeEdge(
    fadeStart: Boolean,
    fadeEnd: Boolean,
    edgeWidth: Dp = 28.dp,
): Modifier {
    val startStrength = animateFloatAsState(
        targetValue = if (fadeStart) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "h_fade_start",
    )
    val endStrength = animateFloatAsState(
        targetValue = if (fadeEnd) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "h_fade_end",
    )
    return this
        .graphicsLayer {
            val active = startStrength.value > 0.005f || endStrength.value > 0.005f
            compositingStrategy = if (active) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithCache {
            val w = size.width
            val h = size.height
            val edgePx = edgeWidth.toPx().coerceIn(0f, w * 0.42f)
            val leftMask = if (edgePx > 0.5f) {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Black,
                        0.42f to Color.Black.copy(alpha = 0.54f),
                        1.00f to Color.Transparent,
                    ),
                    startX = 0f,
                    endX = edgePx,
                )
            } else {
                null
            }
            val rightMask = if (edgePx > 0.5f) {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.58f to Color.Black.copy(alpha = 0.54f),
                        1.00f to Color.Black,
                    ),
                    startX = w - edgePx,
                    endX = w,
                )
            } else {
                null
            }
            val edgeSize = Size(edgePx, h)
            val rightTopLeft = Offset(w - edgePx, 0f)
            onDrawWithContent {
                drawContent()
                val ls = startStrength.value
                if (ls > 0.005f && leftMask != null) {
                    drawRect(
                        brush = leftMask,
                        topLeft = Offset.Zero,
                        size = edgeSize,
                        alpha = ls,
                        blendMode = BlendMode.DstOut,
                    )
                }
                val rs = endStrength.value
                if (rs > 0.005f && rightMask != null) {
                    drawRect(
                        brush = rightMask,
                        topLeft = rightTopLeft,
                        size = edgeSize,
                        alpha = rs,
                        blendMode = BlendMode.DstOut,
                    )
                }
            }
        }
}
