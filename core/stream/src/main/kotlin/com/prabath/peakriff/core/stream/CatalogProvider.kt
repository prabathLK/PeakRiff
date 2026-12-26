package com.prabath.peakriff.core.stream

import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogSection
import com.prabath.peakriff.core.model.HomeCatalogFeed
import com.prabath.peakriff.core.model.RemotePlaylistSummary
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.Track

interface CatalogProvider {
    suspend fun loadHomeSections(): List<CatalogSection>
    suspend fun loadHomeFeed(params: String? = null, maxPages: Int = 3): HomeCatalogFeed =
        HomeCatalogFeed(sections = loadHomeSections())
    suspend fun search(query: String, scope: SearchScope = SearchScope.ALL): List<Track>
    suspend fun searchCollections(query: String, scope: SearchScope = SearchScope.PLAYLISTS): List<CatalogCollection> =
        emptyList()
    suspend fun suggestions(query: String): List<String>
    suspend fun fetchAccountProfile(): AccountProfile? = null
    suspend fun fetchLikedTracks(limit: Int = 200): List<Track> = emptyList()
    suspend fun fetchUserPlaylists(limit: Int = 40): List<RemotePlaylistSummary> = emptyList()
    suspend fun fetchPlaylistTracks(browseId: String, limit: Int = 200): List<Track> = emptyList()
    suspend fun fetchCollectionTracks(
        browseId: String? = null,
        playlistId: String? = null,
        limit: Int = 150,
    ): List<Track> = browseId?.let { fetchPlaylistTracks(it, limit) }.orEmpty()
    suspend fun fetchRelatedTracks(seedTrack: Track, limit: Int = 12): List<Track> = emptyList()
    suspend fun fetchListeningHistory(limit: Int = 40): List<Track> = emptyList()
    suspend fun setTrackLiked(remoteId: String, liked: Boolean): Boolean = false
}
