package com.prabath.peakriff.core.model

import androidx.compose.runtime.Immutable

@Immutable
data class PlaylistSummary(
    val id: String,
    val name: String,
    val trackCount: Int,
    val coverArtworkUri: String? = null,
    val primarySeed: Long = 0xFF5B6CFF,
    val secondarySeed: Long = 0xFF1EC8A5,
    val updatedAtEpochMs: Long = 0L,
) {
    val isSynced: Boolean get() = id.startsWith(REMOTE_PLAYLIST_PREFIX)

    companion object {
        const val REMOTE_PLAYLIST_PREFIX = "remote_pl_"
    }
}

@Immutable
data class AudioFolder(
    val path: String,
    val displayName: String,
    val trackCount: Int,
    val isExcluded: Boolean,
)

@Immutable
data class ScanSummary(
    val totalTracks: Int,
    val totalFolders: Int,
    val addedOrUpdated: Int,
    val removed: Int,
)

@Immutable
data class SavedQueueState(
    val tracks: List<Track>,
    val currentIndex: Int,
    val positionMs: Long,
)
