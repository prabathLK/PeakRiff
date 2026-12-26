package com.prabath.peakriff.feature.library

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prabath.peakriff.core.data.repository.MusicRepository
import com.prabath.peakriff.core.model.AudioFolder
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.model.ListeningInsights
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.Track
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class LibraryTab(@param:StringRes val labelRes: Int) {
    ALL(R.string.library_tab_all),
    LOCAL(R.string.library_tab_local),
    PLAYLISTS(R.string.library_tab_playlists),
    FAVORITES(R.string.library_tab_favorites),
    DOWNLOADS(R.string.library_tab_downloads),
    INSIGHTS(R.string.library_tab_insights),
}

@Immutable
data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.ALL,
    val localTracks: List<Track> = emptyList(),
    val downloadedTracks: List<Track> = emptyList(),
    val activeDownloads: List<DownloadRecord> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
    val insights: ListeningInsights = ListeningInsights(),
    val isScanning: Boolean = false,
) {
    val excludedFolderCount: Int get() = folders.count { it.isExcluded }
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    musicRepository: MusicRepository,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(LibraryTab.ALL)

    private val mediaPart = combine(
        musicRepository.observeLocalTracks(),
        musicRepository.observeDownloadedTracks(),
        musicRepository.observeDownloads(),
        musicRepository.observeFavorites(),
        musicRepository.observePlaylists(),
    ) { local, downloaded, downloadMap, favs, playlists ->
        val active = downloadMap.values.filter {
            it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING
        }
        MediaPart(local, downloaded, active, favs, playlists)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedTab,
        mediaPart,
        musicRepository.observeFolders(),
        musicRepository.observeListeningInsights(),
        musicRepository.isScanning,
    ) { tab, media, folders, insights, scanning ->
        LibraryUiState(
            selectedTab = tab,
            localTracks = media.local,
            downloadedTracks = media.downloaded,
            activeDownloads = media.active,
            favorites = media.favs,
            playlists = media.playlists,
            folders = folders,
            insights = insights,
            isScanning = scanning,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Lazily,
        initialValue = LibraryUiState(),
    )

    fun selectTab(tab: LibraryTab) {
        selectedTab.update { tab }
    }

    private data class MediaPart(
        val local: List<Track>,
        val downloaded: List<Track>,
        val active: List<DownloadRecord>,
        val favs: List<Track>,
        val playlists: List<PlaylistSummary>,
    )
}
