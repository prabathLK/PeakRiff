package com.prabath.peakriff.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.LocalPerformanceClass
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

val LocalAudioEnergyProvider = staticCompositionLocalOf<() -> Float> { { 0f } }

@Composable
fun PeakRiffPulseBars(
    isPlaying: Boolean,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 7,
    barWidth: Dp = 3.dp,
    barSpacing: Dp = 2.6.dp,
    maxHeight: Dp = 18.dp,
) {
    val count = barCount.coerceIn(3, 13)
    val totalWidth = barWidth * count + barSpacing * (count - 1)
    val energyProvider = LocalAudioEnergyProvider.current
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
    val tick = remember { mutableIntStateOf(0) }
    val heights = remember(count) {
        FloatArray(count) { idx -> restingBarFraction(idx, count) }
    }

    LaunchedEffect(isPlaying, count, isLowPerf) {
        var lastNanos = 0L
        var lastDrawNanos = 0L
        var phase = 0.6f
        while (true) {
            val shouldStop = withFrameNanos { frameNanos ->
                if (isLowPerf && lastDrawNanos != 0L && (frameNanos - lastDrawNanos) < 48_000_000L) {
                    return@withFrameNanos false
                }
                lastDrawNanos = frameNanos
                val dt = if (lastNanos == 0L) {
                    0.016f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastNanos = frameNanos
                val rawEnergy = if (isPlaying) energyProvider().coerceIn(0f, 1f) else 0f
                val drive = if (isPlaying) {
                    if (rawEnergy > 0.025f) (0.34f + rawEnergy * 0.86f).coerceIn(0.34f, 1.15f) else 0.56f
                } else {
                    0f
                }
                phase += dt * (4.2f + drive * 3.8f)
                if (phase > 10_000f) phase -= 10_000f

                val rate = if (isPlaying) 14f else 8f
                val alpha = 1f - exp(-dt * rate)
                var settled = !isPlaying
                val pi = PI.toFloat()
                for (i in 0 until count) {
                    val rest = restingBarFraction(i, count)
                    val target = if (isPlaying) {
                        val u = (i + 0.5f) / count
                        val envelope = 0.36f + 0.64f * sin(u * pi)
                        val wave = 0.5f + 0.5f * sin(phase * (0.9f + (i % 3) * 0.24f) + i * 0.95f)
                        (rest * 0.55f + wave * envelope * drive * 0.82f).coerceIn(0.18f, 1f)
                    } else {
                        rest
                    }
                    val next = heights[i] + (target - heights[i]) * alpha
                    heights[i] = if (abs(next - target) < 0.006f) target else next
                    if (abs(heights[i] - rest) >= 0.006f) settled = false
                }
                tick.intValue = tick.intValue + 1
                settled
            }
            if (shouldStop) break
        }
    }

    Spacer(
        modifier = modifier
            .size(totalWidth, maxHeight)
            .graphicsLayer { }
            .drawWithCache {
                val bw = barWidth.toPx()
                val sp = barSpacing.toPx()
                val radius = CornerRadius(bw / 2f, bw / 2f)
                val colors = Array(count) { i ->
                    val t = if (count <= 1) 0f else i.toFloat() / (count - 1).toFloat()
                    lerp(accent, secondary, t)
                }
                val h = size.height
                val centerY = h * 0.5f

                onDrawBehind {
                    tick.intValue
                    for (i in 0 until count) {
                        val barH = (h * heights[i]).coerceAtLeast(bw)
                        drawRoundRect(
                            color = colors[i],
                            topLeft = Offset(i * (bw + sp), centerY - barH * 0.5f),
                            size = Size(bw, barH),
                            cornerRadius = radius,
                        )
                    }
                }
            },
    )
}

private fun restingBarFraction(index: Int, count: Int): Float {
    val u = (index + 0.5f) / count
    return (0.24f + 0.38f * sin(u * PI.toFloat())).coerceIn(0.22f, 0.64f)
}

private data class SatinStopKey(
    val start: Color,
    val end: Color,
    val glow: Color,
    val sheen: Color,
)

@Composable
fun PeakRiffSatinCardBackdrop(
    start: Color,
    end: Color,
    glow: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
    val sheen = if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.52f)
    val target = SatinStopKey(
        start = start,
        end = end,
        glow = if (isLowPerf) Color.Transparent else glow,
        sheen = sheen,
    )
    var current by remember { mutableStateOf(target) }
    var previous by remember { mutableStateOf<SatinStopKey?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(target, isLowPerf) {
        if (target != current) {
            if (isLowPerf) {
                previous = null
                current = target
                progress.snapTo(1f)
            } else {
                previous = current
                current = target
                progress.snapTo(0f)
                progress.animateTo(1f, animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing))
                previous = null
            }
        }
    }

    Box(modifier = modifier) {
        val prev = previous
        if (prev != null) {
            SatinLayer(
                spec = prev,
                alphaProvider = { 1f - progress.value },
            )
        }
        SatinLayer(
            spec = current,
            alphaProvider = { if (prev != null) progress.value else 1f },
        )
    }
}

@Composable
private fun SatinLayer(
    spec: SatinStopKey,
    alphaProvider: () -> Float,
) {
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = alphaProvider() }
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val baseBrush = Brush.linearGradient(
                    colors = listOf(spec.start, spec.end),
                    start = Offset.Zero,
                    end = Offset(w, h),
                )
                val cornerBloom = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to spec.glow,
                        0.62f to spec.glow.copy(alpha = spec.glow.alpha * 0.18f),
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(w * 0.92f, h * 0.15f),
                    radius = max(w, h) * 0.68f,
                )
                val topSheen = Brush.verticalGradient(
                    colors = listOf(spec.sheen, Color.Transparent),
                    startY = 0f,
                    endY = (h * 0.42f).coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    if (spec.glow.alpha > 0.001f) {
                        drawRect(brush = cornerBloom)
                    }
                    drawRect(brush = topSheen)
                }
            },
    )
}
