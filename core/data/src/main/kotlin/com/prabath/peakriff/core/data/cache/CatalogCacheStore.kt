package com.prabath.peakriff.core.data.cache

import com.prabath.peakriff.core.model.CatalogChip
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogSection
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogCacheStore @Inject constructor() {

    private val _exploreHomeSections = MutableStateFlow<List<CatalogSection>>(emptyList())
    val exploreHomeSections: StateFlow<List<CatalogSection>> = _exploreHomeSections.asStateFlow()

    private val _forYouTracks = MutableStateFlow<List<Track>>(emptyList())
    val forYouTracks: StateFlow<List<Track>> = _forYouTracks.asStateFlow()

    private val _tasteShelves = MutableStateFlow<List<CatalogSection>>(emptyList())
    val tasteShelves: StateFlow<List<CatalogSection>> = _tasteShelves.asStateFlow()

    private val _homeFeedChips = MutableStateFlow<List<CatalogChip>>(emptyList())
    val homeFeedChips: StateFlow<List<CatalogChip>> = _homeFeedChips.asStateFlow()

    private val _richHomeSections = MutableStateFlow<List<CatalogSection>>(emptyList())
    val richHomeSections: StateFlow<List<CatalogSection>> = _richHomeSections.asStateFlow()

    private val _syncGeneration = MutableStateFlow(0L)
    val syncGeneration: StateFlow<Long> = _syncGeneration.asStateFlow()

    private val moodFeedCache = ConcurrentHashMap<String, List<CatalogSection>>()
    private val collectionTracksCache = ConcurrentHashMap<String, List<Track>>()

    @Volatile var exploreLoaded: Boolean = false
        private set

    @Volatile var lastTasteFingerprint: String? = null
        private set

    @Volatile var lastSearchQuery: String = ""
        private set

    @Volatile var lastSearchScope: SearchScope = SearchScope.ALL
        private set

    @Volatile var lastSearchResults: List<Track> = emptyList()
        private set

    @Volatile var lastSearchCollections: List<CatalogCollection> = emptyList()
        private set

    @Volatile var lastSearchCompleted: Boolean = false
        private set

    fun saveExploreHomeSections(sections: List<CatalogSection>) {
        _exploreHomeSections.value = sections
        exploreLoaded = sections.isNotEmpty()
    }

    fun savePersonalizedHome(
        fingerprint: String,
        forYou: List<Track>,
        shelves: List<CatalogSection>,
    ) {
        lastTasteFingerprint = fingerprint
        _forYouTracks.value = forYou
        _tasteShelves.value = shelves
    }

    fun saveRichHome(
        fingerprint: String,
        chips: List<CatalogChip>,
        sections: List<CatalogSection>,
    ) {
        if (fingerprint.isNotBlank()) {
            lastTasteFingerprint = fingerprint
        }
        if (chips.isNotEmpty()) {
            _homeFeedChips.value = chips
        }
        _richHomeSections.value = sections
    }

    fun saveMoodFeed(moodId: String, sections: List<CatalogSection>) {
        if (sections.isNotEmpty()) {
            moodFeedCache[moodId] = sections
        }
    }

    fun getMoodFeed(moodId: String): List<CatalogSection>? = moodFeedCache[moodId]

    fun saveCollectionTracks(key: String, tracks: List<Track>) {
        if (key.isNotBlank() && tracks.isNotEmpty()) {
            collectionTracksCache[key] = tracks
        }
    }

    fun getCollectionTracks(key: String): List<Track>? = collectionTracksCache[key]

    fun saveSearchResults(
        query: String,
        scope: SearchScope,
        results: List<Track>,
        collections: List<CatalogCollection> = emptyList(),
    ) {
        lastSearchQuery = query
        lastSearchScope = scope
        lastSearchResults = results
        lastSearchCollections = collections
        lastSearchCompleted = true
    }

    fun clearSearchResults() {
        lastSearchQuery = ""
        lastSearchResults = emptyList()
        lastSearchCollections = emptyList()
        lastSearchCompleted = false
    }

    fun invalidatePersonalized() {
        lastTasteFingerprint = null
        _syncGeneration.value = _syncGeneration.value + 1L
    }

    fun invalidateForAccountChange() {
        exploreLoaded = false
        lastTasteFingerprint = null
        moodFeedCache.clear()
        collectionTracksCache.keys.removeIf { it.startsWith("local_mix:") || it.contains("RDTMAK") || it.startsWith("VLLM") }
        _exploreHomeSections.value = emptyList()
        _forYouTracks.value = emptyList()
        _tasteShelves.value = emptyList()
        _homeFeedChips.value = emptyList()
        _richHomeSections.value = emptyList()
        _syncGeneration.value = _syncGeneration.value + 1L
    }
}
