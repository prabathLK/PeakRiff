package com.prabath.peakriff.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.designsystem.theme.PeakRiffAccentPrimary
import com.prabath.peakriff.core.designsystem.theme.PeakRiffAccentSecondary
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme

@Composable
fun PeakRiffLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    primaryColor: Color = PeakRiffTheme.palette.accent,
    secondaryColor: Color = PeakRiffAccentSecondary,
) {
    val corner = size * 0.30f
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    colors = listOf(primaryColor, PeakRiffAccentPrimary, secondaryColor),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(corner))
            .padding(size * 0.20f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val barWidth = w * 0.13f
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            drawRoundRect(
                color = Color.White.copy(alpha = 0.72f),
                topLeft = Offset(0f, h * 0.56f),
                size = Size(barWidth, h * 0.36f),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w - barWidth, h * 0.44f),
                size = Size(barWidth, h * 0.48f),
                cornerRadius = radius,
            )

            val peakPath = Path().apply {
                moveTo(w * 0.18f, h * 0.84f)
                lineTo(w * 0.40f, h * 0.16f)
                lineTo(w * 0.56f, h * 0.62f)
                lineTo(w * 0.69f, h * 0.34f)
                lineTo(w * 0.82f, h * 0.84f)
            }
            drawPath(
                path = peakPath,
                color = Color.White,
                style = Stroke(
                    width = w * 0.13f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}
