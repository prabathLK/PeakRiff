package com.prabath.peakriff.desktop.ui

import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.desktop.theme.EmptyStateCard
import com.prabath.peakriff.desktop.theme.PeakRiffCard
import com.prabath.peakriff.desktop.theme.PeakRiffIcons
import com.prabath.peakriff.desktop.theme.PeakRiffPillButton
import com.prabath.peakriff.desktop.theme.PeakRiffPillChip
import com.prabath.peakriff.desktop.theme.PeakRiffPillIconButton
import com.prabath.peakriff.desktop.theme.PeakRiffSectionHeader
import com.prabath.peakriff.desktop.theme.PeakRiffShapes
import com.prabath.peakriff.desktop.theme.PeakRiffTheme
import com.prabath.peakriff.desktop.theme.TrackArtwork
import com.prabath.peakriff.desktop.theme.TrackRow
import com.prabath.peakriff.desktop.theme.horizontalFadeEdge

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopExploreScreen(
    state: DesktopAppState,
    bottomPaddingDp: Int,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val query by state.exploreQuery.collectAsState()
    val scope by state.exploreScope.collectAsState()
    val onlineTracks by state.exploreOnlineTracks.collectAsState()
    val onlineCollections by state.exploreOnlineCollections.collectAsState()
    val isSearching by state.isSearching.collectAsState()
    val searchError by state.searchError.collectAsState()
    val prefs by state.preferences.collectAsState()
    val localTracks by state.localTracks.collectAsState()
    val playback by state.playback.collectAsState()
    val homeSections by state.homeSections.collectAsState()

    val localMatches = remember(query, localTracks) {
        val q = query.trim()
        if (q.isBlank()) emptyList()
        else localTracks.filter {
            it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true)
        }.take(20)
    }

    val hPad = 28.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = (bottomPaddingDp + 24).dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "explore_title") {
            Text(
                text = "Explore",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = hPad),
            )
        }

        item(key = "explore_search_bar") {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                shape = CircleShape,
                color = colors.cardPrimary,
                border = BorderStroke(1.dp, if (query.isNotBlank()) palette.accent.copy(alpha = 0.60f) else colors.outline),
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(PeakRiffIcons.Search, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search songs, artists, albums, playlists… (Press Enter)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = state::updateExploreQuery,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { state.submitSearch(query) }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Close,
                            contentDescription = "Clear search",
                            onClick = state::clearSearch,
                            size = 28.dp,
                            iconSize = 15.dp,
                            containerColor = colors.pillSurface,
                            borderColor = null,
                        )
                    }
                    PeakRiffPillButton(
                        text = "Search",
                        onClick = { state.submitSearch(query) },
                        enabled = query.isNotBlank(),
                    )
                }
            }
        }

        item(key = "explore_scopes") {
            val scopeRow = rememberLazyListState()
            LazyRow(
                state = scopeRow,
                modifier = Modifier.fillMaxWidth().horizontalFadeEdge(scopeRow, edgeWidth = 26.dp),
                contentPadding = PaddingValues(horizontal = hPad),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SearchScope.entries, key = { it.name }) { s ->
                    val label = when (s) {
                        SearchScope.ALL -> "All"
                        SearchScope.TRACKS -> "Songs"
                        SearchScope.ARTISTS -> "Artists"
                        SearchScope.ALBUMS -> "Albums"
                        SearchScope.PLAYLISTS -> "Playlists"
                    }
                    PeakRiffPillChip(label = label, selected = scope == s, onClick = { state.selectExploreScope(s) })
                }
            }
        }

        if (query.isBlank()) {
            if (prefs.recentSearches.isNotEmpty()) {
                item(key = "recent_header") {
                    PeakRiffSectionHeader(
                        title = "Recent Searches",
                        trailing = {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { state.storage.clearRecentSearches() }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        },
                        modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(160)).padding(horizontal = hPad),
                    )
                }
                item(key = "recent_chips") {
                    FlowRow(
                        modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(160)).fillMaxWidth().padding(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        prefs.recentSearches.forEach { term ->
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.cardElevated)
                                    .clickable { state.submitSearch(term) }
                                    .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(PeakRiffIcons.History, null, tint = colors.textMuted, modifier = Modifier.size(15.dp))
                                Text(term, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                Icon(
                                    imageVector = PeakRiffIcons.Close,
                                    contentDescription = "Remove",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(15.dp).clip(CircleShape).clickable { state.storage.removeRecentSearch(term) },
                                )
                            }
                        }
                    }
                }
            }

            if (prefs.preferredGenres.isNotEmpty()) {
                item(key = "genres_header") {
                    PeakRiffSectionHeader(title = "Your Genres", modifier = Modifier.padding(horizontal = hPad))
                }
                item(key = "genres_row") {
                    val gRow = rememberLazyListState()
                    LazyRow(
                        state = gRow,
                        modifier = Modifier.fillMaxWidth().horizontalFadeEdge(gRow, edgeWidth = 26.dp),
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(prefs.preferredGenres, key = { it.lowercase() }) { g ->
                            PeakRiffPillChip(label = g, selected = false, leadingIcon = PeakRiffIcons.MusicNote, onClick = { state.submitSearch(g) })
                        }
                    }
                }
            }

            item(key = "moods_header") {
                PeakRiffSectionHeader(title = "Browse Vibes", modifier = Modifier.padding(horizontal = hPad))
            }
            item(key = "moods_grid") {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad)) {
                    val cols = if (maxWidth >= 820.dp) 3 else 2
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DesktopMoodCards.chunked(cols).forEach { row ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { card ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(78.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Brush.linearGradient(listOf(Color(card.startColor), Color(card.endColor))))
                                            .clickable(role = Role.Button) { state.submitSearch(card.query) }
                                            .padding(16.dp),
                                        contentAlignment = Alignment.BottomStart,
                                    ) {
                                        Text(
                                            text = card.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                        )
                                    }
                                }
                                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            homeSections.filter { it.collections.isNotEmpty() || it.tracks.isNotEmpty() }.take(3).forEach { sec ->
                item(key = "exp_sec_${sec.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PeakRiffSectionHeader(title = sec.title, modifier = Modifier.padding(horizontal = hPad))
                        val rowState = rememberLazyListState()
                        LazyRow(
                            state = rowState,
                            modifier = Modifier.fillMaxWidth().horizontalFadeEdge(rowState, edgeWidth = 26.dp),
                            contentPadding = PaddingValues(horizontal = hPad),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (sec.collections.isNotEmpty()) {
                                items(sec.collections, key = { "ec_${sec.id}_${it.id}" }) { col ->
                                    SquareMediaCard(
                                        title = col.title,
                                        subtitle = col.subtitle,
                                        artworkUri = col.coverArtworkUri,
                                        primarySeed = col.primarySeed,
                                        secondarySeed = col.secondarySeed,
                                        onClick = { state.openCollection(col) },
                                    )
                                }
                            } else {
                                items(sec.tracks, key = { "et_${sec.id}_${it.id}" }) { track ->
                                    SquareMediaCard(
                                        title = track.title,
                                        subtitle = track.artist,
                                        artworkUri = track.artworkUri,
                                        primarySeed = track.primarySeed,
                                        secondarySeed = track.secondarySeed,
                                        isActive = playback.currentTrack?.id == track.id,
                                        onClick = {
                                            val idx = sec.tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                            state.audioPlayer.playTracks(sec.tracks, idx, false)
                                        },
                                        onLongClick = { state.openTrackOptions(track) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (localMatches.isNotEmpty()) {
                item(key = "exp_local_hdr") {
                    PeakRiffSectionHeader(title = "On this PC (${localMatches.size})", modifier = Modifier.padding(horizontal = hPad))
                }
                items(localMatches, key = { "el_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isActive = playback.currentTrack?.id == track.id,
                        isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                        onClick = {
                            val idx = localMatches.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                            state.audioPlayer.playTracks(localMatches, idx, false)
                        },
                        onMoreClick = { state.openTrackOptions(track) },
                        modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(150)).padding(horizontal = hPad),
                    )
                }
            }

            if (isSearching) {
                item(key = "exp_loading") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                        Text("Searching online catalog…", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    }
                }
            } else if (searchError) {
                item(key = "exp_err") {
                    PeakRiffCard(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(PeakRiffIcons.WifiOff, null, tint = colors.textSecondary)
                            Text("Online search failed. Check your connection.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, modifier = Modifier.weight(1f))
                            PeakRiffPillButton(text = "Retry", onClick = { state.submitSearch(query, recordHistory = false) })
                        }
                    }
                }
            } else if (onlineCollections.isNotEmpty()) {
                item(key = "exp_col_hdr") {
                    PeakRiffSectionHeader(title = "Collections (${onlineCollections.size})", modifier = Modifier.padding(horizontal = hPad))
                }
                items(onlineCollections, key = { "ecol_${it.id}" }) { col ->
                    PeakRiffCard(
                        modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(150)).fillMaxWidth().padding(horizontal = hPad),
                        contentPadding = PaddingValues(12.dp),
                        onClick = { state.openCollection(col) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TrackArtwork(
                                artworkUri = col.coverArtworkUri,
                                primarySeed = col.primarySeed,
                                secondarySeed = col.secondarySeed,
                                contentDescription = col.title,
                                modifier = Modifier.size(54.dp),
                                shape = PeakRiffShapes.ArtworkSmall,
                                iconSize = 22.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(col.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (col.subtitle.isNotBlank()) {
                                    Text(col.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Icon(PeakRiffIcons.ChevronRight, null, tint = colors.textMuted)
                        }
                    }
                }
            } else if (onlineTracks.isNotEmpty()) {
                item(key = "exp_online_hdr") {
                    val hasOnline = remember(onlineTracks) { onlineTracks.any { it.source == TrackSource.ONLINE } }
                    PeakRiffSectionHeader(
                        title = "Online Results (${onlineTracks.size})",
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (hasOnline) {
                                    PeakRiffPillIconButton(
                                        icon = PeakRiffIcons.Download,
                                        contentDescription = "Download all",
                                        onClick = { state.requestDownloadTracks(query, onlineTracks) },
                                        size = 34.dp,
                                        iconSize = 17.dp,
                                        containerColor = colors.cardElevated,
                                    )
                                }
                                PeakRiffPillButton(
                                    text = "Play all",
                                    icon = PeakRiffIcons.Play,
                                    onClick = { state.audioPlayer.playTracks(onlineTracks, 0, false) },
                                )
                            }
                        },
                        modifier = Modifier.padding(horizontal = hPad),
                    )
                }
                items(onlineTracks, key = { "eo_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isActive = playback.currentTrack?.id == track.id,
                        isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                        onClick = {
                            val idx = onlineTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                            state.audioPlayer.playTracks(onlineTracks, idx, false)
                        },
                        onMoreClick = { state.openTrackOptions(track) },
                        modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(150)).padding(horizontal = hPad),
                    )
                }
            } else if (localMatches.isEmpty()) {
                item(key = "exp_no_results") {
                    EmptyStateCard(
                        icon = PeakRiffIcons.Search,
                        title = "No results yet",
                        description = "Press Enter or click Search to search \"$query\".",
                        actionLabel = "Search now",
                        onAction = { state.submitSearch(query) },
                        modifier = Modifier.padding(horizontal = hPad),
                    )
                }
            }
        }
    }
}
