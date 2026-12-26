package com.prabath.peakriff.core.model

import androidx.compose.runtime.Immutable

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long,
    val contentUri: String? = null,
    val artworkUri: String? = null,
    val folderPath: String = "",
    val mimeType: String = "",
    val bitrateKbps: Int = 0,
    val primarySeed: Long = 0xFF5B6CFF,
    val secondarySeed: Long = 0xFF1EC8A5,
    val tertiarySeed: Long = 0xFF9333EA,
    val source: TrackSource = TrackSource.LOCAL,
    val isFavorite: Boolean = false,
    val dateAddedEpochMs: Long = 0L,
    val lastPlayedEpochMs: Long = 0L,
    val playCount: Int = 0,
) {
    val formatLabel: String
        get() {
            val lower = mimeType.lowercase()
            return when {
                lower.contains("flac") -> "FLAC"
                lower.contains("opus") -> "OPUS"
                lower.contains("wav") || lower.contains("x-wav") -> "WAV"
                lower.contains("mp4") || lower.contains("m4a") || lower.contains("aac") -> "M4A"
                lower.contains("ogg") -> "OGG"
                lower.contains("mpeg") || lower.contains("mp3") -> "MP3"
                else -> when (source) {
                    TrackSource.LOCAL -> "LOCAL"
                    TrackSource.OFFLINE_DOWNLOAD -> "OFFLINE"
                    TrackSource.ONLINE -> "STREAM"
                    TrackSource.PREVIEW -> "PREVIEW"
                }
            }
        }
}

enum class TrackSource {
    LOCAL,
    OFFLINE_DOWNLOAD,
    ONLINE,
    PREVIEW,
}
