package com.prabath.peakriff.core.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import androidx.media3.common.C
import com.prabath.peakriff.core.model.AudioFxState
import com.prabath.peakriff.core.model.AudioVibePreset
import com.prabath.peakriff.core.model.EqPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class AudioFxController @Inject constructor() {

    private val _state = MutableStateFlow(AudioFxState())
    val state: StateFlow<AudioFxState> = _state.asStateFlow()

    private var sessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var presetReverb: PresetReverb? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    @Synchronized
    fun attach(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        if (audioSessionId == sessionId) {
            applyAllLocked(_state.value)
            return
        }
        release()
        sessionId = audioSessionId
        applyAllLocked(_state.value)
    }

    @Synchronized
    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { presetReverb?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        presetReverb = null
        loudnessEnhancer = null
        sessionId = C.AUDIO_SESSION_ID_UNSET
    }

    fun setEnabled(enabled: Boolean) {
        updateAndApply { it.copy(enabled = enabled) }
    }

    fun setBandDb(index: Int, db: Float) {
        if (index !in 0 until 10) return
        val clamped = db.coerceIn(-10f, 10f)
        updateAndApply { cur ->
            val updated = cur.eqBandsDb.toMutableList()
            while (updated.size < 10) updated.add(0f)
            updated[index] = clamped
            cur.copy(enabled = true, eqBandsDb = updated, activePresetId = "custom")
        }
    }

    fun applyEqPreset(presetId: String) {
        val preset = EqPresets.all.firstOrNull { it.id == presetId } ?: return
        updateAndApply {
            it.copy(
                enabled = presetId != "flat" || it.bassBoost > 0f || it.reverbPreset != 0,
                eqBandsDb = preset.bandsDb,
                activePresetId = preset.id,
            )
        }
    }

    fun setBassBoost(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        updateAndApply { it.copy(enabled = true, bassBoost = clamped) }
    }

    fun setReverbPreset(preset: Int) {
        val clamped = preset.coerceIn(0, 6)
        updateAndApply { it.copy(enabled = true, reverbPreset = clamped) }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        updateAndApply { it.copy(speed = clamped, vibe = AudioVibePreset.NORMAL) }
    }

    fun setPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.5f, 1.5f)
        updateAndApply { it.copy(pitch = clamped, vibe = AudioVibePreset.NORMAL) }
    }

    fun setNormalize(enabled: Boolean) {
        updateAndApply { it.copy(normalizeAudio = enabled) }
    }

    fun applyVibe(vibe: AudioVibePreset) {
        when (vibe) {
            AudioVibePreset.NORMAL -> updateAndApply {
                it.copy(
                    vibe = vibe,
                    speed = 1.0f,
                    pitch = 1.0f,
                    reverbPreset = 0,
                )
            }
            AudioVibePreset.SLOWED_REVERB -> updateAndApply {
                it.copy(
                    enabled = true,
                    vibe = vibe,
                    speed = 0.85f,
                    pitch = 0.88f,
                    reverbPreset = PresetReverb.PRESET_LARGEHALL.toInt(),
                    bassBoost = 0.25f,
                )
            }
            AudioVibePreset.NIGHTCORE -> updateAndApply {
                it.copy(
                    enabled = true,
                    vibe = vibe,
                    speed = 1.22f,
                    pitch = 1.18f,
                    reverbPreset = 0,
                    eqBandsDb = EqPresets.all.first { p -> p.id == "pop" }.bandsDb,
                    activePresetId = "pop",
                )
            }
            AudioVibePreset.VOCAL -> updateAndApply {
                it.copy(
                    enabled = true,
                    vibe = vibe,
                    speed = 1.10f,
                    pitch = 1.0f,
                    reverbPreset = 0,
                    eqBandsDb = EqPresets.all.first { p -> p.id == "vocal" }.bandsDb,
                    activePresetId = "vocal",
                )
            }
        }
    }

    fun reset() {
        updateAndApply { cur -> AudioFxState(normalizeAudio = cur.normalizeAudio) }
    }

    @Synchronized
    private fun updateAndApply(transform: (AudioFxState) -> AudioFxState) {
        val next = _state.updateAndGet(transform)
        applyAllLocked(next)
    }

    private fun applyAllLocked(s: AudioFxState) {
        val currentSession = sessionId
        if (currentSession == C.AUDIO_SESSION_ID_UNSET || currentSession == 0) return

        runCatching {
            if (!s.enabled) {
                equalizer?.enabled = false
                return@runCatching
            }
            val eq = equalizer ?: Equalizer(0, currentSession).also { equalizer = it }
            eq.enabled = true
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val bands = eq.numberOfBands.toInt()
            for (band in 0 until bands) {
                val centerHz = eq.getCenterFreq(band.toShort()) / 1000
                val db = sampleVirtualBandDb(s.eqBandsDb, centerHz)
                val targetMb = (db * 100f).roundToInt().coerceIn(minMb, maxMb)
                eq.setBandLevel(band.toShort(), targetMb.toShort())
            }
        }

        runCatching {
            val active = s.enabled && s.bassBoost > 0.01f
            if (!active) {
                bassBoost?.enabled = false
                return@runCatching
            }
            val bb = bassBoost ?: BassBoost(0, currentSession).also { bassBoost = it }
            bb.enabled = true
            if (bb.strengthSupported) {
                bb.setStrength((s.bassBoost * 850f).roundToInt().toShort())
            }
        }

        runCatching {
            val active = s.enabled && s.reverbPreset > 0
            if (!active) {
                presetReverb?.enabled = false
                return@runCatching
            }
            val rv = presetReverb ?: PresetReverb(0, currentSession).also { presetReverb = it }
            rv.enabled = true
            rv.preset = s.reverbPreset.toShort()
        }

        runCatching {
            if (!s.normalizeAudio) {
                loudnessEnhancer?.enabled = false
                return@runCatching
            }
            val le = loudnessEnhancer ?: LoudnessEnhancer(currentSession).also { loudnessEnhancer = it }
            le.enabled = true
            le.setTargetGain(260)
        }
    }

    private fun sampleVirtualBandDb(virtualBands: List<Float>, hz: Int): Float {
        val centers = EqPresets.bandCenterHz
        if (virtualBands.isEmpty()) return 0f
        if (hz <= centers.first()) return virtualBands.first()
        if (hz >= centers.last()) return virtualBands.last()
        for (i in 0 until centers.lastIndex) {
            val lo = centers[i]
            val hi = centers[i + 1]
            if (hz in lo..hi) {
                val t = (hz - lo).toFloat() / (hi - lo).coerceAtLeast(1).toFloat()
                return virtualBands[i] * (1f - t) + virtualBands[i + 1] * t
            }
        }
        return 0f
    }
}
