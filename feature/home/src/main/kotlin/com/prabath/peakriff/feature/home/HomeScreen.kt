package com.prabath.peakriff.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabath.peakriff.core.designsystem.component.LocalBottomOverlayPadding
import com.prabath.peakriff.core.designsystem.component.PeakRiffCollapsibleTopBar
import com.prabath.peakriff.core.designsystem.component.PeakRiffLogoMark
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillChip
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPulseBars
import com.prabath.peakriff.core.designsystem.component.PeakRiffSatinCardBackdrop
import com.prabath.peakriff.core.designsystem.component.PeakRiffSectionHeader
import com.prabath.peakriff.core.designsystem.component.PeakRiffWindowLayout
import com.prabath.peakriff.core.designsystem.component.horizontalFadeEdge
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.CatalogChip
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogCollectionKind
import com.prabath.peakriff.core.model.CatalogSection
import com.prabath.peakriff.core.model.CatalogSectionLayout
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.ui.R as UiR
import com.prabath.peakriff.core.ui.component.AccountProfilePill
import com.prabath.peakriff.core.ui.component.EmptyStateCard
import com.prabath.peakriff.core.ui.component.QuickPickPillCard
import com.prabath.peakriff.core.ui.component.TrackArtwork
import com.prabath.peakriff.core.ui.component.TrackRow

@Composable
fun HomeRoute(
    windowLayout: PeakRiffWindowLayout,
    playback: PlaybackSnapshot,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onShuffleTracks: (List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenExplore: () -> Unit,
    onRequestScan: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit = {},
    onOpenCollection: (CatalogCollection) -> Unit = {},
    isSignedIn: Boolean = false,
    accountProfile: AccountProfile? = null,
    activeStreamInfo: ActiveStreamInfo? = null,
    onTogglePlayPause: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshGreeting(forceCycle = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    HomeScreen(
        uiState = uiState,
        windowLayout = windowLayout,
        playback = playback,
        isSignedIn = isSignedIn,
        accountProfile = accountProfile,
        activeStreamInfo = activeStreamInfo,
        onTogglePlayPause = onTogglePlayPause,
        onOpenAccount = onOpenAccount,
        onSelectFilter = viewModel::selectFilter,
        onSelectMoodChip = viewModel::selectMoodChip,
        onRefreshPersonalized = viewModel::refreshPersonalized,
        onSelectTrack = onSelectTrack,
        onDownloadTracks = onDownloadTracks,
        onOpenTrackOptions = onOpenTrackOptions,
        onOpenPlayer = onOpenPlayer,
        onOpenExplore = onOpenExplore,
        onRequestScan = onRequestScan,
        onOpenPlaylist = onOpenPlaylist,
        onOpenCollection = onOpenCollection,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    windowLayout: PeakRiffWindowLayout,
    playback: PlaybackSnapshot,
    isSignedIn: Boolean,
    accountProfile: AccountProfile?,
    activeStreamInfo: ActiveStreamInfo?,
    onTogglePlayPause: () -> Unit,
    onOpenAccount: () -> Unit,
    onSelectFilter: (HomeFeedFilter) -> Unit,
    onSelectMoodChip: (CatalogChip?) -> Unit,
    onRefreshPersonalized: () -> Unit,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenExplore: () -> Unit,
    onRequestScan: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenCollection: (CatalogCollection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val horizontalPadding = windowLayout.horizontalContentPadding
    val bottomPadding = LocalBottomOverlayPadding.current + 18.dp
    val fontScale = LocalDensity.current.fontScale
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val listState = rememberLazyListState()

    BackHandler(enabled = uiState.selectedMoodId != null || uiState.selectedFilter != HomeFeedFilter.ALL) {
        if (uiState.selectedMoodId != null) {
            onSelectMoodChip(null)
        } else {
            onSelectFilter(HomeFeedFilter.ALL)
        }
    }

    val isLoadingFeed = (uiState.selectedMoodId != null && uiState.isLoadingMood) ||
        (uiState.selectedMoodId == null && uiState.isLoadingPersonalized && uiState.feedSections.isEmpty())

    val isCompletelyEmpty = !uiState.hasLocalLibrary &&
        uiState.feedSections.isEmpty() &&
        uiState.mostPlayed.isEmpty() &&
        !isLoadingFeed

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val activeMoodTitle = remember(uiState.selectedMoodId, uiState.moodChips) {
                uiState.moodChips.firstOrNull { it.id == uiState.selectedMoodId }?.title
            }
            PeakRiffCollapsibleTopBar(
                title = activeMoodTitle ?: stringResource(R.string.home_greeting_brand),
                scrollBehavior = scrollBehavior,
                isCompactHeight = true,
                navigationIcon = {
                    PeakRiffLogoMark(
                        size = 26.dp,
                        modifier = Modifier.padding(start = 14.dp),
                    )
                },
                actions = {
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Refresh,
                        contentDescription = stringResource(R.string.home_refresh_picks),
                        onClick = onRefreshPersonalized,
                        size = 38.dp,
                        iconSize = 19.dp,
                        containerColor = Color.Transparent,
                        borderColor = null,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Search,
                        contentDescription = stringResource(R.string.home_search_action),
                        onClick = onOpenExplore,
                        size = 38.dp,
                        iconSize = 19.dp,
                        containerColor = Color.Transparent,
                        borderColor = null,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                    if (isSignedIn) {
                        AccountProfilePill(
                            profile = accountProfile,
                            onClick = onOpenAccount,
                            showName = false,
                            avatarSize = 30.dp,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                    } else {
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Account,
                            contentDescription = stringResource(UiR.string.account_profile_cd),
                            onClick = onOpenAccount,
                            size = 38.dp,
                            iconSize = 21.dp,
                            containerColor = Color.Transparent,
                            contentColor = colors.textSecondary,
                            borderColor = null,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (uiState.moodChips.isNotEmpty()) {
                item(key = "home_mood_chips", contentType = "mood_chips") {
                    val moodRowState = rememberLazyListState()
                    LazyRow(
                        state = moodRowState,
                        modifier = Modifier.horizontalFadeEdge(moodRowState, edgeWidth = 26.dp),
                        contentPadding = PaddingValues(horizontal = horizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = uiState.moodChips,
                            key = { it.id },
                            contentType = { "mood_chip" },
                        ) { chip ->
                            val selected = chip.id == uiState.selectedMoodId
                            MoodFilterChip(
                                label = chip.title,
                                selected = selected,
                                onClick = { onSelectMoodChip(chip) },
                            )
                        }
                    }
                }
            }

            // Bottom floating mini-player already shows the active track; avoid duplicating it inside the feed.

            if (isLoadingFeed) {
                item(key = "home_loading", contentType = "loading") {
                    Row(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = tween(220),
                                fadeOutSpec = tween(160),
                            )
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding, vertical = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = stringResource(R.string.home_loading_picks),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            uiState.feedSections.forEachIndexed { idx, section ->
                item(key = "sec_${section.id}_$idx", contentType = "section_${section.layout.name}") {
                    Box(
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(260),
                            fadeOutSpec = tween(180),
                        ),
                    ) {
                        RichHomeSection(
                            section = section,
                            horizontalPadding = horizontalPadding,
                            playback = playback,
                            onSelectTrack = onSelectTrack,
                            onDownloadTracks = onDownloadTracks,
                            onOpenTrackOptions = onOpenTrackOptions,
                            onOpenCollection = onOpenCollection,
                        )
                    }
                }
            }

            if (uiState.selectedMoodId == null && uiState.playlists.isNotEmpty()) {
                item(key = "home_playlists", contentType = "section_playlists") {
                    Column(
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(260),
                            fadeOutSpec = tween(180),
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.home_section_your_playlists),
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                        val playlistsRowState = rememberLazyListState()
                        LazyRow(
                            state = playlistsRowState,
                            modifier = Modifier.horizontalFadeEdge(playlistsRowState, edgeWidth = 26.dp),
                            contentPadding = PaddingValues(horizontal = horizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = uiState.playlists,
                                key = { "hpl_${it.id}" },
                                contentType = { "collection_card" },
                            ) { playlist ->
                                val sub = stringResource(UiR.string.playlist_track_count, playlist.trackCount)
                                CollectionSquareCard(
                                    title = playlist.name,
                                    subtitle = if (playlist.isSynced) "$sub · ${stringResource(UiR.string.playlist_synced_badge)}" else sub,
                                    artworkUri = playlist.coverArtworkUri,
                                    primarySeed = playlist.primarySeed,
                                    secondarySeed = playlist.secondarySeed,
                                    badgeText = if (playlist.isSynced) stringResource(UiR.string.playlist_synced_badge) else null,
                                    onClick = { onOpenPlaylist(playlist) },
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.selectedMoodId == null && uiState.mostPlayed.isNotEmpty()) {
                item(key = "home_most_played", contentType = "section_most_played") {
                    val sectionTitle = stringResource(R.string.home_section_most_played)
                    val mostSection = remember(uiState.mostPlayed, sectionTitle) {
                        CatalogSection(
                            id = "most_played",
                            title = sectionTitle,
                            layout = if (uiState.mostPlayed.size >= 4) CatalogSectionLayout.TRACK_PAGES else CatalogSectionLayout.CAROUSEL,
                            tracks = uiState.mostPlayed,
                        )
                    }
                    Box(
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(260),
                            fadeOutSpec = tween(180),
                        ),
                    ) {
                        RichHomeSection(
                            section = mostSection,
                            horizontalPadding = horizontalPadding,
                            playback = playback,
                            showPlayCounts = true,
                            onSelectTrack = onSelectTrack,
                            onDownloadTracks = onDownloadTracks,
                            onOpenTrackOptions = onOpenTrackOptions,
                            onOpenCollection = onOpenCollection,
                        )
                    }
                }
            }

            if (uiState.selectedMoodId == null && uiState.quickPicks.isNotEmpty()) {
                item(key = "home_quick_picks", contentType = "quick_picks") {
                    Column(
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(260),
                            fadeOutSpec = tween(180),
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.home_section_recent),
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding),
                        ) {
                            val columns = when {
                                maxWidth >= 900.dp -> 4
                                maxWidth >= 600.dp -> 3
                                maxWidth >= 300.dp && fontScale <= 1.38f -> 2
                                else -> 1
                            }
                            val spacing = 10.dp
                            val rows = uiState.quickPicks.chunked(columns)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(spacing),
                            ) {
                                rows.forEach { rowTracks ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(spacing),
                                    ) {
                                        rowTracks.forEach { track ->
                                            QuickPickPillCard(
                                                track = track,
                                                isActive = playback.currentTrack?.id == track.id,
                                                isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                                                onClick = { onSelectTrack(track, uiState.quickPicks) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(columns - rowTracks.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.selectedMoodId == null && uiState.hasLocalLibrary) {
                item(key = "home_lib_header", contentType = "section_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.home_section_songs),
                            subtitle = stringResource(R.string.home_section_songs_subtitle, uiState.visibleTracks.size),
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                        val filterRowState = rememberLazyListState()
                        LazyRow(
                            state = filterRowState,
                            modifier = Modifier.horizontalFadeEdge(filterRowState, edgeWidth = 26.dp),
                            contentPadding = PaddingValues(horizontal = horizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = HomeFeedFilter.entries,
                                key = { it.name },
                                contentType = { "filter_chip" },
                            ) { filter ->
                                PeakRiffPillChip(
                                    label = stringResource(filter.labelRes),
                                    selected = uiState.selectedFilter == filter,
                                    onClick = { onSelectFilter(filter) },
                                )
                            }
                        }
                    }
                }

                val visible = uiState.visibleTracks
                if (visible.isEmpty()) {
                    item(key = "home_empty_filtered", contentType = "empty") {
                        EmptyStateCard(
                            icon = PeakRiffIcons.MusicNote,
                            title = stringResource(R.string.home_empty_filtered_title),
                            description = stringResource(R.string.home_empty_filtered_desc),
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                    }
                } else {
                    items(
                        items = visible,
                        key = { "lib_${it.id}" },
                        contentType = { "track_row" },
                    ) { track ->
                        TrackRow(
                            track = track,
                            isActive = playback.currentTrack?.id == track.id,
                            isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                            onClick = { onSelectTrack(track, visible) },
                            onMoreClick = { onOpenTrackOptions(track) },
                            showFormat = true,
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                    }
                }
            } else if (isCompletelyEmpty) {
                item(key = "home_empty_all", contentType = "empty") {
                    EmptyStateCard(
                        icon = PeakRiffIcons.MusicNote,
                        title = stringResource(R.string.home_empty_all_title),
                        description = stringResource(R.string.home_empty_all_desc),
                        actionLabel = stringResource(
                            if (uiState.isScanning) R.string.home_empty_scanning_cta else R.string.home_empty_scan_cta,
                        ),
                        onAction = if (uiState.isScanning) null else onRequestScan,
                        secondaryActionLabel = stringResource(R.string.home_empty_explore_cta),
                        onSecondaryAction = onOpenExplore,
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val bg = when {
        selected -> palette.pillTint
        else -> colors.cardElevated.copy(alpha = if (colors.isDark) 0.72f else 0.92f)
    }
    val fg = when {
        selected -> palette.accent
        else -> colors.textSecondary
    }

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Tab) {
                haptics.toggle()
                onClick()
            }
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun RichHomeSection(
    section: CatalogSection,
    horizontalPadding: Dp,
    playback: PlaybackSnapshot,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenCollection: (CatalogCollection) -> Unit,
    showPlayCounts: Boolean = false,
) {
    when (section.layout) {
        CatalogSectionLayout.TRACK_PAGES -> {
            if (section.tracks.isEmpty()) return
            PagedTrackRowsShelf(
                section = section,
                horizontalPadding = horizontalPadding,
                playback = playback,
                showPlayCounts = showPlayCounts,
                onSelectTrack = onSelectTrack,
                onDownloadTracks = onDownloadTracks,
                onOpenTrackOptions = onOpenTrackOptions,
            )
        }

        CatalogSectionLayout.FEATURED -> {
            val featured = section.featuredCollection ?: section.collections.firstOrNull() ?: return
            FeaturedSimilarSection(
                section = section,
                collection = featured,
                horizontalPadding = horizontalPadding,
                playback = playback,
                onSelectTrack = onSelectTrack,
                onOpenTrackOptions = onOpenTrackOptions,
                onOpenCollection = onOpenCollection,
            )
        }

        CatalogSectionLayout.DAILY_MIX -> {
            val featured = section.featuredCollection ?: section.collections.firstOrNull() ?: return
            DailyDiscoverSection(
                sectionTitle = section.title,
                collection = featured,
                horizontalPadding = horizontalPadding,
                onOpenCollection = onOpenCollection,
                onPlayPreview = { tracks ->
                    if (tracks.isNotEmpty()) {
                        onSelectTrack(tracks.first(), tracks)
                    } else {
                        onOpenCollection(featured)
                    }
                },
            )
        }

        CatalogSectionLayout.CAROUSEL -> {
            SquareCarouselSection(
                section = section,
                horizontalPadding = horizontalPadding,
                playback = playback,
                showPlayCounts = showPlayCounts,
                onSelectTrack = onSelectTrack,
                onDownloadTracks = onDownloadTracks,
                onOpenTrackOptions = onOpenTrackOptions,
                onOpenCollection = onOpenCollection,
            )
        }
    }
}

@Composable
private fun PagedTrackRowsShelf(
    section: CatalogSection,
    horizontalPadding: Dp,
    playback: PlaybackSnapshot,
    showPlayCounts: Boolean,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()
    val hasOnline = remember(section.tracks) { section.tracks.any { it.source == TrackSource.ONLINE } }
    val columns = remember(section.tracks) { section.tracks.chunked(4) }
    val rowState = rememberLazyListState()
    val fling = rememberSnapFlingBehavior(lazyListState = rowState)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ShelfTitleHeader(
            title = section.title,
            strapline = section.strapline,
            straplineAvatarUri = section.straplineAvatarUri,
            subtitle = section.subtitle,
            modifier = Modifier.padding(horizontal = horizontalPadding),
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasOnline) {
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Download,
                            contentDescription = stringResource(UiR.string.common_download_all),
                            onClick = { onDownloadTracks(section.title, section.tracks) },
                            size = 32.dp,
                            iconSize = 16.dp,
                            containerColor = Color.Transparent,
                            borderColor = colors.outline,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, colors.outline, CircleShape)
                            .clickable(role = Role.Button) {
                                haptics.tap()
                                onSelectTrack(section.tracks.first(), section.tracks)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(UiR.string.common_play_all),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            },
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val colWidth = (maxWidth - horizontalPadding * 2 - 22.dp).coerceIn(256.dp, 368.dp)
            LazyRow(
                state = rowState,
                modifier = Modifier.horizontalFadeEdge(rowState, edgeWidth = 26.dp),
                flingBehavior = fling,
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(
                    items = columns,
                    key = { colIdx, _ -> "${section.id}_col_$colIdx" },
                    contentType = { _, _ -> "track_col" },
                ) { _, colTracks ->
                    Column(
                        modifier = Modifier.width(colWidth),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        colTracks.forEach { track ->
                            val isActive = playback.currentTrack?.id == track.id
                            val sub = if (showPlayCounts && track.playCount > 0) {
                                val countLabel = if (track.playCount == 1) {
                                    stringResource(R.string.home_play_count_one)
                                } else {
                                    stringResource(R.string.home_play_count_badge, track.playCount)
                                }
                                "${track.artist} · $countLabel"
                            } else {
                                track.artist
                            }
                            CompactShelfTrackRow(
                                track = track,
                                subtitle = sub,
                                isActive = isActive,
                                onClick = { onSelectTrack(track, section.tracks) },
                                onMoreClick = { onOpenTrackOptions(track) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactShelfTrackRow(
    track: Track,
    subtitle: String,
    isActive: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    onClick()
                },
                onLongClick = {
                    haptics.confirm()
                    onMoreClick()
                },
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TrackArtwork(
            artworkUri = track.artworkUri,
            contentUri = track.contentUri,
            primarySeed = track.primarySeed,
            secondarySeed = track.secondarySeed,
            tertiarySeed = track.tertiarySeed,
            contentDescription = track.title,
            modifier = Modifier.size(50.dp),
            shape = RoundedCornerShape(10.dp),
            iconSize = 18.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isActive) palette.accent else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = stringResource(UiR.string.common_more_options)) {
                    haptics.tap()
                    onMoreClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = PeakRiffIcons.MoreVert,
                contentDescription = stringResource(UiR.string.common_more_options),
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SquareCarouselSection(
    section: CatalogSection,
    horizontalPadding: Dp,
    playback: PlaybackSnapshot,
    showPlayCounts: Boolean,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenCollection: (CatalogCollection) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val hasTrackItems = section.collections.isEmpty() && section.tracks.isNotEmpty()
    val hasOnline = remember(section.tracks) { section.tracks.any { it.source == TrackSource.ONLINE } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShelfTitleHeader(
            title = section.title,
            strapline = section.strapline,
            straplineAvatarUri = section.straplineAvatarUri,
            subtitle = section.subtitle,
            modifier = Modifier.padding(horizontal = horizontalPadding),
            trailing = if (hasTrackItems) {
                {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (hasOnline) {
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.Download,
                                contentDescription = stringResource(UiR.string.common_download_all),
                                onClick = { onDownloadTracks(section.title, section.tracks) },
                                size = 32.dp,
                                iconSize = 16.dp,
                                containerColor = colors.cardElevated,
                            )
                        }
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Play,
                            contentDescription = stringResource(UiR.string.common_play_all),
                            onClick = { onSelectTrack(section.tracks.first(), section.tracks) },
                            size = 32.dp,
                            iconSize = 17.dp,
                            containerColor = palette.pillTint,
                            contentColor = palette.accent,
                            borderColor = palette.accent.copy(alpha = 0.40f),
                        )
                    }
                }
            } else {
                null
            },
        )

        val carouselState = rememberLazyListState()
        LazyRow(
            state = carouselState,
            modifier = Modifier.horizontalFadeEdge(carouselState, edgeWidth = 26.dp),
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (section.collections.isNotEmpty()) {
                items(
                    items = section.collections,
                    key = { "${section.id}_c_${it.id}" },
                    contentType = { "collection_card" },
                ) { col ->
                    val badge = when (col.kind) {
                        CatalogCollectionKind.MIX -> stringResource(UiR.string.playlist_mix_badge)
                        CatalogCollectionKind.ALBUM -> null
                        CatalogCollectionKind.PLAYLIST -> null
                    }
                    CollectionSquareCard(
                        title = col.title,
                        subtitle = col.subtitle,
                        artworkUri = col.coverArtworkUri,
                        primarySeed = col.primarySeed,
                        secondarySeed = col.secondarySeed,
                        badgeText = badge,
                        onClick = { onOpenCollection(col) },
                    )
                }
            } else {
                itemsIndexed(
                    items = section.tracks,
                    key = { idx, t -> "${section.id}_t_${t.id}_$idx" },
                    contentType = { _, _ -> "track_card" },
                ) { idx, track ->
                    HomeShelfTrackCard(
                        track = track,
                        isActive = playback.currentTrack?.id == track.id,
                        badgeText = if (showPlayCounts) "#${idx + 1}" else null,
                        subtitleOverride = if (showPlayCounts && track.playCount > 0) {
                            if (track.playCount == 1) {
                                stringResource(R.string.home_play_count_one)
                            } else {
                                stringResource(R.string.home_play_count_badge, track.playCount)
                            }
                        } else {
                            null
                        },
                        onClick = { onSelectTrack(track, section.tracks) },
                        onLongClick = { onOpenTrackOptions(track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedSimilarSection(
    section: CatalogSection,
    collection: CatalogCollection,
    horizontalPadding: Dp,
    playback: PlaybackSnapshot,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenCollection: (CatalogCollection) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val seedColor = Color(collection.primarySeed)
    val cardBg = remember(collection.primarySeed, colors.cardPrimary, colors.isDark) {
        val top = lerp(colors.cardPrimary, seedColor, if (colors.isDark) 0.28f else 0.14f)
        val bottom = lerp(colors.cardPrimary, Color.Black, if (colors.isDark) 0.18f else 0f)
        Brush.verticalGradient(listOf(top, bottom))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShelfTitleHeader(
            title = section.title,
            strapline = section.strapline.ifBlank { stringResource(R.string.home_section_similar_strapline) },
            straplineAvatarUri = section.straplineAvatarUri ?: collection.coverArtworkUri,
            subtitle = "",
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PeakRiffShapes.HeroCard,
            color = colors.cardPrimary,
            border = BorderStroke(1.dp, seedColor.copy(alpha = if (colors.isDark) 0.30f else 0.20f)),
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg)
                    .clickable(role = Role.Button) {
                        haptics.tap()
                        onOpenCollection(collection)
                    }
                    .padding(16.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TrackArtwork(
                        artworkUri = collection.coverArtworkUri,
                        primarySeed = collection.primarySeed,
                        secondarySeed = collection.secondarySeed,
                        tertiarySeed = collection.tertiarySeed,
                        contentDescription = collection.title,
                        modifier = Modifier.size(174.dp),
                        shape = PeakRiffShapes.ArtworkMedium,
                        iconSize = 46.dp,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = collection.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (collection.subtitle.isNotBlank()) {
                            Text(
                                text = collection.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Play,
                        contentDescription = stringResource(UiR.string.common_play_all),
                        onClick = {
                            if (collection.previewTracks.isNotEmpty()) {
                                onSelectTrack(collection.previewTracks.first(), collection.previewTracks)
                            } else {
                                onOpenCollection(collection)
                            }
                        },
                        size = 44.dp,
                        containerColor = if (colors.isDark) Color.White else palette.accent,
                        contentColor = if (colors.isDark) Color.Black else palette.onAccent,
                        borderColor = null,
                    )
                }

                if (collection.previewTracks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        collection.previewTracks.take(4).forEachIndexed { idx, track ->
                            val isActive = playback.currentTrack?.id == track.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button) {
                                        haptics.tap()
                                        onSelectTrack(track, collection.previewTracks)
                                    }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = TabularNumberStyle.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isActive) palette.accent else colors.textMuted,
                                    modifier = Modifier.width(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isActive) palette.accent else colors.textPrimary,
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
                                }
                                Icon(
                                    imageVector = PeakRiffIcons.MoreVert,
                                    contentDescription = stringResource(UiR.string.common_more_options),
                                    tint = colors.textMuted,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .clickable { onOpenTrackOptions(track) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyDiscoverSection(
    sectionTitle: String,
    collection: CatalogCollection,
    horizontalPadding: Dp,
    onOpenCollection: (CatalogCollection) -> Unit,
    onPlayPreview: (List<Track>) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val seedA = Color(collection.primarySeed)
    val seedB = Color(collection.secondarySeed)
    val bgBrush = remember(collection.primarySeed, collection.secondarySeed, colors.cardPrimary, colors.isDark) {
        val c1 = lerp(colors.cardElevated, seedA, if (colors.isDark) 0.36f else 0.20f)
        val c2 = lerp(colors.cardPrimary, seedB, if (colors.isDark) 0.24f else 0.14f)
        Brush.linearGradient(listOf(c1, c2))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PeakRiffSectionHeader(title = sectionTitle)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PeakRiffShapes.HeroCard,
            color = colors.cardPrimary,
            border = BorderStroke(1.dp, seedA.copy(alpha = if (colors.isDark) 0.34f else 0.22f)),
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgBrush)
                    .clickable(role = Role.Button) {
                        haptics.tap()
                        onOpenCollection(collection)
                    }
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = collection.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = PeakRiffIcons.ChevronRight,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (collection.subtitle.isNotBlank()) {
                            Text(
                                text = collection.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Play,
                        contentDescription = stringResource(UiR.string.common_play_all),
                        onClick = { onPlayPreview(collection.previewTracks) },
                        size = 44.dp,
                        containerColor = if (colors.isDark) Color.White else palette.accent,
                        contentColor = if (colors.isDark) Color.Black else palette.onAccent,
                        borderColor = null,
                    )
                }

                val previews = collection.previewTracks.take(4)
                if (previews.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        previews.forEach { track ->
                            TrackArtwork(
                                artworkUri = track.artworkUri,
                                primarySeed = track.primarySeed,
                                secondarySeed = track.secondarySeed,
                                tertiarySeed = track.tertiarySeed,
                                contentDescription = track.title,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(74.dp),
                                shape = RoundedCornerShape(12.dp),
                                iconSize = 20.dp,
                            )
                        }
                    }
                } else {
                    TrackArtwork(
                        artworkUri = collection.coverArtworkUri,
                        primarySeed = collection.primarySeed,
                        secondarySeed = collection.secondarySeed,
                        contentDescription = collection.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        shape = RoundedCornerShape(16.dp),
                        iconSize = 36.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfTitleHeader(
    title: String,
    strapline: String,
    straplineAvatarUri: String?,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (strapline.isNotBlank() && !straplineAvatarUri.isNullOrBlank()) {
            TrackArtwork(
                artworkUri = straplineAvatarUri,
                primarySeed = 0xFF4F46E5L,
                secondarySeed = 0xFF0EA5E9L,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                iconSize = 16.dp,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            if (strapline.isNotBlank()) {
                Text(
                    text = strapline.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (strapline.isNotBlank()) palette.accent else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun CollectionSquareCard(
    title: String,
    subtitle: String,
    artworkUri: String?,
    primarySeed: Long,
    secondarySeed: Long,
    onClick: () -> Unit,
    badgeText: String? = null,
) {
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()

    Column(
        modifier = Modifier
            .width(150.dp)
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
            .clickable(role = Role.Button) {
                haptics.tap()
                onClick()
            },
    ) {
        Box(modifier = Modifier.size(150.dp)) {
            TrackArtwork(
                artworkUri = artworkUri,
                primarySeed = primarySeed,
                secondarySeed = secondarySeed,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(16.dp),
                iconSize = 36.dp,
            )
            if (!badgeText.isNullOrBlank()) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeShelfTrackCard(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    badgeText: String? = null,
    subtitleOverride: String? = null,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
            .combinedClickable(
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    onClick()
                },
                onLongClick = {
                    haptics.confirm()
                    onLongClick()
                },
            ),
    ) {
        Box(modifier = Modifier.size(142.dp)) {
            TrackArtwork(
                artworkUri = track.artworkUri,
                contentUri = track.contentUri,
                primarySeed = track.primarySeed,
                secondarySeed = track.secondarySeed,
                tertiarySeed = track.tertiarySeed,
                contentDescription = track.title,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(16.dp),
                iconSize = 32.dp,
            )
            if (!badgeText.isNullOrBlank()) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isActive) palette.accent else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = subtitleOverride ?: track.artist,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun CompactNowPlayingHero(
    activeTrack: Track,
    isPlaying: Boolean,
    streamInfo: ActiveStreamInfo?,
    onTogglePlayPause: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val start = if (palette.isDynamic) {
        lerp(colors.cardPrimary, palette.primaryGlow, if (colors.isDark) 0.62f else 0.44f)
    } else {
        colors.cardPrimary
    }
    val end = if (palette.isDynamic) {
        lerp(colors.cardPrimary, palette.secondaryGlow, if (colors.isDark) 0.40f else 0.28f)
    } else {
        colors.cardPrimary
    }
    val glow = if (palette.isDynamic) {
        palette.accent.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
    } else {
        Color.Transparent
    }
    val borderBrush = remember(palette.isDynamic, palette.accent, palette.secondaryAccent, colors.isDark, colors.outlineSubtle) {
        if (palette.isDynamic) {
            Brush.horizontalGradient(
                listOf(
                    palette.accent.copy(alpha = if (colors.isDark) 0.42f else 0.30f),
                    palette.secondaryAccent.copy(alpha = if (colors.isDark) 0.32f else 0.22f),
                ),
            )
        } else {
            Brush.horizontalGradient(listOf(colors.outlineSubtle, colors.outlineSubtle))
        }
    }
    val playBrush = remember(palette.accent, palette.secondaryAccent) {
        Brush.linearGradient(listOf(palette.accent, palette.secondaryAccent))
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = PeakRiffShapes.Card,
        color = colors.cardPrimary,
        border = BorderStroke(1.dp, borderBrush),
        tonalElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PeakRiffShapes.Card)
                .clickable(role = Role.Button) {
                    haptics.tap()
                    onOpenPlayer()
                },
        ) {
            PeakRiffSatinCardBackdrop(
                start = start,
                end = end,
                glow = glow,
                isDark = colors.isDark,
                modifier = Modifier.matchParentSize(),
            )
            val qualityBadge = streamInfo?.compactBadge
                ?: activeTrack.bitrateKbps.takeIf { it > 0 }?.let { "${activeTrack.formatLabel} · $it kbps" }
                ?: stringResource(UiR.string.player_now_playing)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TrackArtwork(
                    artworkUri = activeTrack.artworkUri,
                    contentUri = activeTrack.contentUri,
                    primarySeed = activeTrack.primarySeed,
                    secondarySeed = activeTrack.secondarySeed,
                    tertiarySeed = activeTrack.tertiarySeed,
                    contentDescription = activeTrack.title,
                    modifier = Modifier.size(50.dp),
                    shape = PeakRiffShapes.ArtworkSmall,
                    iconSize = 20.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PeakRiffPulseBars(
                            isPlaying = isPlaying,
                            accent = palette.accent,
                            secondary = palette.secondaryAccent,
                            barCount = 4,
                            barWidth = 2.2.dp,
                            barSpacing = 1.6.dp,
                            maxHeight = 11.dp,
                        )
                        Text(
                            text = qualityBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = activeTrack.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeTrack.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val corner by animateDpAsState(
                    targetValue = if (isPlaying) 14.dp else 22.dp,
                    animationSpec = PeakRiffMotion.snappySpring(),
                    label = "hero_play_corner",
                )
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(corner))
                        .background(playBrush)
                        .clickable(role = Role.Button) {
                            haptics.tap()
                            onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (scaleIn(tween(150), 0.72f) + fadeIn(tween(130)))
                                .togetherWith(scaleOut(tween(120), 0.72f) + fadeOut(tween(110)))
                        },
                        label = "hero_play_icon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) PeakRiffIcons.Pause else PeakRiffIcons.Play,
                            contentDescription = null,
                            tint = palette.onAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
