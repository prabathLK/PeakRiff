package com.prabath.peakriff.core.player

import com.prabath.peakriff.core.common.ApplicationScope
import com.prabath.peakriff.core.model.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SleepTimerController @Inject constructor(
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var endEpochMs: Long = 0L

    @Volatile
    private var onVolumeScale: ((Float) -> Unit)? = null

    @Volatile
    private var onExpired: (() -> Unit)? = null

    fun bindCallbacks(
        setVolume: (Float) -> Unit,
        pausePlayer: () -> Unit,
    ) {
        onVolumeScale = setVolume
        onExpired = pausePlayer
    }

    fun startMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 779)
        timerJob?.cancel()
        val durationMs = clamped * 60_000L
        endEpochMs = System.currentTimeMillis() + durationMs
        _state.value = SleepTimerState(
            isActive = true,
            remainingMs = durationMs,
            stopAtEndOfTrack = false,
        )
        timerJob = scope.launch {
            while (isActive) {
                val remaining = (endEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _state.value = SleepTimerState(
                    isActive = remaining > 0L,
                    remainingMs = remaining,
                    stopAtEndOfTrack = false,
                )
                if (remaining in 1L..FADE_OUT_WINDOW_MS) {
                    val scale = (remaining.toFloat() / FADE_OUT_WINDOW_MS.toFloat()).coerceIn(0f, 1f)
                    onVolumeScale?.invoke(scale)
                    delay(200L)
                } else if (remaining == 0L) {
                    onVolumeScale?.invoke(0f)
                    onExpired?.invoke()
                    delay(150L)
                    onVolumeScale?.invoke(1f)
                    return@launch
                } else {
                    delay(1_000L)
                }
            }
        }
    }

    fun startEndOfTrack() {
        timerJob?.cancel()
        onVolumeScale?.invoke(1f)
        _state.value = SleepTimerState(
            isActive = true,
            remainingMs = 0L,
            stopAtEndOfTrack = true,
        )
    }

    fun consumeEndOfTrackIfActive(): Boolean {
        val cur = _state.value
        if (cur.isActive && cur.stopAtEndOfTrack) {
            _state.value = SleepTimerState()
            onVolumeScale?.invoke(1f)
            return true
        }
        return false
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _state.value = SleepTimerState()
        onVolumeScale?.invoke(1f)
    }

    private companion object {
        const val FADE_OUT_WINDOW_MS = 15_000L
    }
}
