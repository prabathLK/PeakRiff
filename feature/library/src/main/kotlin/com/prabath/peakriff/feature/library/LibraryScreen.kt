package com.prabath.peakriff.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabath.peakriff.core.common.formatByteProgress
import com.prabath.peakriff.core.designsystem.component.LocalBottomOverlayPadding
import com.prabath.peakriff.core.designsystem.component.PeakRiffBadgePill
import com.prabath.peakriff.core.designsystem.component.PeakRiffCard
import com.prabath.peakriff.core.designsystem.component.PeakRiffCollapsibleTopBar
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillChip
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffSectionHeader
import com.prabath.peakriff.core.designsystem.component.PeakRiffWindowLayout
import com.prabath.peakriff.core.designsystem.component.horizontalFadeEdge
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.LocalPerformanceClass
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.ui.R as UiR
import com.prabath.peakriff.core.ui.component.AccountProfilePill
import com.prabath.peakriff.core.ui.component.EmptyStateCard
import com.prabath.peakriff.core.ui.component.TrackArtwork
import com.prabath.peakriff.core.ui.component.TrackRow

@Composable
fun LibraryRoute(
    windowLayout: PeakRiffWindowLayout,
    playback: PlaybackSnapshot,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onShuffleTracks: (List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onCancelDownload: (String) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onRequestScan: () -> Unit,
    onOpenFolders: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportM3u: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    isSignedIn: Boolean = false,
    accountProfile: AccountProfile? = null,
    onOpenAccount: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryScreen(
        uiState = uiState,
        windowLayout = windowLayout,
        playback = playback,
        isSignedIn = isSignedIn,
        accountProfile = accountProfile,
        onOpenAccount = onOpenAccount,
        onSelectTab = viewModel::selectTab,
        onSelectTrack = onSelectTrack,
        onShuffleTracks = onShuffleTracks,
        onDownloadTracks = onDownloadTracks,
        onCancelDownload = onCancelDownload,
        onOpenTrackOptions = onOpenTrackOptions,
        onRequestScan = onRequestScan,
        onOpenFolders = onOpenFolders,
        onCreatePlaylist = onCreatePlaylist,
        onImportM3u = onImportM3u,
        onOpenPlaylist = onOpenPlaylist,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    windowLayout: PeakRiffWindowLayout,
    playback: PlaybackSnapshot,
    isSignedIn: Boolean,
    accountProfile: AccountProfile?,
    onOpenAccount: () -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onShuffleTracks: (List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onCancelDownload: (String) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onRequestScan: () -> Unit,
    onOpenFolders: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportM3u: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val horizontalPadding = windowLayout.horizontalContentPadding
    val bottomPadding = LocalBottomOverlayPadding.current + 16.dp
    val fontScale = LocalDensity.current.fontScale
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette

    BackHandler(enabled = uiState.selectedTab != LibraryTab.ALL) {
        onSelectTab(LibraryTab.ALL)
    }

    val showCompactAvatar = isSignedIn

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PeakRiffCollapsibleTopBar(
                title = stringResource(R.string.library_title),
                scrollBehavior = scrollBehavior,
                isCompactHeight = true,
                actions = {
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Folder,
                        contentDescription = stringResource(R.string.library_action_folders),
                        onClick = onOpenFolders,
                        size = 38.dp,
                        iconSize = 19.dp,
                        containerColor = Color.Transparent,
                        borderColor = null,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Refresh,
                        contentDescription = stringResource(R.string.library_action_rescan),
                        onClick = onRequestScan,
                        size = 38.dp,
                        iconSize = 19.dp,
                        containerColor = Color.Transparent,
                        borderColor = null,
                        modifier = Modifier.padding(end = if (showCompactAvatar) 4.dp else 10.dp),
                    )
                    if (showCompactAvatar) {
                        AccountProfilePill(
                            profile = accountProfile,
                            onClick = onOpenAccount,
                            showName = false,
                            avatarSize = 30.dp,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
        AnimatedContent(
            targetState = uiState.selectedTab,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                val frac = if (isLowPerf) 0.08f else 0.18f
                val dur = if (isLowPerf) 210 else 300
                (slideInHorizontally(tween(dur, easing = PeakRiffMotion.PageSlideEasing)) { (it * frac).toInt() * dir } +
                    fadeIn(tween(if (isLowPerf) 160 else 230)))
                    .togetherWith(
                        slideOutHorizontally(tween(if (isLowPerf) 190 else 270, easing = PeakRiffMotion.PageSlideEasing)) { -(it * frac).toInt() * dir } +
                            fadeOut(tween(if (isLowPerf) 130 else 180)),
                    )
            },
            label = "library_tab_content",
            modifier = Modifier.fillMaxSize(),
        ) { activeTab ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "library_tabs") {
                val tabsRowState = rememberLazyListState()
                LazyRow(
                    state = tabsRowState,
                    modifier = Modifier.horizontalFadeEdge(tabsRowState, edgeWidth = 26.dp),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(LibraryTab.entries, key = { it.name }) { tab ->
                        val baseLabel = stringResource(tab.labelRes)
                        val count = when (tab) {
                            LibraryTab.LOCAL -> uiState.localTracks.size
                            LibraryTab.PLAYLISTS -> uiState.playlists.size
                            LibraryTab.FAVORITES -> uiState.favorites.size
                            LibraryTab.DOWNLOADS -> uiState.downloadedTracks.size
                            else -> 0
                        }
                        PeakRiffPillChip(
                            label = if (count > 0) "$baseLabel · $count" else baseLabel,
                            selected = uiState.selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                        )
                    }
                }
            }

            if (activeTab == LibraryTab.ALL) {
                if (uiState.insights.lifetimePlays > 0) {
                    item(key = "library_insights_banner", contentType = "insights_banner") {
                        val ins = uiState.insights
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding)
                                .clip(PeakRiffShapes.ArtworkMedium)
                                .background(colors.cardPrimary.copy(alpha = if (colors.isDark) 0.72f else 0.94f))
                                .clickable { onSelectTab(LibraryTab.INSIGHTS) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = PeakRiffIcons.Insights,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.library_insights_summary_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.library_insights_summary_line,
                                        ins.todayPlays,
                                        ins.monthPlays,
                                        ins.lifetimePlays,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = PeakRiffIcons.ChevronRight,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Compact native collection rows (no 2x2 bordered dashboard boxes or corner icon badges)
                item(key = "library_quick_collections", contentType = "quick_collections") {
                    val quickCollections = listOf(
                        Triple(PeakRiffIcons.Favorite, stringResource(R.string.library_stat_favorites), uiState.favorites.size to LibraryTab.FAVORITES),
                        Triple(PeakRiffIcons.Playlist, stringResource(R.string.library_stat_playlists), uiState.playlists.size to LibraryTab.PLAYLISTS),
                        Triple(PeakRiffIcons.Download, stringResource(R.string.library_stat_downloads), uiState.downloadedTracks.size to LibraryTab.DOWNLOADS),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding)
                            .clip(PeakRiffShapes.Card)
                            .background(colors.cardPrimary.copy(alpha = if (colors.isDark) 0.64f else 0.94f)),
                    ) {
                        quickCollections.forEachIndexed { idx, (icon, label, countAndTab) ->
                            LibraryCollectionRow(
                                icon = icon,
                                label = label,
                                count = countAndTab.first,
                                onClick = { onSelectTab(countAndTab.second) },
                            )
                            if (idx < quickCollections.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 52.dp, end = 16.dp)
                                        .height(0.5.dp)
                                        .background(colors.outlineSubtle.copy(alpha = 0.55f)),
                                )
                            }
                        }
                    }
                }
            }

            when (activeTab) {
                LibraryTab.ALL, LibraryTab.LOCAL -> {
                    if (uiState.localTracks.isEmpty()) {
                        item(key = "library_local_empty") {
                            EmptyStateCard(
                                icon = PeakRiffIcons.Folder,
                                title = stringResource(R.string.library_local_title),
                                description = stringResource(R.string.library_local_desc),
                                actionLabel = stringResource(
                                    if (uiState.isScanning) R.string.library_local_scanning else R.string.library_local_action,
                                ),
                                onAction = if (uiState.isScanning) null else onRequestScan,
                                secondaryActionLabel = if (uiState.excludedFolderCount > 0) {
                                    stringResource(R.string.library_action_folders)
                                } else {
                                    null
                                },
                                onSecondaryAction = if (uiState.excludedFolderCount > 0) onOpenFolders else null,
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    } else {
                        item(key = "library_local_header") {
                            PeakRiffSectionHeader(
                                title = stringResource(R.string.library_section_local, uiState.localTracks.size),
                                subtitle = stringResource(R.string.library_section_local_subtitle),
                                trailing = if (uiState.excludedFolderCount > 0) {
                                    {
                                        PeakRiffBadgePill(
                                            text = stringResource(
                                                R.string.library_hidden_folders_pill,
                                                uiState.excludedFolderCount,
                                            ),
                                        )
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                        item(key = "library_local_actions") {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPadding),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PeakRiffPillButton(
                                    text = stringResource(UiR.string.common_play_all),
                                    icon = PeakRiffIcons.Play,
                                    onClick = { onSelectTrack(uiState.localTracks.first(), uiState.localTracks) },
                                )
                                PeakRiffPillButton(
                                    text = stringResource(UiR.string.common_shuffle),
                                    icon = PeakRiffIcons.Shuffle,
                                    onClick = { onShuffleTracks(uiState.localTracks) },
                                    containerColor = colors.cardElevated,
                                    contentColor = colors.textPrimary,
                                    borderColor = colors.outline,
                                )
                            }
                        }
                        items(uiState.localTracks, key = { it.id }) { track ->
                            TrackRow(
                                track = track,
                                isActive = playback.currentTrack?.id == track.id,
                                isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                                onClick = { onSelectTrack(track, uiState.localTracks) },
                                onMoreClick = { onOpenTrackOptions(track) },
                                showFormat = true,
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    }
                }

                LibraryTab.PLAYLISTS -> {
                    item(key = "library_playlists_header") {
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.library_section_playlists, uiState.playlists.size),
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                    }
                    item(key = "library_playlists_actions") {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PeakRiffPillButton(
                                text = stringResource(UiR.string.playlist_new),
                                icon = PeakRiffIcons.Add,
                                onClick = onCreatePlaylist,
                            )
                            PeakRiffPillButton(
                                text = stringResource(UiR.string.common_import_m3u),
                                icon = PeakRiffIcons.Import,
                                onClick = onImportM3u,
                                containerColor = colors.cardElevated,
                                contentColor = colors.textPrimary,
                                borderColor = colors.outline,
                            )
                        }
                    }
                    if (uiState.playlists.isEmpty()) {
                        item(key = "library_playlists_empty") {
                            EmptyStateCard(
                                icon = PeakRiffIcons.Playlist,
                                title = stringResource(R.string.library_playlists_title),
                                description = stringResource(R.string.library_playlists_desc),
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    } else {
                        items(uiState.playlists, key = { it.id }) { playlist ->
                            PlaylistRowCard(
                                playlist = playlist,
                                onClick = { onOpenPlaylist(playlist) },
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    }
                }

                LibraryTab.FAVORITES -> {
                    if (uiState.favorites.isEmpty()) {
                        item(key = "library_favorites_empty") {
                            EmptyStateCard(
                                icon = PeakRiffIcons.FavoriteBorder,
                                title = stringResource(R.string.library_favorites_title),
                                description = stringResource(R.string.library_favorites_desc),
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    } else {
                        item(key = "library_favorites_header", contentType = "section_header") {
                            PeakRiffSectionHeader(
                                title = stringResource(R.string.library_section_favorites, uiState.favorites.size),
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                        item(key = "library_favorites_actions", contentType = "action_row") {
                            val favLabel = stringResource(R.string.library_tab_favorites)
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPadding),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PeakRiffPillButton(
                                    text = stringResource(UiR.string.common_play_all),
                                    icon = PeakRiffIcons.Play,
                                    onClick = { onSelectTrack(uiState.favorites.first(), uiState.favorites) },
                                )
                                if (uiState.favorites.any { it.source == TrackSource.ONLINE }) {
                                    PeakRiffPillButton(
                                        text = stringResource(UiR.string.common_download_all),
                                        icon = PeakRiffIcons.Download,
                                        onClick = { onDownloadTracks(favLabel, uiState.favorites) },
                                        containerColor = colors.cardElevated,
                                        contentColor = colors.textPrimary,
                                        borderColor = colors.outline,
                                    )
                                }
                            }
                        }
                        items(uiState.favorites, key = { it.id }, contentType = { "track_row" }) { track ->
                            TrackRow(
                                track = track,
                                isActive = playback.currentTrack?.id == track.id,
                                isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                                onClick = { onSelectTrack(track, uiState.favorites) },
                                onMoreClick = { onOpenTrackOptions(track) },
                                showFormat = true,
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    }
                }

                LibraryTab.DOWNLOADS -> {
                    if (uiState.activeDownloads.isNotEmpty()) {
                        item(key = "active_dl_header") {
                            PeakRiffSectionHeader(
                                title = stringResource(
                                    R.string.library_section_active_downloads,
                                    uiState.activeDownloads.size,
                                ),
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                        items(uiState.activeDownloads, key = { "dl_${it.trackId}" }, contentType = { "active_download" }) { rec ->
                            PeakRiffCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPadding),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = rec.displayTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = if (rec.status == DownloadStatus.QUEUED && rec.bytesDownloaded == 0L) {
                                            stringResource(UiR.string.download_queued_short)
                                        } else {
                                            formatByteProgress(rec.bytesDownloaded, rec.totalBytes)
                                        },
                                        style = TabularNumberStyle,
                                        color = palette.accent,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { onCancelDownload(rec.trackId) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = PeakRiffIcons.Close,
                                            contentDescription = stringResource(UiR.string.download_cancel_cd),
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                if (rec.totalBytes > 0L && rec.status == DownloadStatus.DOWNLOADING) {
                                    LinearProgressIndicator(
                                        progress = { rec.progress },
                                        color = palette.accent,
                                        trackColor = colors.outline,
                                        modifier = Modifier.fillMaxWidth().clip(CircleShape),
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        color = palette.accent,
                                        trackColor = colors.outline,
                                        modifier = Modifier.fillMaxWidth().clip(CircleShape),
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.downloadedTracks.isEmpty() && uiState.activeDownloads.isEmpty()) {
                        item(key = "library_downloads_empty") {
                            EmptyStateCard(
                                icon = PeakRiffIcons.Offline,
                                title = stringResource(R.string.library_downloads_title),
                                description = stringResource(R.string.library_downloads_desc),
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    } else if (uiState.downloadedTracks.isNotEmpty()) {
                        item(key = "dl_done_header") {
                            PeakRiffSectionHeader(
                                title = stringResource(R.string.library_section_downloads, uiState.downloadedTracks.size),
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                        items(uiState.downloadedTracks, key = { "off_${it.id}" }) { track ->
                            TrackRow(
                                track = track,
                                isActive = playback.currentTrack?.id == track.id,
                                isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                                onClick = { onSelectTrack(track, uiState.downloadedTracks) },
                                onMoreClick = { onOpenTrackOptions(track) },
                                showFormat = true,
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    }
                }

                LibraryTab.INSIGHTS -> {
                    val insights = uiState.insights
                    item(key = "insights_badge") {
                        Row(modifier = Modifier.padding(horizontal = horizontalPadding)) {
                            PeakRiffBadgePill(
                                text = stringResource(R.string.library_insights_badge),
                                leadingIcon = PeakRiffIcons.Shield,
                            )
                        }
                    }
                    if (insights.lifetimePlays == 0) {
                        item(key = "library_insights_empty", contentType = "empty") {
                            EmptyStateCard(
                                icon = PeakRiffIcons.Insights,
                                title = stringResource(R.string.library_insights_title),
                                description = stringResource(R.string.library_insights_desc),
                                modifier = Modifier.padding(horizontal = horizontalPadding),
                            )
                        }
                    } else {
                        item(key = "insights_periods", contentType = "insights_periods") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPadding),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                InsightMetricCard(
                                    label = stringResource(R.string.library_insights_today),
                                    value = insights.todayPlays.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                InsightMetricCard(
                                    label = stringResource(R.string.library_insights_month),
                                    value = insights.monthPlays.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                InsightMetricCard(
                                    label = stringResource(R.string.library_insights_lifetime),
                                    value = insights.lifetimePlays.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        insights.topTrack?.let { top ->
                            item(key = "insights_top_spotlight", contentType = "insights_spotlight") {
                                PeakRiffCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPadding),
                                    containerColor = palette.pillTint,
                                    borderColor = palette.accent.copy(alpha = 0.48f),
                                    contentPadding = PaddingValues(14.dp),
                                    onClick = { onSelectTrack(top, insights.topTracks.ifEmpty { listOf(top) }) },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        TrackArtwork(
                                            artworkUri = top.artworkUri,
                                            contentUri = top.contentUri,
                                            primarySeed = top.primarySeed,
                                            secondarySeed = top.secondarySeed,
                                            tertiarySeed = top.tertiarySeed,
                                            contentDescription = top.title,
                                            modifier = Modifier.size(60.dp),
                                            shape = PeakRiffShapes.ArtworkSmall,
                                            iconSize = 24.dp,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(
                                                    imageVector = PeakRiffIcons.Trophy,
                                                    contentDescription = null,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = stringResource(R.string.library_insights_top_song_label),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = palette.accent,
                                                    maxLines = 1,
                                                )
                                            }
                                            Text(
                                                text = top.title,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 2.dp),
                                            )
                                            Text(
                                                text = "${top.artist} · ${stringResource(R.string.library_insights_play_count, top.playCount)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Icon(
                                            imageVector = PeakRiffIcons.Play,
                                            contentDescription = stringResource(UiR.string.player_play),
                                            tint = palette.accent,
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "insights_totals", contentType = "insights_totals") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPadding),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                InsightMetricCard(
                                    label = stringResource(R.string.library_insights_minutes),
                                    value = insights.estimatedMinutes.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                InsightMetricCard(
                                    label = stringResource(R.string.library_insights_unique),
                                    value = insights.totalTracksPlayed.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        item(key = "insights_top_tracks_hdr") {
                            PeakRiffSectionHeader(
                                title = stringResource(R.string.library_insights_top_tracks),
                                modifier = Modifier.padding(
                                    start = horizontalPadding,
                                    end = horizontalPadding,
                                    top = 4.dp,
                                ),
                            )
                        }
                        val maxTrackPlays = insights.topTracks.maxOf { it.playCount }.coerceAtLeast(1)
                        itemsIndexed(insights.topTracks, key = { _, t -> "ins_t_${t.id}" }) { idx, track ->
                            PeakRiffCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPadding),
                                contentPadding = PaddingValues(12.dp),
                                onClick = { onSelectTrack(track, insights.topTracks) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.accent,
                                        modifier = Modifier.width(22.dp),
                                    )
                                    TrackArtwork(
                                        artworkUri = track.artworkUri,
                                        contentUri = track.contentUri,
                                        primarySeed = track.primarySeed,
                                        secondarySeed = track.secondarySeed,
                                        tertiarySeed = track.tertiarySeed,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp),
                                        shape = PeakRiffShapes.ArtworkSmall,
                                        iconSize = 16.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = track.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(colors.outlineSubtle),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth((track.playCount.toFloat() / maxTrackPlays).coerceIn(0.08f, 1f))
                                                    .height(4.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.accent),
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.library_insights_play_count, track.playCount),
                                        style = TabularNumberStyle,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }

                        if (insights.topArtists.isNotEmpty()) {
                            item(key = "insights_top_artists_hdr") {
                                PeakRiffSectionHeader(
                                    title = stringResource(R.string.library_insights_top_artists),
                                    modifier = Modifier.padding(
                                        start = horizontalPadding,
                                        end = horizontalPadding,
                                        top = 6.dp,
                                    ),
                                )
                            }
                            val maxArtistPlays = insights.topArtists.maxOf { it.playCount }.coerceAtLeast(1)
                            items(insights.topArtists, key = { "ins_a_${it.artist}" }) { stat ->
                                PeakRiffCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPadding),
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stat.artist,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = stringResource(R.string.library_insights_play_count, stat.playCount),
                                            style = TabularNumberStyle,
                                            color = colors.textSecondary,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(colors.outlineSubtle),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((stat.playCount.toFloat() / maxArtistPlays).coerceIn(0.08f, 1f))
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(palette.secondaryAccent),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun InsightMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    Column(
        modifier = modifier
            .clip(PeakRiffShapes.ArtworkMedium)
            .background(colors.cardPrimary.copy(alpha = if (colors.isDark) 0.72f else 0.94f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaylistRowCard(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PeakRiffShapes.ArtworkMedium)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TrackArtwork(
            artworkUri = playlist.coverArtworkUri,
            primarySeed = playlist.primarySeed,
            secondarySeed = playlist.secondarySeed,
            contentDescription = null,
            modifier = Modifier.size(54.dp),
            shape = PeakRiffShapes.ArtworkSmall,
            iconSize = 22.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (playlist.isSynced) {
                    PeakRiffBadgePill(text = stringResource(R.string.library_playlist_synced))
                }
            }
            Text(
                text = stringResource(UiR.string.playlist_track_count, playlist.trackCount),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(
            imageVector = PeakRiffIcons.ChevronRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun LibraryCollectionRow(
    icon: ImageVector,
    label: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = TabularNumberStyle,
            color = colors.textSecondary,
            maxLines = 1,
        )
        Icon(
            imageVector = PeakRiffIcons.ChevronRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}
