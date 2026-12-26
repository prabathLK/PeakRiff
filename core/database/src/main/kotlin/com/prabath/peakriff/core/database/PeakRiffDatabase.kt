package com.prabath.peakriff.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.prabath.peakriff.core.database.dao.DownloadDao
import com.prabath.peakriff.core.database.dao.FolderFilterDao
import com.prabath.peakriff.core.database.dao.LyricsDao
import com.prabath.peakriff.core.database.dao.PlayEventDao
import com.prabath.peakriff.core.database.dao.PlaylistDao
import com.prabath.peakriff.core.database.dao.QueueDao
import com.prabath.peakriff.core.database.dao.TrackDao
import com.prabath.peakriff.core.database.entity.DownloadEntity
import com.prabath.peakriff.core.database.entity.ExcludedFolderEntity
import com.prabath.peakriff.core.database.entity.LyricsEntity
import com.prabath.peakriff.core.database.entity.PlayEventEntity
import com.prabath.peakriff.core.database.entity.PlaylistEntity
import com.prabath.peakriff.core.database.entity.PlaylistTrackCrossRef
import com.prabath.peakriff.core.database.entity.QueueEntryEntity
import com.prabath.peakriff.core.database.entity.TrackEntity
import com.prabath.peakriff.core.database.entity.TrackFtsEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        TrackEntity::class,
        TrackFtsEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        QueueEntryEntity::class,
        ExcludedFolderEntity::class,
        DownloadEntity::class,
        LyricsEntity::class,
        PlayEventEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class PeakRiffDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun queueDao(): QueueDao
    abstract fun folderFilterDao(): FolderFilterDao
    abstract fun downloadDao(): DownloadDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun playEventDao(): PlayEventDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `downloads` (
                `trackId` TEXT NOT NULL,
                `filePath` TEXT NOT NULL,
                `bytesDownloaded` INTEGER NOT NULL,
                `totalBytes` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `updatedAtEpochMs` INTEGER NOT NULL,
                PRIMARY KEY(`trackId`)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `lyrics_cache` (
                `trackId` TEXT NOT NULL,
                `syncedLrc` TEXT,
                `plainLyrics` TEXT,
                `source` TEXT NOT NULL,
                `updatedAtEpochMs` INTEGER NOT NULL,
                PRIMARY KEY(`trackId`)
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `play_events` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `trackId` TEXT NOT NULL,
                `playedAtEpochMs` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_events_playedAtEpochMs` ON `play_events` (`playedAtEpochMs`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_events_trackId` ON `play_events` (`trackId`)")
    }
}

object SearchQueryFormatter {
    private val tokenSplit = Regex("[\\s\\p{Punct}]+")

    fun buildFtsPrefixQuery(raw: String): String {
        val tokens = raw.trim()
            .split(tokenSplit)
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.length <= 48 }
            .take(8)
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(separator = " ") { "$it*" }
    }

    fun buildLikePattern(raw: String): String {
        val escaped = raw.trim()
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return "%$escaped%"
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): PeakRiffDatabase = Room.databaseBuilder(
        context,
        PeakRiffDatabase::class.java,
        "peakriff.db",
    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
        .build()

    @Provides
    fun provideTrackDao(db: PeakRiffDatabase): TrackDao = db.trackDao()

    @Provides
    fun providePlaylistDao(db: PeakRiffDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideQueueDao(db: PeakRiffDatabase): QueueDao = db.queueDao()

    @Provides
    fun provideFolderFilterDao(db: PeakRiffDatabase): FolderFilterDao = db.folderFilterDao()

    @Provides
    fun provideDownloadDao(db: PeakRiffDatabase): DownloadDao = db.downloadDao()

    @Provides
    fun provideLyricsDao(db: PeakRiffDatabase): LyricsDao = db.lyricsDao()

    @Provides
    fun providePlayEventDao(db: PeakRiffDatabase): PlayEventDao = db.playEventDao()
}
