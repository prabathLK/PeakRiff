package com.prabath.peakriff.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.desktop.audio.formatByteProgress
import com.prabath.peakriff.desktop.theme.EmptyStateCard
import com.prabath.peakriff.desktop.theme.PeakRiffBadgePill
import com.prabath.peakriff.desktop.theme.PeakRiffCard
import com.prabath.peakriff.desktop.theme.PeakRiffIcons
import com.prabath.peakriff.desktop.theme.PeakRiffMotion
import com.prabath.peakriff.desktop.theme.PeakRiffPillButton
import com.prabath.peakriff.desktop.theme.PeakRiffPillChip
import com.prabath.peakriff.desktop.theme.PeakRiffPillIconButton
import com.prabath.peakriff.desktop.theme.PeakRiffSectionHeader
import com.prabath.peakriff.desktop.theme.PeakRiffShapes
import com.prabath.peakriff.desktop.theme.PeakRiffTheme
import com.prabath.peakriff.desktop.theme.TabularNumberStyle
import com.prabath.peakriff.desktop.theme.TrackArtwork
import com.prabath.peakriff.desktop.theme.TrackRow
import com.prabath.peakriff.desktop.theme.horizontalFadeEdge
import com.prabath.peakriff.desktop.data.DesktopPlatform
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopLibraryScreen(
    state: DesktopAppState,
    bottomPaddingDp: Int,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val selectedTab by state.libraryTab.collectAsState()
    val localTracks by state.localTracks.collectAsState()
    val favorites by state.favorites.collectAsState()
    val playlists by state.playlists.collectAsState()
    val downloadsMap by state.downloads.collectAsState()
    val insights by state.insights.collectAsState()
    val isScanning by state.isScanning.collectAsState()
    val playback by state.playback.collectAsState()

    val downloadedTracks = remember(downloadsMap, localTracks) { state.downloadManager.downloadedTracks() }
    val activeDownloads = remember(downloadsMap) {
        downloadsMap.values.filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING }
    }
    val hPad = 28.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = hPad, end = hPad, top = 24.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PeakRiffPillButton(
                    text = if (isScanning) "Scanning…" else "Scan PC",
                    icon = PeakRiffIcons.Refresh,
                    enabled = !isScanning,
                    onClick = { state.scanLocalLibrary(showToast = true) },
                    containerColor = colors.cardElevated,
                    contentColor = colors.textPrimary,
                    borderColor = colors.outline,
                )
                PeakRiffPillButton(
                    text = "New Playlist",
                    icon = PeakRiffIcons.Add,
                    onClick = state::openCreatePlaylist,
                )
            }
        }

        val tabsRowState = rememberLazyListState()
        LazyRow(
            state = tabsRowState,
            modifier = Modifier.fillMaxWidth().horizontalFadeEdge(tabsRowState, edgeWidth = 26.dp).padding(bottom = 12.dp),
            contentPadding = PaddingValues(horizontal = hPad),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(DesktopLibraryTab.entries, key = { it.name }) { tab ->
                val count = when (tab) {
                    DesktopLibraryTab.LOCAL -> localTracks.size
                    DesktopLibraryTab.PLAYLISTS -> playlists.size
                    DesktopLibraryTab.FAVORITES -> favorites.size
                    DesktopLibraryTab.DOWNLOADS -> downloadedTracks.size
                    else -> 0
                }
                PeakRiffPillChip(
                    label = if (count > 0) "${tab.label} · $count" else tab.label,
                    selected = selectedTab == tab,
                    onClick = { state.selectLibraryTab(tab) },
                )
            }
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(280, easing = PeakRiffMotion.PageSlideEasing)) { (it * 0.14f).toInt() * dir } +
                    fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(tween(240, easing = PeakRiffMotion.PageSlideEasing)) { -(it * 0.14f).toInt() * dir } +
                            fadeOut(tween(170)),
                    )
            },
            label = "desktop_lib_tab",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { activeTab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = (bottomPaddingDp + 24).dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (activeTab == DesktopLibraryTab.ALL) {
                    if (insights.lifetimePlays > 0) {
                        item(key = "lib_insights_banner") {
                            PeakRiffCard(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                                containerColor = colors.cardPrimary.copy(alpha = if (colors.isDark) 0.72f else 0.94f),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                                onClick = { state.selectLibraryTab(DesktopLibraryTab.INSIGHTS) },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(PeakRiffIcons.Insights, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Listening Activity", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                        Text(
                                            "Today: ${insights.todayPlays} · This month: ${insights.monthPlays} · Lifetime: ${insights.lifetimePlays}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                    Icon(PeakRiffIcons.ChevronRight, null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    // Compact borderless horizontal collection shortcuts (replaces 4 bordered dashboard boxes)
                    item(key = "lib_quick_strip") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LibraryCollectionStripItem(PeakRiffIcons.Favorite, "Favorites", favorites.size, { state.selectLibraryTab(DesktopLibraryTab.FAVORITES) }, Modifier.weight(1f))
                            LibraryCollectionStripItem(PeakRiffIcons.Playlist, "Playlists", playlists.size, { state.selectLibraryTab(DesktopLibraryTab.PLAYLISTS) }, Modifier.weight(1f))
                            LibraryCollectionStripItem(PeakRiffIcons.Download, "Offline", downloadedTracks.size, { state.selectLibraryTab(DesktopLibraryTab.DOWNLOADS) }, Modifier.weight(1f))
                            LibraryCollectionStripItem(PeakRiffIcons.Folder, "Local Audio", localTracks.size, { state.selectLibraryTab(DesktopLibraryTab.LOCAL) }, Modifier.weight(1f))
                        }
                    }
                }

                when (activeTab) {
                    DesktopLibraryTab.ALL, DesktopLibraryTab.LOCAL -> {
                        if (localTracks.isEmpty()) {
                            item(key = "local_empty") {
                                EmptyStateCard(
                                    icon = PeakRiffIcons.Folder,
                                    title = "No local PC tracks yet",
                                    description = "Add a music folder or scan your PC's Music folder to play MP3, FLAC, M4A, Opus, OGG & WAV files offline.",
                                    actionLabel = "Add Music Folder",
                                    onAction = { pickFolderDialog()?.let(state::addMusicFolderAndScan) },
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                        } else {
                            item(key = "local_hdr") {
                                PeakRiffSectionHeader(
                                    title = "Local Audio (${localTracks.size})",
                                    trailing = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PeakRiffPillButton(
                                                text = "Add Folder",
                                                icon = PeakRiffIcons.Folder,
                                                onClick = { pickFolderDialog()?.let(state::addMusicFolderAndScan) },
                                                containerColor = colors.cardElevated,
                                                contentColor = colors.textPrimary,
                                                borderColor = colors.outline,
                                            )
                                            PeakRiffPillButton(
                                                text = "Play all",
                                                icon = PeakRiffIcons.Play,
                                                onClick = { state.audioPlayer.playTracks(localTracks, 0, false) },
                                            )
                                            PeakRiffPillButton(
                                                text = "Shuffle",
                                                icon = PeakRiffIcons.Shuffle,
                                                onClick = { state.audioPlayer.playTracks(localTracks, 0, true) },
                                                containerColor = colors.cardElevated,
                                                contentColor = colors.textPrimary,
                                                borderColor = colors.outline,
                                            )
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                            items(localTracks, key = { "loc_${it.id}" }) { track ->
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
                    }

                    DesktopLibraryTab.PLAYLISTS -> {
                        item(key = "pl_actions") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PeakRiffPillButton(text = "Create Playlist", icon = PeakRiffIcons.Add, onClick = state::openCreatePlaylist)
                                PeakRiffPillButton(
                                    text = "Import M3U",
                                    icon = PeakRiffIcons.Import,
                                    onClick = { pickM3uFileToOpen()?.let(state::importM3u) },
                                    containerColor = colors.cardElevated,
                                    contentColor = colors.textPrimary,
                                    borderColor = colors.outline,
                                )
                            }
                        }
                        if (playlists.isEmpty()) {
                            item(key = "pl_empty") {
                                EmptyStateCard(
                                    icon = PeakRiffIcons.Playlist,
                                    title = "No playlists yet",
                                    description = "Create a playlist or save any online mix / album to your library.",
                                    actionLabel = "Create Playlist",
                                    onAction = state::openCreatePlaylist,
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                        } else {
                            items(playlists, key = { "pl_${it.id}" }) { pl ->
                                PeakRiffCard(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                                    contentPadding = PaddingValues(12.dp),
                                    onClick = { state.openLocalPlaylist(pl) },
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        TrackArtwork(
                                            artworkUri = pl.coverArtworkUri,
                                            primarySeed = pl.primarySeed,
                                            secondarySeed = pl.secondarySeed,
                                            contentDescription = pl.name,
                                            modifier = Modifier.size(54.dp),
                                            shape = PeakRiffShapes.ArtworkSmall,
                                            iconSize = 22.dp,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                                            Text(if (pl.trackCount == 1) "1 track" else "${pl.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                        }
                                        Icon(PeakRiffIcons.ChevronRight, null, tint = colors.textMuted)
                                    }
                                }
                            }
                        }
                    }

                    DesktopLibraryTab.FAVORITES -> {
                        if (favorites.isEmpty()) {
                            item(key = "fav_empty") {
                                EmptyStateCard(
                                    icon = PeakRiffIcons.FavoriteBorder,
                                    title = "No favorites yet",
                                    description = "Tap the heart button while listening to save your favorite tracks here.",
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                        } else {
                            item(key = "fav_hdr") {
                                PeakRiffSectionHeader(
                                    title = "Favorites (${favorites.size})",
                                    trailing = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PeakRiffPillButton(text = "Play all", icon = PeakRiffIcons.Play, onClick = { state.audioPlayer.playTracks(favorites, 0, false) })
                                            PeakRiffPillButton(
                                                text = "Download all",
                                                icon = PeakRiffIcons.Download,
                                                onClick = { state.requestDownloadTracks("Favorites", favorites) },
                                                containerColor = colors.cardElevated,
                                                contentColor = colors.textPrimary,
                                                borderColor = colors.outline,
                                            )
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                            items(favorites, key = { "fav_${it.id}" }) { track ->
                                TrackRow(
                                    track = track,
                                    isActive = playback.currentTrack?.id == track.id,
                                    isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                                    onClick = {
                                        val idx = favorites.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                        state.audioPlayer.playTracks(favorites, idx, false)
                                    },
                                    onMoreClick = { state.openTrackOptions(track) },
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                        }
                    }

                    DesktopLibraryTab.DOWNLOADS -> {
                        if (activeDownloads.isNotEmpty()) {
                            item(key = "dl_active_hdr") {
                                PeakRiffSectionHeader(title = "Downloading (${activeDownloads.size})", modifier = Modifier.padding(horizontal = hPad))
                            }
                            items(activeDownloads, key = { "dla_${it.trackId}" }) { rec ->
                                PeakRiffCard(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad), contentPadding = PaddingValues(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(rec.displayTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(formatByteProgress(rec.bytesDownloaded, rec.totalBytes), style = TabularNumberStyle, color = palette.accent)
                                            LinearProgressIndicator(
                                                progress = { rec.progress },
                                                color = palette.accent,
                                                trackColor = colors.outlineSubtle,
                                                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                                            )
                                        }
                                        PeakRiffPillIconButton(
                                            icon = PeakRiffIcons.Close,
                                            contentDescription = "Cancel",
                                            onClick = { state.downloadManager.cancel(rec.trackId) },
                                            size = 34.dp,
                                            iconSize = 16.dp,
                                        )
                                    }
                                }
                            }
                        }
                        if (downloadedTracks.isEmpty() && activeDownloads.isEmpty()) {
                            item(key = "dl_empty") {
                                EmptyStateCard(
                                    icon = PeakRiffIcons.Offline,
                                    title = "No offline downloads yet",
                                    description = "Download any song or entire playlist at your preferred audio quality to listen offline on your PC.",
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                        } else if (downloadedTracks.isNotEmpty()) {
                            item(key = "dl_hdr") {
                                PeakRiffSectionHeader(
                                    title = "Saved Offline (${downloadedTracks.size})",
                                    trailing = {
                                        PeakRiffPillButton(text = "Play all", icon = PeakRiffIcons.Play, onClick = { state.audioPlayer.playTracks(downloadedTracks, 0, false) })
                                    },
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                            items(downloadedTracks, key = { "dld_${it.id}" }) { track ->
                                TrackRow(
                                    track = track,
                                    isActive = playback.currentTrack?.id == track.id,
                                    isPlaying = playback.currentTrack?.id == track.id && playback.isPlaying,
                                    onClick = {
                                        val idx = downloadedTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                        state.audioPlayer.playTracks(downloadedTracks, idx, false)
                                    },
                                    onMoreClick = { state.openTrackOptions(track) },
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                        }
                    }

                    DesktopLibraryTab.INSIGHTS -> {
                        item(key = "ins_badge") {
                            Row(modifier = Modifier.padding(horizontal = hPad)) {
                                PeakRiffBadgePill(text = "100% Stored Locally on this PC", leadingIcon = PeakRiffIcons.Shield)
                            }
                        }
                        if (insights.lifetimePlays == 0) {
                            item(key = "ins_empty") {
                                EmptyStateCard(
                                    icon = PeakRiffIcons.Insights,
                                    title = "No stats yet",
                                    description = "Play a few songs and your daily, monthly, and lifetime listening insights will appear here.",
                                    modifier = Modifier.padding(horizontal = hPad),
                                )
                            }
                        } else {
                            item(key = "ins_metrics") {
                                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    InsightBox("Today", "${insights.todayPlays}", Modifier.weight(1f))
                                    InsightBox("This Month", "${insights.monthPlays}", Modifier.weight(1f))
                                    InsightBox("Lifetime", "${insights.lifetimePlays}", Modifier.weight(1f))
                                    InsightBox("Minutes", "${insights.estimatedMinutes}", Modifier.weight(1f))
                                }
                            }
                            insights.topTrack?.let { top ->
                                item(key = "ins_top1") {
                                    PeakRiffCard(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                                        containerColor = palette.pillTint.copy(alpha = 0.65f),
                                        borderColor = palette.accent.copy(alpha = 0.45f),
                                        onClick = { state.audioPlayer.playTracks(insights.topTracks, 0, false) },
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            TrackArtwork(
                                                artworkUri = top.artworkUri,
                                                primarySeed = top.primarySeed,
                                                secondarySeed = top.secondarySeed,
                                                modifier = Modifier.size(64.dp),
                                                shape = PeakRiffShapes.ArtworkSmall,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                PeakRiffBadgePill(text = "#1 Most Played Song", leadingIcon = PeakRiffIcons.Trophy)
                                                Spacer(Modifier.height(6.dp))
                                                Text(top.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${top.artist} · ${top.playCount} plays", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                            }
                                            PeakRiffPillIconButton(
                                                icon = PeakRiffIcons.Play,
                                                contentDescription = "Play",
                                                onClick = { state.audioPlayer.playTracks(insights.topTracks, 0, false) },
                                                containerColor = palette.accent,
                                                contentColor = palette.onAccent,
                                                borderColor = null,
                                            )
                                        }
                                    }
                                }
                            }
                            if (insights.topTracks.isNotEmpty()) {
                                val maxP = insights.topTracks.maxOf { it.playCount }.coerceAtLeast(1)
                                item(key = "ins_tracks_hdr") {
                                    PeakRiffSectionHeader(title = "Top Songs", modifier = Modifier.padding(horizontal = hPad))
                                }
                                items(insights.topTracks, key = { "it_${it.id}" }) { t ->
                                    PeakRiffCard(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = hPad),
                                        contentPadding = PaddingValues(12.dp),
                                        onClick = {
                                            val idx = insights.topTracks.indexOfFirst { it.id == t.id }.coerceAtLeast(0)
                                            state.audioPlayer.playTracks(insights.topTracks, idx, false)
                                        },
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                Text("${t.title} — ${t.artist}", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                Text("${t.playCount} plays", style = TabularNumberStyle, color = palette.accent)
                                            }
                                            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.outlineSubtle)) {
                                                Box(modifier = Modifier.fillMaxWidth((t.playCount.toFloat() / maxP).coerceIn(0.08f, 1f)).height(6.dp).clip(CircleShape).background(palette.accent))
                                            }
                                        }
                                    }
                                }
                            }
                            if (insights.topArtists.isNotEmpty()) {
                                val maxA = insights.topArtists.maxOf { it.playCount }.coerceAtLeast(1)
                                item(key = "ins_artists_hdr") {
                                    PeakRiffSectionHeader(title = "Top Artists", modifier = Modifier.padding(horizontal = hPad))
                                }
                                items(insights.topArtists, key = { "ia_${it.artist}" }) { stat ->
                                    PeakRiffCard(modifier = Modifier.fillMaxWidth().padding(horizontal = hPad), contentPadding = PaddingValues(12.dp)) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                Text(stat.artist, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                Text("${stat.playCount} plays", style = TabularNumberStyle, color = palette.secondaryAccent)
                                            }
                                            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.outlineSubtle)) {
                                                Box(modifier = Modifier.fillMaxWidth((stat.playCount.toFloat() / maxA).coerceIn(0.08f, 1f)).height(6.dp).clip(CircleShape).background(palette.secondaryAccent))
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
}

@Composable
private fun LibraryCollectionStripItem(
    icon: ImageVector,
    label: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    PeakRiffCard(
        modifier = modifier,
        shape = PeakRiffShapes.ArtworkMedium,
        containerColor = colors.cardPrimary.copy(alpha = if (colors.isDark) 0.68f else 0.94f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = palette.accent, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$count",
                style = TabularNumberStyle,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun InsightBox(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = PeakRiffTheme.colors
    PeakRiffCard(
        modifier = modifier,
        shape = PeakRiffShapes.ArtworkMedium,
        containerColor = colors.cardPrimary.copy(alpha = if (colors.isDark) 0.72f else 0.94f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
    }
}

fun pickFolderDialog(): String? = DesktopPlatform.pickFolder()

fun pickM3uFileToOpen(): File? = DesktopPlatform.pickOpenM3u()

fun pickM3uFileToSave(defaultName: String): File? = DesktopPlatform.pickSaveM3u(defaultName)
