package com.prabath.peakriff.core.data.repository

import android.content.Context
import android.provider.MediaStore
import androidx.core.net.toUri
import com.prabath.peakriff.core.common.IoDispatcher
import com.prabath.peakriff.core.data.scanner.LocalAudioScanner
import com.prabath.peakriff.core.database.SearchQueryFormatter
import com.prabath.peakriff.core.database.dao.DownloadDao
import com.prabath.peakriff.core.database.dao.FolderFilterDao
import com.prabath.peakriff.core.database.dao.PlayEventDao
import com.prabath.peakriff.core.database.dao.PlaylistDao
import com.prabath.peakriff.core.database.dao.QueueDao
import com.prabath.peakriff.core.database.dao.TrackDao
import com.prabath.peakriff.core.database.entity.ExcludedFolderEntity
import com.prabath.peakriff.core.database.entity.PlayEventEntity
import com.prabath.peakriff.core.database.entity.PlaylistEntity
import com.prabath.peakriff.core.database.entity.toEntity
import com.prabath.peakriff.core.database.entity.toModel
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.ArtistPlayStat
import com.prabath.peakriff.core.model.AudioFolder
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.ListeningInsights
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.SavedQueueState
import com.prabath.peakriff.core.model.ScanSummary
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultMusicRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao,
    private val queueDao: QueueDao,
    private val folderFilterDao: FolderFilterDao,
    private val downloadDao: DownloadDao,
    private val playEventDao: PlayEventDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val scanner: LocalAudioScanner,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : MusicRepository {

    private val _isScanning = MutableStateFlow(false)
    override val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()
    private val folderPrefs by lazy {
        context.getSharedPreferences(FOLDER_PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun observeVisibleTracks(): Flow<List<Track>> =
        trackDao.observeVisibleTracks().map { list -> list.map { it.toModel() } }

    override fun observeLocalTracks(): Flow<List<Track>> =
        trackDao.observeVisibleLocalTracks().map { list -> list.map { it.toModel() } }

    override fun observeDownloadedTracks(): Flow<List<Track>> =
        trackDao.observeDownloadedTracks().map { list -> list.map { it.toModel() } }

    override fun observeDownloads(): Flow<Map<String, DownloadRecord>> =
        downloadDao.observeAllWithTrack().map { list -> list.associate { it.trackId to it.toModel() } }

    override fun observeFavorites(): Flow<List<Track>> =
        trackDao.observeFavorites().map { list -> list.map { it.toModel() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeListeningInsights(): Flow<ListeningInsights> =
        observeLocalDayTicker().flatMapLatest { today ->
            val zone = ZoneId.systemDefault()
            val startOfTodayMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val startOfMonthMs = today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
            combine(
                trackDao.observeMostPlayed(limit = 100),
                trackDao.observeTotalPlayCount(),
                playEventDao.observeCountSince(startOfTodayMs),
                playEventDao.observeCountSince(startOfMonthMs),
            ) { entities, totalDbPlays, todayPlays, monthPlays ->
                val tracks = entities.map { it.toModel() }
                val sumTop100 = tracks.sumOf { it.playCount }
                val lifetimePlays = maxOf(totalDbPlays, sumTop100, todayPlays, monthPlays)
                val totalMs = tracks.sumOf { it.playCount.toLong() * it.durationMs.coerceAtLeast(0L) }
                val artists = tracks
                    .groupBy { it.artist.ifBlank { "Unknown Artist" } }
                    .map { (artist, group) ->
                        ArtistPlayStat(
                            artist = artist,
                            playCount = group.sumOf { it.playCount },
                            trackCount = group.size,
                        )
                    }
                    .sortedByDescending { it.playCount }
                    .take(8)
                ListeningInsights(
                    totalPlays = lifetimePlays,
                    todayPlays = todayPlays,
                    monthPlays = monthPlays,
                    lifetimePlays = lifetimePlays,
                    totalTracksPlayed = tracks.size,
                    estimatedMinutes = totalMs / 60_000L,
                    topTrack = tracks.firstOrNull(),
                    topTracks = tracks.take(10),
                    topArtists = artists,
                )
            }
        }.flowOn(ioDispatcher)

    private fun observeLocalDayTicker(): Flow<LocalDate> = flow {
        while (true) {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            emit(today)
            val nextMidnightMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val delayMs = (nextMidnightMs - System.currentTimeMillis() + 500L).coerceAtLeast(1_000L)
            delay(delayMs)
        }
    }

    override suspend fun hasLocalTracks(): Boolean = withContext(ioDispatcher) {
        trackDao.countLocal() > 0
    }

    override fun observeRecentlyPlayed(limit: Int): Flow<List<Track>> =
        trackDao.observeRecentlyPlayed(limit).map { list -> list.map { it.toModel() } }

    override fun observeMostPlayed(limit: Int): Flow<List<Track>> =
        trackDao.observeMostPlayed(limit).map { list -> list.map { it.toModel() } }

    override fun observeRecentlyAdded(limit: Int): Flow<List<Track>> =
        trackDao.observeRecentlyAdded(limit).map { list -> list.map { it.toModel() } }

    override fun searchTracks(query: String, scope: SearchScope): Flow<List<Track>> {
        val trimmed = query.trim()
        if (trimmed.length < 2 || scope == SearchScope.PLAYLISTS) return flowOf(emptyList())
        val fts = SearchQueryFormatter.buildFtsPrefixQuery(trimmed)
        val like = SearchQueryFormatter.buildLikePattern(trimmed)
        val terms = trimmed.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val sourceFlow = if (fts.isNotEmpty()) {
            trackDao.searchTracksWithFts(fts, like)
        } else {
            trackDao.searchTracksLike(like)
        }
        return sourceFlow.map { entities ->
            entities.asSequence()
                .map { it.toModel() }
                .filter { it.source == TrackSource.LOCAL || it.source == TrackSource.OFFLINE_DOWNLOAD }
                .filter { track ->
                    val haystack = when (scope) {
                        SearchScope.ALL -> "${track.title} ${track.artist} ${track.album}"
                        SearchScope.TRACKS -> track.title
                        SearchScope.ARTISTS -> track.artist
                        SearchScope.ALBUMS -> track.album
                        SearchScope.PLAYLISTS -> ""
                    }.lowercase()
                    terms.all { term -> haystack.contains(term) }
                }
                .take(60)
                .filter { verifyTrackFileExists(it) }
                .toList()
        }.flowOn(ioDispatcher)
    }

    private fun verifyTrackFileExists(track: Track): Boolean {
        val uriString = track.contentUri?.takeIf { it.isNotBlank() } ?: return false
        return when {
            uriString.startsWith("file://") -> {
                val path = runCatching { uriString.toUri().path }.getOrNull() ?: return false
                val file = File(path)
                file.isFile && file.length() > 0L
            }
            uriString.startsWith("content://") -> {
                runCatching {
                    context.contentResolver.query(
                        uriString.toUri(),
                        arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.SIZE),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (!cursor.moveToFirst()) return@use false
                        val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                        sizeCol < 0 || cursor.getLong(sizeCol) > 0L
                    } ?: false
                }.getOrDefault(false)
            }
            else -> false
        }
    }

    override fun observeFolders(): Flow<List<AudioFolder>> = combine(
        trackDao.observeLocalFolders(),
        folderFilterDao.observeExcludedFolders(),
    ) { rows, excluded ->
        val excludedKeys = excluded.mapTo(HashSet(excluded.size)) { LocalAudioScanner.normalizeFolderKey(it) }
        rows.map { row ->
            val clean = LocalAudioScanner.normalizeFolderPath(row.folderPath)
            val display = clean.substringAfterLast('/').ifBlank { clean }
            AudioFolder(
                path = clean,
                displayName = display,
                trackCount = row.trackCount,
                isExcluded = LocalAudioScanner.normalizeFolderKey(clean) in excludedKeys,
            )
        }
    }

    override suspend fun scanLocalMedia(): ScanSummary = withContext(ioDispatcher) {
        if (!_isScanning.compareAndSet(false, true)) {
            val current = trackDao.getAllLocalIds().size
            return@withContext ScanSummary(current, 0, 0, 0)
        }
        try {
            val scanned = scanner.scan()
            val existingMeta = trackDao.getLocalUserMeta().associateBy { it.id }
            val entities = scanned.map { track ->
                val meta = existingMeta[track.id]
                track.toEntity().copy(
                    folderPath = LocalAudioScanner.normalizeFolderPath(track.folderPath),
                    isFavorite = meta?.isFavorite ?: false,
                    lastPlayedEpochMs = meta?.lastPlayedEpochMs ?: 0L,
                    playCount = meta?.playCount ?: 0,
                )
            }
            val existingIds = existingMeta.keys
            val scannedIds = entities.mapTo(HashSet(entities.size)) { it.id }
            val removedIds = existingIds.filter { it !in scannedIds }

            val excludedKeys = folderFilterDao.getExcludedFoldersNow()
                .mapTo(HashSet()) { LocalAudioScanner.normalizeFolderKey(it) }
            val autoApplied = folderPrefs.getBoolean(KEY_AUTO_MUSIC_V1, false)
            val seenKeys = if (autoApplied) {
                HashSet(folderPrefs.getStringSet(KEY_SEEN_FOLDERS, emptySet()).orEmpty())
            } else {
                HashSet()
            }
            val includedKeys = HashSet(folderPrefs.getStringSet(KEY_INCLUDED_FOLDERS, emptySet()).orEmpty())
            val distinctFolders = entities.map { it.folderPath }.distinctBy { LocalAudioScanner.normalizeFolderKey(it) }
            for (folder in distinctFolders) {
                val key = LocalAudioScanner.normalizeFolderKey(folder)
                if (
                    key !in seenKeys &&
                    key !in includedKeys &&
                    key !in excludedKeys &&
                    !LocalAudioScanner.isDefaultIncludedFolder(folder)
                ) {
                    folderFilterDao.exclude(ExcludedFolderEntity(folder))
                    excludedKeys.add(key)
                }
                seenKeys.add(key)
            }
            folderPrefs.edit()
                .putStringSet(KEY_SEEN_FOLDERS, seenKeys)
                .putBoolean(KEY_AUTO_MUSIC_V1, true)
                .commit()

            entities.chunked(UPSERT_CHUNK_SIZE).forEach { chunk ->
                trackDao.upsertAll(chunk)
            }
            var removedCount = 0
            if (entities.isEmpty() && existingIds.isNotEmpty()) {
                removedCount = trackDao.deleteAllLocal()
            } else {
                removedIds.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                    removedCount += trackDao.deleteByIds(chunk)
                }
            }
            queueDao.deleteExcludedOrMissingLocal()

            val visibleEntities = entities.filter { LocalAudioScanner.normalizeFolderKey(it.folderPath) !in excludedKeys }
            val folderCount = visibleEntities.mapTo(HashSet()) { it.folderPath }.size
            ScanSummary(
                totalTracks = visibleEntities.size,
                totalFolders = folderCount,
                addedOrUpdated = visibleEntities.size,
                removed = removedCount,
            )
        } finally {
            _isScanning.value = false
        }
    }

    override suspend fun setFolderExcluded(folderPath: String, excluded: Boolean) {
        withContext(ioDispatcher) {
            val clean = LocalAudioScanner.normalizeFolderPath(folderPath)
            val key = LocalAudioScanner.normalizeFolderKey(clean)
            val seenKeys = HashSet(folderPrefs.getStringSet(KEY_SEEN_FOLDERS, emptySet()).orEmpty())
            val includedKeys = HashSet(folderPrefs.getStringSet(KEY_INCLUDED_FOLDERS, emptySet()).orEmpty())
            seenKeys.add(key)
            if (excluded) {
                includedKeys.remove(key)
                folderFilterDao.exclude(ExcludedFolderEntity(clean))
                queueDao.deleteExcludedOrMissingLocal()
            } else {
                includedKeys.add(key)
                folderFilterDao.include(clean)
            }
            folderPrefs.edit()
                .putStringSet(KEY_SEEN_FOLDERS, seenKeys)
                .putStringSet(KEY_INCLUDED_FOLDERS, includedKeys)
                .putBoolean(KEY_AUTO_MUSIC_V1, true)
                .commit()
        }
    }

    override suspend fun clearExcludedFolders() {
        withContext(ioDispatcher) {
            val allKeys = trackDao.getAllLocalFolderPaths()
                .map { LocalAudioScanner.normalizeFolderKey(it) }
            val seenKeys = HashSet(folderPrefs.getStringSet(KEY_SEEN_FOLDERS, emptySet()).orEmpty())
            val includedKeys = HashSet(folderPrefs.getStringSet(KEY_INCLUDED_FOLDERS, emptySet()).orEmpty())
            seenKeys.addAll(allKeys)
            includedKeys.addAll(allKeys)
            folderPrefs.edit()
                .putStringSet(KEY_SEEN_FOLDERS, seenKeys)
                .putStringSet(KEY_INCLUDED_FOLDERS, includedKeys)
                .putBoolean(KEY_AUTO_MUSIC_V1, true)
                .commit()
            folderFilterDao.clearAll()
        }
    }

    override suspend fun toggleFavorite(track: Track): Boolean = withContext(ioDispatcher) {
        if (track.source == TrackSource.PREVIEW) return@withContext false
        val existing = trackDao.getById(track.id)
        if (existing == null) {
            trackDao.upsert(
                track.toEntity().copy(
                    isFavorite = true,
                    dateAddedEpochMs = System.currentTimeMillis(),
                ),
            )
            true
        } else {
            val next = !existing.isFavorite
            trackDao.setFavorite(track.id, next)
            next
        }
    }

    override suspend fun recordPlay(trackId: String) {
        withContext(ioDispatcher) {
            val prefs = preferencesRepository.preferences.first()
            if (!prefs.incognitoMode) {
                val now = System.currentTimeMillis()
                trackDao.recordPlay(trackId, now)
                playEventDao.insert(PlayEventEntity(trackId = trackId, playedAtEpochMs = now))
            }
        }
    }

    override suspend fun ensureTrackStored(track: Track) {
        withContext(ioDispatcher) {
            val existing = trackDao.getById(track.id)
            if (existing == null) {
                trackDao.upsert(track.toEntity())
            }
        }
    }

    override fun observePlaylists(): Flow<List<PlaylistSummary>> =
        playlistDao.observePlaylistSummaries().map { rows -> rows.map { it.toModel() } }

    override fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        playlistDao.observePlaylistTracks(playlistId).map { list -> list.map { it.toModel() } }

    override suspend fun createPlaylist(name: String): String = withContext(ioDispatcher) {
        val clean = name.trim().ifBlank { "Untitled Playlist" }
        val now = System.currentTimeMillis()
        val id = "pl_${UUID.randomUUID()}"
        playlistDao.upsertPlaylist(
            PlaylistEntity(
                id = id,
                name = clean,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
        id
    }

    override suspend fun createPlaylistWithTracks(name: String, tracks: List<Track>): String =
        withContext(ioDispatcher) {
            val clean = name.trim().ifBlank { "Untitled Playlist" }
            val now = System.currentTimeMillis()
            val id = "pl_${UUID.randomUUID()}"
            val persistable = tracks.filter { it.source != TrackSource.PREVIEW }.distinctBy { it.id }
            persistable.forEach { ensureTrackStored(it) }
            playlistDao.replacePlaylistTracks(
                playlist = PlaylistEntity(
                    id = id,
                    name = clean,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                ),
                trackIds = persistable.map { it.id },
                nowMs = now,
            )
            id
        }

    override suspend fun renamePlaylist(playlistId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        withContext(ioDispatcher) {
            playlistDao.renamePlaylist(playlistId, clean, System.currentTimeMillis())
        }
    }

    override suspend fun deletePlaylist(playlistId: String) {
        withContext(ioDispatcher) { playlistDao.deletePlaylist(playlistId) }
    }

    override suspend fun addTrackToPlaylist(playlistId: String, track: Track) {
        withContext(ioDispatcher) {
            if (track.source != TrackSource.PREVIEW) {
                ensureTrackStored(track)
                playlistDao.appendTrack(playlistId, track.id, System.currentTimeMillis())
            }
        }
    }

    override suspend fun removeTrackFromPlaylist(playlistId: String, index: Int) {
        withContext(ioDispatcher) {
            playlistDao.removeAt(playlistId, index, System.currentTimeMillis())
        }
    }

    override suspend fun movePlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        withContext(ioDispatcher) {
            playlistDao.moveTrack(playlistId, fromIndex, toIndex, System.currentTimeMillis())
        }
    }

    override suspend fun saveQueue(tracks: List<Track>, currentIndex: Int, positionMs: Long) {
        withContext(ioDispatcher) {
            val persistable = tracks.filter { it.source != TrackSource.PREVIEW }
            persistable.forEach { ensureTrackStored(it) }
            queueDao.replaceQueue(persistable.map { it.id })
            val clampedIndex = if (persistable.isEmpty()) 0 else currentIndex.coerceIn(0, persistable.lastIndex)
            preferencesRepository.savePlaybackBookmark(clampedIndex, positionMs.coerceAtLeast(0L))
        }
    }

    override suspend fun restoreQueue(): SavedQueueState = withContext(ioDispatcher) {
        val tracks = queueDao.getSavedQueueTracks().map { it.toModel() }
        val prefs = preferencesRepository.preferences.first()
        val index = if (tracks.isEmpty()) 0 else prefs.lastQueueIndex.coerceIn(0, tracks.lastIndex)
        SavedQueueState(
            tracks = tracks,
            currentIndex = index,
            positionMs = prefs.lastQueuePositionMs.coerceAtLeast(0L),
        )
    }

    private companion object {
        const val UPSERT_CHUNK_SIZE = 250
        const val DELETE_CHUNK_SIZE = 450
        const val FOLDER_PREFS_NAME = "peakriff_folder_state"
        const val KEY_SEEN_FOLDERS = "seen_folders"
        const val KEY_INCLUDED_FOLDERS = "included_folders"
        const val KEY_AUTO_MUSIC_V1 = "auto_music_only_v1"
    }
}
