package com.prabath.peakriff.core.model

import androidx.compose.runtime.Immutable

@Immutable
data class PlaybackSnapshot(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

enum class AudioQuality(val estimatedKbps: Int) {
    DATA_SAVER(64),
    NORMAL(128),
    HIGH(192),
}

@Immutable
data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val stopAtEndOfTrack: Boolean = false,
)

enum class AudioVibePreset {
    NORMAL,
    SLOWED_REVERB,
    NIGHTCORE,
    VOCAL,
}

@Immutable
data class EqPreset(
    val id: String,
    val bandsDb: List<Float>,
)

object EqPresets {
    val bandLabels = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")
    val bandCenterHz = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    val all: List<EqPreset> = listOf(
        EqPreset("flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        EqPreset("bass", listOf(5.5f, 4.8f, 3.6f, 2.0f, 0.5f, 0f, 0.5f, 1.0f, 1.5f, 1.5f)),
        EqPreset("vocal", listOf(-2f, -1.5f, -0.5f, 1.5f, 3.5f, 4.2f, 3.8f, 2.0f, 0.5f, -0.5f)),
        EqPreset("acoustic", listOf(2.5f, 2.0f, 1.5f, 0.5f, 1.2f, 1.5f, 2.5f, 3.0f, 2.5f, 1.5f)),
        EqPreset("pop", listOf(-1f, 1.5f, 3.0f, 3.2f, 1.5f, -0.5f, -1f, 1.0f, 2.5f, 3.0f)),
        EqPreset("electronic", listOf(4.5f, 3.8f, 1.8f, 0f, -1.5f, 0.5f, 1.8f, 3.2f, 4.0f, 4.5f)),
        EqPreset("rock", listOf(3.8f, 2.8f, 1.2f, -1.0f, -1.5f, 0.5f, 2.2f, 3.5f, 3.8f, 3.2f)),
        EqPreset("night", listOf(-3.0f, -1.5f, 0.5f, 1.5f, 2.0f, 1.5f, 0.5f, -1.0f, -2.5f, -3.5f)),
    )
}

@Immutable
data class AudioFxState(
    val enabled: Boolean = false,
    val eqBandsDb: List<Float> = EqPresets.all.first().bandsDb,
    val activePresetId: String = "flat",
    val bassBoost: Float = 0f,
    val reverbPreset: Int = 0,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val vibe: AudioVibePreset = AudioVibePreset.NORMAL,
    val normalizeAudio: Boolean = false,
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

@Immutable
data class DownloadRecord(
    val trackId: String,
    val filePath: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: DownloadStatus,
    val updatedAtEpochMs: Long,
    val title: String = "",
    val artist: String = "",
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val displayTitle: String
        get() = title.ifBlank { trackId.removePrefix("online_") }
}

@Immutable
data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
)

@Immutable
data class LyricsDocument(
    val trackId: String,
    val syncedLines: List<LyricLine> = emptyList(),
    val plainText: String = "",
    val source: String = "",
    val isCachedOffline: Boolean = false,
) {
    val isSynced: Boolean get() = syncedLines.isNotEmpty()
    val isEmpty: Boolean get() = syncedLines.isEmpty() && plainText.isBlank()
}

@Immutable
data class SponsorSegment(
    val startMs: Long,
    val endMs: Long,
    val category: String,
)

@Immutable
data class ArtistPlayStat(
    val artist: String,
    val playCount: Int,
    val trackCount: Int,
)

@Immutable
data class ListeningInsights(
    val totalPlays: Int = 0,
    val todayPlays: Int = 0,
    val monthPlays: Int = 0,
    val lifetimePlays: Int = totalPlays,
    val totalTracksPlayed: Int = 0,
    val estimatedMinutes: Long = 0L,
    val topTrack: Track? = null,
    val topTracks: List<Track> = emptyList(),
    val topArtists: List<ArtistPlayStat> = emptyList(),
)

@Immutable
data class AccountSyncState(
    val isSyncing: Boolean = false,
    val lastSyncedEpochMs: Long = 0L,
    val syncedLikesCount: Int = 0,
    val syncedPlaylistsCount: Int = 0,
    val hasError: Boolean = false,
)

@Immutable
data class StorageStats(
    val imageCacheBytes: Long = 0L,
    val audioCacheBytes: Long = 0L,
    val downloadsBytes: Long = 0L,
    val downloadCount: Int = 0,
)

@Immutable
data class BackupSummary(
    val playlistsCount: Int,
    val favoritesCount: Int,
    val excludedFoldersCount: Int,
    val importedTracksMatched: Int = 0,
)
