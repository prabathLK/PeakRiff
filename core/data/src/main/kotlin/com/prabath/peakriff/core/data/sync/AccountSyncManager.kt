package com.prabath.peakriff.core.data.sync

import com.prabath.peakriff.core.common.ApplicationScope
import com.prabath.peakriff.core.common.IoDispatcher
import com.prabath.peakriff.core.data.cache.CatalogCacheStore
import com.prabath.peakriff.core.database.dao.PlaylistDao
import com.prabath.peakriff.core.database.dao.TrackDao
import com.prabath.peakriff.core.database.entity.PlaylistEntity
import com.prabath.peakriff.core.database.entity.toEntity
import com.prabath.peakriff.core.datastore.EncryptedSessionStore
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.AccountSyncState
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.CatalogProvider
import com.prabath.peakriff.core.stream.StreamTrackIds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountSyncManager @Inject constructor(
    private val sessionStore: EncryptedSessionStore,
    private val catalogProvider: CatalogProvider,
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val catalogCacheStore: CatalogCacheStore,
    @param:ApplicationScope private val appScope: CoroutineScope,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val running = AtomicBoolean(false)
    private val _syncState = MutableStateFlow(AccountSyncState())
    val syncState: StateFlow<AccountSyncState> = _syncState.asStateFlow()

    init {
        appScope.launch(ioDispatcher) {
            val savedTs = runCatching { preferencesRepository.preferences.first().lastAccountSyncEpochMs }.getOrDefault(0L)
            if (savedTs > 0L && sessionStore.isSignedIn.value) {
                _syncState.update { it.copy(lastSyncedEpochMs = savedTs) }
            }
        }
    }

    suspend fun syncNow(force: Boolean = false): Boolean = withContext(ioDispatcher) {
        if (!sessionStore.isSignedIn.value) return@withContext false
        val now = System.currentTimeMillis()
        val last = maxOf(
            _syncState.value.lastSyncedEpochMs,
            runCatching { preferencesRepository.preferences.first().lastAccountSyncEpochMs }.getOrDefault(0L),
        )
        if (!force && last > 0L && now - last < AUTO_SYNC_INTERVAL_MS) {
            _syncState.update { it.copy(lastSyncedEpochMs = last) }
            return@withContext true
        }
        if (!running.compareAndSet(false, true)) return@withContext false
        _syncState.update { it.copy(isSyncing = true, hasError = false) }
        try {
            var anySucceeded = false
            var likesCount = _syncState.value.syncedLikesCount
            var playlistsCount = _syncState.value.syncedPlaylistsCount

            val profile = runCatching { catalogProvider.fetchAccountProfile() }.getOrNull()
            if (profile != null && sessionStore.isSignedIn.value) {
                sessionStore.saveAccountProfile(profile)
                anySucceeded = true
            }

            if (!sessionStore.isSignedIn.value) return@withContext false

            val likedResult = runCatching { catalogProvider.fetchLikedTracks(limit = 200) }
            likedResult.getOrNull()?.let { likedTracks ->
                if (likedTracks.isNotEmpty() || anySucceeded) {
                    mergeTracksPreservingLocal(likedTracks, markFavorite = true)
                    likesCount = likedTracks.size
                    anySucceeded = true
                }
            }

            if (!sessionStore.isSignedIn.value) return@withContext false

            val playlistsResult = runCatching { catalogProvider.fetchUserPlaylists(limit = 40) }
            playlistsResult.getOrNull()?.let { remotePlaylists ->
                val semaphore = Semaphore(permits = 3)
                val syncedIds = HashSet<String>()
                coroutineScope {
                    remotePlaylists.map { summary ->
                        async {
                            semaphore.withPermit {
                                val tracks = runCatching {
                                    catalogProvider.fetchPlaylistTracks(summary.browseId, limit = 150)
                                }.getOrNull() ?: return@withPermit null
                                summary to tracks
                            }
                        }
                    }.awaitAll().filterNotNull().forEach { (summary, tracks) ->
                        if (!sessionStore.isSignedIn.value) return@forEach
                        mergeTracksPreservingLocal(tracks, markFavorite = false)
                        val localId = "${PlaylistSummary.REMOTE_PLAYLIST_PREFIX}${summary.browseId}"
                        syncedIds.add(localId)
                        playlistDao.replacePlaylistTracks(
                            playlist = PlaylistEntity(
                                id = localId,
                                name = summary.title,
                                createdAtEpochMs = now,
                                updatedAtEpochMs = now,
                            ),
                            trackIds = tracks.map { it.id }.distinct(),
                            nowMs = now,
                        )
                    }
                }
                if (remotePlaylists.isNotEmpty() && syncedIds.isNotEmpty()) {
                    val existingRemoteIds = playlistDao.getPlaylistIdsWithPrefix(
                        "${PlaylistSummary.REMOTE_PLAYLIST_PREFIX}%",
                    )
                    existingRemoteIds.filter { it !in syncedIds }.forEach { obsoleteId ->
                        playlistDao.deletePlaylist(obsoleteId)
                    }
                }
                playlistsCount = syncedIds.size
                anySucceeded = true
            }

            if (!sessionStore.isSignedIn.value) return@withContext false

            if (anySucceeded) {
                val finishedAt = System.currentTimeMillis()
                preferencesRepository.setLastAccountSyncEpochMs(finishedAt)
                catalogCacheStore.invalidatePersonalized()
                _syncState.value = AccountSyncState(
                    isSyncing = false,
                    lastSyncedEpochMs = finishedAt,
                    syncedLikesCount = likesCount,
                    syncedPlaylistsCount = playlistsCount,
                    hasError = false,
                )
            } else {
                _syncState.update { it.copy(isSyncing = false, hasError = true) }
            }
            anySucceeded
        } finally {
            running.set(false)
        }
    }

    fun pushFavoriteChangeAsync(track: Track, isNowFavorite: Boolean) {
        if (!sessionStore.isSignedIn.value) return
        if (track.source != TrackSource.ONLINE && track.source != TrackSource.OFFLINE_DOWNLOAD) return
        val remoteId = StreamTrackIds.toRemoteId(track.id) ?: return
        appScope.launch(ioDispatcher) {
            runCatching { catalogProvider.setTrackLiked(remoteId, isNowFavorite) }
        }
    }

    suspend fun onSignOut() = withContext(ioDispatcher) {
        runCatching {
            playlistDao.deletePlaylistsWithPrefix("${PlaylistSummary.REMOTE_PLAYLIST_PREFIX}%")
        }
        runCatching { preferencesRepository.setLastAccountSyncEpochMs(0L) }
        catalogCacheStore.invalidateForAccountChange()
        _syncState.value = AccountSyncState()
    }

    private suspend fun mergeTracksPreservingLocal(tracks: List<Track>, markFavorite: Boolean) {
        if (tracks.isEmpty()) return
        val existing = trackDao.getByIds(tracks.map { it.id }).associateBy { it.id }
        val toUpsert = tracks.distinctBy { it.id }.map { incoming ->
            val current = existing[incoming.id]
            if (current == null) {
                incoming.toEntity().copy(
                    isFavorite = markFavorite || incoming.isFavorite,
                )
            } else {
                current.copy(
                    title = incoming.title.ifBlank { current.title },
                    artist = incoming.artist.ifBlank { current.artist },
                    artworkUri = incoming.artworkUri ?: current.artworkUri,
                    durationMs = if (current.durationMs > 0L) current.durationMs else incoming.durationMs,
                    isFavorite = current.isFavorite || markFavorite,
                )
            }
        }
        toUpsert.chunked(200).forEach { trackDao.upsertAll(it) }
    }

    private companion object {
        const val AUTO_SYNC_INTERVAL_MS = 10 * 60_000L
    }
}
