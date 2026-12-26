package com.prabath.peakriff.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.prabath.peakriff.core.model.PlaylistSummary

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["trackId"])],
)
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val position: Int,
    val addedAtEpochMs: Long,
)

data class PlaylistSummaryRow(
    val id: String,
    val name: String,
    val trackCount: Int,
    val coverArtworkUri: String?,
    val primarySeed: Long?,
    val secondarySeed: Long?,
    val updatedAtEpochMs: Long,
)

fun PlaylistSummaryRow.toModel(): PlaylistSummary = PlaylistSummary(
    id = id,
    name = name,
    trackCount = trackCount,
    coverArtworkUri = coverArtworkUri,
    primarySeed = primarySeed ?: 0xFF5B6CFF,
    secondarySeed = secondarySeed ?: 0xFF1EC8A5,
    updatedAtEpochMs = updatedAtEpochMs,
)

@Entity(tableName = "queue_entries")
data class QueueEntryEntity(
    @PrimaryKey val position: Int,
    val trackId: String,
)

@Entity(tableName = "excluded_folders")
data class ExcludedFolderEntity(
    @PrimaryKey val folderPath: String,
)
