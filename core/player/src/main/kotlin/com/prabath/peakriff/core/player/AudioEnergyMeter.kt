package com.prabath.peakriff.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.StreamDescriptor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

@Singleton
class AudioEnergyMeter @Inject constructor() {
    @Volatile private var level: Float = 0f
    @Volatile private var updatedAtMs: Long = 0L

    fun sample(): Float {
        if (System.currentTimeMillis() - updatedAtMs > STALE_MS) return 0f
        return level.coerceIn(0f, 1f)
    }

    fun reset() {
        level = 0f
        updatedAtMs = 0L
    }

    internal fun publish(rms: Float) {
        val shaped = sqrt((rms * 4.2f).coerceIn(0f, 1f))
        level = shaped
        updatedAtMs = System.currentTimeMillis()
    }

    private companion object {
        const val STALE_MS = 280L
    }
}

@UnstableApi
internal class AudioEnergyProcessor(
    private val meter: AudioEnergyMeter,
) : BaseAudioProcessor() {

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_FLOAT,
            -> inputAudioFormat
            else -> AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val startPos = inputBuffer.position()
        val encoding = inputAudioFormat.encoding
        if (encoding == C.ENCODING_PCM_16BIT && remaining >= 2) {
            val totalSamples = remaining / 2
            val stride = (totalSamples / SAMPLE_BUDGET).coerceAtLeast(1)
            var sumSq = 0.0
            var count = 0
            var idx = 0
            while (idx < totalSamples) {
                val sample = inputBuffer.getShort(startPos + idx * 2).toFloat() / 32768f
                sumSq += sample * sample
                count++
                idx += stride
            }
            if (count > 0) meter.publish(sqrt(sumSq / count).toFloat())
        } else if (encoding == C.ENCODING_PCM_FLOAT && remaining >= 4) {
            val totalSamples = remaining / 4
            val stride = (totalSamples / SAMPLE_BUDGET).coerceAtLeast(1)
            var sumSq = 0.0
            var count = 0
            var idx = 0
            while (idx < totalSamples) {
                val sample = inputBuffer.getFloat(startPos + idx * 4).coerceIn(-1f, 1f)
                sumSq += sample * sample
                count++
                idx += stride
            }
            if (count > 0) meter.publish(sqrt(sumSq / count).toFloat())
        }

        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onFlush() {
        meter.reset()
    }

    override fun onReset() {
        meter.reset()
    }

    private companion object {
        const val SAMPLE_BUDGET = 48
    }
}

@OptIn(UnstableApi::class)
@Singleton
class ActiveStreamInfoStore @Inject constructor() {
    private val _current = MutableStateFlow<ActiveStreamInfo?>(null)
    val current: StateFlow<ActiveStreamInfo?> = _current.asStateFlow()

    fun updateFromDescriptor(descriptor: StreamDescriptor) {
        val container = parseContainer(descriptor.mimeType, descriptor.codecs)
        val codec = parseCodecLabel(descriptor.codecs, descriptor.mimeType)
        _current.value = ActiveStreamInfo(
            trackId = descriptor.trackId,
            container = container,
            codecLabel = codec,
            rawCodecs = descriptor.codecs,
            mimeType = descriptor.mimeType,
            bitrateKbps = descriptor.bitrateKbps,
            sampleRateHz = descriptor.sampleRateHz,
            channels = descriptor.channels,
            loudnessDb = descriptor.loudnessDb,
            contentLengthBytes = descriptor.contentLength,
            itag = descriptor.itag,
            deliveryLabel = descriptor.profileLabel,
        )
    }

    fun mergeFromExoFormat(trackId: String, format: Format, fileSizeBytes: Long? = null, deliveryFallback: String = "") {
        val existing = _current.value?.takeIf { it.trackId == trackId }
        val mime = format.sampleMimeType ?: format.containerMimeType ?: existing?.mimeType.orEmpty()
        val rawCodecs = format.codecs ?: existing?.rawCodecs.orEmpty()
        val bitrateKbps = when {
            existing != null && existing.bitrateKbps > 0 -> existing.bitrateKbps
            format.bitrate > 0 -> (format.bitrate / 1000).coerceAtLeast(1)
            else -> 0
        }
        val sampleRate = format.sampleRate.takeIf { it > 0 } ?: existing?.sampleRateHz
        val channels = format.channelCount.takeIf { it > 0 } ?: existing?.channels
        _current.value = ActiveStreamInfo(
            trackId = trackId,
            container = existing?.container?.ifBlank { null } ?: parseContainer(mime, rawCodecs),
            codecLabel = existing?.codecLabel?.ifBlank { null } ?: parseCodecLabel(rawCodecs, mime),
            rawCodecs = rawCodecs,
            mimeType = mime,
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRate,
            channels = channels,
            loudnessDb = existing?.loudnessDb,
            contentLengthBytes = existing?.contentLengthBytes ?: fileSizeBytes,
            itag = existing?.itag,
            deliveryLabel = existing?.deliveryLabel?.ifBlank { null } ?: deliveryFallback,
        )
    }

    fun clearIfDifferent(trackId: String?) {
        if (trackId == null || _current.value?.trackId != trackId) {
            _current.value = null
        }
    }

    private fun parseContainer(mime: String, codecs: String): String {
        val m = mime.lowercase()
        val c = codecs.lowercase()
        return when {
            m.contains("flac") || c.contains("flac") -> "FLAC"
            m.contains("webm") -> "WEBM"
            m.contains("mp4") || m.contains("m4a") -> "M4A"
            m.contains("mpeg") || m.contains("mp3") -> "MP3"
            m.contains("ogg") -> "OGG"
            m.contains("wav") -> "WAV"
            m.contains("opus") || c.contains("opus") -> "OPUS"
            m.contains("aac") -> "AAC"
            else -> ""
        }
    }

    private fun parseCodecLabel(codecs: String, mime: String): String {
        val c = codecs.lowercase()
        val m = mime.lowercase()
        return when {
            c.contains("opus") || m.contains("opus") -> "OPUS"
            c.startsWith("mp4a.40.5") -> "HE-AAC"
            c.startsWith("mp4a.40.29") -> "HE-AAC v2"
            c.startsWith("mp4a.40.2") -> "AAC-LC"
            c.contains("mp4a") || m.contains("aac") -> "AAC"
            c.contains("flac") || m.contains("flac") -> "FLAC"
            c.contains("vorbis") || m.contains("vorbis") -> "VORBIS"
            m.contains("mpeg") || m.contains("mp3") -> "MP3"
            m.contains("raw") || m.contains("wav") -> "PCM"
            else -> c.uppercase().take(12)
        }
    }
}
