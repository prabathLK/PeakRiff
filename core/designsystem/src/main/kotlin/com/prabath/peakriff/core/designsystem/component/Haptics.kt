package com.prabath.peakriff.core.designsystem.component

import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.prabath.peakriff.core.designsystem.theme.LocalHapticsEnabled

@Immutable
class PeakRiffHaptics(
    private val enabled: Boolean,
    private val perform: (Int) -> Unit,
) {
    fun tap() {
        if (enabled) perform(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun toggle() {
        if (enabled) perform(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun confirm() {
        if (enabled) perform(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}

@Composable
fun rememberPeakRiffHaptics(): PeakRiffHaptics {
    val enabled = LocalHapticsEnabled.current
    val view = LocalView.current
    return remember(enabled, view) {
        PeakRiffHaptics(enabled = enabled) { constant ->
            view.performHapticFeedback(constant)
        }
    }
}
