package com.prabath.peakriff.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val PitchBlack = Color(0xFF000000)
val DarkCardPrimary = Color(0xFF0E0E10)
val DarkCardElevated = Color(0xFF16161A)
val DarkPillSurface = Color(0xFF1C1C22)
val DarkFloatingBar = Color(0xFF111115)
val DarkOutline = Color(0xFF26262E)
val DarkOutlineSubtle = Color(0xFF1A1A20)
val DarkTextPrimary = Color(0xFFF5F6FA)
val DarkTextSecondary = Color(0xFFA2A7B5)
val DarkTextMuted = Color(0xFF6F7482)

val LightCanvas = Color(0xFFF6F7F9)
val LightCardPrimary = Color(0xFFFFFFFF)
val LightCardElevated = Color(0xFFEEF0F4)
val LightPillSurface = Color(0xFFE7EAF0)
val LightFloatingBar = Color(0xFFFFFFFF)
val LightOutline = Color(0xFFDFE3EB)
val LightOutlineSubtle = Color(0xFFEAECEF)
val LightTextPrimary = Color(0xFF101319)
val LightTextSecondary = Color(0xFF525866)
val LightTextMuted = Color(0xFF7B8292)

val PeakRiffAccentPrimary = Color(0xFF5E6BFF)
val PeakRiffAccentSecondary = Color(0xFF1FD1A5)
val PeakRiffError = Color(0xFFFF5C72)
val PeakRiffErrorLight = Color(0xFFD9304F)

@Immutable
data class PeakRiffExtendedColors(
    val isDark: Boolean,
    val canvas: Color,
    val cardPrimary: Color,
    val cardElevated: Color,
    val pillSurface: Color,
    val floatingBar: Color,
    val outline: Color,
    val outlineSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
)

val DarkExtendedColors = PeakRiffExtendedColors(
    isDark = true,
    canvas = PitchBlack,
    cardPrimary = DarkCardPrimary,
    cardElevated = DarkCardElevated,
    pillSurface = DarkPillSurface,
    floatingBar = DarkFloatingBar,
    outline = DarkOutline,
    outlineSubtle = DarkOutlineSubtle,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted,
)

val LightExtendedColors = PeakRiffExtendedColors(
    isDark = false,
    canvas = LightCanvas,
    cardPrimary = LightCardPrimary,
    cardElevated = LightCardElevated,
    pillSurface = LightPillSurface,
    floatingBar = LightFloatingBar,
    outline = LightOutline,
    outlineSubtle = LightOutlineSubtle,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted,
)
