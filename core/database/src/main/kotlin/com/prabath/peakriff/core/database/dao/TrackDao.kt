package com.prabath.peakriff.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.prabath.peakriff.core.database.entity.FolderCountRow
import com.prabath.peakriff.core.database.entity.TrackEntity
import com.prabath.peakriff.core.database.entity.TrackUserMeta
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {

    @Query(
        """
        SELECT * FROM tracks
        WHERE source = 'OFFLINE_DOWNLOAD'
        ORDER BY dateAddedEpochMs DESC
        """,
    )
    fun observeDownloadedTracks(): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE playCount > 0
          AND (source != 'LOCAL' OR LOWER(TRIM(folderPath)) NOT IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders))
        ORDER BY playCount DESC, lastPlayedEpochMs DESC
        LIMIT :limit
        """,
    )
    fun observeMostPlayed(limit: Int = 50): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM tracks WHERE source = 'LOCAL'")
    suspend fun countLocal(): Int

    @Query("SELECT COALESCE(SUM(playCount), 0) FROM tracks")
    fun observeTotalPlayCount(): Flow<Int>

    @Query("SELECT * FROM tracks")
    suspend fun getAllSnapshot(): List<TrackEntity>

    @Query("UPDATE tracks SET isFavorite = 1 WHERE id IN (:ids)")
    suspend fun markFavorites(ids: List<String>)

    @Query("UPDATE tracks SET isFavorite = :isFavorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: String, isFavorite: Boolean)

    @Query(
        """
        UPDATE tracks
        SET source = 'OFFLINE_DOWNLOAD', contentUri = :fileUri
        WHERE id = :trackId
        """,
    )
    suspend fun markOfflineDownload(trackId: String, fileUri: String)

    @Query(
        """
        UPDATE tracks
        SET source = 'ONLINE', contentUri = :streamUri
        WHERE id = :trackId AND source = 'OFFLINE_DOWNLOAD'
        """,
    )
    suspend fun revertOfflineToOnline(trackId: String, streamUri: String)

    @Query(
        """
        UPDATE tracks
        SET playCount = :playCount, lastPlayedEpochMs = :lastPlayed
        WHERE id = :trackId AND playCount < :playCount
        """,
    )
    suspend fun mergePlayStats(trackId: String, playCount: Int, lastPlayed: Long)

    @Query(
        """
        SELECT * FROM tracks
        WHERE (source = 'LOCAL' AND LOWER(TRIM(folderPath)) NOT IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders))
           OR source = 'OFFLINE_DOWNLOAD'
        ORDER BY title COLLATE NOCASE ASC
        """,
    )
    fun observeVisibleTracks(): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE source = 'LOCAL' AND LOWER(TRIM(folderPath)) NOT IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders)
        ORDER BY title COLLATE NOCASE ASC
        """,
    )
    fun observeVisibleLocalTracks(): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE isFavorite = 1
          AND (source != 'LOCAL' OR LOWER(TRIM(folderPath)) NOT IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders))
        ORDER BY title COLLATE NOCASE ASC
        """,
    )
    fun observeFavorites(): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE lastPlayedEpochMs > 0
          AND (source != 'LOCAL' OR LOWER(TRIM(folderPath)) NOT IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders))
        ORDER BY lastPlayedEpochMs DESC
        LIMIT :limit
        """,
    )
    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE (source = 'LOCAL' AND LOWER(TRIM(folderPath)) NOT IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders))
           OR source = 'OFFLINE_DOWNLOAD'
        ORDER BY dateAddedEpochMs DESC
        LIMIT :limit
        """,
    )
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE (
            (source = 'LOCAL' AND LOWER(TRIM(folderPath)) NOT IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders))
            OR source = 'OFFLINE_DOWNLOAD'
          )
          AND (
            rowid IN (SELECT docid FROM tracks_fts WHERE tracks_fts MATCH :ftsQuery)
            OR title LIKE :likeQuery ESCAPE '\'
            OR artist LIKE :likeQuery ESCAPE '\'
            OR album LIKE :likeQuery ESCAPE '\'
          )
        ORDER BY title COLLATE NOCASE ASC
        LIMIT 80
        """,
    )
    fun searchTracksWithFts(
        ftsQuery: String,
        likeQuery: String,
    ): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE (
            (source = 'LOCAL' AND LOWER(TRIM(folderPath)) NOT IN (SELECT LOWER(TRIM(folderPath)) FROM excluded_folders))
            OR source = 'OFFLINE_DOWNLOAD'
          )
          AND (
            title LIKE :likeQuery ESCAPE '\'
            OR artist LIKE :likeQuery ESCAPE '\'
            OR album LIKE :likeQuery ESCAPE '\'
          )
        ORDER BY title COLLATE NOCASE ASC
        LIMIT 80
        """,
    )
    fun searchTracksLike(likeQuery: String): Flow<List<TrackEntity>>

    @Query("SELECT DISTINCT folderPath FROM tracks WHERE source = 'LOCAL'")
    suspend fun getAllLocalFolderPaths(): List<String>

    @Query(
        """
        SELECT folderPath, COUNT(*) AS trackCount
        FROM tracks
        WHERE source = 'LOCAL'
        GROUP BY folderPath
        ORDER BY folderPath COLLATE NOCASE ASC
        """,
    )
    fun observeLocalFolders(): Flow<List<FolderCountRow>>

    @Query("SELECT id, isFavorite, lastPlayedEpochMs, playCount FROM tracks WHERE source = 'LOCAL'")
    suspend fun getLocalUserMeta(): List<TrackUserMeta>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<TrackEntity>

    @Upsert
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Upsert
    suspend fun upsert(track: TrackEntity)

    @Query("SELECT id FROM tracks WHERE source = 'LOCAL'")
    suspend fun getAllLocalIds(): List<String>

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>): Int

    @Query("DELETE FROM tracks WHERE source = 'LOCAL'")
    suspend fun deleteAllLocal(): Int

    @Query("UPDATE tracks SET isFavorite = NOT isFavorite WHERE id = :trackId")
    suspend fun toggleFavorite(trackId: String)

    @Query(
        """
        UPDATE tracks
        SET playCount = playCount + 1, lastPlayedEpochMs = :playedAtEpochMs
        WHERE id = :trackId
        """,
    )
    suspend fun recordPlay(trackId: String, playedAtEpochMs: Long)
}
