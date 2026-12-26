package com.prabath.peakriff.desktop.data

import com.prabath.peakriff.core.model.AccountSyncState
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.CatalogProvider
import com.prabath.peakriff.core.stream.StreamTrackIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

class DesktopAccountSyncManager(
    private val sessionStore: DesktopSessionStore,
    private val catalogProvider: CatalogProvider,
    private val storage: DesktopStorage,
    private val errorReporter: DesktopErrorReporter,
    private val onSyncCompleted: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private val _syncState = MutableStateFlow(AccountSyncState())
    val syncState: StateFlow<AccountSyncState> = _syncState.asStateFlow()

    init {
        val savedTs = storage.preferences.value.lastAccountSyncEpochMs
        if (savedTs > 0L && sessionStore.isSignedIn.value) {
            _syncState.update { it.copy(lastSyncedEpochMs = savedTs) }
        }
    }

    suspend fun syncNow(force: Boolean = false, reportErrors: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        if (!sessionStore.isSignedIn.value) return@withContext false
        val now = System.currentTimeMillis()
        val last = maxOf(_syncState.value.lastSyncedEpochMs, storage.preferences.value.lastAccountSyncEpochMs)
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
            val failures = mutableListOf<Pair<String, Throwable>>()

            val profileRes = runCatching { catalogProvider.fetchAccountProfile() }
            profileRes.onSuccess { profile ->
                if (profile != null && sessionStore.isSignedIn.value) {
                    sessionStore.saveAccountProfile(profile)
                    anySucceeded = true
                }
            }.onFailure { failures.add("profile" to it) }

            if (!sessionStore.isSignedIn.value) return@withContext false

            val likedRes = runCatching { catalogProvider.fetchLikedTracks(limit = 200) }
            likedRes.onSuccess { likedTracks ->
                if (likedTracks.isNotEmpty() || anySucceeded) {
                    storage.mergeTracksPreservingLocal(likedTracks, markFavorite = true)
                    likesCount = likedTracks.size
                    anySucceeded = true
                }
            }.onFailure { failures.add("liked songs" to it) }

            if (!sessionStore.isSignedIn.value) return@withContext false

            val playlistsRes = runCatching { catalogProvider.fetchUserPlaylists(limit = 40) }
            playlistsRes.onSuccess { remotePlaylists ->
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
                        storage.mergeTracksPreservingLocal(tracks, markFavorite = false)
                        val localId = "${PlaylistSummary.REMOTE_PLAYLIST_PREFIX}${summary.browseId}"
                        syncedIds.add(localId)
                        storage.upsertRemotePlaylist(
                            id = localId,
                            name = summary.title,
                            trackIds = tracks.map { it.id }.distinct(),
                            coverArtworkUri = summary.coverArtworkUri ?: tracks.firstOrNull()?.artworkUri,
                            updatedAtMs = now,
                        )
                    }
                }
                if (remotePlaylists.isNotEmpty() && syncedIds.isNotEmpty()) {
                    storage.remotePlaylistIds()
                        .filter { it !in syncedIds }
                        .forEach { storage.deletePlaylist(it) }
                }
                playlistsCount = syncedIds.size
                anySucceeded = true
            }.onFailure { failures.add("playlists" to it) }

            if (!sessionStore.isSignedIn.value) return@withContext false

            if (anySucceeded) {
                val finishedAt = System.currentTimeMillis()
                storage.updatePreferences { it.copy(lastAccountSyncEpochMs = finishedAt) }
                _syncState.value = AccountSyncState(
                    isSyncing = false,
                    lastSyncedEpochMs = finishedAt,
                    syncedLikesCount = likesCount,
                    syncedPlaylistsCount = playlistsCount,
                    hasError = false,
                )
                onSyncCompleted()
            } else {
                val primaryErr = failures.firstOrNull()?.second
                    ?: IOException("The server did not return account profile, liked songs, or playlists. Your session cookie may be expired or incomplete.")
                _syncState.update { it.copy(isSyncing = false, hasError = true) }
                if (reportErrors) {
                    errorReporter.report(
                        category = ErrorCategory.SYNC,
                        title = "Account sync failed",
                        fallbackSummary = "Could not sync account data",
                        throwable = primaryErr,
                        contextNote = "Steps attempted: ${failures.joinToString(", ") { it.first }.ifBlank { "profile, liked songs, playlists" }}",
                    )
                }
            }
            anySucceeded
        } finally {
            running.set(false)
            if (_syncState.value.isSyncing) {
                _syncState.update { it.copy(isSyncing = false) }
            }
        }
    }

    fun pushFavoriteChangeAsync(track: Track, isNowFavorite: Boolean) {
        if (!sessionStore.isSignedIn.value) return
        if (track.source != TrackSource.ONLINE && track.source != TrackSource.OFFLINE_DOWNLOAD) return
        val remoteId = StreamTrackIds.toRemoteId(track.id) ?: return
        scope.launch {
            runCatching {
                val ok = catalogProvider.setTrackLiked(remoteId, isNowFavorite)
                if (!ok) {
                    errorReporter.reportMessage(
                        category = ErrorCategory.SYNC,
                        title = "Like sync rejected",
                        summary = "Saved locally, but remote like update was not confirmed",
                        reason = "The remote music service did not confirm the ${if (isNowFavorite) "like" else "unlike"} request. Your change is still saved locally on this device.",
                        contextNote = "Track: ${track.title}",
                        showBanner = false,
                    )
                }
            }.onFailure { err ->
                errorReporter.report(
                    category = ErrorCategory.SYNC,
                    title = "Couldn't sync favorite",
                    fallbackSummary = "Saved locally, but failed to sync like",
                    throwable = err,
                    contextNote = "Track: ${track.title}",
                    showBanner = false,
                )
            }
        }
    }

    fun onSignOut() {
        storage.deletePlaylistsWithPrefix(PlaylistSummary.REMOTE_PLAYLIST_PREFIX)
        storage.updatePreferences { it.copy(lastAccountSyncEpochMs = 0L) }
        _syncState.value = AccountSyncState()
    }

    fun release() {
        scope.cancel()
    }

    private companion object {
        const val AUTO_SYNC_INTERVAL_MS = 10 * 60_000L
    }
}
