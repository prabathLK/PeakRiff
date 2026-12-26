package com.prabath.peakriff.core.database.entity

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["source"]),
        Index(value = ["folderPath"]),
        Index(value = ["isFavorite"]),
        Index(value = ["lastPlayedEpochMs"]),
    ],
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: String?,
    val artworkUri: String?,
    val folderPath: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val primarySeed: Long,
    val secondarySeed: Long,
    val tertiarySeed: Long,
    val source: String,
    val isFavorite: Boolean,
    val dateAddedEpochMs: Long,
    val lastPlayedEpochMs: Long,
    val playCount: Int,
)

@Fts4(
    contentEntity = TrackEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61,
)
@Entity(tableName = "tracks_fts")
data class TrackFtsEntity(
    val title: String,
    val artist: String,
    val album: String,
)

data class TrackUserMeta(
    val id: String,
    val isFavorite: Boolean,
    val lastPlayedEpochMs: Long,
    val playCount: Int,
)

data class FolderCountRow(
    val folderPath: String,
    val trackCount: Int,
)

fun TrackEntity.toModel(): Track = Track(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    contentUri = contentUri,
    artworkUri = artworkUri,
    folderPath = folderPath,
    mimeType = mimeType,
    bitrateKbps = bitrateKbps,
    primarySeed = primarySeed,
    secondarySeed = secondarySeed,
    tertiarySeed = tertiarySeed,
    source = TrackSource.entries.firstOrNull { it.name == source } ?: TrackSource.LOCAL,
    isFavorite = isFavorite,
    dateAddedEpochMs = dateAddedEpochMs,
    lastPlayedEpochMs = lastPlayedEpochMs,
    playCount = playCount,
)

fun Track.toEntity(): TrackEntity = TrackEntity(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    contentUri = contentUri,
    artworkUri = artworkUri,
    folderPath = folderPath,
    mimeType = mimeType,
    bitrateKbps = bitrateKbps,
    primarySeed = primarySeed,
    secondarySeed = secondarySeed,
    tertiarySeed = tertiarySeed,
    source = source.name,
    isFavorite = isFavorite,
    dateAddedEpochMs = dateAddedEpochMs,
    lastPlayedEpochMs = lastPlayedEpochMs,
    playCount = playCount,
)
