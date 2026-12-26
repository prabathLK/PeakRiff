package com.prabath.peakriff.core.common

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

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val message: String, val cause: Throwable? = null) : AppResult<Nothing>
}
