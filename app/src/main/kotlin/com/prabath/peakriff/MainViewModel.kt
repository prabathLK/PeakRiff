package com.prabath.peakriff

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.prabath.peakriff.core.data.backup.BackupManager
import com.prabath.peakriff.core.data.cache.CatalogCacheStore
import com.prabath.peakriff.core.data.download.DownloadEnqueueResult
import com.prabath.peakriff.core.data.download.OfflineDownloadManager
import com.prabath.peakriff.core.data.lyrics.LyricsRepository
import com.prabath.peakriff.core.data.repository.MusicRepository
import com.prabath.peakriff.core.data.scanner.AudioPermissions
import com.prabath.peakriff.core.data.sync.AccountSyncManager
import com.prabath.peakriff.core.datastore.EncryptedSessionStore
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.AccountSyncState
import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.AudioFolder
import com.prabath.peakriff.core.model.AudioFxState
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.AudioVibePreset
import com.prabath.peakriff.core.model.BackupSummary
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.model.LyricsDocument
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.ScanSummary
import com.prabath.peakriff.core.model.SleepTimerState
import com.prabath.peakriff.core.model.StorageStats
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.model.UserPreferences
import com.prabath.peakriff.core.player.AudioStreamCache
import com.prabath.peakriff.core.player.PlaybackController
import com.prabath.peakriff.core.stream.LanPairingClient
import com.prabath.peakriff.core.stream.LanPairingProtocol
import com.prabath.peakriff.core.stream.MultiClientStreamResolver
import com.prabath.peakriff.feature.settings.AccountAuthAllowlist
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MainUiEvent {
    data class ScanFinished(val summary: ScanSummary) : MainUiEvent
    data object AddedPlayNext : MainUiEvent
    data object AddedToQueue : MainUiEvent
    data class PlayingAllNext(val count: Int) : MainUiEvent
    data class AddedAllToQueue(val count: Int) : MainUiEvent
    data class SavedToLibrary(val title: String) : MainUiEvent
    data class AddedToPlaylist(val playlistName: String) : MainUiEvent
    data object PreviewNotSaveable : MainUiEvent
    data object DownloadStarted : MainUiEvent
    data class BatchDownloadStarted(
        val started: Int,
        val alreadyDownloaded: Int,
        val blockedWifiOnly: Boolean,
    ) : MainUiEvent
    data object DownloadWifiOnly : MainUiEvent
    data object DownloadAlreadyExists : MainUiEvent
    data object DownloadLocalOnly : MainUiEvent
    data object DownloadRemoved : MainUiEvent
    data object CacheCleared : MainUiEvent
    data object DownloadsCleared : MainUiEvent
    data class BackupExported(val summary: BackupSummary) : MainUiEvent
    data class BackupImported(val summary: BackupSummary) : MainUiEvent
    data object BackupFailed : MainUiEvent
    data class M3uImported(val count: Int) : MainUiEvent
    data class M3uExported(val count: Int) : MainUiEvent
    data object SignedIn : MainUiEvent
    data object SignedOut : MainUiEvent
    data class SyncCompleted(val likesCount: Int, val playlistsCount: Int) : MainUiEvent
    data object SyncFailed : MainUiEvent
    data class DesktopLinked(val desktopName: String) : MainUiEvent
    data class PlaybackFailed(
        val trackId: String,
        val trackTitle: String,
        val httpCode: Int? = null,
        val isNetworkError: Boolean = false,
    ) : MainUiEvent
}

@Immutable
data class PendingDownloadRequest(
    val title: String,
    val tracks: List<Track>,
) {
    val totalDurationMs: Long get() = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
}

@Immutable
data class LinkDesktopUiState(
    val isOpen: Boolean = false,
    val isScanning: Boolean = false,
    val isLinking: Boolean = false,
    val discoveredDesktops: List<LanPairingProtocol.DiscoveredDesktop> = emptyList(),
    val errorMessage: String? = null,
)

@Immutable
data class MainUiState(
    val preferences: UserPreferences = UserPreferences(),
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val audioFx: AudioFxState = AudioFxState(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
    val isScanning: Boolean = false,
    val isSignedIn: Boolean = false,
    val accountProfile: AccountProfile? = null,
    val activeStreamInfo: ActiveStreamInfo? = null,
    val isPlayerExpanded: Boolean = false,
    val isQueueOpen: Boolean = false,
    val isLyricsOpen: Boolean = false,
    val isStreamInfoOpen: Boolean = false,
    val lyricsDocument: LyricsDocument? = null,
    val isLoadingLyrics: Boolean = false,
    val isAudioFxOpen: Boolean = false,
    val isSleepTimerOpen: Boolean = false,
    val isStorageOpen: Boolean = false,
    val storageStats: StorageStats = StorageStats(),
    val isFoldersOpen: Boolean = false,
    val optionsTrack: Track? = null,
    val addToPlaylistTrack: Track? = null,
    val activePlaylist: PlaylistSummary? = null,
    val activePlaylistTracks: List<Track> = emptyList(),
    val showCreatePlaylistDialog: Boolean = false,
    val renamingPlaylist: PlaylistSummary? = null,
    val pendingDownload: PendingDownloadRequest? = null,
    val isTastePickerOpen: Boolean = false,
    val showAudioPermissionRationale: Boolean = false,
    val linkDesktop: LinkDesktopUiState = LinkDesktopUiState(),
)

private data class OverlayState(
    val isPlayerExpanded: Boolean = false,
    val isQueueOpen: Boolean = false,
    val isLyricsOpen: Boolean = false,
    val isStreamInfoOpen: Boolean = false,
    val lyricsDocument: LyricsDocument? = null,
    val isLoadingLyrics: Boolean = false,
    val isAudioFxOpen: Boolean = false,
    val isSleepTimerOpen: Boolean = false,
    val isStorageOpen: Boolean = false,
    val storageStats: StorageStats = StorageStats(),
    val isFoldersOpen: Boolean = false,
    val optionsTrack: Track? = null,
    val addToPlaylistTrack: Track? = null,
    val activePlaylistId: String? = null,
    val showCreatePlaylistDialog: Boolean = false,
    val renamingPlaylist: PlaylistSummary? = null,
    val pendingDownload: PendingDownloadRequest? = null,
    val isTastePickerOpen: Boolean = false,
    val showAudioPermissionRationale: Boolean = false,
    val linkDesktop: LinkDesktopUiState = LinkDesktopUiState(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository,
    private val sessionStore: EncryptedSessionStore,
    private val musicRepository: MusicRepository,
    private val downloadManager: OfflineDownloadManager,
    private val lyricsRepository: LyricsRepository,
    private val backupManager: BackupManager,
    private val playbackController: PlaybackController,
    private val accountSyncManager: AccountSyncManager,
    private val catalogCacheStore: CatalogCacheStore,
    private val streamResolver: MultiClientStreamResolver,
    private val audioStreamCache: AudioStreamCache,
) : ViewModel() {

    val loadedPreferences: StateFlow<UserPreferences?> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null,
        )

    val isReady: StateFlow<Boolean> = loadedPreferences
        .map { it != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false,
        )

    val playbackPositionMs: StateFlow<Long> = playbackController.playbackPositionMs
    val sleepTimerState: StateFlow<SleepTimerState> = playbackController.sleepTimerState
    val syncState: StateFlow<AccountSyncState> = accountSyncManager.syncState
    val downloads: StateFlow<Map<String, DownloadRecord>> = downloadManager.observeDownloads()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = emptyMap(),
        )

    private val overlay = MutableStateFlow(OverlayState())
    private val _events = MutableSharedFlow<MainUiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private var startedOnce = false
    private var pendingM3uExportPlaylistId: String? = null
    private var lyricsJob: Job? = null
    private var loadingLyricsTrackId: String? = null

    init {
        viewModelScope.launch {
            playbackController.playbackErrors.collect { failure ->
                _events.emit(
                    MainUiEvent.PlaybackFailed(
                        trackId = failure.trackId,
                        trackTitle = failure.trackTitle,
                        httpCode = failure.httpCode,
                        isNetworkError = failure.isNetworkError,
                    ),
                )
            }
        }
    }

    private val activePlaylistTracksFlow = overlay
        .flatMapLatest { state ->
            val id = state.activePlaylistId
            if (id == null) flowOf(emptyList()) else musicRepository.observePlaylistTracks(id)
        }

    private val engineFlow = combine(
        preferencesRepository.preferences,
        playbackController.playbackState,
        playbackController.audioFxState,
    ) { prefs, playback, fx ->
        EngineData(prefs, playback, fx)
    }

    private val libraryMetaFlow = combine(
        musicRepository.observePlaylists(),
        musicRepository.observeFolders(),
        musicRepository.isScanning,
        sessionStore.isSignedIn,
        sessionStore.accountProfile,
    ) { playlists, folders, scanning, signedIn, profile ->
        LibraryMeta(playlists, folders, scanning, signedIn, if (signedIn) profile else null)
    }

    val uiState: StateFlow<MainUiState> = combine(
        engineFlow,
        libraryMetaFlow,
        overlay,
        activePlaylistTracksFlow,
        playbackController.activeStreamInfo,
    ) { eng, lib, ov, playlistTracks, streamInfo ->
        val activePlaylist = ov.activePlaylistId?.let { id ->
            lib.playlists.firstOrNull { it.id == id }
        }
        val hasCurrent = eng.playback.currentTrack != null
        MainUiState(
            preferences = eng.preferences,
            playback = eng.playback,
            audioFx = eng.fx,
            playlists = lib.playlists,
            folders = lib.folders,
            isScanning = lib.scanning,
            isSignedIn = lib.isSignedIn,
            accountProfile = lib.accountProfile,
            activeStreamInfo = streamInfo,
            isPlayerExpanded = ov.isPlayerExpanded && hasCurrent,
            isQueueOpen = ov.isQueueOpen && hasCurrent,
            isLyricsOpen = ov.isLyricsOpen && hasCurrent,
            isStreamInfoOpen = ov.isStreamInfoOpen && hasCurrent,
            lyricsDocument = ov.lyricsDocument,
            isLoadingLyrics = ov.isLoadingLyrics,
            isAudioFxOpen = ov.isAudioFxOpen,
            isSleepTimerOpen = ov.isSleepTimerOpen,
            isStorageOpen = ov.isStorageOpen,
            storageStats = ov.storageStats,
            isFoldersOpen = ov.isFoldersOpen,
            optionsTrack = ov.optionsTrack,
            addToPlaylistTrack = ov.addToPlaylistTrack,
            activePlaylist = activePlaylist,
            activePlaylistTracks = if (activePlaylist != null) playlistTracks else emptyList(),
            showCreatePlaylistDialog = ov.showCreatePlaylistDialog,
            renamingPlaylist = ov.renamingPlaylist,
            pendingDownload = ov.pendingDownload,
            isTastePickerOpen = ov.isTastePickerOpen,
            showAudioPermissionRationale = ov.showAudioPermissionRationale,
            linkDesktop = ov.linkDesktop,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    fun onAppStart() {
        if (startedOnce) return
        startedOnce = true
        playbackController.connect()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val prefs = runCatching { preferencesRepository.preferences.first() }.getOrNull()
            val maxMb = prefs?.maxAudioCacheMb ?: 32
            audioStreamCache.trimToLimit(maxMb.toLong() * 1024L * 1024L)
        }
        if (sessionStore.isSignedIn.value) {
            viewModelScope.launch {
                accountSyncManager.syncNow(force = false)
            }
        }
        viewModelScope.launch {
            if (AudioPermissions.hasReadAudioPermission(context)) {
                if (!musicRepository.hasLocalTracks()) {
                    scanLocalLibrary(showToast = false)
                } else {
                    delay(1_500L)
                    scanLocalLibrary(showToast = false)
                }
            }
        }
    }

    fun onAppResume() {
        if (sessionStore.isSignedIn.value) {
            viewModelScope.launch {
                accountSyncManager.syncNow(force = false)
            }
        }
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoplayEnabled(enabled)
        }
    }

    fun playTracksNext(tracks: List<Track>) {
        val valid = tracks.filter { it.source != TrackSource.PREVIEW }
        if (valid.isEmpty()) return
        playbackController.playTracksNext(valid)
        _events.tryEmit(MainUiEvent.PlayingAllNext(valid.size))
    }

    fun addTracksToQueue(tracks: List<Track>) {
        val valid = tracks.filter { it.source != TrackSource.PREVIEW }
        if (valid.isEmpty()) return
        playbackController.addTracksToQueue(valid)
        _events.tryEmit(MainUiEvent.AddedAllToQueue(valid.size))
    }

    fun saveCollectionToLibrary(title: String, tracks: List<Track>) {
        val valid = tracks.filter { it.source != TrackSource.PREVIEW }
        if (valid.isEmpty()) return
        viewModelScope.launch {
            val clean = title.trim().ifBlank { "Saved Playlist" }
            musicRepository.createPlaylistWithTracks(clean, valid)
            _events.emit(MainUiEvent.SavedToLibrary(clean))
        }
    }

    fun completeOnboarding(
        selectedGenres: List<String>,
        selectedQuality: AudioQuality,
        audioGranted: Boolean,
    ) {
        viewModelScope.launch {
            preferencesRepository.setPreferredGenres(selectedGenres)
            preferencesRepository.setAudioQuality(selectedQuality)
            preferencesRepository.setOnboardingCompleted(true)
            catalogCacheStore.invalidatePersonalized()
            if (audioGranted || AudioPermissions.hasReadAudioPermission(context)) {
                scanLocalLibrary(showToast = false)
            }
        }
    }

    fun openTastePicker() {
        overlay.value = overlay.value.copy(isTastePickerOpen = true)
    }

    fun closeTastePicker() {
        overlay.value = overlay.value.copy(isTastePickerOpen = false)
    }

    fun updatePreferredGenres(genres: List<String>) {
        overlay.value = overlay.value.copy(isTastePickerOpen = false)
        viewModelScope.launch {
            preferencesRepository.setPreferredGenres(genres)
            catalogCacheStore.invalidatePersonalized()
        }
    }

    fun openAudioPermissionRationale() {
        overlay.value = overlay.value.copy(showAudioPermissionRationale = true)
    }

    fun closeAudioPermissionRationale() {
        overlay.value = overlay.value.copy(showAudioPermissionRationale = false)
    }

    fun openLinkDesktop() {
        overlay.value = overlay.value.copy(
            linkDesktop = LinkDesktopUiState(isOpen = true, isScanning = true),
        )
        scanDesktopsOnLan()
    }

    fun closeLinkDesktop() {
        overlay.value = overlay.value.copy(linkDesktop = LinkDesktopUiState())
    }

    fun clearLinkDesktopError() {
        overlay.value = overlay.value.copy(
            linkDesktop = overlay.value.linkDesktop.copy(errorMessage = null),
        )
    }

    fun scanDesktopsOnLan() {
        viewModelScope.launch {
            overlay.value = overlay.value.copy(
                linkDesktop = overlay.value.linkDesktop.copy(isScanning = true, errorMessage = null),
            )
            val found = LanPairingClient.discoverDesktops()
            overlay.value = overlay.value.copy(
                linkDesktop = overlay.value.linkDesktop.copy(
                    isScanning = false,
                    discoveredDesktops = found,
                ),
            )
        }
    }

    fun linkDesktopWithPin(host: String, port: Int, pin: String) {
        if (overlay.value.linkDesktop.isLinking) return
        viewModelScope.launch {
            val cookie = sessionStore.readSessionCookie()
            if (cookie.isNullOrBlank()) {
                overlay.value = overlay.value.copy(
                    linkDesktop = overlay.value.linkDesktop.copy(
                        errorMessage = "Sign in on PeakRiff Mobile first before linking a PC.",
                    ),
                )
                return@launch
            }
            val profile = sessionStore.accountProfile.value
            overlay.value = overlay.value.copy(
                linkDesktop = overlay.value.linkDesktop.copy(isLinking = true, errorMessage = null),
            )
            val result = LanPairingClient.sendSessionToDesktop(
                host = host,
                port = port,
                pin = pin,
                payload = LanPairingProtocol.PairingPayload(
                    cookie = cookie,
                    displayName = profile?.displayName.orEmpty(),
                    handle = profile?.handle.orEmpty(),
                    avatarUrl = profile?.avatarUrl,
                ),
            )
            when (result) {
                is LanPairingProtocol.PairingSendResult.Success -> {
                    overlay.value = overlay.value.copy(linkDesktop = LinkDesktopUiState())
                    _events.emit(MainUiEvent.DesktopLinked(result.desktopName))
                }
                is LanPairingProtocol.PairingSendResult.WrongPin -> {
                    overlay.value = overlay.value.copy(
                        linkDesktop = overlay.value.linkDesktop.copy(
                            isLinking = false,
                            errorMessage = "Wrong 6-digit code (${result.attemptsLeft} attempts left).",
                        ),
                    )
                }
                LanPairingProtocol.PairingSendResult.Expired -> {
                    overlay.value = overlay.value.copy(
                        linkDesktop = overlay.value.linkDesktop.copy(
                            isLinking = false,
                            errorMessage = "Code expired on PC. Tap Generate New Code on Desktop and try again.",
                        ),
                    )
                }
                LanPairingProtocol.PairingSendResult.Locked -> {
                    overlay.value = overlay.value.copy(
                        linkDesktop = overlay.value.linkDesktop.copy(
                            isLinking = false,
                            errorMessage = "Pairing locked on PC after too many attempts. Generate a fresh code on Desktop.",
                        ),
                    )
                }
                LanPairingProtocol.PairingSendResult.NotLocalNetwork -> {
                    overlay.value = overlay.value.copy(
                        linkDesktop = overlay.value.linkDesktop.copy(
                            isLinking = false,
                            errorMessage = "For your security, only private local Wi-Fi addresses are allowed.",
                        ),
                    )
                }
                LanPairingProtocol.PairingSendResult.ServerVerificationFailed -> {
                    overlay.value = overlay.value.copy(
                        linkDesktop = overlay.value.linkDesktop.copy(
                            isLinking = false,
                            errorMessage = "Security check failed — PC could not prove the 6-digit code. Your session was NOT sent.",
                        ),
                    )
                }
                is LanPairingProtocol.PairingSendResult.NetworkError -> {
                    overlay.value = overlay.value.copy(
                        linkDesktop = overlay.value.linkDesktop.copy(
                            isLinking = false,
                            errorMessage = result.reason,
                        ),
                    )
                }
            }
        }
    }

    fun syncAccountNow() {
        if (!sessionStore.isSignedIn.value) return
        viewModelScope.launch {
            val ok = accountSyncManager.syncNow(force = true)
            if (ok) {
                val state = accountSyncManager.syncState.value
                _events.emit(MainUiEvent.SyncCompleted(state.syncedLikesCount, state.syncedPlaylistsCount))
            } else {
                _events.emit(MainUiEvent.SyncFailed)
            }
        }
    }

    fun scanLocalLibrary(showToast: Boolean = true) {
        viewModelScope.launch {
            val summary = musicRepository.scanLocalMedia()
            if (showToast) {
                _events.emit(MainUiEvent.ScanFinished(summary))
            }
        }
    }

    fun playTracks(track: Track, queue: List<Track>) {
        val list = queue.ifEmpty { listOf(track) }
        val index = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playTracks(list, startIndex = index, shuffle = false)
    }

    fun playTracksAt(tracks: List<Track>, index: Int, shuffle: Boolean = false) {
        playbackController.playTracks(tracks, startIndex = index, shuffle = shuffle)
    }

    fun shuffleTracks(tracks: List<Track>) {
        playbackController.playTracks(tracks, startIndex = 0, shuffle = true)
    }

    fun playTrackAtQueueIndex(index: Int) = playbackController.playTrackAt(index)
    fun moveQueueItem(from: Int, to: Int) = playbackController.moveQueueItem(from, to)
    fun removeQueueItem(index: Int) = playbackController.removeFromQueue(index)
    fun clearUpcomingQueue() = playbackController.clearUpcoming()
    fun togglePlayPause() = playbackController.togglePlayPause()
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun seekToMs(ms: Long) = playbackController.seekTo(ms)
    fun seekToFraction(fraction: Float) = playbackController.seekToFraction(fraction)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeat() = playbackController.cycleRepeatMode()
    fun sampleAudioEnergy(): Float = playbackController.sampleAudioEnergy()

    fun playNext(track: Track) {
        if (track.source == TrackSource.PREVIEW) {
            _events.tryEmit(MainUiEvent.PreviewNotSaveable)
            return
        }
        playbackController.playNext(track)
        _events.tryEmit(MainUiEvent.AddedPlayNext)
    }

    fun addToQueue(track: Track) {
        if (track.source == TrackSource.PREVIEW) {
            _events.tryEmit(MainUiEvent.PreviewNotSaveable)
            return
        }
        playbackController.addToQueue(track)
        _events.tryEmit(MainUiEvent.AddedToQueue)
    }

    fun toggleCurrentFavorite() {
        val current = playbackController.playbackState.value.currentTrack ?: return
        toggleFavorite(current)
    }

    fun toggleFavorite(track: Track) {
        if (track.source == TrackSource.PREVIEW) return
        viewModelScope.launch {
            val isNowFavorite = musicRepository.toggleFavorite(track)
            accountSyncManager.pushFavoriteChangeAsync(track, isNowFavorite)
        }
    }

    fun toggleDownload(track: Track) {
        requestDownloadTrack(track)
    }

    fun requestDownloadTrack(track: Track) {
        viewModelScope.launch {
            if (track.source == TrackSource.LOCAL) {
                _events.emit(MainUiEvent.DownloadLocalOnly)
                return@launch
            }
            if (track.source == TrackSource.PREVIEW) {
                _events.emit(MainUiEvent.PreviewNotSaveable)
                return@launch
            }
            val currentStatus = downloads.value[track.id]?.status
            if (track.source == TrackSource.OFFLINE_DOWNLOAD || currentStatus == DownloadStatus.COMPLETED) {
                downloadManager.removeDownload(track.id)
                _events.emit(MainUiEvent.DownloadRemoved)
                return@launch
            }
            if (currentStatus == DownloadStatus.QUEUED || currentStatus == DownloadStatus.DOWNLOADING) {
                return@launch
            }
            overlay.value = overlay.value.copy(
                pendingDownload = PendingDownloadRequest(track.title, listOf(track)),
            )
        }
    }

    fun requestDownloadTracks(title: String, tracks: List<Track>) {
        val currentMap = downloads.value
        val candidates = tracks.distinctBy { it.id }.filter { track ->
            track.source == TrackSource.ONLINE &&
                currentMap[track.id]?.status !in setOf(
                    DownloadStatus.COMPLETED,
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.QUEUED,
                )
        }
        if (candidates.isEmpty()) {
            _events.tryEmit(MainUiEvent.BatchDownloadStarted(started = 0, alreadyDownloaded = tracks.size, blockedWifiOnly = false))
            return
        }
        overlay.value = overlay.value.copy(
            pendingDownload = PendingDownloadRequest(title = title, tracks = candidates),
        )
    }

    fun dismissDownloadSheet() {
        overlay.value = overlay.value.copy(pendingDownload = null)
    }

    fun confirmDownload(quality: AudioQuality) {
        val request = overlay.value.pendingDownload ?: return
        overlay.value = overlay.value.copy(pendingDownload = null)
        viewModelScope.launch {
            if (request.tracks.size == 1) {
                when (downloadManager.enqueue(request.tracks.first(), qualityOverride = quality)) {
                    DownloadEnqueueResult.STARTED -> Unit // Single live SideDownloadIndicator shows progress directly
                    DownloadEnqueueResult.BLOCKED_WIFI_ONLY -> _events.emit(MainUiEvent.DownloadWifiOnly)
                    DownloadEnqueueResult.ALREADY_DOWNLOADED -> _events.emit(MainUiEvent.DownloadAlreadyExists)
                    DownloadEnqueueResult.UNAVAILABLE -> _events.emit(MainUiEvent.PreviewNotSaveable)
                }
            } else {
                val res = downloadManager.enqueueBatch(request.tracks, quality)
                if (res.blockedWifiOnly || res.started <= 0) {
                    _events.emit(
                        MainUiEvent.BatchDownloadStarted(
                            started = res.started,
                            alreadyDownloaded = res.alreadyDownloaded,
                            blockedWifiOnly = res.blockedWifiOnly,
                        ),
                    )
                }
            }
        }
    }

    fun cancelDownload(trackId: String) {
        viewModelScope.launch {
            downloadManager.removeDownload(trackId)
        }
    }

    fun openLyrics() {
        val track = playbackController.playbackState.value.currentTrack ?: return
        val hasCached = overlay.value.lyricsDocument?.trackId == track.id
        overlay.value = overlay.value.copy(
            isLyricsOpen = true,
            isLoadingLyrics = !hasCached,
        )
        if (!hasCached && loadingLyricsTrackId != track.id) {
            loadLyricsFor(track, forceRefresh = false)
        }
    }

    fun preloadLyricsForCurrent() {
        val track = playbackController.playbackState.value.currentTrack ?: return
        if (overlay.value.lyricsDocument?.trackId == track.id) return
        if (overlay.value.isLoadingLyrics && loadingLyricsTrackId == track.id) return
        overlay.value = overlay.value.copy(isLoadingLyrics = true)
        loadLyricsFor(track, forceRefresh = false)
    }

    fun openStreamInfo() {
        if (playbackController.playbackState.value.currentTrack != null) {
            overlay.value = overlay.value.copy(isStreamInfoOpen = true)
        }
    }

    fun closeStreamInfo() {
        overlay.value = overlay.value.copy(isStreamInfoOpen = false)
    }

    fun refreshLyrics() {
        val track = playbackController.playbackState.value.currentTrack ?: return
        overlay.value = overlay.value.copy(isLoadingLyrics = true)
        loadLyricsFor(track, forceRefresh = true)
    }

    fun closeLyrics() {
        overlay.value = overlay.value.copy(isLyricsOpen = false)
    }

    fun setLyricsFontScale(scale: Float) {
        viewModelScope.launch { preferencesRepository.setLyricsFontScale(scale) }
    }

    private fun loadLyricsFor(track: Track, forceRefresh: Boolean) {
        lyricsJob?.cancel()
        loadingLyricsTrackId = track.id
        lyricsJob = viewModelScope.launch {
            val doc = lyricsRepository.getLyrics(track, forceRefresh = forceRefresh)
            if (loadingLyricsTrackId == track.id) {
                loadingLyricsTrackId = null
                overlay.value = overlay.value.copy(
                    lyricsDocument = doc,
                    isLoadingLyrics = false,
                )
            }
        }
    }

    fun openAudioFx() {
        overlay.value = overlay.value.copy(isAudioFxOpen = true)
    }

    fun closeAudioFx() {
        overlay.value = overlay.value.copy(isAudioFxOpen = false)
    }

    fun setFxEnabled(enabled: Boolean) = playbackController.setFxEnabled(enabled)
    fun setEqBandDb(index: Int, db: Float) = playbackController.setEqBandDb(index, db)
    fun applyEqPreset(presetId: String) = playbackController.applyEqPreset(presetId)
    fun setBassBoost(fraction: Float) = playbackController.setBassBoost(fraction)
    fun setReverbPreset(preset: Int) = playbackController.setReverbPreset(preset)
    fun setSpeed(speed: Float) = playbackController.setSpeed(speed)
    fun setPitch(pitch: Float) = playbackController.setPitch(pitch)
    fun applyVibe(vibe: AudioVibePreset) = playbackController.applyVibe(vibe)
    fun resetFx() = playbackController.resetFx()

    fun openSleepTimer() {
        overlay.value = overlay.value.copy(isSleepTimerOpen = true)
    }

    fun closeSleepTimer() {
        overlay.value = overlay.value.copy(isSleepTimerOpen = false)
    }

    fun startSleepTimerMinutes(minutes: Int) = playbackController.startSleepTimerMinutes(minutes)
    fun startSleepTimerEndOfTrack() = playbackController.startSleepTimerEndOfTrack()
    fun cancelSleepTimer() = playbackController.cancelSleepTimer()

    fun openStorage() {
        overlay.value = overlay.value.copy(isStorageOpen = true)
        refreshStorageStats()
    }

    fun closeStorage() {
        overlay.value = overlay.value.copy(isStorageOpen = false)
    }

    fun setMaxImageCacheMb(mb: Int) {
        viewModelScope.launch { preferencesRepository.setMaxImageCacheMb(mb) }
    }

    fun setMaxAudioCacheMb(mb: Int) {
        viewModelScope.launch {
            preferencesRepository.setMaxAudioCacheMb(mb)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                audioStreamCache.trimToLimit(mb.toLong() * 1024L * 1024L)
            }
            refreshStorageStats()
        }
    }

    fun clearImageCache() {
        viewModelScope.launch {
            runCatching { SingletonImageLoader.get(context).memoryCache?.clear() }
            downloadManager.clearImageCache()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                audioStreamCache.clearAll()
            }
            refreshStorageStats()
            _events.emit(MainUiEvent.CacheCleared)
        }
    }

    fun deleteAllDownloads() {
        viewModelScope.launch {
            downloadManager.deleteAllDownloads()
            refreshStorageStats()
            _events.emit(MainUiEvent.DownloadsCleared)
        }
    }

    private fun refreshStorageStats() {
        viewModelScope.launch {
            val stats = downloadManager.getStorageStats()
            overlay.value = overlay.value.copy(storageStats = stats)
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching { backupManager.exportBackupZip(uri) }
                .onSuccess { _events.emit(MainUiEvent.BackupExported(it)) }
                .onFailure { _events.emit(MainUiEvent.BackupFailed) }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching { backupManager.importBackup(uri) }
                .onSuccess { _events.emit(MainUiEvent.BackupImported(it)) }
                .onFailure { _events.emit(MainUiEvent.BackupFailed) }
        }
    }

    fun prepareExportPlaylistM3u(playlistId: String) {
        pendingM3uExportPlaylistId = playlistId
    }

    fun exportPendingPlaylistM3u(uri: Uri) {
        val playlistId = pendingM3uExportPlaylistId ?: return
        pendingM3uExportPlaylistId = null
        viewModelScope.launch {
            runCatching { backupManager.exportPlaylistM3u(playlistId, uri) }
                .onSuccess { _events.emit(MainUiEvent.M3uExported(it)) }
                .onFailure { _events.emit(MainUiEvent.BackupFailed) }
        }
    }

    fun importPlaylistM3u(uri: Uri) {
        viewModelScope.launch {
            val defaultName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringBeforeLast('.')
                ?.ifBlank { null }
                ?: "Imported Playlist"
            runCatching { backupManager.importPlaylistM3u(defaultName, uri) }
                .onSuccess { _events.emit(MainUiEvent.M3uImported(it)) }
                .onFailure { _events.emit(MainUiEvent.BackupFailed) }
        }
    }

    fun saveSessionCookie(rawCookie: String): Boolean {
        val saved = sessionStore.saveSessionCookie(rawCookie)
        if (saved) {
            streamResolver.clearSessionState()
            viewModelScope.launch {
                accountSyncManager.syncNow(force = true)
            }
            _events.tryEmit(MainUiEvent.SignedIn)
        }
        return saved
    }

    fun signOutAndPurge() {
        sessionStore.purgeAllSessionData()
        streamResolver.clearSessionState()
        AccountAuthAllowlist.wipeWebViewData(null)
        viewModelScope.launch {
            accountSyncManager.onSignOut()
        }
        _events.tryEmit(MainUiEvent.SignedOut)
    }

    fun expandPlayer() {
        if (playbackController.playbackState.value.currentTrack != null) {
            overlay.value = overlay.value.copy(isPlayerExpanded = true)
        }
    }

    fun collapsePlayer() {
        overlay.value = overlay.value.copy(
            isPlayerExpanded = false,
            isQueueOpen = false,
            isLyricsOpen = false,
            isStreamInfoOpen = false,
        )
    }

    fun openQueue() { overlay.value = overlay.value.copy(isQueueOpen = true) }
    fun closeQueue() { overlay.value = overlay.value.copy(isQueueOpen = false) }
    fun openFolders() { overlay.value = overlay.value.copy(isFoldersOpen = true) }
    fun closeFolders() { overlay.value = overlay.value.copy(isFoldersOpen = false) }

    fun setFolderExcluded(path: String, excluded: Boolean) {
        viewModelScope.launch { musicRepository.setFolderExcluded(path, excluded) }
    }

    fun showAllFolders() {
        viewModelScope.launch { musicRepository.clearExcludedFolders() }
    }

    fun openTrackOptions(track: Track) { overlay.value = overlay.value.copy(optionsTrack = track) }
    fun closeTrackOptions() { overlay.value = overlay.value.copy(optionsTrack = null) }

    fun openAddToPlaylist(track: Track) {
        if (track.source == TrackSource.PREVIEW) {
            _events.tryEmit(MainUiEvent.PreviewNotSaveable)
            return
        }
        overlay.value = overlay.value.copy(addToPlaylistTrack = track)
    }

    fun closeAddToPlaylist() { overlay.value = overlay.value.copy(addToPlaylistTrack = null) }
    fun openCreatePlaylistDialog() { overlay.value = overlay.value.copy(showCreatePlaylistDialog = true) }
    fun closeCreatePlaylistDialog() { overlay.value = overlay.value.copy(showCreatePlaylistDialog = false) }

    fun createPlaylist(name: String) {
        val pendingTrack = overlay.value.addToPlaylistTrack
        overlay.value = overlay.value.copy(showCreatePlaylistDialog = false, addToPlaylistTrack = null)
        viewModelScope.launch {
            val id = musicRepository.createPlaylist(name)
            if (pendingTrack != null) {
                musicRepository.addTrackToPlaylist(id, pendingTrack)
                _events.emit(MainUiEvent.AddedToPlaylist(name.trim()))
            }
        }
    }

    fun addPendingTrackToPlaylist(playlist: PlaylistSummary) {
        val track = overlay.value.addToPlaylistTrack ?: return
        overlay.value = overlay.value.copy(addToPlaylistTrack = null)
        viewModelScope.launch {
            musicRepository.addTrackToPlaylist(playlist.id, track)
            _events.emit(MainUiEvent.AddedToPlaylist(playlist.name))
        }
    }

    fun openPlaylistDetail(playlist: PlaylistSummary) {
        overlay.value = overlay.value.copy(activePlaylistId = playlist.id)
    }

    fun closePlaylistDetail() { overlay.value = overlay.value.copy(activePlaylistId = null) }
    fun startRenamingPlaylist(playlist: PlaylistSummary) { overlay.value = overlay.value.copy(renamingPlaylist = playlist) }
    fun cancelRenamingPlaylist() { overlay.value = overlay.value.copy(renamingPlaylist = null) }

    fun confirmRenamePlaylist(newName: String) {
        val target = overlay.value.renamingPlaylist ?: return
        overlay.value = overlay.value.copy(renamingPlaylist = null)
        viewModelScope.launch { musicRepository.renamePlaylist(target.id, newName) }
    }

    fun deletePlaylist(playlist: PlaylistSummary) {
        overlay.value = overlay.value.copy(activePlaylistId = null, renamingPlaylist = null)
        viewModelScope.launch { musicRepository.deletePlaylist(playlist.id) }
    }

    fun removeTrackFromActivePlaylist(index: Int) {
        val playlistId = overlay.value.activePlaylistId ?: return
        viewModelScope.launch { musicRepository.removeTrackFromPlaylist(playlistId, index) }
    }

    fun moveTrackInActivePlaylist(from: Int, to: Int) {
        val playlistId = overlay.value.activePlaylistId ?: return
        viewModelScope.launch { musicRepository.movePlaylistTrack(playlistId, from, to) }
    }

    private data class EngineData(
        val preferences: UserPreferences,
        val playback: PlaybackSnapshot,
        val fx: AudioFxState,
    )

    private data class LibraryMeta(
        val playlists: List<PlaylistSummary>,
        val folders: List<AudioFolder>,
        val scanning: Boolean,
        val isSignedIn: Boolean,
        val accountProfile: AccountProfile?,
    )
}
