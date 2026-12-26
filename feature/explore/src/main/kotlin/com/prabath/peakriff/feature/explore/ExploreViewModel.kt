package com.prabath.peakriff.feature.explore

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prabath.peakriff.core.data.cache.CatalogCacheStore
import com.prabath.peakriff.core.data.repository.MusicRepository
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogSection
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.stream.CatalogProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class MoodTile(
    val id: String,
    @param:StringRes val labelRes: Int,
    val query: String,
    val startColor: Long,
    val endColor: Long,
)

@Immutable
data class ExploreUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val localResults: List<Track> = emptyList(),
    val onlineResults: List<Track> = emptyList(),
    val onlineCollections: List<CatalogCollection> = emptyList(),
    val homeSections: List<CatalogSection> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val preferredGenres: List<String> = emptyList(),
    val isSearchingOnline: Boolean = false,
    val onlineError: Boolean = false,
    val moods: List<MoodTile> = DefaultMoodTiles,
)

private val DefaultMoodTiles = listOf(
    MoodTile("phonk", R.string.explore_mood_phonk, "phonk funk drift music", 0xFFEC4899, 0xFF8B5CF6),
    MoodTile("calm", R.string.explore_mood_calm, "chill ambient instrumental", 0xFF0EA5E9, 0xFF14B8A6),
    MoodTile("focus", R.string.explore_mood_focus, "lofi study focus beats", 0xFF6366F1, 0xFF3B82F6),
    MoodTile("acoustic", R.string.explore_mood_acoustic, "acoustic guitar songs", 0xFFF97316, 0xFFF43F5E),
    MoodTile("electronic", R.string.explore_mood_electronic, "synthwave electronic music", 0xFF8B5CF6, 0xFFD946EF),
    MoodTile("workout", R.string.explore_mood_workout, "workout energy hits", 0xFFEF4444, 0xFFF59E0B),
    MoodTile("hiphop", R.string.explore_mood_hiphop, "hip hop rap hits", 0xFFF59E0B, 0xFFEA580C),
    MoodTile("rain", R.string.explore_mood_rain, "sinhala acoustic chill", 0xFF10B981, 0xFF059669),
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val catalogProvider: CatalogProvider,
    private val preferencesRepository: UserPreferencesRepository,
    private val catalogCacheStore: CatalogCacheStore,
) : ViewModel() {

    private val queryFlow = MutableStateFlow(catalogCacheStore.lastSearchQuery)
    private val scopeFlow = MutableStateFlow(catalogCacheStore.lastSearchScope)
    private val onlineResultsFlow = MutableStateFlow(catalogCacheStore.lastSearchResults)
    private val onlineCollectionsFlow = MutableStateFlow(catalogCacheStore.lastSearchCollections)
    private val isSearchingOnlineFlow = MutableStateFlow(false)
    private val onlineErrorFlow = MutableStateFlow(false)
    private var onlineSearchJob: Job? = null

    init {
        if (!catalogCacheStore.exploreLoaded) {
            fetchHomeSections()
        }
        viewModelScope.launch {
            catalogCacheStore.syncGeneration.drop(1).collect {
                if (!catalogCacheStore.exploreLoaded) {
                    fetchHomeSections()
                }
            }
        }
    }

    private fun fetchHomeSections() {
        viewModelScope.launch {
            runCatching { catalogProvider.loadHomeSections() }
                .onSuccess { catalogCacheStore.saveExploreHomeSections(it) }
        }
    }

    private val localResultsFlow = combine(
        queryFlow.debounce(120L),
        scopeFlow,
    ) { q, s -> q to s }
        .flatMapLatest { (q, s) ->
            if (q.isBlank()) flowOf(emptyList()) else musicRepository.searchTracks(q, s)
        }

    private val onlineStateFlow = combine(
        onlineResultsFlow,
        onlineCollectionsFlow,
        isSearchingOnlineFlow,
        onlineErrorFlow,
        catalogCacheStore.exploreHomeSections,
    ) { res, cols, loading, err, sections -> OnlineState(res, cols, loading, err, sections) }

    val uiState: StateFlow<ExploreUiState> = combine(
        queryFlow,
        scopeFlow,
        localResultsFlow,
        onlineStateFlow,
        preferencesRepository.preferences,
    ) { query, scope, local, online, prefs ->
        ExploreUiState(
            query = query,
            scope = scope,
            localResults = local,
            onlineResults = online.results,
            onlineCollections = online.collections,
            homeSections = online.sections,
            recentSearches = prefs.recentSearches.take(5),
            preferredGenres = prefs.preferredGenres,
            isSearchingOnline = online.loading,
            onlineError = online.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Lazily,
        initialValue = ExploreUiState(
            query = catalogCacheStore.lastSearchQuery,
            scope = catalogCacheStore.lastSearchScope,
            onlineResults = catalogCacheStore.lastSearchResults,
            onlineCollections = catalogCacheStore.lastSearchCollections,
            homeSections = catalogCacheStore.exploreHomeSections.value,
        ),
    )

    fun onQueryChange(value: String) {
        if (value == queryFlow.value) return
        queryFlow.value = value
        scheduleOnlineSearch(value, scopeFlow.value, immediate = false, force = false)
    }

    fun submitSearch(raw: String) {
        val trimmed = raw.trim()
        queryFlow.value = raw
        if (trimmed.length >= 2) {
            recordSearch(trimmed)
        }
        scheduleOnlineSearch(raw, scopeFlow.value, immediate = true, force = false)
    }

    fun recordSearch(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.length < 2) return
        viewModelScope.launch {
            preferencesRepository.addRecentSearch(trimmed)
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            preferencesRepository.removeRecentSearch(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            preferencesRepository.clearRecentSearches()
        }
    }

    fun selectScope(scope: SearchScope) {
        if (scope == scopeFlow.value) return
        scopeFlow.update { scope }
        if (queryFlow.value.isNotBlank()) {
            scheduleOnlineSearch(queryFlow.value, scope, immediate = true, force = false)
        }
    }

    fun retryOnlineSearch() {
        scheduleOnlineSearch(queryFlow.value, scopeFlow.value, immediate = true, force = true)
    }

    private fun scheduleOnlineSearch(
        raw: String,
        scope: SearchScope,
        immediate: Boolean = false,
        force: Boolean = false,
    ) {
        onlineSearchJob?.cancel()
        val trimmed = raw.trim()
        if (trimmed.length < 2) {
            onlineResultsFlow.value = emptyList()
            onlineCollectionsFlow.value = emptyList()
            isSearchingOnlineFlow.value = false
            onlineErrorFlow.value = false
            if (trimmed.isEmpty()) {
                catalogCacheStore.clearSearchResults()
            }
            return
        }
        if (
            !force &&
            !onlineErrorFlow.value &&
            catalogCacheStore.lastSearchCompleted &&
            catalogCacheStore.lastSearchQuery.equals(trimmed, ignoreCase = true) &&
            catalogCacheStore.lastSearchScope == scope
        ) {
            onlineResultsFlow.value = catalogCacheStore.lastSearchResults
            onlineCollectionsFlow.value = catalogCacheStore.lastSearchCollections
            isSearchingOnlineFlow.value = false
            return
        }
        onlineSearchJob = viewModelScope.launch {
            if (!immediate) delay(360L)
            isSearchingOnlineFlow.value = true
            onlineErrorFlow.value = false
            val isCollectionScope = scope == SearchScope.PLAYLISTS || scope == SearchScope.ALBUMS
            if (isCollectionScope) {
                runCatching { catalogProvider.searchCollections(trimmed, scope) }
                    .onSuccess { cols ->
                        onlineCollectionsFlow.value = cols
                        onlineResultsFlow.value = emptyList()
                        onlineErrorFlow.value = false
                        catalogCacheStore.saveSearchResults(trimmed, scope, emptyList(), cols)
                    }
                    .onFailure {
                        onlineCollectionsFlow.value = emptyList()
                        onlineResultsFlow.value = emptyList()
                        onlineErrorFlow.value = true
                    }
            } else {
                runCatching { catalogProvider.search(trimmed, scope) }
                    .onSuccess { tracks ->
                        onlineResultsFlow.value = tracks
                        onlineCollectionsFlow.value = emptyList()
                        onlineErrorFlow.value = false
                        catalogCacheStore.saveSearchResults(trimmed, scope, tracks, emptyList())
                    }
                    .onFailure {
                        onlineResultsFlow.value = emptyList()
                        onlineCollectionsFlow.value = emptyList()
                        onlineErrorFlow.value = true
                    }
            }
            isSearchingOnlineFlow.value = false
        }
    }

    private data class OnlineState(
        val results: List<Track>,
        val collections: List<CatalogCollection>,
        val loading: Boolean,
        val error: Boolean,
        val sections: List<CatalogSection>,
    )
}
