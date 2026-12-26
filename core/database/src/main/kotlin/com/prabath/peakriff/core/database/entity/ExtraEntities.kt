package com.prabath.peakriff.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val trackId: String,
    val filePath: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: String,
    val updatedAtEpochMs: Long,
)

data class DownloadWithTrackRow(
    val trackId: String,
    val filePath: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: String,
    val updatedAtEpochMs: Long,
    val trackTitle: String?,
    val trackArtist: String?,
)

fun DownloadEntity.toModel(): DownloadRecord = DownloadRecord(
    trackId = trackId,
    filePath = filePath,
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    status = DownloadStatus.entries.firstOrNull { it.name == status } ?: DownloadStatus.FAILED,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun DownloadWithTrackRow.toModel(): DownloadRecord = DownloadRecord(
    trackId = trackId,
    filePath = filePath,
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    status = DownloadStatus.entries.firstOrNull { it.name == status } ?: DownloadStatus.FAILED,
    updatedAtEpochMs = updatedAtEpochMs,
    title = trackTitle.orEmpty(),
    artist = trackArtist.orEmpty(),
)

@Entity(tableName = "lyrics_cache")
data class LyricsEntity(
    @PrimaryKey val trackId: String,
    val syncedLrc: String?,
    val plainLyrics: String?,
    val source: String,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "play_events",
    indices = [
        Index(value = ["playedAtEpochMs"]),
        Index(value = ["trackId"]),
    ],
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val playedAtEpochMs: Long,
)
