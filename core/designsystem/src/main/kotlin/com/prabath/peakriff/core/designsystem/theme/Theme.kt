package com.prabath.peakriff.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.prabath.peakriff.core.model.ThemeMode

val LocalPeakRiffExtendedColors = staticCompositionLocalOf { DarkExtendedColors }
val LocalPeakRiffPalette = compositionLocalOf {
    PeakRiffPaletteEngine.defaultPalette(isDark = true)
}
val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun shouldUseDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun PeakRiffTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicPalette: PeakRiffDynamicPalette? = null,
    hapticsEnabled: Boolean = true,
    performanceClass: DevicePerformanceClass = DevicePerformanceClass.STANDARD,
    content: @Composable () -> Unit,
) {
    val isDark = shouldUseDarkTheme(themeMode)
    val extendedColors = if (isDark) DarkExtendedColors else LightExtendedColors
    val palette = dynamicPalette ?: remember(isDark) { PeakRiffPaletteEngine.defaultPalette(isDark) }

    val colorScheme = remember(isDark, palette) {
        if (isDark) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.pillTint,
                onPrimaryContainer = DarkTextPrimary,
                secondary = palette.secondaryAccent,
                onSecondary = palette.onAccent,
                secondaryContainer = DarkCardElevated,
                onSecondaryContainer = DarkTextPrimary,
                background = PitchBlack,
                onBackground = DarkTextPrimary,
                surface = PitchBlack,
                onSurface = DarkTextPrimary,
                surfaceVariant = DarkCardPrimary,
                onSurfaceVariant = DarkTextSecondary,
                surfaceContainerLowest = PitchBlack,
                surfaceContainerLow = DarkCardPrimary,
                surfaceContainer = DarkCardPrimary,
                surfaceContainerHigh = DarkCardElevated,
                surfaceContainerHighest = DarkPillSurface,
                outline = DarkOutline,
                outlineVariant = DarkOutlineSubtle,
                error = PeakRiffError,
                onError = PitchBlack,
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.pillTint,
                onPrimaryContainer = LightTextPrimary,
                secondary = palette.secondaryAccent,
                onSecondary = palette.onAccent,
                secondaryContainer = LightCardElevated,
                onSecondaryContainer = LightTextPrimary,
                background = LightCanvas,
                onBackground = LightTextPrimary,
                surface = LightCanvas,
                onSurface = LightTextPrimary,
                surfaceVariant = LightCardPrimary,
                onSurfaceVariant = LightTextSecondary,
                surfaceContainerLowest = LightCardPrimary,
                surfaceContainerLow = LightCardPrimary,
                surfaceContainer = LightCardPrimary,
                surfaceContainerHigh = LightCardElevated,
                surfaceContainerHighest = LightPillSurface,
                outline = LightOutline,
                outlineVariant = LightOutlineSubtle,
                error = PeakRiffErrorLight,
                onError = LightCardPrimary,
            )
        }
    }

    CompositionLocalProvider(
        LocalPeakRiffExtendedColors provides extendedColors,
        LocalPeakRiffPalette provides palette,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalPerformanceClass provides performanceClass,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PeakRiffTypography,
            shapes = PeakRiffMaterialShapes,
            content = content,
        )
    }
}

object PeakRiffTheme {
    val colors: PeakRiffExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPeakRiffExtendedColors.current

    val palette: PeakRiffDynamicPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalPeakRiffPalette.current

    val shapes: PeakRiffShapes
        get() = PeakRiffShapes
}
