package com.prabath.peakriff.feature.home

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prabath.peakriff.core.data.cache.CatalogCacheStore
import com.prabath.peakriff.core.data.repository.MusicRepository
import com.prabath.peakriff.core.datastore.EncryptedSessionStore
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.CatalogChip
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogCollectionKind
import com.prabath.peakriff.core.model.CatalogSection
import com.prabath.peakriff.core.model.CatalogSectionLayout
import com.prabath.peakriff.core.model.HomeCatalogFeed
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.stream.CatalogProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.abs

enum class HomeFeedFilter(@param:StringRes val labelRes: Int) {
    ALL(R.string.home_filter_all),
    RECENT(R.string.home_filter_recent),
    ADDED(R.string.home_filter_added),
    FAVORITES(R.string.home_filter_favorites),
}

@Immutable
data class HomeUiState(
    @param:StringRes val greetingRes: Int = resolveGreetingRes(),
    val selectedFilter: HomeFeedFilter = HomeFeedFilter.ALL,
    val moodChips: List<CatalogChip> = DefaultMoodChips,
    val selectedMoodId: String? = null,
    val isLoadingMood: Boolean = false,
    val allTracks: List<Track> = emptyList(),
    val recentlyPlayed: List<Track> = emptyList(),
    val mostPlayed: List<Track> = emptyList(),
    val recentlyAdded: List<Track> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val feedSections: List<CatalogSection> = emptyList(),
    val isLoadingPersonalized: Boolean = false,
    val isScanning: Boolean = false,
) {
    val hasLocalLibrary: Boolean get() = allTracks.isNotEmpty()

    val quickPicks: List<Track>
        get() = when {
            selectedMoodId != null -> emptyList()
            recentlyPlayed.isNotEmpty() || mostPlayed.isNotEmpty() ->
                (recentlyPlayed + mostPlayed).distinctBy { it.id }.take(6)
            else -> emptyList()
        }

    val visibleTracks: List<Track>
        get() = when {
            !hasLocalLibrary -> emptyList()
            selectedFilter == HomeFeedFilter.ALL -> allTracks
            selectedFilter == HomeFeedFilter.RECENT -> recentlyPlayed
            selectedFilter == HomeFeedFilter.ADDED -> recentlyAdded
            else -> favorites
        }
}

private val DefaultMoodChips: List<CatalogChip> = listOf(
    CatalogChip("mood_relax", "Relax", queryFallback = "relax chill music"),
    CatalogChip("mood_energize", "Energize", queryFallback = "energize upbeat hits"),
    CatalogChip("mood_workout", "Workout", queryFallback = "workout phonk bass"),
    CatalogChip("mood_focus", "Focus", queryFallback = "lofi study focus beats"),
    CatalogChip("mood_sleep", "Sleep", queryFallback = "sleep ambient instrumental"),
    CatalogChip("mood_sad", "Sad", queryFallback = "sad emotional songs"),
    CatalogChip("mood_romance", "Romance", queryFallback = "romantic acoustic songs"),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val sessionStore: EncryptedSessionStore,
    private val catalogProvider: CatalogProvider,
    private val catalogCacheStore: CatalogCacheStore,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(HomeFeedFilter.ALL)
    private val greetingOffset = MutableStateFlow(kotlin.random.Random.nextInt(12))
    private var lastGreetingHour = LocalTime.now().hour
    private val selectedMoodChip = MutableStateFlow<CatalogChip?>(null)
    private val moodSections = MutableStateFlow<List<CatalogSection>>(emptyList())
    private val isLoadingMood = MutableStateFlow(false)
    private val isLoadingPersonalized = MutableStateFlow(false)

    private var personalizeJob: Job? = null
    private var moodJob: Job? = null

    private val libraryFlow = combine(
        musicRepository.observeVisibleTracks(),
        musicRepository.observeRecentlyPlayed(limit = 16),
        musicRepository.observeMostPlayed(limit = 16),
        musicRepository.observeRecentlyAdded(limit = 24),
        musicRepository.observeFavorites(),
    ) { all, recent, most, added, favs ->
        LibraryPart(all, recent, most, added, favs)
    }

    private val moodStateFlow = combine(
        selectedMoodChip,
        moodSections,
        isLoadingMood,
    ) { chip, sections, loading ->
        MoodPart(chip, sections, loading)
    }

    private val personalizedFlow = combine(
        catalogCacheStore.homeFeedChips,
        catalogCacheStore.richHomeSections,
        isLoadingPersonalized,
        preferencesRepository.preferences,
        musicRepository.observePlaylists(),
    ) { serverChips, sections, loading, prefs, playlists ->
        PersonalizedPart(serverChips, sections, loading, prefs.preferredGenres, playlists)
    }

    private val filterAndGreetingFlow = combine(
        selectedFilter,
        greetingOffset,
    ) { filter, offset -> filter to offset }

    val uiState: StateFlow<HomeUiState> = combine(
        filterAndGreetingFlow,
        libraryFlow,
        personalizedFlow,
        moodStateFlow,
        musicRepository.isScanning,
    ) { (filter, offset), lib, pers, mood, scanning ->
        val mergedChips = buildMergedChips(pers.serverChips, pers.genres)
        val activeSections = if (mood.chip != null) {
            mood.sections
        } else if (pers.sections.isNotEmpty()) {
            pers.sections
        } else {
            val localSeed = (lib.mostPlayed.take(6) + lib.favs.take(6)).distinctBy { it.id }
            if (localSeed.isNotEmpty()) {
                listOf(
                    CatalogSection(
                        id = "you_like_local",
                        title = "You Like",
                        layout = if (localSeed.size >= 4) CatalogSectionLayout.TRACK_PAGES else CatalogSectionLayout.CAROUSEL,
                        tracks = localSeed,
                    ),
                )
            } else {
                emptyList()
            }
        }
        HomeUiState(
            greetingRes = resolveGreetingRes(offset),
            selectedFilter = filter,
            moodChips = mergedChips,
            selectedMoodId = mood.chip?.id,
            isLoadingMood = mood.loading,
            allTracks = lib.all,
            recentlyPlayed = lib.recent,
            mostPlayed = lib.mostPlayed,
            recentlyAdded = lib.added,
            favorites = lib.favs,
            playlists = pers.playlists,
            feedSections = activeSections,
            isLoadingPersonalized = pers.loading,
            isScanning = scanning,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Lazily,
        initialValue = HomeUiState(
            greetingRes = resolveGreetingRes(greetingOffset.value),
            moodChips = buildMergedChips(catalogCacheStore.homeFeedChips.value, emptyList()),
            feedSections = catalogCacheStore.richHomeSections.value,
        ),
    )

    init {
        viewModelScope.launch {
            combine(
                preferencesRepository.preferences,
                musicRepository.observeMostPlayed(limit = 10),
                musicRepository.observeFavorites(),
                catalogCacheStore.syncGeneration,
            ) { prefs, most, favs, gen ->
                val topArtists = most.asSequence()
                    .map { it.artist.trim() }
                    .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
                    .distinct()
                    .take(3)
                    .toList()
                val genres = prefs.preferredGenres.take(6)
                val searches = prefs.recentSearches.take(2)
                val fp = buildString {
                    append(if (sessionStore.isSignedIn.value) "s" else "g")
                    append('|')
                    append(genres.joinToString(","))
                    append('|')
                    append(searches.joinToString(","))
                    append('|')
                    append(topArtists.joinToString(","))
                    append('|')
                    append(gen)
                }
                TasteTrigger(fp, genres, searches, topArtists, most, favs)
            }
                .distinctUntilChanged { a, b -> a.fingerprint == b.fingerprint }
                .collect { trigger ->
                    loadRichHome(trigger, force = false)
                }
        }
    }

    fun refreshGreeting(forceCycle: Boolean = false) {
        val nowHour = LocalTime.now().hour
        if (forceCycle || nowHour != lastGreetingHour) {
            lastGreetingHour = nowHour
            greetingOffset.update { it + 1 }
        }
    }

    fun selectFilter(filter: HomeFeedFilter) {
        selectedFilter.update { filter }
    }

    fun selectMoodChip(chip: CatalogChip?) {
        val current = selectedMoodChip.value
        val target = if (chip == null || chip.id == current?.id) null else chip
        selectedMoodChip.value = target
        moodJob?.cancel()
        if (target == null) {
            moodSections.value = emptyList()
            isLoadingMood.value = false
            return
        }
        val cached = catalogCacheStore.getMoodFeed(target.id)
        if (!cached.isNullOrEmpty()) {
            moodSections.value = cached
            isLoadingMood.value = false
            return
        }
        moodJob = viewModelScope.launch {
            isLoadingMood.value = true
            moodSections.value = emptyList()
            try {
                val loaded = buildList<CatalogSection> {
                    if (!target.params.isNullOrBlank()) {
                        val feed = runCatching { catalogProvider.loadHomeFeed(params = target.params, maxPages = 2) }
                            .getOrDefault(HomeCatalogFeed())
                        addAll(feed.sections)
                    }
                    if (isEmpty()) {
                        val query = target.queryFallback ?: "${target.title} music"
                        val tracks = runCatching { catalogProvider.search(query, SearchScope.TRACKS) }
                            .getOrDefault(emptyList())
                            .distinctBy { it.id }
                        if (tracks.isNotEmpty()) {
                            add(
                                CatalogSection(
                                    id = "mood_tracks_${target.id}",
                                    title = target.title,
                                    layout = CatalogSectionLayout.TRACK_PAGES,
                                    tracks = tracks.take(16),
                                ),
                            )
                        }
                        val collections = runCatching { catalogProvider.searchCollections(query, SearchScope.PLAYLISTS) }
                            .getOrDefault(emptyList())
                        if (collections.isNotEmpty()) {
                            add(
                                CatalogSection(
                                    id = "mood_pl_${target.id}",
                                    title = "${target.title} playlists",
                                    layout = CatalogSectionLayout.CAROUSEL,
                                    collections = collections.take(10),
                                ),
                            )
                        }
                    }
                }
                if (selectedMoodChip.value?.id == target.id) {
                    moodSections.value = loaded
                    catalogCacheStore.saveMoodFeed(target.id, loaded)
                }
            } finally {
                if (selectedMoodChip.value?.id == target.id) {
                    isLoadingMood.value = false
                }
            }
        }
    }

    fun refreshPersonalized() {
        refreshGreeting(forceCycle = true)
        val activeMood = selectedMoodChip.value
        if (activeMood != null) {
            selectedMoodChip.value = null
            selectMoodChip(activeMood)
            return
        }
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val most = musicRepository.observeMostPlayed(limit = 10).first()
            val favs = musicRepository.observeFavorites().first()
            val topArtists = most.asSequence()
                .map { it.artist.trim() }
                .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
                .distinct()
                .take(3)
                .toList()
            val genres = prefs.preferredGenres.take(6)
            val searches = prefs.recentSearches.take(2)
            val fp = "${if (sessionStore.isSignedIn.value) "s" else "g"}|${genres.joinToString(",")}|${searches.joinToString(",")}|${topArtists.joinToString(",")}|${catalogCacheStore.syncGeneration.value}"
            loadRichHome(TasteTrigger(fp, genres, searches, topArtists, most, favs), force = true)
        }
    }

    private fun buildMergedChips(serverChips: List<CatalogChip>, genres: List<String>): List<CatalogChip> {
        val seen = HashSet<String>()
        val out = mutableListOf<CatalogChip>()
        val base = if (serverChips.isNotEmpty()) serverChips else DefaultMoodChips
        for (chip in base) {
            if (seen.add(chip.title.lowercase())) out.add(chip)
        }
        for (genre in genres.take(4)) {
            val clean = genre.trim()
            if (clean.isNotEmpty() && seen.add(clean.lowercase())) {
                out.add(
                    CatalogChip(
                        id = "genre_${clean.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                        title = clean,
                        params = null,
                        queryFallback = "$clean music",
                    ),
                )
            }
        }
        return out.take(12)
    }

    private fun loadRichHome(trigger: TasteTrigger, force: Boolean) {
        val cachedSections = catalogCacheStore.richHomeSections.value
        if (!force && catalogCacheStore.lastTasteFingerprint == trigger.fingerprint && cachedSections.isNotEmpty()) {
            return
        }
        personalizeJob?.cancel()
        personalizeJob = viewModelScope.launch {
            isLoadingPersonalized.value = true
            try {
                val signedIn = sessionStore.isSignedIn.value
                val genreSeeds = trigger.genres.take(2)
                val primaryGenre = genreSeeds.firstOrNull()
                val searchSeed = trigger.recentSearches.firstOrNull { q ->
                    genreSeeds.none { it.equals(q, ignoreCase = true) }
                }
                val topArtist = trigger.topArtists.firstOrNull()
                val seedKeyword = primaryGenre ?: topArtist ?: searchSeed ?: "phonk funk"

                val assembled = coroutineScope {
                    val serverHomeDeferred = async {
                        runCatching { catalogProvider.loadHomeFeed(params = null, maxPages = 3) }
                            .getOrDefault(HomeCatalogFeed())
                    }
                    val historyDeferred: Deferred<List<Track>>? = if (signedIn) {
                        async {
                            runCatching { catalogProvider.fetchListeningHistory(limit = 16) }
                                .getOrDefault(emptyList())
                        }
                    } else {
                        null
                    }
                    val genreDeferreds = genreSeeds.map { genre ->
                        async {
                            val q = if (genre.contains("music", true) || genre.contains("songs", true)) genre else "$genre music"
                            val tracks = runCatching { catalogProvider.search(q, SearchScope.TRACKS) }
                                .getOrDefault(emptyList())
                                .distinctBy { it.id }
                                .take(16)
                            genre to tracks
                        }
                    }
                    val searchDeferred: Deferred<List<Track>>? = searchSeed?.let { q ->
                        async {
                            runCatching { catalogProvider.search(q, SearchScope.TRACKS) }
                                .getOrDefault(emptyList())
                                .take(12)
                        }
                    }
                    val artistDeferred: Deferred<List<Track>>? = topArtist?.let { artist ->
                        async {
                            runCatching { catalogProvider.search(artist, SearchScope.TRACKS) }
                                .getOrDefault(emptyList())
                                .take(12)
                        }
                    }
                    val remixDeferred: Deferred<List<Track>>? = if (!signedIn) {
                        async {
                            runCatching { catalogProvider.search("$seedKeyword slowed remix", SearchScope.TRACKS) }
                                .getOrDefault(emptyList())
                                .take(12)
                        }
                    } else {
                        null
                    }
                    val longListenDeferred: Deferred<List<Track>>? = if (!signedIn) {
                        async {
                            runCatching { catalogProvider.search("$seedKeyword 1 hour mix", SearchScope.ALL) }
                                .getOrDefault(emptyList())
                                .take(10)
                        }
                    } else {
                        null
                    }
                    val playlistsDeferred: Deferred<List<CatalogCollection>>? = if (!signedIn) {
                        async {
                            runCatching { catalogProvider.searchCollections(seedKeyword, SearchScope.PLAYLISTS) }
                                .getOrDefault(emptyList())
                                .take(8)
                        }
                    } else {
                        null
                    }

                    val serverFeed = serverHomeDeferred.await()
                    val historyTracks = historyDeferred?.await().orEmpty()
                    val genreResults = genreDeferreds.awaitAll()
                    val searchTracks = searchDeferred?.await().orEmpty()
                    val artistTracks = artistDeferred?.await().orEmpty()
                    val remixTracks = remixDeferred?.await().orEmpty()
                    val longTracks = longListenDeferred?.await().orEmpty()
                    val seedPlaylists = playlistsDeferred?.await().orEmpty()

                    if (serverFeed.sections.isNotEmpty() && !catalogCacheStore.exploreLoaded) {
                        catalogCacheStore.saveExploreHomeSections(serverFeed.sections.take(8))
                    }

                    val forYouBuckets = buildList<List<Track>> {
                        if (trigger.mostPlayed.isNotEmpty()) add(trigger.mostPlayed.take(5))
                        genreResults.forEach { (_, tracks) -> if (tracks.isNotEmpty()) add(tracks.take(6)) }
                        if (searchTracks.isNotEmpty()) add(searchTracks.take(5))
                        if (artistTracks.isNotEmpty()) add(artistTracks.take(5))
                        if (trigger.favorites.isNotEmpty()) add(trigger.favorites.take(5))
                        if (historyTracks.isNotEmpty()) add(historyTracks.take(6))
                        serverFeed.sections.firstOrNull { it.tracks.isNotEmpty() }?.tracks?.take(8)?.let(::add)
                    }
                    val forYou = interleaveTracks(forYouBuckets, maxTotal = 16)

                    val finalSections = mutableListOf<CatalogSection>()
                    val usedTitles = HashSet<String>()
                    fun addUnique(section: CatalogSection) {
                        if (section.isEmpty) return
                        val key = "${section.strapline.lowercase()}|${section.title.lowercase()}"
                        if (usedTitles.add(key)) {
                            finalSections.add(section)
                        }
                    }

                    val serverSections = serverFeed.sections
                    val hasRichServerFeed = signedIn && serverSections.size >= 4

                    if (forYou.isNotEmpty() && (!hasRichServerFeed || trigger.mostPlayed.isNotEmpty() || genreResults.isNotEmpty())) {
                        addUnique(
                            CatalogSection(
                                id = "home_song_mixes",
                                title = if (hasRichServerFeed) "You Like" else "Song mixes",
                                subtitle = if (hasRichServerFeed) "From your plays & taste" else "",
                                layout = if (forYou.size >= 4) CatalogSectionLayout.TRACK_PAGES else CatalogSectionLayout.CAROUSEL,
                                tracks = forYou,
                            ),
                        )
                    }

                    val serverCollections = serverSections.filter { it.collections.isNotEmpty() || it.featuredCollection != null }
                    val serverTrackShelves = serverSections.filter { it.tracks.isNotEmpty() && it.collections.isEmpty() }

                    if (hasRichServerFeed) {
                        serverSections.forEach { section ->
                            addUnique(section)
                        }
                        genreResults.forEachIndexed { idx, (genre, tracks) ->
                            if (tracks.isNotEmpty() && usedTitles.none { it.contains(genre.lowercase()) }) {
                                addUnique(
                                    CatalogSection(
                                        id = "genre_shelf_$idx",
                                        title = genre,
                                        layout = CatalogSectionLayout.CAROUSEL,
                                        tracks = tracks.take(12),
                                    ),
                                )
                            }
                        }
                    } else {
                        serverCollections.firstOrNull()?.let { addUnique(it) }

                        if (seedPlaylists.isNotEmpty()) {
                            addUnique(
                                CatalogSection(
                                    id = "seed_playlists",
                                    title = primaryGenre ?: "Featured playlists",
                                    layout = CatalogSectionLayout.CAROUSEL,
                                    collections = seedPlaylists,
                                ),
                            )
                        }

                        if (remixTracks.size >= 4) {
                            addUnique(
                                CatalogSection(
                                    id = "covers_remixes",
                                    title = "Covers and remixes",
                                    layout = CatalogSectionLayout.TRACK_PAGES,
                                    tracks = remixTracks,
                                ),
                            )
                        }

                        serverTrackShelves.forEach { addUnique(it) }

                        val featuredArtist = topArtist ?: forYou.firstOrNull()?.artist?.takeIf { !it.equals("Unknown Artist", true) }
                        val featuredTracks = if (artistTracks.size >= 3) artistTracks else forYou.drop(2)
                        if (featuredArtist != null && featuredTracks.size >= 3) {
                            val mixKey = "local_mix:similar_${abs(featuredArtist.hashCode())}"
                            val fullList = featuredTracks.distinctBy { it.id }.take(15)
                            catalogCacheStore.saveCollectionTracks(mixKey, fullList)
                            val lead = fullList.first()
                            val artistsSub = fullList.map { it.artist }.distinct().take(3).joinToString(", ")
                            addUnique(
                                CatalogSection(
                                    id = "similar_featured",
                                    title = featuredArtist,
                                    strapline = "SIMILAR TO",
                                    straplineAvatarUri = lead.artworkUri,
                                    layout = CatalogSectionLayout.FEATURED,
                                    featuredCollection = CatalogCollection(
                                        id = mixKey,
                                        title = lead.title,
                                        subtitle = "Mix · ${fullList.size} tracks · $artistsSub",
                                        browseId = mixKey,
                                        coverArtworkUri = lead.artworkUri,
                                        kind = CatalogCollectionKind.MIX,
                                        primarySeed = lead.primarySeed,
                                        secondarySeed = lead.secondarySeed,
                                        tertiarySeed = lead.tertiarySeed,
                                        previewTracks = fullList.take(3),
                                    ),
                                ),
                            )
                        }

                        if (longTracks.size >= 4) {
                            addUnique(
                                CatalogSection(
                                    id = "long_listens",
                                    title = "Long listens",
                                    layout = CatalogSectionLayout.TRACK_PAGES,
                                    tracks = longTracks,
                                ),
                            )
                        }

                        serverCollections.drop(1).forEach { addUnique(it) }

                        genreResults.forEachIndexed { idx, (genre, tracks) ->
                            if (tracks.isNotEmpty() && idx > 0) {
                                addUnique(
                                    CatalogSection(
                                        id = "genre_shelf_$idx",
                                        title = genre,
                                        layout = CatalogSectionLayout.CAROUSEL,
                                        tracks = tracks.take(12),
                                    ),
                                )
                            }
                        }

                        val syntheticMixes = buildSyntheticMixes(
                            forYou = forYou,
                            genreResults = genreResults,
                            remixTracks = remixTracks,
                        )
                        if (syntheticMixes.isNotEmpty() && finalSections.none { it.title.contains("mixed for you", true) }) {
                            addUnique(
                                CatalogSection(
                                    id = "mixed_for_you",
                                    title = "Mixed for you",
                                    layout = CatalogSectionLayout.CAROUSEL,
                                    collections = syntheticMixes,
                                ),
                            )
                        }
                    }

                    val hasDailyDiscover = finalSections.any { it.layout == CatalogSectionLayout.DAILY_MIX }
                    val discoverPool = (forYou.drop(4) + remixTracks + artistTracks + searchTracks)
                        .distinctBy { it.id }
                        .take(18)
                    if (!hasDailyDiscover && discoverPool.size >= 4) {
                        val key = "local_mix:daily_discover"
                        catalogCacheStore.saveCollectionTracks(key, discoverPool)
                        val lead = discoverPool.first()
                        val sub = discoverPool.map { it.artist }.distinct().take(4).joinToString(", ")
                        addUnique(
                            CatalogSection(
                                id = "daily_discover",
                                title = "Your daily discover",
                                layout = CatalogSectionLayout.DAILY_MIX,
                                featuredCollection = CatalogCollection(
                                    id = key,
                                    title = "Discover Mix",
                                    subtitle = sub,
                                    browseId = key,
                                    coverArtworkUri = lead.artworkUri,
                                    kind = CatalogCollectionKind.MIX,
                                    primarySeed = lead.primarySeed,
                                    secondarySeed = lead.secondarySeed,
                                    tertiarySeed = lead.tertiarySeed,
                                    previewTracks = discoverPool.take(4),
                                ),
                            ),
                        )
                    }

                    val gotOnline = serverFeed.sections.isNotEmpty() ||
                        genreResults.any { it.second.isNotEmpty() } ||
                        remixTracks.isNotEmpty() ||
                        searchTracks.isNotEmpty() ||
                        artistTracks.isNotEmpty() ||
                        historyTracks.isNotEmpty()
                    Triple(serverFeed.chips, finalSections.take(14), gotOnline)
                }

                val (chips, sections, gotOnline) = assembled
                catalogCacheStore.saveRichHome(
                    fingerprint = if (gotOnline) trigger.fingerprint else "",
                    chips = chips,
                    sections = sections,
                )
            } finally {
                isLoadingPersonalized.value = false
            }
        }
    }

    private fun buildSyntheticMixes(
        forYou: List<Track>,
        genreResults: List<Pair<String, List<Track>>>,
        remixTracks: List<Track>,
    ): List<CatalogCollection> {
        val mixes = mutableListOf<CatalogCollection>()
        val pools = buildList<Pair<String, List<Track>>> {
            if (forYou.size >= 4) add("My Mix 1" to forYou.take(14))
            genreResults.firstOrNull { it.second.size >= 4 }?.let { (g, t) -> add("$g Mix" to t.take(14)) }
            if (remixTracks.size >= 4) add("My Mix 2" to remixTracks.take(14))
            genreResults.getOrNull(1)?.takeIf { it.second.size >= 4 }?.let { (g, t) -> add("$g Mix" to t.take(14)) }
        }
        pools.distinctBy { it.first.lowercase() }.take(4).forEachIndexed { idx, (label, tracks) ->
            val key = "local_mix:mix_${idx}_${abs(label.hashCode())}"
            catalogCacheStore.saveCollectionTracks(key, tracks)
            val lead = tracks.first()
            val sub = tracks.map { it.artist }.distinct().take(3).joinToString(", ")
            mixes.add(
                CatalogCollection(
                    id = key,
                    title = label,
                    subtitle = sub,
                    browseId = key,
                    coverArtworkUri = lead.artworkUri,
                    kind = CatalogCollectionKind.MIX,
                    primarySeed = lead.primarySeed,
                    secondarySeed = lead.secondarySeed,
                    tertiarySeed = lead.tertiarySeed,
                    previewTracks = tracks.take(4),
                ),
            )
        }
        return mixes
    }

    private fun interleaveTracks(buckets: List<List<Track>>, maxTotal: Int): List<Track> {
        val out = LinkedHashMap<String, Track>()
        val maxLen = buckets.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (bucket in buckets) {
                val t = bucket.getOrNull(i) ?: continue
                out.putIfAbsent(t.id, t)
                if (out.size >= maxTotal) return out.values.toList()
            }
        }
        return out.values.toList()
    }

    private data class LibraryPart(
        val all: List<Track>,
        val recent: List<Track>,
        val mostPlayed: List<Track>,
        val added: List<Track>,
        val favs: List<Track>,
    )

    private data class MoodPart(
        val chip: CatalogChip?,
        val sections: List<CatalogSection>,
        val loading: Boolean,
    )

    private data class PersonalizedPart(
        val serverChips: List<CatalogChip>,
        val sections: List<CatalogSection>,
        val loading: Boolean,
        val genres: List<String>,
        val playlists: List<PlaylistSummary>,
    )

    private data class TasteTrigger(
        val fingerprint: String,
        val genres: List<String>,
        val recentSearches: List<String>,
        val topArtists: List<String>,
        val mostPlayed: List<Track>,
        val favorites: List<Track>,
    )
}

@StringRes
private fun resolveGreetingRes(offset: Int = 0): Int {
    val hour = LocalTime.now().hour
    val pool = when (hour) {
        in 5..11 -> listOf(
            R.string.home_greeting_morning,
            R.string.home_greeting_brand,
            R.string.home_greeting_morning_alt,
        )
        in 12..16 -> listOf(
            R.string.home_greeting_afternoon,
            R.string.home_greeting_brand,
            R.string.home_greeting_afternoon_alt,
        )
        in 17..20 -> listOf(
            R.string.home_greeting_evening,
            R.string.home_greeting_brand,
            R.string.home_greeting_evening_alt,
        )
        in 21..23 -> listOf(
            R.string.home_greeting_night,
            R.string.home_greeting_brand,
            R.string.home_greeting_night_alt,
        )
        else -> listOf(
            R.string.home_greeting_brand,
            R.string.home_greeting_night_alt,
            R.string.home_greeting_after_hours,
        )
    }
    return pool[((hour + offset) % pool.size + pool.size) % pool.size]
}
