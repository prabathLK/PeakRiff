package com.prabath.peakriff.desktop.ui

import androidx.compose.runtime.Immutable
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.AccountSyncState
import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.AudioFxState
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.AudioVibePreset
import com.prabath.peakriff.core.model.CatalogChip
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogCollectionKind
import com.prabath.peakriff.core.model.CatalogSection
import com.prabath.peakriff.core.model.CatalogSectionLayout
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.ListeningInsights
import com.prabath.peakriff.core.model.LyricsDocument
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.SleepTimerState
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.model.UserPreferences
import com.prabath.peakriff.core.stream.Ipv4FirstDns
import com.prabath.peakriff.core.stream.LanPairingProtocol
import com.prabath.peakriff.core.stream.LanPairingServer
import com.prabath.peakriff.core.stream.LrclibClient
import com.prabath.peakriff.core.stream.MultiClientStreamResolver
import com.prabath.peakriff.core.stream.RemoteCatalogProvider
import com.prabath.peakriff.core.stream.SponsorBlockClient
import com.prabath.peakriff.desktop.audio.DesktopAudioPlayer
import com.prabath.peakriff.desktop.audio.DesktopStreamProxy
import com.prabath.peakriff.desktop.data.AppErrorReport
import com.prabath.peakriff.desktop.data.CookieParseResult
import com.prabath.peakriff.desktop.data.DesktopAccountSyncManager
import com.prabath.peakriff.desktop.data.DesktopDownloadManager
import com.prabath.peakriff.desktop.data.DesktopErrorReporter
import com.prabath.peakriff.desktop.data.DesktopLocalScanner
import com.prabath.peakriff.desktop.data.DesktopLyricsRepository
import com.prabath.peakriff.desktop.data.DesktopPlatform
import com.prabath.peakriff.desktop.data.DesktopSessionStore
import com.prabath.peakriff.desktop.data.DesktopStorage
import com.prabath.peakriff.desktop.data.ErrorCategory
import com.prabath.peakriff.desktop.data.SessionCookieParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.time.LocalTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

enum class DesktopTab(val label: String) {
    HOME("Home"),
    EXPLORE("Explore"),
    LIBRARY("Library"),
    SETTINGS("Settings"),
}

enum class DesktopLibraryTab(val label: String) {
    ALL("All"),
    LOCAL("Local"),
    PLAYLISTS("Playlists"),
    FAVORITES("Favorites"),
    DOWNLOADS("Downloads"),
    INSIGHTS("Insights"),
}

@Immutable
data class PlaylistViewTarget(
    val playlistId: String? = null,
    val browseId: String? = null,
    val remotePlaylistId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val coverArtworkUri: String? = null,
    val isMix: Boolean = false,
    val primarySeed: Long = 0xFF5B6CFFL,
    val secondarySeed: Long = 0xFF1EC8A5L,
    val seedTracks: List<Track> = emptyList(),
)

@Immutable
data class PendingDownloadRequest(
    val title: String,
    val tracks: List<Track>,
)

@Immutable
data class MoodCardItem(
    val title: String,
    val query: String,
    val startColor: Long,
    val endColor: Long,
)

val DesktopMoodCards = listOf(
    MoodCardItem("Phonk / Funk", "phonk funk drift", 0xFF7C3AED, 0xFFEC4899),
    MoodCardItem("Chill & Lo-Fi", "lofi chill beats", 0xFF0EA5E9, 0xFF14B8A6),
    MoodCardItem("Workout Energy", "workout gym hype music", 0xFFEF4444, 0xFFF97316),
    MoodCardItem("Night Drive", "synthwave night drive", 0xFF4F46E5, 0xFF06B6D4),
    MoodCardItem("Focus & Study", "deep focus instrumental", 0xFF10B981, 0xFF3B82F6),
    MoodCardItem("Trending Hits", "top global hits 2026", 0xFFF59E0B, 0xFFE11D48),
)

val DefaultHomeMoodChips = listOf(
    CatalogChip("mood_relax", "Relax", queryFallback = "relax chill music"),
    CatalogChip("mood_energize", "Energize", queryFallback = "energize upbeat hits"),
    CatalogChip("mood_workout", "Workout", queryFallback = "workout phonk bass"),
    CatalogChip("mood_focus", "Focus", queryFallback = "lofi study focus beats"),
    CatalogChip("mood_sleep", "Sleep", queryFallback = "sleep ambient instrumental"),
    CatalogChip("mood_sad", "Sad", queryFallback = "sad emotional songs"),
    CatalogChip("mood_romance", "Romance", queryFallback = "romantic acoustic songs"),
)

val DefaultTasteGenres = listOf(
    "Phonk / Funk",
    "Hip-Hop",
    "Pop",
    "Electronic",
    "Lo-Fi",
    "Rock",
    "R&B",
    "Synthwave",
    "Anime",
    "Acoustic",
    "Classical",
    "Jazz",
    "K-Pop",
    "Indie",
    "Metal",
    "Ambient",
)

class DesktopAppState {
    private val scopeExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        val chain = generateSequence(throwable) { it.cause }.take(6).toList()
        if (chain.any { it is CancellationException }) return@CoroutineExceptionHandler
        if (chain.any { it is java.net.SocketException }) return@CoroutineExceptionHandler
        errorReporter.report(
            category = ErrorCategory.SYSTEM,
            title = "Background task failed",
            fallbackSummary = "An operation encountered an error",
            throwable = throwable,
        )
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + scopeExceptionHandler)

    val storage = DesktopStorage()
    val errorReporter = DesktopErrorReporter()
    val sessionStore = DesktopSessionStore(storage.rootDir)

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        })
        .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
        .dns(Ipv4FirstDns { storage.preferences.value.preferIpv4Dns })
        // Keep IP-pinned stream URLs on one address family instead of racing IPv4/IPv6 mid-track.
        .fastFallback(false)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()

    // Separate dispatcher for cover-art images so rapid search/scrolling never saturates audio stream requests
    val imageOkHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 8
        })
        .build()

    val streamResolver = MultiClientStreamResolver(okHttpClient, sessionStore)
    val catalogProvider = RemoteCatalogProvider(okHttpClient, sessionStore)
    val sponsorBlockClient = SponsorBlockClient(okHttpClient)
    val lyricsRepository = DesktopLyricsRepository(LrclibClient(okHttpClient, sessionStore), storage.lyricsCacheDir)
    val downloadManager = DesktopDownloadManager(
        okHttpClient = okHttpClient,
        streamResolver = streamResolver,
        storage = storage,
        onDownloadError = { title, err ->
            errorReporter.report(
                category = ErrorCategory.DOWNLOAD,
                title = "Download failed",
                fallbackSummary = "Couldn't download \"$title\"",
                throwable = err,
                contextNote = "Track: $title",
            )
        },
    )
    val syncManager = DesktopAccountSyncManager(
        sessionStore = sessionStore,
        catalogProvider = catalogProvider,
        storage = storage,
        errorReporter = errorReporter,
        onSyncCompleted = {
            moodCache.clear()
            collectionCache.clear()
            if (storage.preferences.value.onboardingCompleted) {
                loadHomeFeed(force = true)
            }
        },
    )

    private lateinit var _audioPlayer: DesktopAudioPlayer
    val streamProxy = DesktopStreamProxy(
        okHttpClient = okHttpClient,
        streamResolver = streamResolver,
        cacheDir = storage.audioCacheDir,
        maxCacheMbProvider = { storage.preferences.value.maxAudioCacheMb },
        onStreamInfo = { info ->
            if (::_audioPlayer.isInitialized) _audioPlayer.updateStreamInfo(info)
        },
    )

    val audioPlayer: DesktopAudioPlayer = DesktopAudioPlayer(
        streamProxy = streamProxy,
        streamResolver = streamResolver,
        catalogProvider = catalogProvider,
        sponsorBlockClient = sponsorBlockClient,
        offlineFileProvider = { id -> downloadManager.getCompletedFilePath(id) },
        qualityProvider = { storage.preferences.value.audioQuality },
        autoplayProvider = { storage.preferences.value.autoplayEnabled },
        sponsorBlockProvider = { storage.preferences.value.sponsorBlockEnabled },
        crossfadeProvider = { storage.preferences.value.crossfadeSeconds },
        onRecordPlay = { track -> storage.recordPlay(track) },
        onPersistQueue = { tracks, idx, pos -> storage.saveQueue(tracks, idx, pos) },
    ).also { _audioPlayer = it }

    // Reactive UI StateFlows
    val preferences: StateFlow<UserPreferences> = storage.preferences
    val musicFolders: StateFlow<List<String>> = storage.musicFolders
    val localTracks: StateFlow<List<Track>> = storage.localTracks
    val favorites: StateFlow<List<Track>> = storage.favorites
    val recentlyPlayed: StateFlow<List<Track>> = storage.recentlyPlayed
    val mostPlayed: StateFlow<List<Track>> = storage.mostPlayed
    val playlists: StateFlow<List<PlaylistSummary>> = storage.playlistSummaries
    val insights: StateFlow<ListeningInsights> = storage.insights
    val downloads: StateFlow<Map<String, DownloadRecord>> = downloadManager.downloads
    val isSignedIn: StateFlow<Boolean> = sessionStore.isSignedIn
    val accountProfile: StateFlow<AccountProfile?> = sessionStore.accountProfile
    val syncState: StateFlow<AccountSyncState> = syncManager.syncState
    val errorHistory: StateFlow<List<AppErrorReport>> = errorReporter.history
    val latestErrorBanner: StateFlow<AppErrorReport?> = errorReporter.latestBanner

    val playback: StateFlow<PlaybackSnapshot> = audioPlayer.playbackState
    val playbackPositionMs: StateFlow<Long> = audioPlayer.playbackPositionMs
    val activeStreamInfo: StateFlow<ActiveStreamInfo?> = audioPlayer.activeStreamInfo
    val audioFx: StateFlow<AudioFxState> = audioPlayer.audioFxState
    val sleepTimer: StateFlow<SleepTimerState> = audioPlayer.sleepTimerState
    val volume: StateFlow<Float> = audioPlayer.volume
    val isMuted: StateFlow<Boolean> = audioPlayer.isMuted

    // Navigation & Overlays
    private val _selectedTab = MutableStateFlow(DesktopTab.HOME)
    val selectedTab: StateFlow<DesktopTab> = _selectedTab.asStateFlow()

    private val _libraryTab = MutableStateFlow(DesktopLibraryTab.ALL)
    val libraryTab: StateFlow<DesktopLibraryTab> = _libraryTab.asStateFlow()

    private val _activePlaylistView = MutableStateFlow<PlaylistViewTarget?>(null)
    val activePlaylistView: StateFlow<PlaylistViewTarget?> = _activePlaylistView.asStateFlow()

    private val _playlistViewTracks = MutableStateFlow<List<Track>>(emptyList())
    val playlistViewTracks: StateFlow<List<Track>> = _playlistViewTracks.asStateFlow()

    private val _isLoadingPlaylistView = MutableStateFlow(false)
    val isLoadingPlaylistView: StateFlow<Boolean> = _isLoadingPlaylistView.asStateFlow()

    private val _showAbout = MutableStateFlow(false)
    val showAbout: StateFlow<Boolean> = _showAbout.asStateFlow()

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    private val _nowPlayingShowSidePanel = MutableStateFlow(true)
    val nowPlayingShowSidePanel: StateFlow<Boolean> = _nowPlayingShowSidePanel.asStateFlow()

    private val _nowPlayingRightTab = MutableStateFlow(0)
    val nowPlayingRightTab: StateFlow<Int> = _nowPlayingRightTab.asStateFlow()

    private val _isQueueOpen = MutableStateFlow(false)
    val isQueueOpen: StateFlow<Boolean> = _isQueueOpen.asStateFlow()

    private val _isLyricsOpen = MutableStateFlow(false)
    val isLyricsOpen: StateFlow<Boolean> = _isLyricsOpen.asStateFlow()

    private val _isAudioFxOpen = MutableStateFlow(false)
    val isAudioFxOpen: StateFlow<Boolean> = _isAudioFxOpen.asStateFlow()

    private val _isSleepTimerOpen = MutableStateFlow(false)
    val isSleepTimerOpen: StateFlow<Boolean> = _isSleepTimerOpen.asStateFlow()

    private val _isTastePickerOpen = MutableStateFlow(false)
    val isTastePickerOpen: StateFlow<Boolean> = _isTastePickerOpen.asStateFlow()

    private val _optionsTrack = MutableStateFlow<Track?>(null)
    val optionsTrack: StateFlow<Track?> = _optionsTrack.asStateFlow()

    private val _addToPlaylistTrack = MutableStateFlow<Track?>(null)
    val addToPlaylistTrack: StateFlow<Track?> = _addToPlaylistTrack.asStateFlow()

    private val _showCreatePlaylist = MutableStateFlow(false)
    val showCreatePlaylist: StateFlow<Boolean> = _showCreatePlaylist.asStateFlow()

    private val _renamingPlaylist = MutableStateFlow<PlaylistSummary?>(null)
    val renamingPlaylist: StateFlow<PlaylistSummary?> = _renamingPlaylist.asStateFlow()

    private val _pendingDownload = MutableStateFlow<PendingDownloadRequest?>(null)
    val pendingDownload: StateFlow<PendingDownloadRequest?> = _pendingDownload.asStateFlow()

    private val _isSignInDialogOpen = MutableStateFlow(false)
    val isSignInDialogOpen: StateFlow<Boolean> = _isSignInDialogOpen.asStateFlow()

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn.asStateFlow()

    private val _signInError = MutableStateFlow<AppErrorReport?>(null)
    val signInError: StateFlow<AppErrorReport?> = _signInError.asStateFlow()

    data class LanPairingUiState(
        val isActive: Boolean = false,
        val pinFormatted: String = "",
        val addressLabel: String = "",
        val deviceName: String = "",
        val expiresAtEpochMs: Long = 0L,
        val status: LanPairingServer.Status = LanPairingServer.Status.CLOSED,
        val errorMessage: String? = null,
    )

    private val _lanPairingState = MutableStateFlow(LanPairingUiState())
    val lanPairingState: StateFlow<LanPairingUiState> = _lanPairingState.asStateFlow()
    private var activePairingServer: LanPairingServer? = null
    private var signInJob: Job? = null

    private val _inspectedError = MutableStateFlow<AppErrorReport?>(null)
    val inspectedError: StateFlow<AppErrorReport?> = _inspectedError.asStateFlow()

    private val _isErrorLogOpen = MutableStateFlow(false)
    val isErrorLogOpen: StateFlow<Boolean> = _isErrorLogOpen.asStateFlow()

    // Home Feed
    private val greetingOffset = MutableStateFlow(Random.nextInt(12))
    private val _homeGreeting = MutableStateFlow(resolveGreeting(greetingOffset.value))
    val homeGreeting: StateFlow<String> = _homeGreeting.asStateFlow()

    private val _homeChips = MutableStateFlow<List<CatalogChip>>(DefaultHomeMoodChips)
    val homeChips: StateFlow<List<CatalogChip>> = _homeChips.asStateFlow()

    private val _selectedMoodId = MutableStateFlow<String?>(null)
    val selectedMoodId: StateFlow<String?> = _selectedMoodId.asStateFlow()

    private val _homeSections = MutableStateFlow<List<CatalogSection>>(emptyList())
    val homeSections: StateFlow<List<CatalogSection>> = _homeSections.asStateFlow()

    private val _moodSections = MutableStateFlow<List<CatalogSection>>(emptyList())
    val moodSections: StateFlow<List<CatalogSection>> = _moodSections.asStateFlow()

    private val _isLoadingHome = MutableStateFlow(false)
    val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Explore
    private val _exploreQuery = MutableStateFlow("")
    val exploreQuery: StateFlow<String> = _exploreQuery.asStateFlow()

    private val _exploreScope = MutableStateFlow(SearchScope.ALL)
    val exploreScope: StateFlow<SearchScope> = _exploreScope.asStateFlow()

    private val _exploreOnlineTracks = MutableStateFlow<List<Track>>(emptyList())
    val exploreOnlineTracks: StateFlow<List<Track>> = _exploreOnlineTracks.asStateFlow()

    private val _exploreOnlineCollections = MutableStateFlow<List<CatalogCollection>>(emptyList())
    val exploreOnlineCollections: StateFlow<List<CatalogCollection>> = _exploreOnlineCollections.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchError = MutableStateFlow(false)
    val searchError: StateFlow<Boolean> = _searchError.asStateFlow()

    // Lyrics
    private val _lyricsDocument = MutableStateFlow<LyricsDocument?>(null)
    val lyricsDocument: StateFlow<LyricsDocument?> = _lyricsDocument.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    // Toast messages
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val moodCache = ConcurrentHashMap<String, List<CatalogSection>>()
    private val collectionCache = ConcurrentHashMap<String, List<Track>>()
    private var homeJob: Job? = null
    private var moodJob: Job? = null
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null
    private var playlistLoadJob: Job? = null

    init {
        runCatching { streamProxy.start() }.onFailure { err ->
            errorReporter.report(
                category = ErrorCategory.SYSTEM,
                title = "Local audio proxy failed to start",
                fallbackSummary = "Online streaming unavailable on startup",
                throwable = err,
                contextNote = "Loopback TCP bind on 127.0.0.1",
            )
        }

        val savedQueue = storage.restoreQueue()
        if (savedQueue.tracks.isNotEmpty()) {
            audioPlayer.restoreSavedQueue(savedQueue.tracks, savedQueue.currentIndex, savedQueue.positionMs)
        }

        scope.launch {
            audioPlayer.errors.collect { ev ->
                errorReporter.report(
                    category = ev.category,
                    title = ev.title,
                    fallbackSummary = ev.summary,
                    throwable = ev.throwable,
                    contextNote = ev.contextNote,
                )
            }
        }
        scope.launch {
            storage.favorites.collect { favs ->
                audioPlayer.refreshFavoriteFlags(favs.mapTo(HashSet()) { it.id })
            }
        }
        scope.launch {
            storage.playlistSummaries.collect {
                val active = _activePlaylistView.value
                if (active?.playlistId != null) {
                    val fresh = storage.playlistSummary(active.playlistId)
                    if (fresh == null) {
                        _activePlaylistView.value = null
                    } else {
                        _activePlaylistView.value = active.copy(title = fresh.name, coverArtworkUri = fresh.coverArtworkUri)
                        _playlistViewTracks.value = storage.playlistTracks(active.playlistId)
                    }
                }
            }
        }

        if (storage.preferences.value.onboardingCompleted) {
            loadHomeFeed(force = false)
            if (sessionStore.isSignedIn.value) {
                scope.launch { syncManager.syncNow(force = false, reportErrors = false) }
            }
            if (storage.musicFolders.value.isNotEmpty()) {
                scanLocalLibrary(showToast = false)
            }
        }
    }

    fun showToast(message: String) {
        scope.launch { _messages.emit(message) }
    }

    fun openExternalUrl(url: String) {
        DesktopPlatform.openUrl(url).onFailure { err ->
            errorReporter.report(
                category = ErrorCategory.SYSTEM,
                title = "Couldn't open browser",
                fallbackSummary = "Unable to launch web browser",
                throwable = err,
                contextNote = "Target host: ${runCatching { java.net.URI(url).host.orEmpty() }.getOrDefault("")}",
            )
        }
    }

    // ---- Account & Sync ----

    fun openSignInDialog() {
        _signInError.value = null
        _isSigningIn.value = false
        _isSignInDialogOpen.value = true
    }

    fun closeSignInDialog() {
        signInJob?.cancel()
        signInJob = null
        _isSigningIn.value = false
        stopLanPairing()
        _isSignInDialogOpen.value = false
        _signInError.value = null
    }

    fun clearSignInError() {
        _signInError.value = null
    }

    fun startLanPairing() {
        stopLanPairing()
        _signInError.value = null
        val deviceName = DesktopPlatform.deviceDisplayName()
        try {
            lateinit var server: LanPairingServer
            server = LanPairingServer(
                deviceName = deviceName,
                onPayloadDecrypted = { payload ->
                    handleLanPairedPayload(payload)
                },
                onStatusChange = { status ->
                    _lanPairingState.value = _lanPairingState.value.copy(
                        isActive = status == LanPairingServer.Status.LISTENING || status == LanPairingServer.Status.VERIFYING,
                        status = status,
                    )
                },
            )
            server.start()
            activePairingServer = server
            _lanPairingState.value = LanPairingUiState(
                isActive = true,
                pinFormatted = server.formattedPin,
                addressLabel = server.addressLabel,
                deviceName = deviceName,
                expiresAtEpochMs = server.expiresAtEpochMs,
                status = LanPairingServer.Status.LISTENING,
                errorMessage = null,
            )
        } catch (err: Throwable) {
            _lanPairingState.value = LanPairingUiState(
                isActive = false,
                status = LanPairingServer.Status.CLOSED,
                errorMessage = "Could not open local Wi-Fi pairing port (${err.message ?: "firewall blocked"}).",
            )
        }
    }

    fun stopLanPairing() {
        runCatching { activePairingServer?.close() }
        activePairingServer = null
        _lanPairingState.value = LanPairingUiState()
    }

    private fun handleLanPairedPayload(payload: LanPairingProtocol.PairingPayload): Boolean {
        val saved = runCatching { sessionStore.saveSessionCookie(payload.cookie) }.getOrDefault(false)
        if (!saved) return false
        if (payload.displayName.isNotBlank()) {
            runCatching {
                sessionStore.saveAccountProfile(
                    AccountProfile(
                        displayName = payload.displayName,
                        handle = payload.handle,
                        avatarUrl = payload.avatarUrl,
                    ),
                )
            }
        }
        signInJob?.cancel()
        signInJob = scope.launch(Dispatchers.IO) {
            _isSigningIn.value = true
            try {
                runCatching { catalogProvider.fetchAccountProfile() }
                    .getOrNull()
                    ?.let { freshProfile ->
                        runCatching { sessionStore.saveAccountProfile(freshProfile) }
                    }
                _isSignInDialogOpen.value = false
                stopLanPairing()
                val label = sessionStore.accountProfile.value?.displayName?.takeIf { it.isNotBlank() }
                showToast(if (label != null) "Linked as $label — syncing library…" else "Linked from Mobile — syncing library…")
                scope.launch(Dispatchers.IO) {
                    syncManager.syncNow(force = true, reportErrors = true)
                }
            } catch (err: Throwable) {
                if (err !is CancellationException) {
                    _signInError.value = errorReporter.report(
                        category = ErrorCategory.ACCOUNT,
                        title = "Pairing finalization failed",
                        fallbackSummary = "Could not finish linking account",
                        throwable = err,
                        showBanner = false,
                    )
                }
            } finally {
                _isSigningIn.value = false
            }
        }
        return true
    }

    fun signInFromCookiesFile(file: File) {
        if (_isSigningIn.value) return
        val content = runCatching {
            if (file.length() > 2 * 1024 * 1024L) {
                error("Selected file is too large to be a cookies.txt export.")
            }
            file.readText()
        }.getOrElse { err ->
            _signInError.value = errorReporter.report(
                category = ErrorCategory.ACCOUNT,
                title = "Could not read cookies file",
                fallbackSummary = "Unable to open selected file",
                throwable = err,
                showBanner = false,
            )
            return
        }
        signInWithSessionInput(content)
    }

    fun signInWithSessionInput(rawInput: String) {
        if (_isSigningIn.value) return
        when (val parsed = SessionCookieParser.parse(rawInput)) {
            is CookieParseResult.Invalid -> {
                _signInError.value = errorReporter.reportMessage(
                    category = ErrorCategory.ACCOUNT,
                    title = "Invalid session input",
                    summary = parsed.summary,
                    reason = parsed.reason,
                    showBanner = false,
                )
            }
            is CookieParseResult.Valid -> {
                _signInError.value = null
                _isSigningIn.value = true
                signInJob?.cancel()
                signInJob = scope.launch(Dispatchers.IO) {
                    try {
                        val saved = runCatching { sessionStore.saveSessionCookie(parsed.cookieHeader) }.getOrDefault(false)
                        if (!saved) {
                            _signInError.value = errorReporter.reportMessage(
                                category = ErrorCategory.ACCOUNT,
                                title = "Could not store encrypted session",
                                summary = "Failed to save session locally",
                                reason = "The local AES-256-GCM session store rejected or failed to encrypt the cookie. Check write permissions on your home folder.",
                                showBanner = false,
                            )
                            return@launch
                        }

                        val profileResult = runCatching { catalogProvider.fetchAccountProfile() }
                        val profile = profileResult.getOrNull()
                        val profileErr = profileResult.exceptionOrNull()

                        if (profile != null) {
                            runCatching { sessionStore.saveAccountProfile(profile) }
                            _isSignInDialogOpen.value = false
                            showToast("Signed in as ${profile.displayName} — syncing library…")
                            scope.launch(Dispatchers.IO) {
                                syncManager.syncNow(force = true, reportErrors = true)
                            }
                        } else if (profileErr != null) {
                            sessionStore.purgeAllSessionData()
                            _signInError.value = errorReporter.report(
                                category = ErrorCategory.ACCOUNT,
                                title = "Account verification failed",
                                fallbackSummary = "Could not verify session with music server",
                                throwable = profileErr,
                                contextNote = "Detected format: ${parsed.detectedFormat}",
                                showBanner = false,
                            )
                        } else {
                            val synced = syncManager.syncNow(force = true, reportErrors = false)
                            if (synced && (sessionStore.accountProfile.value != null || syncManager.syncState.value.syncedLikesCount > 0 || syncManager.syncState.value.syncedPlaylistsCount > 0)) {
                                _isSignInDialogOpen.value = false
                                showToast("Account connected & synced")
                            } else {
                                sessionStore.purgeAllSessionData()
                                _signInError.value = errorReporter.reportMessage(
                                    category = ErrorCategory.ACCOUNT,
                                    title = "Session not accepted",
                                    summary = "Server treated the pasted session as signed out",
                                    reason = "Parsed cookies from ${parsed.detectedFormat}, but the server returned no account profile, liked songs, or playlists. Make sure you are signed in and copy from a fresh authenticated 'browse' request in the Network tab.",
                                    showBanner = false,
                                )
                            }
                        }
                    } catch (err: Throwable) {
                        if (err !is CancellationException) {
                            _signInError.value = errorReporter.report(
                                category = ErrorCategory.ACCOUNT,
                                title = "Sign-in failed",
                                fallbackSummary = "Unexpected error while verifying account",
                                throwable = err,
                                showBanner = false,
                            )
                        }
                    } finally {
                        _isSigningIn.value = false
                    }
                }
            }
        }
    }

    fun syncAccountNow() {
        if (!sessionStore.isSignedIn.value) {
            openSignInDialog()
            return
        }
        scope.launch {
            val ok = syncManager.syncNow(force = true, reportErrors = true)
            if (ok) {
                val st = syncManager.syncState.value
                showToast("Synced ${st.syncedLikesCount} liked songs & ${st.syncedPlaylistsCount} playlists")
            }
        }
    }

    fun signOutAccount() {
        sessionStore.purgeAllSessionData()
        syncManager.onSignOut()
        moodCache.clear()
        collectionCache.clear()
        loadHomeFeed(force = true)
        showToast("Signed out and wiped local session data")
    }

    fun inspectError(report: AppErrorReport) {
        errorReporter.dismissBanner()
        _inspectedError.value = report
    }

    fun closeInspectedError() {
        _inspectedError.value = null
    }

    fun dismissErrorBanner() {
        errorReporter.dismissBanner()
    }

    fun openErrorLog() {
        _isErrorLogOpen.value = true
    }

    fun closeErrorLog() {
        _isErrorLogOpen.value = false
    }

    fun clearErrorLog() {
        errorReporter.clearHistory()
        showToast("Error log cleared")
    }

    // ---- Onboarding ----

    fun completeOnboarding(genres: List<String>, quality: AudioQuality, scanFolders: Boolean) {
        storage.updatePreferences {
            it.copy(
                onboardingCompleted = true,
                preferredGenres = genres,
                audioQuality = quality.name,
            )
        }
        loadHomeFeed(force = true)
        if (scanFolders && storage.musicFolders.value.isNotEmpty()) {
            scanLocalLibrary(showToast = false)
        }
    }

    // ---- Navigation ----

    fun selectTab(tab: DesktopTab) {
        _activePlaylistView.value = null
        _showAbout.value = false
        _selectedTab.value = tab
    }

    fun selectLibraryTab(tab: DesktopLibraryTab) {
        _libraryTab.value = tab
    }

    fun openAbout() {
        _showAbout.value = true
    }

    fun closeAbout() {
        _showAbout.value = false
    }

    fun handleEscapeOrBack(): Boolean = when {
        _inspectedError.value != null -> { _inspectedError.value = null; true }
        _isErrorLogOpen.value -> { _isErrorLogOpen.value = false; true }
        _isSignInDialogOpen.value -> { closeSignInDialog(); true }
        _pendingDownload.value != null -> { _pendingDownload.value = null; true }
        _optionsTrack.value != null -> { _optionsTrack.value = null; true }
        _addToPlaylistTrack.value != null -> { _addToPlaylistTrack.value = null; true }
        _showCreatePlaylist.value -> { _showCreatePlaylist.value = false; true }
        _renamingPlaylist.value != null -> { _renamingPlaylist.value = null; true }
        _isTastePickerOpen.value -> { _isTastePickerOpen.value = false; true }
        _isQueueOpen.value -> { _isQueueOpen.value = false; true }
        _isLyricsOpen.value -> { _isLyricsOpen.value = false; true }
        _isAudioFxOpen.value -> { _isAudioFxOpen.value = false; true }
        _isSleepTimerOpen.value -> { _isSleepTimerOpen.value = false; true }
        _isPlayerExpanded.value -> { _isPlayerExpanded.value = false; true }
        _activePlaylistView.value != null -> { _activePlaylistView.value = null; true }
        _showAbout.value -> { _showAbout.value = false; true }
        _selectedTab.value == DesktopTab.EXPLORE && _exploreQuery.value.isNotBlank() -> { clearSearch(); true }
        _selectedTab.value == DesktopTab.LIBRARY && _libraryTab.value != DesktopLibraryTab.ALL -> { _libraryTab.value = DesktopLibraryTab.ALL; true }
        _selectedTab.value == DesktopTab.HOME && _selectedMoodId.value != null -> { selectMoodChip(null); true }
        _selectedTab.value != DesktopTab.HOME -> { _selectedTab.value = DesktopTab.HOME; true }
        else -> false
    }

    // ---- Home Feed & Moods ----

    fun refreshHome() {
        greetingOffset.update { it + 1 }
        _homeGreeting.value = resolveGreeting(greetingOffset.value)
        val activeMood = _homeChips.value.firstOrNull { it.id == _selectedMoodId.value }
        if (activeMood != null) {
            moodCache.remove(activeMood.id)
            _selectedMoodId.value = null
            selectMoodChip(activeMood)
        } else {
            loadHomeFeed(force = true)
        }
    }

    fun loadHomeFeed(force: Boolean) {
        if (!force && _homeSections.value.isNotEmpty()) return
        homeJob?.cancel()
        homeJob = scope.launch(Dispatchers.IO) {
            _isLoadingHome.value = true
            try {
                val genres = storage.preferences.value.preferredGenres.ifEmpty { listOf("Phonk / Funk") }
                val topArtist = storage.mostPlayed.value.firstOrNull()?.artist
                    ?.takeIf { it.isNotBlank() && !it.equals("Unknown Artist", true) }

                val (feedRes, tasteTracks, longTracks, similarTracks) = coroutineScope {
                    val feedDef = async { runCatching { catalogProvider.loadHomeFeed(params = null, maxPages = 3) } }
                    val primaryGenre = genres.first()
                    val tasteDef = async {
                        runCatching { catalogProvider.search(primaryGenre, SearchScope.TRACKS) }.getOrDefault(emptyList())
                    }
                    val longDef = async {
                        runCatching { catalogProvider.search("$primaryGenre 1 hour mix", SearchScope.ALL) }.getOrDefault(emptyList())
                    }
                    val simQuery = topArtist ?: primaryGenre
                    val simDef = async {
                        runCatching { catalogProvider.search(simQuery, SearchScope.TRACKS) }.getOrDefault(emptyList())
                    }
                    Quad(feedDef.await(), tasteDef.await(), longDef.await(), simDef.await())
                }
                val feed = feedRes.getOrNull()
                if (feed == null && tasteTracks.isEmpty() && longTracks.isEmpty() && similarTracks.isEmpty()) {
                    feedRes.exceptionOrNull()?.let { err ->
                        if (err !is CancellationException) {
                            errorReporter.report(
                                category = ErrorCategory.NETWORK,
                                title = "Couldn't load Home feed",
                                fallbackSummary = "Failed to fetch music recommendations",
                                throwable = err,
                                showBanner = _homeSections.value.isEmpty(),
                            )
                        }
                    }
                }

                val mergedChips = buildMergedChips(feed?.chips.orEmpty(), genres)
                _homeChips.value = mergedChips

                val sections = mutableListOf<CatalogSection>()
                val serverSections = feed?.sections.orEmpty().filterNot { it.isEmpty }

                // Put user's primary taste ("You Like") right near the top
                val youLikePool = (tasteTracks.take(12) + storage.favorites.value.take(6)).distinctBy { it.id }
                if (youLikePool.isNotEmpty()) {
                    sections.add(
                        CatalogSection(
                            id = "you_like",
                            title = if (genres.isNotEmpty()) "Picked for you · ${genres.first()}" else "You Like",
                            subtitle = "Shaped by your plays & music taste",
                            layout = if (youLikePool.size >= 4) CatalogSectionLayout.TRACK_PAGES else CatalogSectionLayout.CAROUSEL,
                            tracks = youLikePool.take(16),
                        ),
                    )
                }

                sections.addAll(serverSections.take(8))

                // Featured "SIMILAR TO" spotlight card
                val spotlightTracks = similarTracks.distinctBy { it.id }.take(12)
                if (spotlightTracks.size >= 3) {
                    val lead = spotlightTracks.first()
                    val spotlightLabel = topArtist ?: genres.first()
                    sections.add(
                        CatalogSection(
                            id = "featured_similar",
                            title = spotlightLabel,
                            strapline = "SIMILAR TO",
                            straplineAvatarUri = lead.artworkUri,
                            layout = CatalogSectionLayout.FEATURED,
                            featuredCollection = CatalogCollection(
                                id = "local_mix:similar",
                                title = "$spotlightLabel Mix",
                                subtitle = "${spotlightTracks.size} tracks · Auto mix",
                                coverArtworkUri = lead.artworkUri,
                                kind = CatalogCollectionKind.MIX,
                                primarySeed = lead.primarySeed,
                                secondarySeed = lead.secondarySeed,
                                tertiarySeed = lead.tertiarySeed,
                                previewTracks = spotlightTracks,
                            ),
                        ),
                    )
                }

                // Long listens shelf
                val longList = longTracks.distinctBy { it.id }.take(12)
                if (longList.size >= 4 && sections.none { it.title.contains("Long", true) }) {
                    sections.add(
                        CatalogSection(
                            id = "long_listens",
                            title = "Long listens",
                            layout = CatalogSectionLayout.TRACK_PAGES,
                            tracks = longList,
                        ),
                    )
                }

                // Daily Discover Mix mosaic card
                val discoverPool = (tasteTracks.drop(4) + similarTracks.drop(2)).distinctBy { it.id }.take(20)
                if (discoverPool.size >= 4) {
                    val artistsLine = discoverPool.map { it.artist }.distinct().take(4).joinToString(", ")
                    sections.add(
                        CatalogSection(
                            id = "daily_discover",
                            title = "Your daily discover",
                            layout = CatalogSectionLayout.DAILY_MIX,
                            featuredCollection = CatalogCollection(
                                id = "local_mix:daily",
                                title = "Discover Mix",
                                subtitle = artistsLine.ifBlank { "Fresh tracks shaped around your taste" },
                                coverArtworkUri = discoverPool.first().artworkUri,
                                kind = CatalogCollectionKind.MIX,
                                primarySeed = discoverPool.first().primarySeed,
                                secondarySeed = discoverPool.first().secondarySeed,
                                previewTracks = discoverPool,
                            ),
                        ),
                    )
                }

                _homeSections.value = sections
            } finally {
                _isLoadingHome.value = false
            }
        }
    }

    fun selectMoodChip(chip: CatalogChip?) {
        val target = if (chip == null || chip.id == _selectedMoodId.value) null else chip
        _selectedMoodId.value = target?.id
        moodJob?.cancel()
        if (target == null) {
            _moodSections.value = emptyList()
            return
        }
        moodCache[target.id]?.let { cached ->
            _moodSections.value = cached
            return
        }
        moodJob = scope.launch(Dispatchers.IO) {
            _isLoadingHome.value = true
            try {
                val loaded = mutableListOf<CatalogSection>()
                if (!target.params.isNullOrBlank()) {
                    val feed = runCatching { catalogProvider.loadHomeFeed(params = target.params, maxPages = 2) }.getOrNull()
                    if (feed != null) loaded.addAll(feed.sections.filterNot { it.isEmpty })
                }
                if (loaded.isEmpty()) {
                    val q = target.queryFallback ?: target.title
                    val tracks = runCatching { catalogProvider.search(q, SearchScope.TRACKS) }.getOrDefault(emptyList())
                    val playlists = runCatching { catalogProvider.searchCollections(q, SearchScope.PLAYLISTS) }.getOrDefault(emptyList())
                    if (tracks.isNotEmpty()) {
                        loaded.add(
                            CatalogSection(
                                id = "mood_t_${target.id}",
                                title = target.title,
                                layout = CatalogSectionLayout.TRACK_PAGES,
                                tracks = tracks.take(16),
                            ),
                        )
                    }
                    if (playlists.isNotEmpty()) {
                        loaded.add(
                            CatalogSection(
                                id = "mood_p_${target.id}",
                                title = "${target.title} playlists",
                                layout = CatalogSectionLayout.CAROUSEL,
                                collections = playlists.take(10),
                            ),
                        )
                    }
                }
                if (_selectedMoodId.value == target.id) {
                    moodCache[target.id] = loaded
                    _moodSections.value = loaded
                }
            } finally {
                _isLoadingHome.value = false
            }
        }
    }

    private fun buildMergedChips(serverChips: List<CatalogChip>, genres: List<String>): List<CatalogChip> {
        val seen = HashSet<String>()
        val out = mutableListOf<CatalogChip>()
        val base = if (serverChips.isNotEmpty()) serverChips else DefaultHomeMoodChips
        for (c in base) if (seen.add(c.title.lowercase())) out.add(c)
        for (g in genres.take(4)) {
            if (seen.add(g.lowercase())) {
                out.add(CatalogChip("genre_${g.lowercase().replace(Regex("[^a-z0-9]+"), "_")}", g, queryFallback = g))
            }
        }
        return out
    }

    // ---- Explore & Search ----

    fun updateExploreQuery(query: String) {
        _exploreQuery.value = query
        if (query.isBlank()) {
            searchJob?.cancel()
            _exploreOnlineTracks.value = emptyList()
            _exploreOnlineCollections.value = emptyList()
            _isSearching.value = false
            _searchError.value = false
        }
    }

    fun selectExploreScope(scopeChoice: SearchScope) {
        _exploreScope.value = scopeChoice
        val q = _exploreQuery.value.trim()
        if (q.isNotBlank()) submitSearch(q, recordHistory = false)
    }

    fun submitSearch(query: String, recordHistory: Boolean = true) {
        val clean = query.trim()
        _exploreQuery.value = clean
        if (clean.isBlank()) {
            clearSearch()
            return
        }
        if (recordHistory) storage.addRecentSearch(clean)
        val activeScope = _exploreScope.value
        searchJob?.cancel()
        searchJob = scope.launch(Dispatchers.IO) {
            _isSearching.value = true
            _searchError.value = false
            try {
                if (activeScope == SearchScope.PLAYLISTS || activeScope == SearchScope.ALBUMS) {
                    val cols = catalogProvider.searchCollections(clean, activeScope)
                    _exploreOnlineCollections.value = cols
                    _exploreOnlineTracks.value = emptyList()
                } else {
                    val tracks = catalogProvider.search(clean, activeScope)
                    _exploreOnlineTracks.value = tracks
                    _exploreOnlineCollections.value = emptyList()
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _searchError.value = true
                errorReporter.report(
                    category = ErrorCategory.NETWORK,
                    title = "Search failed",
                    fallbackSummary = "Could not complete online search",
                    throwable = t,
                    contextNote = "Scope: ${activeScope.name}",
                )
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _exploreQuery.value = ""
        _exploreOnlineTracks.value = emptyList()
        _exploreOnlineCollections.value = emptyList()
        _isSearching.value = false
        _searchError.value = false
    }

    // ---- Playlist / Album / Mix Full-Screen View ----

    fun openLocalPlaylist(summary: PlaylistSummary) {
        playlistLoadJob?.cancel()
        _isLoadingPlaylistView.value = false
        _activePlaylistView.value = PlaylistViewTarget(
            playlistId = summary.id,
            title = summary.name,
            coverArtworkUri = summary.coverArtworkUri,
            primarySeed = summary.primarySeed,
            secondarySeed = summary.secondarySeed,
        )
        _playlistViewTracks.value = storage.playlistTracks(summary.id)
    }

    fun openCollection(collection: CatalogCollection) {
        playlistLoadJob?.cancel()
        val target = PlaylistViewTarget(
            browseId = collection.browseId,
            remotePlaylistId = collection.playlistId,
            title = collection.title,
            subtitle = collection.subtitle,
            coverArtworkUri = collection.coverArtworkUri,
            isMix = collection.kind == CatalogCollectionKind.MIX,
            primarySeed = collection.primarySeed,
            secondarySeed = collection.secondarySeed,
            seedTracks = collection.previewTracks,
        )
        _activePlaylistView.value = target
        if (collection.id.startsWith("local_mix:") || (collection.browseId.isNullOrBlank() && collection.playlistId.isNullOrBlank())) {
            _playlistViewTracks.value = collection.previewTracks
            _isLoadingPlaylistView.value = false
            return
        }
        val cacheKey = "${collection.browseId.orEmpty()}|${collection.playlistId.orEmpty()}"
        collectionCache[cacheKey]?.let { cached ->
            _playlistViewTracks.value = cached
            _isLoadingPlaylistView.value = false
            return
        }
        _playlistViewTracks.value = collection.previewTracks
        _isLoadingPlaylistView.value = true
        playlistLoadJob = scope.launch(Dispatchers.IO) {
            try {
                val fetchedRes = runCatching {
                    catalogProvider.fetchCollectionTracks(
                        browseId = collection.browseId,
                        playlistId = collection.playlistId,
                        limit = 150,
                    )
                }
                val fetched = fetchedRes.getOrDefault(emptyList())
                if (fetched.isEmpty() && collection.previewTracks.isEmpty()) {
                    fetchedRes.exceptionOrNull()?.let { err ->
                        if (err !is CancellationException) {
                            errorReporter.report(
                                category = ErrorCategory.NETWORK,
                                title = "Couldn't load playlist",
                                fallbackSummary = "Failed to fetch \"${collection.title}\"",
                                throwable = err,
                                contextNote = "Collection: ${collection.title}",
                            )
                        }
                    }
                }
                val finalTracks = fetched.ifEmpty { collection.previewTracks }
                if (finalTracks.isNotEmpty()) collectionCache[cacheKey] = finalTracks
                if (_activePlaylistView.value?.browseId == collection.browseId &&
                    _activePlaylistView.value?.remotePlaylistId == collection.playlistId
                ) {
                    _playlistViewTracks.value = finalTracks
                    if (target.coverArtworkUri.isNullOrBlank() && finalTracks.firstOrNull()?.artworkUri != null) {
                        _activePlaylistView.update { it?.copy(coverArtworkUri = finalTracks.first().artworkUri) }
                    }
                }
            } finally {
                _isLoadingPlaylistView.value = false
            }
        }
    }

    fun closePlaylistView() {
        _activePlaylistView.value = null
    }

    fun saveCollectionToLibrary(title: String, tracks: List<Track>) {
        if (tracks.isEmpty()) return
        storage.createPlaylist(title, tracks)
        showToast("Saved \"$title\" to your playlists")
    }

    // ---- Local Library Scanning ----

    fun scanLocalLibrary(showToast: Boolean = true) {
        if (_isScanning.value) return
        scope.launch {
            _isScanning.value = true
            try {
                val folders = storage.musicFolders.value
                val (tracks, summary) = DesktopLocalScanner.scanFolders(folders)
                storage.upsertLocalTracks(tracks)
                if (showToast) {
                    val msg = if (summary.totalTracks > 0) {
                        "Indexed ${summary.totalTracks} tracks across ${summary.totalFolders} folders"
                    } else {
                        "No audio files found in selected folders"
                    }
                    showToast(msg)
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun addMusicFolderAndScan(path: String) {
        storage.addMusicFolder(path)
        scanLocalLibrary(showToast = true)
    }

    fun removeMusicFolderAndScan(path: String) {
        storage.removeMusicFolder(path)
        scanLocalLibrary(showToast = false)
    }

    // ---- Lyrics ----

    fun loadLyricsForCurrent(forceRefresh: Boolean = false) {
        val track = playback.value.currentTrack ?: return
        if (!forceRefresh && _lyricsDocument.value?.trackId == track.id && !_lyricsDocument.value!!.isEmpty) return
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            _isLoadingLyrics.value = true
            try {
                val doc = lyricsRepository.getLyrics(track, forceRefresh)
                if (playback.value.currentTrack?.id == track.id) {
                    _lyricsDocument.value = doc
                }
            } finally {
                _isLoadingLyrics.value = false
            }
        }
    }

    fun openLyricsDialog() {
        _isLyricsOpen.value = true
        loadLyricsForCurrent(false)
    }

    fun closeLyricsDialog() {
        _isLyricsOpen.value = false
    }

    fun setLyricsFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.75f, 1.6f)
        storage.updatePreferences { it.copy(lyricsFontScale = clamped) }
    }

    // ---- Downloads ----

    fun requestDownloadTracks(title: String, tracks: List<Track>) {
        val online = tracks.filter { it.source == TrackSource.ONLINE }
        if (online.isEmpty()) {
            showToast("Only online tracks can be downloaded")
            return
        }
        _pendingDownload.value = PendingDownloadRequest(title = title, tracks = online)
    }

    fun confirmPendingDownload(quality: AudioQuality) {
        val req = _pendingDownload.value ?: return
        _pendingDownload.value = null
        var started = 0
        var existing = 0
        for (t in req.tracks) {
            if (downloadManager.getCompletedFilePath(t.id) != null) {
                existing++
            } else if (downloadManager.enqueue(t, quality)) {
                started++
            }
        }
        // Consolidate notifications: when downloads start, DesktopSideDownloadIndicator shows live KB/MB progress directly
        when {
            started > 0 -> Unit
            existing > 0 -> showToast("Already downloaded")
            else -> showToast("Nothing new to download")
        }
    }

    fun toggleDownloadForTrack(track: Track) {
        if (downloadManager.getCompletedFilePath(track.id) != null || track.source == TrackSource.OFFLINE_DOWNLOAD) {
            downloadManager.removeDownload(track.id)
            showToast("Offline copy removed")
        } else {
            requestDownloadTracks(track.title, listOf(track))
        }
    }

    // ---- Overlays & Preferences helpers ----

    fun expandPlayer() { if (playback.value.currentTrack != null) _isPlayerExpanded.value = true }
    fun collapsePlayer() { _isPlayerExpanded.value = false }
    fun setNowPlayingShowSidePanel(show: Boolean) { _nowPlayingShowSidePanel.value = show }
    fun setNowPlayingRightTab(tab: Int) { _nowPlayingRightTab.value = tab.coerceIn(0, 1) }
    fun openQueue() { if (playback.value.currentTrack != null) _isQueueOpen.value = true }
    fun closeQueue() { _isQueueOpen.value = false }
    fun openAudioFx() { _isAudioFxOpen.value = true }
    fun closeAudioFx() { _isAudioFxOpen.value = false }
    fun openSleepTimer() { _isSleepTimerOpen.value = true }
    fun closeSleepTimer() { _isSleepTimerOpen.value = false }
    fun openTastePicker() { _isTastePickerOpen.value = true }
    fun closeTastePicker() { _isTastePickerOpen.value = false }
    fun openTrackOptions(track: Track) { _optionsTrack.value = track }
    fun closeTrackOptions() { _optionsTrack.value = null }
    fun openAddToPlaylist(track: Track) { _addToPlaylistTrack.value = track }
    fun closeAddToPlaylist() { _addToPlaylistTrack.value = null }
    fun openCreatePlaylist() { _showCreatePlaylist.value = true }
    fun closeCreatePlaylist() { _showCreatePlaylist.value = false }
    fun startRenamingPlaylist(pl: PlaylistSummary) { _renamingPlaylist.value = pl }
    fun cancelRenamingPlaylist() { _renamingPlaylist.value = null }
    fun cancelPendingDownload() { _pendingDownload.value = null }

    fun createPlaylist(name: String) {
        val pendingTrack = _addToPlaylistTrack.value
        val created = storage.createPlaylist(name, listOfNotNull(pendingTrack))
        _showCreatePlaylist.value = false
        _addToPlaylistTrack.value = null
        showToast(if (pendingTrack != null) "Added to \"${created.name}\"" else "Created \"${created.name}\"")
    }

    fun addPendingTrackToPlaylist(playlist: PlaylistSummary) {
        val track = _addToPlaylistTrack.value ?: return
        storage.addTrackToPlaylist(playlist.id, track)
        _addToPlaylistTrack.value = null
        showToast("Added to \"${playlist.name}\"")
    }

    fun confirmRenamePlaylist(newName: String) {
        val pl = _renamingPlaylist.value ?: return
        storage.renamePlaylist(pl.id, newName)
        _renamingPlaylist.value = null
    }

    fun deletePlaylist(pl: PlaylistSummary) {
        storage.deletePlaylist(pl.id)
        showToast("Deleted \"${pl.name}\"")
    }

    fun toggleFavorite(track: Track) {
        val isFav = storage.toggleFavorite(track)
        syncManager.pushFavoriteChangeAsync(track, isFav)
        showToast(if (isFav) "Added to Favorites" else "Removed from Favorites")
    }

    fun updatePreferredGenres(genres: List<String>) {
        _isTastePickerOpen.value = false
        storage.updatePreferences { it.copy(preferredGenres = genres) }
        loadHomeFeed(force = true)
    }

    fun setThemeMode(mode: ThemeMode) = storage.updatePreferences { it.copy(themeMode = mode.name) }
    fun setDynamicGradients(enabled: Boolean) = storage.updatePreferences { it.copy(dynamicGradients = enabled) }
    fun setAudioQuality(quality: AudioQuality) = storage.updatePreferences { it.copy(audioQuality = quality.name) }
    fun setAutoplayEnabled(enabled: Boolean) = storage.updatePreferences { it.copy(autoplayEnabled = enabled) }
    fun setSponsorBlockEnabled(enabled: Boolean) = storage.updatePreferences { it.copy(sponsorBlockEnabled = enabled) }
    fun setIncognitoMode(enabled: Boolean) = storage.updatePreferences { it.copy(incognitoMode = enabled) }
    fun setPreferIpv4Dns(enabled: Boolean) = storage.updatePreferences { it.copy(preferIpv4Dns = enabled) }
    fun setCrossfadeSeconds(seconds: Int) = storage.updatePreferences { it.copy(crossfadeSeconds = seconds.coerceIn(0, 12)) }
    fun setMaxAudioCacheMb(mb: Int) {
        storage.updatePreferences { it.copy(maxAudioCacheMb = mb.coerceIn(16, 512)) }
        scope.launch(Dispatchers.IO) { streamProxy.evictCacheIfNeeded() }
    }

    fun imageCacheSizeBytes(): Long =
        runCatching { storage.imageCacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)

    fun clearAudioCache() {
        streamProxy.clearCache()
        runCatching {
            storage.imageCacheDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        }
        showToast("Stream & image cache cleared")
    }

    fun clearAllDownloads() {
        downloadManager.deleteAllDownloads()
        showToast("All offline downloads removed")
    }

    fun exportM3u(playlistId: String, file: File) {
        runCatching { storage.exportPlaylistM3u(playlistId, file) }
            .onSuccess { count -> showToast("Exported $count tracks to ${file.name}") }
            .onFailure { err ->
                errorReporter.report(ErrorCategory.LIBRARY, "Export failed", "Couldn't export playlist to M3U", err)
            }
    }

    fun importM3u(file: File) {
        runCatching { storage.importPlaylistM3u(file) }
            .onSuccess { count ->
                showToast(if (count > 0) "Imported $count tracks from ${file.name}" else "No playable tracks found in M3U")
            }
            .onFailure { err ->
                errorReporter.report(ErrorCategory.LIBRARY, "Import failed", "Couldn't import M3U playlist", err)
            }
    }

    fun dispose() {
        stopLanPairing()
        homeJob?.cancel()
        moodJob?.cancel()
        searchJob?.cancel()
        lyricsJob?.cancel()
        playlistLoadJob?.cancel()
        syncManager.release()
        audioPlayer.release()
        downloadManager.release()
        streamProxy.stop()
        storage.flush()
        scope.cancel()
    }

    private fun resolveGreeting(offset: Int): String {
        val hour = LocalTime.now().hour
        val pool = when (hour) {
            in 5..11 -> listOf("Good morning", "PeakRiff", "Morning vibes")
            in 12..16 -> listOf("Good afternoon", "PeakRiff", "Afternoon flow")
            in 17..20 -> listOf("Good evening", "PeakRiff", "Evening unwind")
            in 21..23 -> listOf("Good night", "PeakRiff", "Midnight vibes")
            else -> listOf("PeakRiff", "Midnight vibes", "After hours")
        }
        return pool[((hour + offset) % pool.size + pool.size) % pool.size]
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
