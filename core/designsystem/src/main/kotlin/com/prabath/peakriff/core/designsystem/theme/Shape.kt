package com.prabath.peakriff.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object PeakRiffShapes {
    val Pill = CircleShape
    val Card = RoundedCornerShape(24.dp)
    val HeroCard = RoundedCornerShape(28.dp)
    val Sheet = RoundedCornerShape(32.dp)
    val FloatingBar = RoundedCornerShape(32.dp)
    val MiniPlayer = RoundedCornerShape(28.dp)
    val ArtworkSmall = RoundedCornerShape(14.dp)
    val ArtworkMedium = RoundedCornerShape(20.dp)
    val ArtworkLarge = RoundedCornerShape(28.dp)
}

val PeakRiffMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

object PeakRiffSpacing {
    val XSmall = 4.dp
    val Small = 8.dp
    val Medium = 12.dp
    val Base = 16.dp
    val Large = 20.dp
    val XLarge = 24.dp
    val XXLarge = 32.dp
}

object PeakRiffMotion {
    const val PaletteTransitionMs = 760
    const val QuickTransitionMs = 200
    const val ScreenTransitionMs = 260

    val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val PageSlideEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val StandardEasing = FastOutSlowInEasing

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.92f,
        stiffness = 520f,
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = 0.94f,
        stiffness = 300f,
    )

    fun <T> expressiveSpring() = spring<T>(
        dampingRatio = 0.88f,
        stiffness = 400f,
    )

    fun <T> sheetEnterSpring() = spring<T>(
        dampingRatio = 0.90f,
        stiffness = 420f,
    )

    fun <T> tabIndicatorSpring() = spring<T>(
        dampingRatio = 0.88f,
        stiffness = 480f,
    )

    fun <T> paletteTween() = tween<T>(
        durationMillis = PaletteTransitionMs,
        easing = StandardEasing,
    )
}
