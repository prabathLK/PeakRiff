package com.prabath.peakriff.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme

@Composable
fun PeakRiffPillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = PeakRiffTheme.palette
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()

    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(value.coerceIn(0f, 1f)) }

    val displayed = if (isDragging) dragFraction else value.coerceIn(0f, 1f)
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 12.dp else 7.dp,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "pill_slider_height",
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 0.dp,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "pill_slider_thumb",
    )

    val inactiveColor = if (colors.isDark) {
        Color.White.copy(alpha = 0.20f)
    } else {
        Color.Black.copy(alpha = 0.14f)
    }
    val activeStart = palette.accent
    val activeEnd = palette.secondaryAccent
    val thumbColor = palette.onAccent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
            .semantics {
                this.contentDescription = contentDescription
                this.progressBarRangeInfo = ProgressBarRangeInfo(displayed, 0f..1f)
                setProgress { target ->
                    if (!enabled) return@setProgress false
                    val clamped = target.coerceIn(0f, 1f)
                    onValueChange(clamped)
                    onValueChangeFinished(clamped)
                    true
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val fraction = (offset.x / widthPx).coerceIn(0f, 1f)
                    haptics.tap()
                    onValueChange(fraction)
                    onValueChangeFinished(fraction)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        haptics.tap()
                        onValueChange(dragFraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        haptics.tap()
                        onValueChangeFinished(dragFraction)
                    },
                    onDragCancel = {
                        isDragging = false
                        onValueChangeFinished(dragFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        onValueChange(dragFraction)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
        ) {
            val barH = trackHeight.toPx()
            val top = (size.height - barH) / 2f
            val corner = CornerRadius(barH / 2f, barH / 2f)

            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(0f, top),
                size = Size(size.width, barH),
                cornerRadius = corner,
            )

            val filledWidth = (size.width * displayed).coerceIn(barH.coerceAtMost(size.width), size.width)
            if (displayed > 0.002f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(activeStart, activeEnd)),
                    topLeft = Offset(0f, top),
                    size = Size(filledWidth, barH),
                    cornerRadius = corner,
                )
            }

            val r = thumbRadius.toPx()
            if (r > 0.5f) {
                val cx = (size.width * displayed).coerceIn(r, (size.width - r).coerceAtLeast(r))
                drawCircle(
                    color = activeEnd,
                    radius = r + 1.5.dp.toPx(),
                    center = Offset(cx, size.height / 2f),
                )
                drawCircle(
                    color = thumbColor,
                    radius = r,
                    center = Offset(cx, size.height / 2f),
                )
            }
        }
    }
}
