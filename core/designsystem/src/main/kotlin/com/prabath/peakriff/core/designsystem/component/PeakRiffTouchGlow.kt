package com.prabath.peakriff.core.designsystem.component

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.LocalPerformanceClass
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import kotlinx.coroutines.channels.Channel
import kotlin.math.exp

private class TouchGlowSlot {
    var pointerId: Long = -1L
    var x: Float = 0f
    var y: Float = 0f
    var alpha: Float = 0f
    var scale: Float = 0.84f
    var held: Boolean = false
    var active: Boolean = false
    var lastEventMs: Long = 0L
}

@Composable
fun PeakRiffTouchGlowHost(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (LocalPerformanceClass.current == DevicePerformanceClass.LOW) {
        Box(modifier = modifier, content = content)
        return
    }
    val slots = remember { Array(2) { TouchGlowSlot() } }
    val visibleState = remember { mutableStateOf(false) }
    val drawTick = remember { mutableIntStateOf(0) }
    val wakeChannel = remember { Channel<Unit>(Channel.CONFLATED) }

    DisposableEffect(Unit) {
        onDispose {
            wakeChannel.close()
            for (slot in slots) {
                slot.held = false
                slot.active = false
                slot.alpha = 0f
            }
            visibleState.value = false
        }
    }

    LaunchedEffect(Unit) {
        for (signal in wakeChannel) {
            if (!slots.any { it.active }) {
                visibleState.value = false
                continue
            }
            visibleState.value = true
            var lastNanos = 0L
            while (true) {
                val anyAlive = withFrameNanos { nowNanos ->
                    val dt = if (lastNanos == 0L) {
                        0.016f
                    } else {
                        ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    }
                    lastNanos = nowNanos
                    val nowMs = SystemClock.uptimeMillis()
                    var alive = false

                    for (slot in slots) {
                        if (!slot.active) continue
                        if (slot.held && nowMs - slot.lastEventMs > STALE_HOLD_TIMEOUT_MS) {
                            slot.held = false
                        }
                        if (slot.held) {
                            slot.alpha += (1f - slot.alpha) * (1f - exp(-dt * 18f))
                            slot.scale += (0.94f - slot.scale) * (1f - exp(-dt * 14f))
                            alive = true
                        } else {
                            slot.alpha += (0f - slot.alpha) * (1f - exp(-dt * 6.8f))
                            slot.scale += (1.18f - slot.scale) * (1f - exp(-dt * 4.6f))
                            if (slot.alpha <= 0.006f) {
                                slot.alpha = 0f
                                slot.active = false
                                slot.pointerId = -1L
                            } else {
                                alive = true
                            }
                        }
                    }
                    drawTick.intValue = drawTick.intValue + 1
                    alive
                }
                if (!anyAlive) {
                    visibleState.value = false
                    break
                }
            }
        }
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            val pressedIds = LongArray(4)
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val nowMs = SystemClock.uptimeMillis()
                        var pressedCount = 0
                        var shouldWake = false

                        if (event.type != PointerEventType.Exit) {
                            for (change in event.changes) {
                                if (change.pressed) {
                                    val pid = change.id.value
                                    if (pressedCount < pressedIds.size) {
                                        pressedIds[pressedCount++] = pid
                                    }
                                    val existing = slots.firstOrNull { it.active && it.held && it.pointerId == pid }
                                    if (existing != null) {
                                        existing.x = change.position.x
                                        existing.y = change.position.y
                                        existing.lastEventMs = nowMs
                                    } else {
                                        val target = slots.firstOrNull { !it.active }
                                            ?: slots.minBy { it.alpha }
                                        target.pointerId = pid
                                        target.x = change.position.x
                                        target.y = change.position.y
                                        target.alpha = 0.42f
                                        target.scale = 0.76f
                                        target.held = true
                                        target.active = true
                                        target.lastEventMs = nowMs
                                    }
                                    shouldWake = true
                                }
                            }
                        }

                        for (slot in slots) {
                            if (!slot.held) continue
                            var stillDown = false
                            for (i in 0 until pressedCount) {
                                if (pressedIds[i] == slot.pointerId) {
                                    stillDown = true
                                    break
                                }
                            }
                            if (!stillDown) {
                                slot.held = false
                                shouldWake = true
                            }
                        }

                        if (shouldWake) {
                            wakeChannel.trySend(Unit)
                        }
                    }
                }
            } finally {
                for (slot in slots) {
                    slot.held = false
                }
                if (slots.any { it.active }) {
                    wakeChannel.trySend(Unit)
                }
            }
        },
    ) {
        content()
        TouchGlowOverlay(
            slots = slots,
            visibleState = visibleState,
            drawTick = drawTick,
        )
    }
}

@Composable
private fun TouchGlowOverlay(
    slots: Array<TouchGlowSlot>,
    visibleState: MutableState<Boolean>,
    drawTick: MutableIntState,
) {
    if (!visibleState.value) return
    val palette = PeakRiffTheme.palette
    val isDark = PeakRiffTheme.colors.isDark
    val accent = palette.accent
    val secondary = palette.secondaryAccent

    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { }
            .drawWithCache {
                val baseRadius = 114.dp.toPx()
                val peak = if (isDark) 0.28f else 0.20f
                val glowBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to accent.copy(alpha = peak),
                        0.26f to accent.copy(alpha = peak * 0.68f),
                        0.52f to secondary.copy(alpha = peak * 0.34f),
                        0.78f to accent.copy(alpha = peak * 0.09f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset.Zero,
                    radius = baseRadius,
                )

                onDrawBehind {
                    drawTick.intValue
                    for (slot in slots) {
                        if (!slot.active || slot.alpha <= 0.006f) continue
                        withTransform({
                            translate(slot.x, slot.y)
                            scale(slot.scale, slot.scale, pivot = Offset.Zero)
                        }) {
                            drawCircle(
                                brush = glowBrush,
                                radius = baseRadius,
                                alpha = slot.alpha.coerceIn(0f, 1f),
                                center = Offset.Zero,
                            )
                        }
                    }
                }
            },
    )
}

private const val STALE_HOLD_TIMEOUT_MS = 2_400L
