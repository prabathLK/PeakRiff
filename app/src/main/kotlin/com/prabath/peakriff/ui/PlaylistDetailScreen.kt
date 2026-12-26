package com.prabath.peakriff.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.prabath.peakriff.core.common.formatDuration
import com.prabath.peakriff.core.data.cache.CatalogCacheStore
import com.prabath.peakriff.core.data.repository.MusicRepository
import com.prabath.peakriff.core.designsystem.component.AnimatedEqualizerBars
import com.prabath.peakriff.core.designsystem.component.LocalBottomOverlayPadding
import com.prabath.peakriff.core.designsystem.component.PeakRiffBadgePill
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffWindowLayout
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffAmbientBackdrop
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.CatalogProvider
import com.prabath.peakriff.core.ui.R as UiR
import com.prabath.peakriff.core.ui.component.EmptyStateCard
import com.prabath.peakriff.core.ui.component.TrackArtwork
import com.prabath.peakriff.navigation.PlaylistDetailRouteDest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaylistDetailUiState(
    val title: String = "",
    val subtitle: String = "",
    val coverArtworkUri: String? = null,
    val primarySeed: Long = 0xFF5B6CFFL,
    val secondarySeed: Long = 0xFF1EC8A5L,
    val isLocal: Boolean = false,
    val isSynced: Boolean = false,
    val isMix: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
    val deleted: Boolean = false,
)

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val catalogProvider: CatalogProvider,
    private val catalogCacheStore: CatalogCacheStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistDetailUiState())
    val uiState: StateFlow<PlaylistDetailUiState> = _uiState.asStateFlow()

    private var activeKey: String? = null
    private var loadJob: Job? = null

    fun bind(dest: PlaylistDetailRouteDest, forceRefresh: Boolean = false) {
        val key = dest.playlistId?.let { "local:$it" }
            ?: "remote:${dest.browseId.orEmpty()}|${dest.remotePlaylistId.orEmpty()}|${dest.title}"
        if (!forceRefresh && key == activeKey) return
        activeKey = key
        loadJob?.cancel()

        val localId = dest.playlistId
        if (!localId.isNullOrBlank()) {
            _uiState.value = PlaylistDetailUiState(
                title = dest.title,
                subtitle = dest.subtitle,
                coverArtworkUri = dest.coverArtworkUri,
                primarySeed = dest.primarySeed,
                secondarySeed = dest.secondarySeed,
                isLocal = true,
                isSynced = localId.startsWith(PlaylistSummary.REMOTE_PLAYLIST_PREFIX),
                isLoading = true,
            )
            loadJob = viewModelScope.launch {
                combine(
                    musicRepository.observePlaylists(),
                    musicRepository.observePlaylistTracks(localId),
                ) { playlists, tracks ->
                    playlists.firstOrNull { it.id == localId } to tracks
                }.collect { (summary, tracks) ->
                    if (summary == null && !_uiState.value.isLoading) {
                        _uiState.update { it.copy(deleted = true) }
                    } else if (summary != null) {
                        _uiState.value = PlaylistDetailUiState(
                            title = summary.name,
                            subtitle = dest.subtitle,
                            coverArtworkUri = summary.coverArtworkUri ?: tracks.firstOrNull()?.artworkUri ?: dest.coverArtworkUri,
                            primarySeed = summary.primarySeed,
                            secondarySeed = summary.secondarySeed,
                            isLocal = true,
                            isSynced = summary.isSynced,
                            isMix = false,
                            tracks = tracks,
                            isLoading = false,
                            hasError = false,
                        )
                    } else {
                        _uiState.update { it.copy(tracks = tracks, isLoading = false) }
                    }
                }
            }
        } else {
            val cacheKey = dest.browseId?.takeIf { it.isNotBlank() }
                ?: dest.remotePlaylistId?.takeIf { it.isNotBlank() }
                ?: "title:${dest.title}"
            val cached = if (!forceRefresh) catalogCacheStore.getCollectionTracks(cacheKey) else null
            _uiState.value = PlaylistDetailUiState(
                title = dest.title,
                subtitle = dest.subtitle,
                coverArtworkUri = dest.coverArtworkUri ?: cached?.firstOrNull()?.artworkUri,
                primarySeed = dest.primarySeed,
                secondarySeed = dest.secondarySeed,
                isLocal = false,
                isSynced = false,
                isMix = dest.isMix,
                tracks = cached.orEmpty(),
                isLoading = cached.isNullOrEmpty(),
                hasError = false,
            )
            if (!cached.isNullOrEmpty()) return
            if (cacheKey.startsWith("local_mix:")) {
                _uiState.update { it.copy(isLoading = false, hasError = it.tracks.isEmpty()) }
                return
            }
            loadJob = viewModelScope.launch {
                runCatching {
                    catalogProvider.fetchCollectionTracks(
                        browseId = dest.browseId,
                        playlistId = dest.remotePlaylistId,
                        limit = 150,
                    )
                }.onSuccess { fetched ->
                    if (fetched.isNotEmpty()) {
                        catalogCacheStore.saveCollectionTracks(cacheKey, fetched)
                    }
                    _uiState.update {
                        it.copy(
                            tracks = fetched,
                            coverArtworkUri = it.coverArtworkUri ?: fetched.firstOrNull()?.artworkUri,
                            isLoading = false,
                            hasError = fetched.isEmpty(),
                        )
                    }
                }.onFailure {
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }
            }
        }
    }

    fun moveTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            musicRepository.movePlaylistTrack(playlistId, fromIndex, toIndex)
        }
    }

    fun removeTrack(playlistId: String, index: Int) {
        viewModelScope.launch {
            musicRepository.removeTrackFromPlaylist(playlistId, index)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistDetailScreen(
    dest: PlaylistDetailRouteDest,
    windowLayout: PeakRiffWindowLayout,
    playback: PlaybackSnapshot,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onPlayTracksNext: (List<Track>) -> Unit,
    onAddTracksToQueue: (List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onSaveToLibrary: (String, List<Track>) -> Unit,
    onExportM3u: (String, String) -> Unit,
    onRenamePlaylist: (PlaylistSummary) -> Unit,
    onDeletePlaylist: (PlaylistSummary) -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(dest) {
        viewModel.bind(dest)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onBack()
    }

    var isSearchOpen by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val searchState = rememberTextFieldState()
    val filterQuery = if (isSearchOpen) searchState.text.toString().trim() else ""

    BackHandler(enabled = isSearchOpen || isEditing) {
        when {
            isSearchOpen -> {
                isSearchOpen = false
                searchState.clearText()
            }
            isEditing -> isEditing = false
        }
    }

    val displayedTracks = remember(uiState.tracks, filterQuery) {
        if (filterQuery.isEmpty()) {
            uiState.tracks
        } else {
            uiState.tracks.filter {
                it.title.contains(filterQuery, ignoreCase = true) ||
                    it.artist.contains(filterQuery, ignoreCase = true) ||
                    it.album.contains(filterQuery, ignoreCase = true)
            }
        }
    }

    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val horizontalPadding = windowLayout.horizontalContentPadding
    val bottomPadding = LocalBottomOverlayPadding.current + 20.dp
    val totalDurationMs = remember(uiState.tracks) {
        uiState.tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    }
    val hasDownloadable = remember(uiState.tracks) {
        uiState.tracks.any { it.source == TrackSource.ONLINE }
    }
    val canEdit = uiState.isLocal && !uiState.isSynced && !dest.playlistId.isNullOrBlank()
    val currentSummary = remember(dest.playlistId, uiState.title, uiState.tracks.size, uiState.coverArtworkUri) {
        dest.playlistId?.let { id ->
            PlaylistSummary(
                id = id,
                name = uiState.title,
                trackCount = uiState.tracks.size,
                coverArtworkUri = uiState.coverArtworkUri,
                primarySeed = uiState.primarySeed,
                secondarySeed = uiState.secondarySeed,
            )
        }
    }

    val headerTint = remember(uiState.primarySeed, colors.isDark) {
        val seed = Color(uiState.primarySeed)
        Brush.verticalGradient(
            listOf(
                seed.copy(alpha = if (colors.isDark) 0.34f else 0.18f),
                Color.Transparent,
            ),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(headerTint),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "pl_top_bar", contentType = "top_bar") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth(),
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Back,
                        contentDescription = stringResource(UiR.string.common_back),
                        onClick = onBack,
                        size = 42.dp,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (uiState.tracks.size >= 6) {
                        PeakRiffPillIconButton(
                            icon = if (isSearchOpen) PeakRiffIcons.Close else PeakRiffIcons.Search,
                            contentDescription = stringResource(UiR.string.playlist_search_hint),
                            onClick = {
                                if (isSearchOpen) {
                                    isSearchOpen = false
                                    searchState.clearText()
                                } else {
                                    isSearchOpen = true
                                }
                            },
                            size = 40.dp,
                            iconSize = 20.dp,
                        )
                    }
                    if (canEdit && uiState.tracks.isNotEmpty()) {
                        PeakRiffPillIconButton(
                            icon = if (isEditing) PeakRiffIcons.Check else PeakRiffIcons.Edit,
                            contentDescription = stringResource(if (isEditing) UiR.string.common_done else UiR.string.common_edit),
                            onClick = { isEditing = !isEditing },
                            size = 40.dp,
                            iconSize = 19.dp,
                            containerColor = if (isEditing) palette.pillTint else colors.pillSurface,
                            contentColor = if (isEditing) palette.accent else colors.textPrimary,
                        )
                    }
                    if (uiState.tracks.isNotEmpty() || uiState.isLocal) {
                        Box {
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.MoreVert,
                                contentDescription = stringResource(UiR.string.common_more_options),
                                onClick = { menuExpanded = true },
                                size = 40.dp,
                                iconSize = 20.dp,
                            )
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = colors.floatingBar,
                            ) {
                                if (uiState.tracks.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(UiR.string.options_play_next), color = colors.textPrimary) },
                                        leadingIcon = { Icon(PeakRiffIcons.QueuePlayNext, null, tint = colors.textPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onPlayTracksNext(uiState.tracks)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(UiR.string.options_add_queue), color = colors.textPrimary) },
                                        leadingIcon = { Icon(PeakRiffIcons.AddToQueue, null, tint = colors.textPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onAddTracksToQueue(uiState.tracks)
                                        },
                                    )
                                    if (!uiState.isLocal) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(UiR.string.common_save_library), color = colors.textPrimary) },
                                            leadingIcon = { Icon(PeakRiffIcons.PlaylistAdd, null, tint = colors.textPrimary) },
                                            onClick = {
                                                menuExpanded = false
                                                onSaveToLibrary(uiState.title, uiState.tracks)
                                            },
                                        )
                                    }
                                    if (hasDownloadable) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(UiR.string.common_download_all), color = colors.textPrimary) },
                                            leadingIcon = { Icon(PeakRiffIcons.Download, null, tint = colors.textPrimary) },
                                            onClick = {
                                                menuExpanded = false
                                                onDownloadTracks(uiState.title, uiState.tracks)
                                            },
                                        )
                                    }
                                    if (uiState.isLocal && !dest.playlistId.isNullOrBlank()) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(UiR.string.common_export_m3u), color = colors.textPrimary) },
                                            leadingIcon = { Icon(PeakRiffIcons.Export, null, tint = colors.textPrimary) },
                                            onClick = {
                                                menuExpanded = false
                                                onExportM3u(dest.playlistId, uiState.title)
                                            },
                                        )
                                    }
                                }
                                if (canEdit && currentSummary != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(UiR.string.common_rename), color = colors.textPrimary) },
                                        leadingIcon = { Icon(PeakRiffIcons.Edit, null, tint = colors.textPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onRenamePlaylist(currentSummary)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(UiR.string.common_delete), color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(PeakRiffIcons.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuExpanded = false
                                            onDeletePlaylist(currentSummary)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = isSearchOpen,
                    enter = expandVertically(
                        animationSpec = tween(260, easing = PeakRiffMotion.PageSlideEasing),
                    ) + fadeIn(tween(220)),
                    exit = shrinkVertically(
                        animationSpec = tween(220, easing = PeakRiffMotion.PageSlideEasing),
                    ) + fadeOut(tween(160)),
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = horizontalPadding, end = horizontalPadding, bottom = 8.dp),
                        shape = CircleShape,
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.50f)),
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(PeakRiffIcons.Search, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(UiR.string.playlist_search_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textMuted,
                                    )
                                }
                                BasicTextField(
                                    state = searchState,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                    cursorBrush = SolidColor(palette.accent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (searchState.text.isNotEmpty()) {
                                Icon(
                                    imageVector = PeakRiffIcons.Close,
                                    contentDescription = stringResource(UiR.string.common_clear),
                                    tint = colors.textSecondary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable { searchState.clearText() },
                                )
                            }
                        }
                    }
                }
                }
            }

            item(key = "pl_hero", contentType = "hero") {
                Column(
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = tween(220),
                            fadeOutSpec = tween(160),
                        )
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TrackArtwork(
                        artworkUri = uiState.coverArtworkUri,
                        primarySeed = uiState.primarySeed,
                        secondarySeed = uiState.secondarySeed,
                        contentDescription = uiState.title,
                        modifier = Modifier.size(204.dp),
                        shape = PeakRiffShapes.ArtworkLarge,
                        iconSize = 54.dp,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    if (uiState.isSynced || uiState.isMix) {
                        PeakRiffBadgePill(
                            text = stringResource(
                                if (uiState.isSynced) UiR.string.playlist_synced_badge else UiR.string.playlist_mix_badge,
                            ),
                            leadingIcon = if (uiState.isSynced) PeakRiffIcons.Sync else PeakRiffIcons.AutoAwesome,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Text(
                        text = uiState.title.ifBlank { stringResource(UiR.string.common_brand_name) },
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (uiState.subtitle.isNotBlank()) {
                        Text(
                            text = uiState.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (uiState.tracks.isNotEmpty()) {
                        val meta = if (totalDurationMs > 0L) {
                            stringResource(UiR.string.playlist_summary_with_duration, uiState.tracks.size, formatDuration(totalDurationMs))
                        } else {
                            stringResource(UiR.string.playlist_track_count, uiState.tracks.size)
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    if (uiState.tracks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PeakRiffPillButton(
                                text = stringResource(UiR.string.common_play),
                                icon = PeakRiffIcons.Play,
                                onClick = { onPlayTracks(uiState.tracks, 0, false) },
                            )
                            PeakRiffPillButton(
                                text = stringResource(UiR.string.common_shuffle),
                                icon = PeakRiffIcons.Shuffle,
                                onClick = { onPlayTracks(uiState.tracks, 0, true) },
                                containerColor = colors.cardElevated,
                                contentColor = colors.textPrimary,
                                borderColor = colors.outline,
                            )
                            if (hasDownloadable) {
                                PeakRiffPillIconButton(
                                    icon = PeakRiffIcons.Download,
                                    contentDescription = stringResource(UiR.string.common_download_all),
                                    onClick = { onDownloadTracks(uiState.title, uiState.tracks) },
                                    size = 46.dp,
                                    containerColor = colors.cardElevated,
                                    borderColor = colors.outline,
                                )
                            }
                            if (!uiState.isLocal) {
                                PeakRiffPillIconButton(
                                    icon = PeakRiffIcons.PlaylistAdd,
                                    contentDescription = stringResource(UiR.string.common_save_library),
                                    onClick = { onSaveToLibrary(uiState.title, uiState.tracks) },
                                    size = 46.dp,
                                    containerColor = colors.cardElevated,
                                    borderColor = colors.outline,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "pl_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(6.dp))
            }

            when {
                uiState.isLoading -> {
                    item(key = "pl_loading", contentType = "loading") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 44.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = palette.accent)
                            Text(
                                text = stringResource(UiR.string.playlist_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }

                uiState.hasError && uiState.tracks.isEmpty() -> {
                    item(key = "pl_error", contentType = "error") {
                        EmptyStateCard(
                            icon = PeakRiffIcons.WifiOff,
                            title = stringResource(UiR.string.playlist_load_failed),
                            description = uiState.title,
                            actionLabel = stringResource(UiR.string.lyrics_retry),
                            onAction = { viewModel.bind(dest, forceRefresh = true) },
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    fadeOutSpec = tween(160),
                                )
                                .widthIn(max = 820.dp)
                                .padding(horizontal = horizontalPadding),
                        )
                    }
                }

                displayedTracks.isEmpty() -> {
                    item(key = "pl_empty", contentType = "empty") {
                        EmptyStateCard(
                            icon = PeakRiffIcons.Playlist,
                            title = stringResource(UiR.string.playlist_empty_tracks),
                            description = uiState.title,
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    fadeOutSpec = tween(160),
                                )
                                .widthIn(max = 820.dp)
                                .padding(horizontal = horizontalPadding),
                        )
                    }
                }

                else -> {
                    itemsIndexed(
                        items = displayedTracks,
                        key = { idx, t -> "${t.id}_$idx" },
                        contentType = { _, _ -> "track_row" },
                    ) { idx, track ->
                        val isActive = playback.currentTrack?.id == track.id
                        val isPlaying = isActive && playback.isPlaying
                        val realIndex = if (filterQuery.isEmpty()) idx else uiState.tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                        PlaylistTrackRow(
                            index = realIndex + 1,
                            track = track,
                            isActive = isActive,
                            isPlaying = isPlaying,
                            isEditing = isEditing && canEdit && filterQuery.isEmpty(),
                            canMoveUp = realIndex > 0,
                            canMoveDown = realIndex < uiState.tracks.lastIndex,
                            onClick = {
                                haptics.tap()
                                onPlayTracks(uiState.tracks, realIndex, false)
                            },
                            onMoreClick = { onOpenTrackOptions(track) },
                            onMoveUp = { dest.playlistId?.let { viewModel.moveTrack(it, realIndex, realIndex - 1) } },
                            onMoveDown = { dest.playlistId?.let { viewModel.moveTrack(it, realIndex, realIndex + 1) } },
                            onRemove = { dest.playlistId?.let { viewModel.removeTrack(it, realIndex) } },
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    fadeOutSpec = tween(160),
                                )
                                .widthIn(max = 820.dp)
                                .padding(horizontal = horizontalPadding),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistTrackRow(
    index: Int,
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    isEditing: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 62.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) palette.pillTint else colors.cardPrimary.copy(alpha = if (colors.isDark) 0.72f else 0.92f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) palette.accent.copy(alpha = 0.50f) else colors.outlineSubtle.copy(alpha = 0.7f),
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = {
                        haptics.confirm()
                        onMoreClick()
                    },
                )
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier.width(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isActive) {
                    AnimatedEqualizerBars(
                        isPlaying = isPlaying,
                        color = palette.accent,
                        barCount = 3,
                        barWidth = 2.4.dp,
                        maxHeight = 13.dp,
                        spacing = 2.dp,
                    )
                } else {
                    Text(
                        text = index.toString(),
                        style = TabularNumberStyle,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
            }

            TrackArtwork(
                artworkUri = track.artworkUri,
                contentUri = track.contentUri,
                primarySeed = track.primarySeed,
                secondarySeed = track.secondarySeed,
                tertiarySeed = track.tertiarySeed,
                contentDescription = null,
                modifier = Modifier.size(46.dp),
                shape = PeakRiffShapes.ArtworkSmall,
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
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }

            if (isEditing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canMoveUp) {
                        RowIconTap(PeakRiffIcons.ArrowUp, stringResource(UiR.string.queue_move_up), onMoveUp)
                    }
                    if (canMoveDown) {
                        RowIconTap(PeakRiffIcons.ArrowDown, stringResource(UiR.string.queue_move_down), onMoveDown)
                    }
                    RowIconTap(PeakRiffIcons.Close, stringResource(UiR.string.playlist_remove_track), onRemove)
                }
            } else {
                if (track.durationMs > 0L) {
                    Text(
                        text = formatDuration(track.durationMs),
                        style = TabularNumberStyle,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
                RowIconTap(PeakRiffIcons.MoreVert, stringResource(UiR.string.common_more_options), onMoreClick)
            }
        }
    }
}

@Composable
private fun RowIconTap(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val haptics = rememberPeakRiffHaptics()
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = contentDescription) {
                haptics.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = PeakRiffTheme.colors.textSecondary,
            modifier = Modifier.size(19.dp),
        )
    }
}
