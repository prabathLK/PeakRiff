package com.prabath.peakriff.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.prabath.peakriff.core.database.entity.DownloadEntity
import com.prabath.peakriff.core.database.entity.DownloadWithTrackRow
import com.prabath.peakriff.core.database.entity.LyricsEntity
import com.prabath.peakriff.core.database.entity.PlayEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query(
        """
        SELECT
            d.trackId,
            d.filePath,
            d.bytesDownloaded,
            d.totalBytes,
            d.status,
            d.updatedAtEpochMs,
            t.title AS trackTitle,
            t.artist AS trackArtist
        FROM downloads d
        LEFT JOIN tracks t ON t.id = d.trackId
        ORDER BY d.updatedAtEpochMs DESC
        """,
    )
    fun observeAllWithTrack(): Flow<List<DownloadWithTrackRow>>

    @Query("SELECT * FROM downloads WHERE trackId = :trackId LIMIT 1")
    suspend fun getById(trackId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED'")
    suspend fun getCompleted(): List<DownloadEntity>

    @Upsert
    suspend fun upsert(entity: DownloadEntity)

    @Query("DELETE FROM downloads WHERE trackId = :trackId")
    suspend fun deleteById(trackId: String)

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}

@Dao
interface LyricsDao {

    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getById(trackId: String): LyricsEntity?

    @Upsert
    suspend fun upsert(entity: LyricsEntity)

    @Query("DELETE FROM lyrics_cache WHERE trackId = :trackId")
    suspend fun deleteById(trackId: String)

    @Query("DELETE FROM lyrics_cache")
    suspend fun clearAll()
}

@Dao
interface PlayEventDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: PlayEventEntity)

    @Query("SELECT COUNT(*) FROM play_events WHERE playedAtEpochMs >= :sinceEpochMs")
    fun observeCountSince(sinceEpochMs: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM play_events")
    fun observeTotalCount(): Flow<Int>

    @Query("DELETE FROM play_events")
    suspend fun clearAll()
}
