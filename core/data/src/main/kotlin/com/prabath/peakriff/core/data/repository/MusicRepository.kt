package com.prabath.peakriff.core.data.repository

import com.prabath.peakriff.core.model.AudioFolder
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.ListeningInsights
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.SavedQueueState
import com.prabath.peakriff.core.model.ScanSummary
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface MusicRepository {
    val isScanning: StateFlow<Boolean>

    fun observeVisibleTracks(): Flow<List<Track>>
    fun observeLocalTracks(): Flow<List<Track>>
    fun observeDownloadedTracks(): Flow<List<Track>>
    fun observeDownloads(): Flow<Map<String, DownloadRecord>>
    fun observeFavorites(): Flow<List<Track>>
    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<Track>>
    fun observeMostPlayed(limit: Int = 20): Flow<List<Track>>
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<Track>>
    fun observeListeningInsights(): Flow<ListeningInsights>
    fun searchTracks(query: String, scope: SearchScope = SearchScope.ALL): Flow<List<Track>>
    fun observeFolders(): Flow<List<AudioFolder>>

    suspend fun hasLocalTracks(): Boolean
    suspend fun scanLocalMedia(): ScanSummary
    suspend fun setFolderExcluded(folderPath: String, excluded: Boolean)
    suspend fun clearExcludedFolders()
    suspend fun toggleFavorite(track: Track): Boolean
    suspend fun recordPlay(trackId: String)
    suspend fun ensureTrackStored(track: Track)

    fun observePlaylists(): Flow<List<PlaylistSummary>>
    fun observePlaylistTracks(playlistId: String): Flow<List<Track>>
    suspend fun createPlaylist(name: String): String
    suspend fun createPlaylistWithTracks(name: String, tracks: List<Track>): String
    suspend fun renamePlaylist(playlistId: String, newName: String)
    suspend fun deletePlaylist(playlistId: String)
    suspend fun addTrackToPlaylist(playlistId: String, track: Track)
    suspend fun removeTrackFromPlaylist(playlistId: String, index: Int)
    suspend fun movePlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int)

    suspend fun saveQueue(tracks: List<Track>, currentIndex: Int, positionMs: Long)
    suspend fun restoreQueue(): SavedQueueState
}
