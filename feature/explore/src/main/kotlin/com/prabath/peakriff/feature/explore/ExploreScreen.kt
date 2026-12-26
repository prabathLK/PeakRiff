package com.prabath.peakriff.feature.explore

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabath.peakriff.core.designsystem.component.LocalBottomOverlayPadding
import com.prabath.peakriff.core.designsystem.component.PeakRiffCard
import com.prabath.peakriff.core.designsystem.component.PeakRiffCollapsibleTopBar
import com.prabath.peakriff.core.designsystem.component.horizontalFadeEdge
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillChip
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffSectionHeader
import com.prabath.peakriff.core.designsystem.component.PeakRiffWindowLayout
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.ui.R as UiR
import com.prabath.peakriff.core.ui.component.AccountProfilePill
import com.prabath.peakriff.core.ui.component.EmptyStateCard
import com.prabath.peakriff.core.ui.component.TrackArtwork
import com.prabath.peakriff.core.ui.component.TrackRow
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun ExploreRoute(
    windowLayout: PeakRiffWindowLayout,
    playback: PlaybackSnapshot,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenCollection: (CatalogCollection) -> Unit = {},
    isSignedIn: Boolean = false,
    accountProfile: AccountProfile? = null,
    onOpenAccount: () -> Unit = {},
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ExploreScreen(
        uiState = uiState,
        windowLayout = windowLayout,
        playback = playback,
        isSignedIn = isSignedIn,
        accountProfile = accountProfile,
        onOpenAccount = onOpenAccount,
        onQueryChange = viewModel::onQueryChange,
        onSubmitSearch = viewModel::submitSearch,
        onRecordSearch = viewModel::recordSearch,
        onRemoveRecentSearch = viewModel::removeRecentSearch,
        onClearRecentSearches = viewModel::clearRecentSearches,
        onSelectScope = viewModel::selectScope,
        onRetryOnline = viewModel::retryOnlineSearch,
        onSelectTrack = onSelectTrack,
        onDownloadTracks = onDownloadTracks,
        onOpenTrackOptions = onOpenTrackOptions,
        onOpenCollection = onOpenCollection,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    uiState: ExploreUiState,
    windowLayout: PeakRiffWindowLayout,
    playback: PlaybackSnapshot,
    isSignedIn: Boolean,
    accountProfile: AccountProfile?,
    onOpenAccount: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onRecordSearch: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onSelectScope: (SearchScope) -> Unit,
    onRetryOnline: () -> Unit,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onOpenCollection: (CatalogCollection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val textState = rememberTextFieldState(initialText = uiState.query)
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }
            .distinctUntilChanged()
            .collect(onQueryChange)
    }

    val horizontalPadding = windowLayout.horizontalContentPadding
    val bottomPadding = LocalBottomOverlayPadding.current + 16.dp
    val focusManager = LocalFocusManager.current
    val fontScale = LocalDensity.current.fontScale
    val activeQuery = textState.text.toString()
    BackHandler(enabled = activeQuery.isNotBlank()) {
        textState.clearText()
        focusManager.clearFocus()
    }
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    val showCompactAvatar by remember(isSignedIn, windowLayout.isCompactHeight, scrollBehavior) {
        derivedStateOf {
            isSignedIn && (windowLayout.isCompactHeight || scrollBehavior.state.collapsedFraction > 0.35f)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PeakRiffCollapsibleTopBar(
                title = stringResource(R.string.explore_title),
                scrollBehavior = scrollBehavior,
                isCompactHeight = windowLayout.isCompactHeight,
                expandedTopContent = {
                    if (isSignedIn) {
                        AccountProfilePill(
                            profile = accountProfile,
                            onClick = onOpenAccount,
                        )
                    }
                },
                actions = {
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
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "explore_search_bar", contentType = "search_bar") {
                PillSearchBar(
                    state = textState,
                    onSearch = {
                        focusManager.clearFocus()
                        onSubmitSearch(activeQuery)
                    },
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                )
            }

            item(key = "explore_scope_chips", contentType = "scope_chips") {
                val scopeRowState = rememberLazyListState()
                LazyRow(
                    state = scopeRowState,
                    modifier = Modifier.horizontalFadeEdge(scopeRowState, edgeWidth = 26.dp),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = SearchScope.entries,
                        key = { it.name },
                        contentType = { "scope_chip" },
                    ) { scope ->
                        PeakRiffPillChip(
                            label = stringResource(scopeLabelRes(scope)),
                            selected = uiState.scope == scope,
                            onClick = { onSelectScope(scope) },
                        )
                    }
                }
            }

            if (activeQuery.isBlank()) {
                if (uiState.recentSearches.isNotEmpty()) {
                    item(key = "explore_recent_header", contentType = "section_header") {
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.explore_section_recent),
                            trailing = {
                                Text(
                                    text = stringResource(UiR.string.common_clear),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.accent,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) {
                                            haptics.tap()
                                            onClearRecentSearches()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            },
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .padding(horizontal = horizontalPadding),
                        )
                    }
                    item(key = "explore_recent_chips", contentType = "recent_chips") {
                        FlowRow(
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.recentSearches.forEach { query ->
                                RecentSearchChip(
                                    query = query,
                                    onClick = {
                                        textState.setTextAndPlaceCursorAtEnd(query)
                                        focusManager.clearFocus()
                                        onSubmitSearch(query)
                                    },
                                    onRemove = { onRemoveRecentSearch(query) },
                                )
                            }
                        }
                    }
                }

                if (uiState.preferredGenres.isNotEmpty()) {
                    item(key = "explore_genres_header", contentType = "section_header") {
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.explore_section_your_genres),
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                    }
                    item(key = "explore_genres_row", contentType = "genre_chips") {
                        val genresRowState = rememberLazyListState()
                        LazyRow(
                            state = genresRowState,
                            modifier = Modifier.horizontalFadeEdge(genresRowState, edgeWidth = 26.dp),
                            contentPadding = PaddingValues(horizontal = horizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = uiState.preferredGenres,
                                key = { "pref_${it.lowercase()}" },
                                contentType = { "genre_chip" },
                            ) { genre ->
                                PeakRiffPillChip(
                                    label = genre,
                                    selected = false,
                                    leadingIcon = PeakRiffIcons.MusicNote,
                                    onClick = {
                                        textState.setTextAndPlaceCursorAtEnd(genre)
                                        focusManager.clearFocus()
                                        onSubmitSearch(genre)
                                    },
                                )
                            }
                        }
                    }
                }

                item(key = "explore_moods_header", contentType = "section_header") {
                    PeakRiffSectionHeader(
                        title = stringResource(R.string.explore_section_moods),
                        modifier = Modifier
                            .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                            .padding(horizontal = horizontalPadding),
                    )
                }

                item(key = "explore_moods_grid", contentType = "moods_grid") {
                    BoxWithConstraints(
                        modifier = Modifier
                            .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding),
                    ) {
                        val columns = when {
                            maxWidth >= 600.dp -> 4
                            maxWidth >= 280.dp && fontScale <= 1.45f -> 2
                            else -> 1
                        }
                        val spacing = 10.dp
                        val rows = uiState.moods.chunked(columns)

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing),
                        ) {
                            rows.forEach { rowMoods ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing),
                                ) {
                                    rowMoods.forEach { mood ->
                                        MoodGradientCard(
                                            mood = mood,
                                            onClick = {
                                                textState.setTextAndPlaceCursorAtEnd(mood.query)
                                                focusManager.clearFocus()
                                                onSubmitSearch(mood.query)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(columns - rowMoods.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                uiState.homeSections.forEach { section ->
                    item(key = "section_header_${section.id}", contentType = "section_header") {
                        val hasOnline = remember(section.tracks) {
                            section.tracks.any { it.source == TrackSource.ONLINE }
                        }
                        PeakRiffSectionHeader(
                            title = section.title,
                            trailing = if (section.tracks.isNotEmpty()) {
                                {
                                    ExploreSectionActions(
                                        hasDownloadable = hasOnline,
                                        onPlayAll = { onSelectTrack(section.tracks.first(), section.tracks) },
                                        onDownloadAll = { onDownloadTracks(section.title, section.tracks) },
                                    )
                                }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .padding(
                                    start = horizontalPadding,
                                    end = horizontalPadding,
                                    top = 6.dp,
                                ),
                        )
                    }
                    item(key = "section_row_${section.id}", contentType = "discover_row") {
                        val discoverRowState = rememberLazyListState()
                        LazyRow(
                            state = discoverRowState,
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .horizontalFadeEdge(discoverRowState, edgeWidth = 26.dp),
                            contentPadding = PaddingValues(horizontal = horizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (section.collections.isNotEmpty()) {
                                items(
                                    items = section.collections,
                                    key = { "${section.id}_c_${it.id}" },
                                    contentType = { "discover_card" },
                                ) { col ->
                                    DiscoverCollectionCard(
                                        collection = col,
                                        onClick = { onOpenCollection(col) },
                                    )
                                }
                            } else {
                                items(
                                    items = section.tracks,
                                    key = { "${section.id}_${it.id}" },
                                    contentType = { "discover_card" },
                                ) { track ->
                                    DiscoverTrackCard(
                                        track = track,
                                        onClick = { onSelectTrack(track, section.tracks) },
                                        onLongClick = { onOpenTrackOptions(track) },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (uiState.localResults.isNotEmpty()) {
                    item(key = "local_header", contentType = "section_header") {
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.explore_section_local, uiState.localResults.size),
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .padding(horizontal = horizontalPadding),
                        )
                    }
                    items(
                        items = uiState.localResults,
                        key = { "loc_${it.id}" },
                        contentType = { "track_row" },
                    ) { track ->
                        TrackRow(
                            track = track,
                            isActive = playback.currentTrack?.id == track.id,
                            isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                            onClick = {
                                onRecordSearch(activeQuery)
                                onSelectTrack(track, uiState.localResults)
                            },
                            onMoreClick = { onOpenTrackOptions(track) },
                            showFormat = true,
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .padding(horizontal = horizontalPadding),
                        )
                    }
                }

                if (uiState.isSearchingOnline) {
                    item(key = "online_loading", contentType = "loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.explore_searching_online),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                } else if (uiState.onlineError) {
                    item(key = "online_error", contentType = "error") {
                        PeakRiffCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = PeakRiffIcons.WifiOff,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                )
                                Text(
                                    text = stringResource(R.string.explore_online_offline),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                PeakRiffPillButton(
                                    text = stringResource(R.string.explore_retry),
                                    onClick = onRetryOnline,
                                )
                            }
                        }
                    }
                } else if (uiState.onlineCollections.isNotEmpty()) {
                    item(key = "online_col_header", contentType = "section_header") {
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.explore_section_collections, uiState.onlineCollections.size),
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .padding(
                                    start = horizontalPadding,
                                    end = horizontalPadding,
                                    top = 4.dp,
                                ),
                        )
                    }
                    items(
                        items = uiState.onlineCollections,
                        key = { "col_${it.id}" },
                        contentType = { "collection_row" },
                    ) { col ->
                        PeakRiffCard(
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding),
                            contentPadding = PaddingValues(10.dp),
                            onClick = {
                                onRecordSearch(activeQuery)
                                onOpenCollection(col)
                            },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TrackArtwork(
                                    artworkUri = col.coverArtworkUri,
                                    primarySeed = col.primarySeed,
                                    secondarySeed = col.secondarySeed,
                                    contentDescription = col.title,
                                    modifier = Modifier.size(52.dp),
                                    shape = PeakRiffShapes.ArtworkSmall,
                                    iconSize = 20.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = col.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (col.subtitle.isNotBlank()) {
                                        Text(
                                            text = col.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = PeakRiffIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                )
                            }
                        }
                    }
                } else if (uiState.onlineResults.isNotEmpty()) {
                    item(key = "online_header", contentType = "section_header") {
                        val hasOnline = remember(uiState.onlineResults) {
                            uiState.onlineResults.any { it.source == TrackSource.ONLINE }
                        }
                        val label = activeQuery.trim().ifBlank { stringResource(R.string.explore_title) }
                        PeakRiffSectionHeader(
                            title = stringResource(R.string.explore_section_online, uiState.onlineResults.size),
                            trailing = {
                                ExploreSectionActions(
                                    hasDownloadable = hasOnline,
                                    onPlayAll = {
                                        onRecordSearch(activeQuery)
                                        onSelectTrack(uiState.onlineResults.first(), uiState.onlineResults)
                                    },
                                    onDownloadAll = { onDownloadTracks(label, uiState.onlineResults) },
                                )
                            },
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))
                                .padding(
                                    start = horizontalPadding,
                                    end = horizontalPadding,
                                top = 4.dp,
                            ),
                        )
                    }
                    items(
                        items = uiState.onlineResults,
                        key = { "onl_${it.id}" },
                        contentType = { "track_row" },
                    ) { track ->
                        TrackRow(
                            track = track,
                            isActive = playback.currentTrack?.id == track.id,
                            isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                            onClick = {
                                onRecordSearch(activeQuery)
                                onSelectTrack(track, uiState.onlineResults)
                            },
                            onMoreClick = { onOpenTrackOptions(track) },
                            showFormat = false,
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                    }
                } else if (uiState.localResults.isEmpty() && uiState.onlineCollections.isEmpty() && activeQuery.trim().length >= 2) {
                    item(key = "explore_empty", contentType = "empty") {
                        EmptyStateCard(
                            icon = PeakRiffIcons.Search,
                            title = stringResource(R.string.explore_empty_title),
                            description = stringResource(R.string.explore_empty_desc),
                            actionLabel = stringResource(UiR.string.common_clear),
                            onAction = { textState.clearText() },
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreSectionActions(
    hasDownloadable: Boolean,
    onPlayAll: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasDownloadable) {
            PeakRiffPillIconButton(
                icon = PeakRiffIcons.Download,
                contentDescription = stringResource(UiR.string.common_download_all),
                onClick = onDownloadAll,
                size = 34.dp,
                iconSize = 17.dp,
                containerColor = colors.cardElevated,
            )
        }
        PeakRiffPillIconButton(
            icon = PeakRiffIcons.Play,
            contentDescription = stringResource(UiR.string.common_play_all),
            onClick = onPlayAll,
            size = 34.dp,
            iconSize = 18.dp,
            containerColor = palette.pillTint,
            contentColor = palette.accent,
            borderColor = palette.accent.copy(alpha = 0.40f),
        )
    }
}

@Composable
private fun RecentSearchChip(
    query: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .background(colors.cardElevated)
            .border(1.dp, colors.outlineSubtle, CircleShape)
            .clickable(role = Role.Button) {
                haptics.tap()
                onClick()
            }
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = PeakRiffIcons.History,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = query,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) {
                    haptics.tap()
                    onRemove()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = PeakRiffIcons.Close,
                contentDescription = stringResource(R.string.explore_remove_recent),
                tint = colors.textMuted,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun DiscoverCollectionCard(
    collection: CatalogCollection,
    onClick: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
            .clickable(role = Role.Button) {
                haptics.tap()
                onClick()
            },
    ) {
        TrackArtwork(
            artworkUri = collection.coverArtworkUri,
            primarySeed = collection.primarySeed,
            secondarySeed = collection.secondarySeed,
            tertiarySeed = collection.tertiarySeed,
            contentDescription = collection.title,
            modifier = Modifier.size(136.dp),
            shape = PeakRiffShapes.ArtworkMedium,
            iconSize = 32.dp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = collection.title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = collection.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiscoverTrackCard(
    track: Track,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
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
        TrackArtwork(
            artworkUri = track.artworkUri,
            primarySeed = track.primarySeed,
            secondarySeed = track.secondarySeed,
            tertiarySeed = track.tertiarySeed,
            contentDescription = track.title,
            modifier = Modifier.size(136.dp),
            shape = PeakRiffShapes.ArtworkMedium,
            iconSize = 32.dp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = track.artist,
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
private fun PillSearchBar(
    state: TextFieldState,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val hasText = state.text.isNotEmpty()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp),
        shape = CircleShape,
        color = colors.cardElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasText) palette.accent.copy(alpha = 0.55f) else colors.outline,
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = PeakRiffIcons.Search,
                contentDescription = null,
                tint = if (hasText) palette.accent else colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (!hasText) {
                    Text(
                        text = stringResource(R.string.explore_search_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = state,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { onSearch() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (hasText) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(colors.pillSurface)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(UiR.string.common_clear),
                            onClick = {
                                haptics.tap()
                                state.clearText()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = PeakRiffIcons.Close,
                        contentDescription = stringResource(UiR.string.common_clear),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodGradientCard(
    mood: MoodTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()
    val start = Color(mood.startColor)
    val end = Color(mood.endColor)
    val bgBrush = remember(mood.startColor, mood.endColor, colors.cardPrimary, colors.isDark) {
        val bgStart = lerp(colors.cardPrimary, start, if (colors.isDark) 0.24f else 0.16f)
        val bgEnd = lerp(colors.cardPrimary, end, if (colors.isDark) 0.14f else 0.10f)
        Brush.linearGradient(listOf(bgStart, bgEnd))
    }
    val barBrush = remember(mood.startColor, mood.endColor) {
        Brush.horizontalGradient(listOf(start, end))
    }

    Surface(
        modifier = modifier.defaultMinSize(minHeight = 84.dp),
        shape = PeakRiffShapes.Card,
        color = colors.cardPrimary,
        border = BorderStroke(1.dp, start.copy(alpha = if (colors.isDark) 0.26f else 0.22f)),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .clickable(
                    role = Role.Button,
                    onClick = {
                        haptics.tap()
                        onClick()
                    },
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(barBrush),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(mood.labelRes),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun scopeLabelRes(scope: SearchScope): Int = when (scope) {
    SearchScope.ALL -> R.string.explore_scope_all
    SearchScope.TRACKS -> R.string.explore_scope_tracks
    SearchScope.ARTISTS -> R.string.explore_scope_artists
    SearchScope.ALBUMS -> R.string.explore_scope_albums
    SearchScope.PLAYLISTS -> R.string.explore_scope_playlists
}
