package com.prabath.peakriff.desktop.audio

import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.StreamDescriptor
import java.io.File

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun formatBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe < 1_024L -> "$safe B"
        safe < 1_024L * 1_024L -> "${(safe / 1_024L).coerceAtLeast(1L)} KB"
        safe < 10L * 1_024L * 1_024L -> "%.1f MB".format(safe / (1_024f * 1_024f))
        safe < 1_024L * 1_024L * 1_024L -> "%.0f MB".format(safe / (1_024f * 1_024f))
        else -> "%.2f GB".format(safe / (1_024f * 1_024f * 1_024f))
    }
}

fun formatByteProgress(downloaded: Long, total: Long): String {
    val done = downloaded.coerceAtLeast(0L)
    if (total <= 0L) return formatBytes(done)
    val clampedDone = done.coerceAtMost(total)
    return if (total >= 1_024L * 1_024L && clampedDone >= 1_024L * 1_024L) {
        "%.1f / %.1f MB".format(
            clampedDone / (1_024f * 1_024f),
            total / (1_024f * 1_024f),
        )
    } else {
        "${formatBytes(clampedDone)} / ${formatBytes(total)}"
    }
}

fun estimateAudioBytes(durationMs: Long, kbps: Int): Long {
    if (durationMs <= 0L || kbps <= 0) return 0L
    return (durationMs / 1_000L) * (kbps * 125L)
}

fun StreamDescriptor.toActiveStreamInfo(): ActiveStreamInfo {
    val lowerMime = mimeType.lowercase()
    val lowerCodecs = codecs.lowercase()
    val container = when {
        lowerMime.contains("webm") -> "WebM"
        lowerMime.contains("mp4") || lowerMime.contains("m4a") -> "MP4"
        lowerMime.contains("ogg") -> "OGG"
        lowerMime.contains("flac") -> "FLAC"
        lowerMime.contains("mpeg") || lowerMime.contains("mp3") -> "MP3"
        else -> ""
    }
    val codec = when {
        lowerCodecs.contains("opus") || lowerMime.contains("opus") -> "OPUS"
        lowerCodecs.contains("mp4a") || lowerMime.contains("aac") -> "AAC"
        lowerCodecs.contains("vorbis") -> "VORBIS"
        lowerCodecs.contains("flac") || lowerMime.contains("flac") -> "FLAC"
        lowerMime.contains("mpeg") || lowerMime.contains("mp3") -> "MP3"
        else -> container.uppercase()
    }
    return ActiveStreamInfo(
        trackId = trackId,
        container = container,
        codecLabel = codec,
        rawCodecs = codecs,
        mimeType = mimeType,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        channels = channels,
        loudnessDb = loudnessDb,
        contentLengthBytes = contentLength,
        itag = itag,
        deliveryLabel = profileLabel.ifBlank { "Stream" },
    )
}

fun localFileStreamInfo(trackId: String, file: File, delivery: String): ActiveStreamInfo {
    val ext = file.extension.uppercase()
    val codec = when (ext) {
        "M4A", "MP4", "AAC" -> "AAC"
        "WEBM" -> "OPUS"
        else -> ext.ifBlank { "AUDIO" }
    }
    return ActiveStreamInfo(
        trackId = trackId,
        container = ext,
        codecLabel = codec,
        contentLengthBytes = file.takeIf { it.isFile }?.length(),
        deliveryLabel = delivery,
    )
}
