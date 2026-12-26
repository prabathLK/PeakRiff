package com.prabath.peakriff.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.desktop.audio.formatDuration
import com.prabath.peakriff.desktop.theme.EmptyStateCard
import com.prabath.peakriff.desktop.theme.PeakRiffAmbientBackdrop
import com.prabath.peakriff.desktop.theme.PeakRiffBadgePill
import com.prabath.peakriff.desktop.theme.PeakRiffIcons
import com.prabath.peakriff.desktop.theme.PeakRiffMotion
import com.prabath.peakriff.desktop.theme.PeakRiffPillButton
import com.prabath.peakriff.desktop.theme.PeakRiffPillIconButton
import com.prabath.peakriff.desktop.theme.PeakRiffShapes
import com.prabath.peakriff.desktop.theme.PeakRiffTheme
import com.prabath.peakriff.desktop.theme.TrackArtwork
import com.prabath.peakriff.desktop.theme.TrackRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopPlaylistDetailScreen(
    target: PlaylistViewTarget,
    state: DesktopAppState,
    bottomPaddingDp: Int,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val tracks by state.playlistViewTracks.collectAsState()
    val isLoading by state.isLoadingPlaylistView.collectAsState()
    val playback by state.playback.collectAsState()

    var isSearchOpen by remember(target) { mutableStateOf(false) }
    var searchQuery by remember(target) { mutableStateOf("") }
    var isEditing by remember(target) { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val isLocal = !target.playlistId.isNullOrBlank()
    val summary = remember(target.playlistId, target.title, tracks.size) {
        target.playlistId?.let { state.storage.playlistSummary(it) }
    }
    val hasDownloadable = remember(tracks) { tracks.any { it.source == TrackSource.ONLINE } }
    val totalDurationMs = remember(tracks) { tracks.sumOf { it.durationMs.coerceAtLeast(0L) } }
    val displayedTracks = remember(tracks, searchQuery, isSearchOpen) {
        val q = if (isSearchOpen) searchQuery.trim() else ""
        if (q.isEmpty()) tracks
        else tracks.filter { it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }
    }

    val headerTint = remember(target.primarySeed, colors.isDark) {
        Brush.verticalGradient(listOf(Color(target.primarySeed).copy(alpha = if (colors.isDark) 0.34f else 0.18f), Color.Transparent))
    }
    val hPad = 28.dp

    Box(modifier = Modifier.fillMaxSize()) {
        PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())
        Box(modifier = Modifier.fillMaxWidth().height(300.dp).background(headerTint))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 20.dp, bottom = (bottomPaddingDp + 24).dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "pl_top") {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PeakRiffPillIconButton(icon = PeakRiffIcons.Back, contentDescription = "Back", onClick = state::closePlaylistView, size = 40.dp)
                        Spacer(Modifier.weight(1f))
                        if (tracks.size >= 5) {
                            PeakRiffPillIconButton(
                                icon = if (isSearchOpen) PeakRiffIcons.Close else PeakRiffIcons.Search,
                                contentDescription = "Filter tracks",
                                onClick = {
                                    isSearchOpen = !isSearchOpen
                                    if (!isSearchOpen) searchQuery = ""
                                },
                                size = 38.dp,
                            )
                        }
                        if (isLocal && tracks.isNotEmpty()) {
                            PeakRiffPillIconButton(
                                icon = if (isEditing) PeakRiffIcons.Check else PeakRiffIcons.Edit,
                                contentDescription = if (isEditing) "Done" else "Reorder",
                                onClick = { isEditing = !isEditing },
                                size = 38.dp,
                                containerColor = if (isEditing) palette.pillTint else colors.pillSurface,
                                contentColor = if (isEditing) palette.accent else colors.textPrimary,
                            )
                        }
                        Box {
                            PeakRiffPillIconButton(icon = PeakRiffIcons.MoreVert, contentDescription = "More", onClick = { menuOpen = true }, size = 38.dp)
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = colors.floatingBar) {
                                if (tracks.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Play all next") },
                                        leadingIcon = { Icon(PeakRiffIcons.QueuePlayNext, null) },
                                        onClick = { menuOpen = false; state.audioPlayer.playTracksNext(tracks); state.showToast("Playing ${tracks.size} tracks next") },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add all to queue") },
                                        leadingIcon = { Icon(PeakRiffIcons.AddToQueue, null) },
                                        onClick = { menuOpen = false; state.audioPlayer.addTracksToQueue(tracks); state.showToast("Added ${tracks.size} tracks to queue") },
                                    )
                                    if (!isLocal) {
                                        DropdownMenuItem(
                                            text = { Text("Save to library") },
                                            leadingIcon = { Icon(PeakRiffIcons.PlaylistAdd, null) },
                                            onClick = { menuOpen = false; state.saveCollectionToLibrary(target.title, tracks) },
                                        )
                                    }
                                    if (hasDownloadable) {
                                        DropdownMenuItem(
                                            text = { Text("Download all") },
                                            leadingIcon = { Icon(PeakRiffIcons.Download, null) },
                                            onClick = { menuOpen = false; state.requestDownloadTracks(target.title, tracks) },
                                        )
                                    }
                                }
                                if (isLocal && summary != null) {
                                    DropdownMenuItem(
                                        text = { Text("Export M3U") },
                                        leadingIcon = { Icon(PeakRiffIcons.Export, null) },
                                        onClick = {
                                            menuOpen = false
                                            pickM3uFileToSave(summary.name)?.let { f -> state.exportM3u(summary.id, f) }
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = { Icon(PeakRiffIcons.Edit, null) },
                                        onClick = { menuOpen = false; state.startRenamingPlaylist(summary) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete playlist", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(PeakRiffIcons.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = { menuOpen = false; state.deletePlaylist(summary) },
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = isSearchOpen,
                        enter = expandVertically(tween(240, easing = PeakRiffMotion.PageSlideEasing)) + fadeIn(tween(200)),
                        exit = shrinkVertically(tween(200, easing = PeakRiffMotion.PageSlideEasing)) + fadeOut(tween(150)),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            color = colors.cardElevated,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.50f)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(PeakRiffIcons.Search, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) Text("Search inside playlist…", style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                        cursorBrush = SolidColor(palette.accent),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(PeakRiffIcons.Close, "Clear", tint = colors.textSecondary, modifier = Modifier.size(18.dp).clip(CircleShape).clickable { searchQuery = "" })
                                }
                            }
                        }
                    }
                }
            }

            item(key = "pl_hero") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    TrackArtwork(
                        artworkUri = target.coverArtworkUri ?: tracks.firstOrNull()?.artworkUri,
                        primarySeed = target.primarySeed,
                        secondarySeed = target.secondarySeed,
                        contentDescription = target.title,
                        modifier = Modifier.size(180.dp),
                        shape = PeakRiffShapes.ArtworkLarge,
                        iconSize = 52.dp,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (target.isMix) {
                            PeakRiffBadgePill(text = "Mix", leadingIcon = PeakRiffIcons.AutoAwesome)
                        }
                        Text(
                            text = target.title.ifBlank { "Playlist" },
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (target.subtitle.isNotBlank()) {
                            Text(target.subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, maxLines = 2)
                        }
                        if (tracks.isNotEmpty()) {
                            val meta = if (totalDurationMs > 0L) "${tracks.size} tracks · ${formatDuration(totalDurationMs)}" else "${tracks.size} tracks"
                            Text(meta, style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                        }
                        if (tracks.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PeakRiffPillButton(text = "Play", icon = PeakRiffIcons.Play, onClick = { state.audioPlayer.playTracks(tracks, 0, false) })
                                PeakRiffPillButton(
                                    text = "Shuffle",
                                    icon = PeakRiffIcons.Shuffle,
                                    onClick = { state.audioPlayer.playTracks(tracks, 0, true) },
                                    containerColor = colors.cardElevated,
                                    contentColor = colors.textPrimary,
                                    borderColor = colors.outline,
                                )
                                if (hasDownloadable) {
                                    PeakRiffPillButton(
                                        text = "Download all",
                                        icon = PeakRiffIcons.Download,
                                        onClick = { state.requestDownloadTracks(target.title, tracks) },
                                        containerColor = colors.cardElevated,
                                        contentColor = colors.textPrimary,
                                        borderColor = colors.outline,
                                    )
                                }
                                if (!isLocal) {
                                    PeakRiffPillButton(
                                        text = "Save to Library",
                                        icon = PeakRiffIcons.PlaylistAdd,
                                        onClick = { state.saveCollectionToLibrary(target.title, tracks) },
                                        containerColor = colors.cardElevated,
                                        contentColor = colors.textPrimary,
                                        borderColor = colors.outline,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading && tracks.isEmpty()) {
                item(key = "pl_loading") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                        Text("Loading tracks…", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    }
                }
            } else if (displayedTracks.isEmpty()) {
                item(key = "pl_empty") {
                    EmptyStateCard(
                        icon = PeakRiffIcons.Playlist,
                        title = "No tracks here",
                        description = if (searchQuery.isNotBlank()) "No matches for \"$searchQuery\"." else "Add tracks to this playlist from any song menu.",
                        modifier = Modifier.padding(horizontal = hPad),
                    )
                }
            } else {
                itemsIndexed(displayedTracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    val realIndex = if (searchQuery.isBlank()) idx else tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    Row(
                        modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(150)).fillMaxWidth().padding(horizontal = hPad),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TrackRow(
                            track = track,
                            isActive = playback.currentTrack?.id == track.id,
                            isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                            indexBadge = realIndex + 1,
                            onClick = { state.audioPlayer.playTracks(tracks, realIndex, false) },
                            onMoreClick = { state.openTrackOptions(track) },
                            modifier = Modifier.weight(1f),
                        )
                        if (isEditing && isLocal && searchQuery.isBlank()) {
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.ArrowUp,
                                contentDescription = "Move up",
                                onClick = { if (realIndex > 0) state.storage.movePlaylistTrack(target.playlistId, realIndex, realIndex - 1) },
                                size = 32.dp,
                                iconSize = 16.dp,
                            )
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.ArrowDown,
                                contentDescription = "Move down",
                                onClick = { if (realIndex < tracks.lastIndex) state.storage.movePlaylistTrack(target.playlistId, realIndex, realIndex + 1) },
                                size = 32.dp,
                                iconSize = 16.dp,
                            )
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.Delete,
                                contentDescription = "Remove",
                                onClick = { state.storage.removeTrackFromPlaylist(target.playlistId, realIndex) },
                                size = 32.dp,
                                iconSize = 16.dp,
                                contentColor = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}
