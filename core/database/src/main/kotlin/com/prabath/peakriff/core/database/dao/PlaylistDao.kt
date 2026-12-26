package com.prabath.peakriff.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.prabath.peakriff.core.database.entity.ExcludedFolderEntity
import com.prabath.peakriff.core.database.entity.PlaylistEntity
import com.prabath.peakriff.core.database.entity.PlaylistSummaryRow
import com.prabath.peakriff.core.database.entity.PlaylistTrackCrossRef
import com.prabath.peakriff.core.database.entity.QueueEntryEntity
import com.prabath.peakriff.core.database.entity.TrackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Query(
        """
        SELECT
            p.id,
            p.name,
            COUNT(pt.trackId) AS trackCount,
            (
                SELECT t.artworkUri FROM playlist_tracks pt2
                INNER JOIN tracks t ON t.id = pt2.trackId
                WHERE pt2.playlistId = p.id
                ORDER BY pt2.position ASC
                LIMIT 1
            ) AS coverArtworkUri,
            (
                SELECT t.primarySeed FROM playlist_tracks pt2
                INNER JOIN tracks t ON t.id = pt2.trackId
                WHERE pt2.playlistId = p.id
                ORDER BY pt2.position ASC
                LIMIT 1
            ) AS primarySeed,
            (
                SELECT t.secondarySeed FROM playlist_tracks pt2
                INNER JOIN tracks t ON t.id = pt2.trackId
                WHERE pt2.playlistId = p.id
                ORDER BY pt2.position ASC
                LIMIT 1
            ) AS secondarySeed,
            p.updatedAtEpochMs
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId
        GROUP BY p.id
        ORDER BY p.updatedAtEpochMs DESC
        """,
    )
    fun observePlaylistSummaries(): Flow<List<PlaylistSummaryRow>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """,
    )
    fun observePlaylistTracks(playlistId: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAtEpochMs ASC")
    suspend fun getAllPlaylists(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistRefs(playlistId: String): List<PlaylistTrackCrossRef>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: String): Int

    @Upsert
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET name = :name, updatedAtEpochMs = :updatedAt WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: String, name: String, updatedAt: Long)

    @Query("UPDATE playlists SET updatedAtEpochMs = :updatedAt WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: String, updatedAt: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("DELETE FROM playlists WHERE id LIKE :prefix")
    suspend fun deletePlaylistsWithPrefix(prefix: String)

    @Query("SELECT id FROM playlists WHERE id LIKE :prefix")
    suspend fun getPlaylistIdsWithPrefix(prefix: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRefs(refs: List<PlaylistTrackCrossRef>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistRefs(playlistId: String)

    @Transaction
    suspend fun replacePlaylistTracks(playlist: PlaylistEntity, trackIds: List<String>, nowMs: Long) {
        upsertPlaylist(playlist)
        clearPlaylistRefs(playlist.id)
        if (trackIds.isNotEmpty()) {
            insertRefs(
                trackIds.mapIndexed { index, trackId ->
                    PlaylistTrackCrossRef(
                        playlistId = playlist.id,
                        trackId = trackId,
                        position = index,
                        addedAtEpochMs = nowMs,
                    )
                },
            )
        }
    }

    @Transaction
    suspend fun appendTrack(playlistId: String, trackId: String, nowMs: Long) {
        val nextPosition = getMaxPosition(playlistId) + 1
        insertRefs(
            listOf(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = trackId,
                    position = nextPosition,
                    addedAtEpochMs = nowMs,
                ),
            ),
        )
        touchPlaylist(playlistId, nowMs)
    }

    @Transaction
    suspend fun removeAt(playlistId: String, index: Int, nowMs: Long) {
        val current = getPlaylistRefs(playlistId).toMutableList()
        if (index !in current.indices) return
        current.removeAt(index)
        val reindexed = current.mapIndexed { pos, ref -> ref.copy(position = pos) }
        clearPlaylistRefs(playlistId)
        if (reindexed.isNotEmpty()) insertRefs(reindexed)
        touchPlaylist(playlistId, nowMs)
    }

    @Transaction
    suspend fun moveTrack(playlistId: String, fromIndex: Int, toIndex: Int, nowMs: Long) {
        val current = getPlaylistRefs(playlistId).toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        val reindexed = current.mapIndexed { pos, ref -> ref.copy(position = pos) }
        clearPlaylistRefs(playlistId)
        insertRefs(reindexed)
        touchPlaylist(playlistId, nowMs)
    }
}

@Dao
interface QueueDao {

    @Query(
        """
        SELECT t.* FROM queue_entries q
        INNER JOIN tracks t ON t.id = q.trackId
        ORDER BY q.position ASC
        """,
    )
    suspend fun getSavedQueueTracks(): List<TrackEntity>

    @Query(
        """
        DELETE FROM queue_entries
        WHERE trackId NOT IN (SELECT id FROM tracks)
           OR trackId IN (
               SELECT id FROM tracks
               WHERE source = 'LOCAL'
                 AND LOWER(TRIM(folderPath)) IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders)
           )
        """,
    )
    suspend fun deleteExcludedOrMissingLocal()

    @Query("DELETE FROM queue_entries")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<QueueEntryEntity>)

    @Transaction
    suspend fun replaceQueue(trackIds: List<String>) {
        clear()
        if (trackIds.isNotEmpty()) {
            insertAll(trackIds.mapIndexed { index, id -> QueueEntryEntity(index, id) })
        }
    }
}

@Dao
interface FolderFilterDao {

    @Query("SELECT folderPath FROM excluded_folders")
    fun observeExcludedFolders(): Flow<List<String>>

    @Query("SELECT folderPath FROM excluded_folders")
    suspend fun getExcludedFoldersNow(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun exclude(folder: ExcludedFolderEntity)

    @Query("DELETE FROM excluded_folders WHERE LOWER(TRIM(folderPath)) = LOWER(TRIM(:folderPath))")
    suspend fun include(folderPath: String)

    @Query("DELETE FROM excluded_folders")
    suspend fun clearAll()
}
