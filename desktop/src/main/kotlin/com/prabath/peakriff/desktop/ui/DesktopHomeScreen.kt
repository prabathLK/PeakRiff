package com.prabath.peakriff.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prabath.peakriff.core.model.CatalogChip
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogCollectionKind
import com.prabath.peakriff.core.model.CatalogSection
import com.prabath.peakriff.core.model.CatalogSectionLayout
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.desktop.theme.EmptyStateCard
import com.prabath.peakriff.desktop.theme.PeakRiffAccountAvatar
import com.prabath.peakriff.desktop.theme.PeakRiffIcons
import com.prabath.peakriff.desktop.theme.PeakRiffLogoMark
import com.prabath.peakriff.desktop.theme.PeakRiffMotion
import com.prabath.peakriff.desktop.theme.PeakRiffPillIconButton
import com.prabath.peakriff.desktop.theme.PeakRiffSectionHeader
import com.prabath.peakriff.desktop.theme.PeakRiffShapes
import com.prabath.peakriff.desktop.theme.PeakRiffTheme
import com.prabath.peakriff.desktop.theme.TabularNumberStyle
import com.prabath.peakriff.desktop.theme.TrackArtwork
import com.prabath.peakriff.desktop.theme.TrackRow
import com.prabath.peakriff.desktop.theme.horizontalFadeEdge

@Composable
fun DesktopHomeScreen(
    state: DesktopAppState,
    bottomPaddingDp: Int,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val greeting by state.homeGreeting.collectAsState()
    val chips by state.homeChips.collectAsState()
    val selectedMoodId by state.selectedMoodId.collectAsState()
    val homeSections by state.homeSections.collectAsState()
    val moodSections by state.moodSections.collectAsState()
    val isLoading by state.isLoadingHome.collectAsState()
    val playlists by state.playlists.collectAsState()
    val mostPlayed by state.mostPlayed.collectAsState()
    val recentlyPlayed by state.recentlyPlayed.collectAsState()
    val localTracks by state.localTracks.collectAsState()
    val playback by state.playback.collectAsState()
    val isSignedIn by state.isSignedIn.collectAsState()
    val accountProfile by state.accountProfile.collectAsState()

    val displayedSections = if (selectedMoodId != null) moodSections else homeSections
    val activeMoodTitle = remember(selectedMoodId, chips) { chips.firstOrNull { it.id == selectedMoodId }?.title }
    val quickPicks = remember(recentlyPlayed, mostPlayed, selectedMoodId) {
        if (selectedMoodId != null) emptyList() else (recentlyPlayed + mostPlayed).distinctBy { it.id }.take(8)
    }
    val hPad = 28.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = (bottomPaddingDp + 24).dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item(key = "home_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PeakRiffLogoMark(size = 20.dp)
                        Text(
                            text = "PeakRiff",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp),
                            color = colors.textSecondary,
                        )
                    }
                    AnimatedContent(
                        targetState = activeMoodTitle ?: greeting,
                        transitionSpec = {
                            (fadeIn(tween(240, easing = PeakRiffMotion.PageSlideEasing)) +
                                slideInVertically(tween(240, easing = PeakRiffMotion.PageSlideEasing)) { it / 5 })
                                .togetherWith(fadeOut(tween(150)))
                        },
                        label = "home_header_title",
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Refresh,
                        contentDescription = "Refresh feed",
                        onClick = state::refreshHome,
                        size = 40.dp,
                    )
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Search,
                        contentDescription = "Search music",
                        onClick = { state.selectTab(DesktopTab.EXPLORE) },
                        size = 40.dp,
                    )
                    PeakRiffPillIconButton(
                        icon = if (isFullscreen) PeakRiffIcons.FullscreenExit else PeakRiffIcons.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                        onClick = onToggleFullscreen,
                        size = 40.dp,
                        contentColor = if (isFullscreen) palette.accent else colors.textPrimary,
                    )
                    if (isSignedIn) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { state.selectTab(DesktopTab.SETTINGS) },
                            contentAlignment = Alignment.Center,
                        ) {
                            PeakRiffAccountAvatar(profile = accountProfile, size = 34.dp, showOnlineDot = true)
                        }
                    } else {
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Account,
                            contentDescription = "Sign in to sync",
                            onClick = state::openSignInDialog,
                            size = 40.dp,
                            contentColor = palette.accent,
                        )
                    }
                }
            }
        }

        if (chips.isNotEmpty()) {
            item(key = "home_mood_chips") {
                val chipRowState = rememberLazyListState()
                LazyRow(
                    state = chipRowState,
                    modifier = Modifier.fillMaxWidth().horizontalFadeEdge(chipRowState, edgeWidth = 28.dp),
                    contentPadding = PaddingValues(horizontal = hPad),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(chips, key = { it.id }) { chip ->
                        MoodFilterChip(
                            chip = chip,
                            selected = chip.id == selectedMoodId,
                            onClick = { state.selectMoodChip(chip) },
                        )
                    }
                }
            }
        }

        if (isLoading && displayedSections.isEmpty()) {
            item(key = "home_loading") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.6.dp, modifier = Modifier.size(22.dp))
                    Text("Personalizing your feed…", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }
        }

        displayedSections.forEachIndexed { idx, section ->
            item(key = "sec_${section.id}_$idx") {
                Box(modifier = Modifier.animateItem(fadeInSpec = tween(240), fadeOutSpec = tween(160))) {
                    DesktopRichSection(
                        section = section,
                        horizontalPadding = hPad,
                        playback = playback,
                        showPlayCounts = false,
                        onSelectTrack = { track, queue ->
                            val startIdx = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                            state.audioPlayer.playTracks(queue, startIdx, shuffle = false)
                        },
                        onDownloadTracks = state::requestDownloadTracks,
                        onOpenOptions = state::openTrackOptions,
                        onOpenCollection = state::openCollection,
                    )
                }
            }
        }

        if (selectedMoodId == null && playlists.isNotEmpty()) {
            item(key = "home_playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PeakRiffSectionHeader(title = "Your playlists", modifier = Modifier.padding(horizontal = hPad))
                    val plState = rememberLazyListState()
                    LazyRow(
                        state = plState,
                        modifier = Modifier.fillMaxWidth().horizontalFadeEdge(plState, edgeWidth = 28.dp),
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(playlists, key = { "hpl_${it.id}" }) { pl ->
                            SquareMediaCard(
                                title = pl.name,
                                subtitle = if (pl.trackCount == 1) "1 track" else "${pl.trackCount} tracks",
                                artworkUri = pl.coverArtworkUri,
                                primarySeed = pl.primarySeed,
                                secondarySeed = pl.secondarySeed,
                                onClick = { state.openLocalPlaylist(pl) },
                            )
                        }
                    }
                }
            }
        }

        if (selectedMoodId == null && mostPlayed.isNotEmpty()) {
            item(key = "home_most_played") {
                val mostSection = remember(mostPlayed) {
                    CatalogSection(
                        id = "most_played",
                        title = "Most Played",
                        subtitle = "Your top songs on this PC",
                        layout = if (mostPlayed.size >= 4) CatalogSectionLayout.TRACK_PAGES else CatalogSectionLayout.CAROUSEL,
                        tracks = mostPlayed,
                    )
                }
                DesktopRichSection(
                    section = mostSection,
                    horizontalPadding = hPad,
                    playback = playback,
                    showPlayCounts = true,
                    onSelectTrack = { track, queue ->
                        val startIdx = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                        state.audioPlayer.playTracks(queue, startIdx, shuffle = false)
                    },
                    onDownloadTracks = state::requestDownloadTracks,
                    onOpenOptions = state::openTrackOptions,
                    onOpenCollection = state::openCollection,
                )
            }
        }

        if (quickPicks.isNotEmpty()) {
            item(key = "home_quick_picks") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PeakRiffSectionHeader(title = "Listen again", modifier = Modifier.padding(horizontal = hPad))
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad)) {
                        val cols = when {
                            maxWidth >= 1020.dp -> 4
                            maxWidth >= 700.dp -> 3
                            else -> 2
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            quickPicks.chunked(cols).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    row.forEach { track ->
                                        QuickPickCard(
                                            track = track,
                                            isActive = playback.currentTrack?.id == track.id,
                                            onClick = {
                                                val idx = quickPicks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                                state.audioPlayer.playTracks(quickPicks, idx, false)
                                            },
                                            onLongClick = { state.openTrackOptions(track) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedMoodId == null && localTracks.isNotEmpty()) {
            item(key = "home_local_header") {
                PeakRiffSectionHeader(
                    title = "Local PC Library",
                    subtitle = "${localTracks.size} tracks indexed",
                    modifier = Modifier.padding(horizontal = hPad),
                )
            }
            items(localTracks.take(12), key = { "hl_${it.id}" }) { track ->
                TrackRow(
                    track = track,
                    isActive = playback.currentTrack?.id == track.id,
                    isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                    onClick = {
                        val idx = localTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                        state.audioPlayer.playTracks(localTracks, idx, false)
                    },
                    onMoreClick = { state.openTrackOptions(track) },
                    modifier = Modifier.padding(horizontal = hPad),
                )
            }
        }

        if (!isLoading && displayedSections.isEmpty() && localTracks.isEmpty() && mostPlayed.isEmpty()) {
            item(key = "home_empty") {
                EmptyStateCard(
                    icon = PeakRiffIcons.MusicNote,
                    title = "Start listening",
                    description = "Search the online catalog or scan your PC Music folder to build your feed.",
                    actionLabel = "Explore music",
                    onAction = { state.selectTab(DesktopTab.EXPLORE) },
                    modifier = Modifier.padding(horizontal = hPad),
                )
            }
        }
    }
}

@Composable
private fun MoodFilterChip(chip: CatalogChip, selected: Boolean, onClick: () -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val bg = when {
        selected && colors.isDark -> Color.White
        selected -> palette.accent
        else -> colors.cardElevated.copy(alpha = if (colors.isDark) 0.88f else 0.96f)
    }
    val fg = when {
        selected && colors.isDark -> Color.Black
        selected -> palette.onAccent
        else -> colors.textPrimary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, if (selected) bg else colors.outlineSubtle, RoundedCornerShape(10.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = chip.title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun DesktopRichSection(
    section: CatalogSection,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    playback: PlaybackSnapshot,
    showPlayCounts: Boolean,
    onSelectTrack: (Track, List<Track>) -> Unit,
    onDownloadTracks: (String, List<Track>) -> Unit,
    onOpenOptions: (Track) -> Unit,
    onOpenCollection: (CatalogCollection) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette

    when {
        section.layout == CatalogSectionLayout.FEATURED && section.featuredCollection != null -> {
            val col = section.featuredCollection!!
            val seedColor = Color(col.primarySeed)
            val cardBg = remember(col.primarySeed, colors.cardPrimary, colors.isDark) {
                Brush.linearGradient(
                    listOf(
                        lerp(colors.cardPrimary, seedColor, if (colors.isDark) 0.28f else 0.14f),
                        colors.cardPrimary,
                    ),
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShelfTitleHeader(section.title, section.strapline.ifBlank { "SIMILAR TO" }, section.straplineAvatarUri ?: col.coverArtworkUri, "")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PeakRiffShapes.HeroCard,
                    color = colors.cardPrimary,
                    border = BorderStroke(1.dp, seedColor.copy(alpha = 0.30f)),
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cardBg)
                            .clickable(role = Role.Button) { onOpenCollection(col) }
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            TrackArtwork(
                                artworkUri = col.coverArtworkUri,
                                primarySeed = col.primarySeed,
                                secondarySeed = col.secondarySeed,
                                tertiarySeed = col.tertiarySeed,
                                contentDescription = col.title,
                                modifier = Modifier.size(154.dp),
                                shape = PeakRiffShapes.ArtworkMedium,
                                iconSize = 42.dp,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(modifier = Modifier.width(106.dp)) {
                                    Text(col.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (col.subtitle.isNotBlank()) {
                                        Text(col.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                PeakRiffPillIconButton(
                                    icon = PeakRiffIcons.Play,
                                    contentDescription = "Play",
                                    onClick = {
                                        if (col.previewTracks.isNotEmpty()) onSelectTrack(col.previewTracks.first(), col.previewTracks)
                                        else onOpenCollection(col)
                                    },
                                    size = 40.dp,
                                    containerColor = if (colors.isDark) Color.White else palette.accent,
                                    contentColor = if (colors.isDark) Color.Black else palette.onAccent,
                                    borderColor = null,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            col.previewTracks.take(4).forEachIndexed { idx, track ->
                                TrackRow(
                                    track = track,
                                    isActive = playback.currentTrack?.id == track.id,
                                    isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                                    indexBadge = idx + 1,
                                    onClick = { onSelectTrack(track, col.previewTracks) },
                                    onMoreClick = { onOpenOptions(track) },
                                )
                            }
                        }
                    }
                }
            }
        }

        section.layout == CatalogSectionLayout.DAILY_MIX && section.featuredCollection != null -> {
            val col = section.featuredCollection!!
            val seedA = Color(col.primarySeed)
            val seedB = Color(col.secondarySeed)
            val bg = remember(col.primarySeed, col.secondarySeed, colors.cardPrimary, colors.isDark) {
                Brush.linearGradient(
                    listOf(
                        lerp(colors.cardElevated, seedA, if (colors.isDark) 0.34f else 0.18f),
                        lerp(colors.cardPrimary, seedB, if (colors.isDark) 0.24f else 0.14f),
                    ),
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PeakRiffSectionHeader(title = section.title)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PeakRiffShapes.HeroCard,
                    color = colors.cardPrimary,
                    border = BorderStroke(1.dp, seedA.copy(alpha = 0.32f)),
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg)
                            .clickable(role = Role.Button) { onOpenCollection(col) }
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(col.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                                Icon(PeakRiffIcons.ChevronRight, null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                            }
                            if (col.subtitle.isNotBlank()) {
                                Text(col.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(4.dp))
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.Play,
                                contentDescription = "Play mix",
                                onClick = {
                                    if (col.previewTracks.isNotEmpty()) onSelectTrack(col.previewTracks.first(), col.previewTracks)
                                    else onOpenCollection(col)
                                },
                                size = 44.dp,
                                containerColor = if (colors.isDark) Color.White else palette.accent,
                                contentColor = if (colors.isDark) Color.Black else palette.onAccent,
                                borderColor = null,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            col.previewTracks.take(4).forEach { t ->
                                TrackArtwork(
                                    artworkUri = t.artworkUri,
                                    primarySeed = t.primarySeed,
                                    secondarySeed = t.secondarySeed,
                                    tertiarySeed = t.tertiarySeed,
                                    contentDescription = t.title,
                                    modifier = Modifier.size(92.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    iconSize = 24.dp,
                                )
                            }
                        }
                    }
                }
            }
        }

        section.layout == CatalogSectionLayout.TRACK_PAGES && section.tracks.isNotEmpty() -> {
            val hasOnline = remember(section.tracks) { section.tracks.any { it.source == TrackSource.ONLINE } }
            val columns = remember(section.tracks) { section.tracks.chunked(4) }
            val rowState = rememberLazyListState()

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShelfTitleHeader(
                    title = section.title,
                    strapline = section.strapline,
                    avatarUri = section.straplineAvatarUri,
                    subtitle = section.subtitle,
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (hasOnline) {
                                PeakRiffPillIconButton(
                                    icon = PeakRiffIcons.Download,
                                    contentDescription = "Download all",
                                    onClick = { onDownloadTracks(section.title, section.tracks) },
                                    size = 34.dp,
                                    iconSize = 17.dp,
                                    containerColor = Color.Transparent,
                                    borderColor = colors.outline,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(1.dp, colors.outline, CircleShape)
                                    .clickable(role = Role.Button) { onSelectTrack(section.tracks.first(), section.tracks) }
                                    .padding(horizontal = 13.dp, vertical = 6.dp),
                            ) {
                                Text("Play all", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                            }
                        }
                    },
                )
                LazyRow(
                    state = rowState,
                    modifier = Modifier.fillMaxWidth().horizontalFadeEdge(rowState, edgeWidth = 28.dp),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(columns, key = { i, _ -> "${section.id}_col_$i" }) { _, colTracks ->
                        Column(modifier = Modifier.width(340.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            colTracks.forEach { track ->
                                val sub = if (showPlayCounts && track.playCount > 0) {
                                    val c = if (track.playCount == 1) "1 play" else "${track.playCount} plays"
                                    "${track.artist} · $c"
                                } else {
                                    track.artist
                                }
                                TrackRow(
                                    track = track,
                                    isActive = playback.currentTrack?.id == track.id,
                                    isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                                    subtitleOverride = sub,
                                    onClick = { onSelectTrack(track, section.tracks) },
                                    onMoreClick = { onOpenOptions(track) },
                                )
                            }
                        }
                    }
                }
            }
        }

        else -> {
            val hasTrackItems = section.collections.isEmpty() && section.tracks.isNotEmpty()
            val hasOnline = remember(section.tracks) { section.tracks.any { it.source == TrackSource.ONLINE } }
            val rowState = rememberLazyListState()

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShelfTitleHeader(
                    title = section.title,
                    strapline = section.strapline,
                    avatarUri = section.straplineAvatarUri,
                    subtitle = section.subtitle,
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                    trailing = if (hasTrackItems) {
                        {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (hasOnline) {
                                    PeakRiffPillIconButton(
                                        icon = PeakRiffIcons.Download,
                                        contentDescription = "Download all",
                                        onClick = { onDownloadTracks(section.title, section.tracks) },
                                        size = 34.dp,
                                        iconSize = 17.dp,
                                        containerColor = colors.cardElevated,
                                    )
                                }
                                PeakRiffPillIconButton(
                                    icon = PeakRiffIcons.Play,
                                    contentDescription = "Play all",
                                    onClick = { onSelectTrack(section.tracks.first(), section.tracks) },
                                    size = 34.dp,
                                    iconSize = 18.dp,
                                    containerColor = palette.pillTint,
                                    contentColor = palette.accent,
                                    borderColor = palette.accent.copy(alpha = 0.40f),
                                )
                            }
                        }
                    } else null,
                )
                LazyRow(
                    state = rowState,
                    modifier = Modifier.fillMaxWidth().horizontalFadeEdge(rowState, edgeWidth = 28.dp),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (section.collections.isNotEmpty()) {
                        items(section.collections, key = { "${section.id}_c_${it.id}" }) { col ->
                            SquareMediaCard(
                                title = col.title,
                                subtitle = col.subtitle,
                                artworkUri = col.coverArtworkUri,
                                primarySeed = col.primarySeed,
                                secondarySeed = col.secondarySeed,
                                badge = if (col.kind == CatalogCollectionKind.MIX) "Mix" else null,
                                onClick = { onOpenCollection(col) },
                            )
                        }
                    } else {
                        itemsIndexed(section.tracks, key = { i, t -> "${section.id}_t_${t.id}_$i" }) { idx, track ->
                            val playSub = if (showPlayCounts && track.playCount > 0) {
                                if (track.playCount == 1) "1 play" else "${track.playCount} plays"
                            } else track.artist
                            SquareMediaCard(
                                title = track.title,
                                subtitle = playSub,
                                artworkUri = track.artworkUri,
                                primarySeed = track.primarySeed,
                                secondarySeed = track.secondarySeed,
                                isActive = playback.currentTrack?.id == track.id,
                                badge = if (showPlayCounts) "#${idx + 1}" else null,
                                onClick = { onSelectTrack(track, section.tracks) },
                                onLongClick = { onOpenOptions(track) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfTitleHeader(
    title: String,
    strapline: String,
    avatarUri: String?,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = PeakRiffTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (strapline.isNotBlank() && !avatarUri.isNullOrBlank()) {
            TrackArtwork(
                artworkUri = avatarUri,
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                iconSize = 16.dp,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            if (strapline.isNotBlank()) {
                Text(
                    text = strapline.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.textMuted,
                    maxLines = 1,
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
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SquareMediaCard(
    title: String,
    subtitle: String,
    artworkUri: String?,
    primarySeed: Long,
    secondarySeed: Long,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isActive: Boolean = false,
    badge: String? = null,
    sizeDp: Int = 158,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Column(
        modifier = Modifier
            .width(sizeDp.dp)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(modifier = Modifier.size(sizeDp.dp)) {
            TrackArtwork(
                artworkUri = artworkUri,
                primarySeed = primarySeed,
                secondarySeed = secondarySeed,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(18.dp),
                iconSize = 36.dp,
            )
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isActive) palette.accent else colors.textPrimary,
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
        Spacer(Modifier.height(4.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickPickCard(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (isActive) palette.pillTint else colors.cardPrimary,
        border = BorderStroke(1.dp, if (isActive) palette.accent.copy(alpha = 0.50f) else colors.outlineSubtle),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
                .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TrackArtwork(
                artworkUri = track.artworkUri,
                primarySeed = track.primarySeed,
                secondarySeed = track.secondarySeed,
                contentDescription = track.title,
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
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
                )
            }
        }
    }
}
