package com.prabath.peakriff.core.designsystem.component

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

@Immutable
data class PeakRiffWindowLayout(
    val isMediumWidth: Boolean,
    val isExpandedWidth: Boolean,
    val isCompactHeight: Boolean,
) {
    val useNavigationRail: Boolean
        get() = isMediumWidth

    val useTwoPanePlayer: Boolean
        get() = isExpandedWidth || (isMediumWidth && isCompactHeight)

    val horizontalContentPadding: Dp
        get() = when {
            isExpandedWidth -> 28.dp
            isMediumWidth -> 24.dp
            else -> 16.dp
        }
}

val LocalBottomOverlayPadding = compositionLocalOf { 0.dp }

@Composable
fun rememberPeakRiffWindowLayout(): PeakRiffWindowLayout {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return PeakRiffWindowLayout(
        isMediumWidth = windowSizeClass.isWidthAtLeastBreakpoint(
            WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
        ),
        isExpandedWidth = windowSizeClass.isWidthAtLeastBreakpoint(
            WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
        ),
        isCompactHeight = !windowSizeClass.isHeightAtLeastBreakpoint(
            WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
        ),
    )
}
