package com.prabath.peakriff.core.ui.component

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.prabath.peakriff.core.common.formatDuration
import com.prabath.peakriff.core.designsystem.component.AnimatedEqualizerBars
import com.prabath.peakriff.core.designsystem.component.PeakRiffCard
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.AudioFolder
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.ui.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSmoothSheetDismiss(sheetState: SheetState): (() -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    val dismissing = remember(sheetState) { mutableStateOf(false) }
    return remember(sheetState, scope) {
        { afterDismiss ->
            if (!dismissing.value) {
                dismissing.value = true
                scope.launch {
                    try {
                        sheetState.hide()
                    } finally {
                        afterDismiss()
                    }
                }
            }
        }
    }
}

@Composable
private fun sheetContainerColor(): Color {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    return if (palette.isDynamic) {
        lerp(colors.floatingBar, palette.primaryGlow, if (colors.isDark) 0.28f else 0.16f)
    } else {
        colors.floatingBar
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
    fun QueueBottomSheet(
    snapshot: PlaybackSnapshot,
    onDismiss: () -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearUpcoming: () -> Unit,
    autoplayEnabled: Boolean = true,
    onToggleAutoplay: ((Boolean) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val totalMs = snapshot.queue.sumOf { it.durationMs.coerceAtLeast(0L) }
    val hasUpcoming = snapshot.currentIndex >= 0 && snapshot.currentIndex < snapshot.queue.lastIndex

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = sheetContainerColor(),
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.queue_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = stringResource(
                            R.string.queue_summary,
                            snapshot.queue.size,
                            formatDuration(totalMs),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                if (hasUpcoming) {
                    PeakRiffPillButton(
                        text = stringResource(R.string.queue_clear_upcoming),
                        icon = PeakRiffIcons.ClearAll,
                        onClick = onClearUpcoming,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (onToggleAutoplay != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = PeakRiffShapes.Card,
                    color = colors.cardPrimary,
                    border = BorderStroke(1.dp, colors.outlineSubtle),
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Switch) { onToggleAutoplay(!autoplayEnabled) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.queue_autoplay_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = stringResource(R.string.queue_autoplay_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = autoplayEnabled,
                            onCheckedChange = onToggleAutoplay,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = palette.accent,
                                uncheckedThumbColor = colors.textSecondary,
                                uncheckedTrackColor = colors.pillSurface,
                                uncheckedBorderColor = colors.outline,
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (snapshot.queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.queue_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = snapshot.queue,
                        key = { index, track -> "${track.id}_$index" },
                    ) { index, track ->
                        val isCurrent = index == snapshot.currentIndex
                        QueueItemRow(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && snapshot.isPlaying,
                            canMoveUp = index > 0,
                            canMoveDown = index < snapshot.queue.lastIndex,
                            onClick = { onJumpToIndex(index) },
                            onMoveUp = { onMoveItem(index, index - 1) },
                            onMoveDown = { onMoveItem(index, index + 1) },
                            onRemove = { onRemoveItem(index) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueItemRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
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
        shape = PeakRiffShapes.Card,
        color = if (isCurrent) palette.pillTint else colors.cardPrimary,
        border = BorderStroke(
            1.dp,
            if (isCurrent) palette.accent.copy(alpha = 0.65f) else colors.outlineSubtle,
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClick = {
                        haptics.tap()
                        onClick()
                    },
                )
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    contentUri = track.contentUri,
                    primarySeed = track.primarySeed,
                    secondarySeed = track.secondarySeed,
                    tertiarySeed = track.tertiarySeed,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    shape = PeakRiffShapes.ArtworkSmall,
                    iconSize = 16.dp,
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(PeakRiffShapes.ArtworkSmall)
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedEqualizerBars(
                            isPlaying = isPlaying,
                            color = Color.White,
                            barCount = 3,
                            barWidth = 2.4.dp,
                            maxHeight = 12.dp,
                            spacing = 2.dp,
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) palette.accent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isCurrent) {
                        stringResource(R.string.queue_now_playing_label)
                    } else {
                        track.artist
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canMoveUp) {
                    SmallSheetIcon(
                        icon = PeakRiffIcons.ArrowUp,
                        contentDescription = stringResource(R.string.queue_move_up),
                        onClick = onMoveUp,
                    )
                }
                if (canMoveDown) {
                    SmallSheetIcon(
                        icon = PeakRiffIcons.ArrowDown,
                        contentDescription = stringResource(R.string.queue_move_down),
                        onClick = onMoveDown,
                    )
                }
                SmallSheetIcon(
                    icon = PeakRiffIcons.Close,
                    contentDescription = stringResource(R.string.queue_remove),
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun SmallSheetIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = PeakRiffTheme.colors.textSecondary,
) {
    val haptics = rememberPeakRiffHaptics()
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    downloadStatus: DownloadStatus?,
    streamInfo: ActiveStreamInfo? = null,
    onDismiss: () -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val smoothDismiss = rememberSmoothSheetDismiss(sheetState)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = sheetContainerColor(),
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .padding(bottom = 18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    contentUri = track.contentUri,
                    primarySeed = track.primarySeed,
                    secondarySeed = track.secondarySeed,
                    tertiarySeed = track.tertiarySeed,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    shape = PeakRiffShapes.ArtworkSmall,
                    iconSize = 22.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 2,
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

            Spacer(modifier = Modifier.height(16.dp))

            PeakRiffCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp),
            ) {
                SheetActionRow(
                    icon = PeakRiffIcons.QueuePlayNext,
                    label = stringResource(R.string.options_play_next),
                    onClick = { smoothDismiss { onDismiss(); onPlayNext(track) } },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = colors.outlineSubtle)
                SheetActionRow(
                    icon = PeakRiffIcons.AddToQueue,
                    label = stringResource(R.string.options_add_queue),
                    onClick = { smoothDismiss { onDismiss(); onAddToQueue(track) } },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = colors.outlineSubtle)
                SheetActionRow(
                    icon = PeakRiffIcons.PlaylistAdd,
                    label = stringResource(R.string.options_add_playlist),
                    onClick = { smoothDismiss { onDismiss(); onAddToPlaylist(track) } },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = colors.outlineSubtle)
                SheetActionRow(
                    icon = if (track.isFavorite) PeakRiffIcons.Favorite else PeakRiffIcons.FavoriteBorder,
                    label = stringResource(
                        if (track.isFavorite) R.string.options_remove_favorite else R.string.options_add_favorite,
                    ),
                    iconTint = if (track.isFavorite) palette.accent else colors.textPrimary,
                    onClick = { smoothDismiss { onDismiss(); onToggleFavorite(track) } },
                )
                if (track.source == TrackSource.ONLINE || track.source == TrackSource.OFFLINE_DOWNLOAD) {
                    val saved = track.source == TrackSource.OFFLINE_DOWNLOAD || downloadStatus == DownloadStatus.COMPLETED
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = colors.outlineSubtle)
                    SheetActionRow(
                        icon = if (saved) PeakRiffIcons.Delete else PeakRiffIcons.Download,
                        label = stringResource(
                            if (saved) R.string.options_remove_download else R.string.options_download,
                        ),
                        iconTint = if (saved) MaterialTheme.colorScheme.error else colors.textPrimary,
                        onClick = { smoothDismiss { onDismiss(); onToggleDownload(track) } },
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            PeakRiffCard(modifier = Modifier.fillMaxWidth()) {
                TechnicalAudioDetails(
                    track = track,
                    streamInfo = streamInfo?.takeIf { it.trackId == track.id },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamInfoBottomSheet(
    track: Track,
    streamInfo: ActiveStreamInfo?,
    onDismiss: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = sheetContainerColor(),
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    contentUri = track.contentUri,
                    primarySeed = track.primarySeed,
                    secondarySeed = track.secondarySeed,
                    tertiarySeed = track.tertiarySeed,
                    contentDescription = null,
                    modifier = Modifier.size(50.dp),
                    shape = PeakRiffShapes.ArtworkSmall,
                    iconSize = 20.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.player_stream_info_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "${track.title} · ${track.artist}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            PeakRiffCard(modifier = Modifier.fillMaxWidth()) {
                TechnicalAudioDetails(
                    track = track,
                    streamInfo = streamInfo?.takeIf { it.trackId == track.id },
                )
            }
        }
    }
}

@Composable
private fun TechnicalAudioDetails(
    track: Track,
    streamInfo: ActiveStreamInfo?,
) {
    val sourceText = when (track.source) {
        TrackSource.ONLINE -> stringResource(R.string.options_source_online)
        TrackSource.OFFLINE_DOWNLOAD -> stringResource(R.string.options_source_offline)
        TrackSource.LOCAL -> stringResource(R.string.options_source_local)
        TrackSource.PREVIEW -> stringResource(R.string.options_source_preview)
    }
    DetailLine(stringResource(R.string.options_details_source), sourceText)

    val codec = streamInfo?.codecLabel?.ifBlank { null }
    val rawCodec = streamInfo?.rawCodecs?.ifBlank { null }
    if (codec != null) {
        val codecValue = if (rawCodec != null && !rawCodec.equals(codec, ignoreCase = true)) {
            "$codec ($rawCodec)"
        } else {
            codec
        }
        DetailLine(stringResource(R.string.options_details_codec), codecValue)
    }

    val container = streamInfo?.container?.ifBlank { null }
        ?: track.formatLabel.takeIf { it.isNotBlank() && it != "STREAM" }
    if (container != null) {
        val mimeSuffix = streamInfo?.mimeType?.takeIf { it.contains('/') }?.let { " · $it" }.orEmpty()
        DetailLine(stringResource(R.string.options_details_container), "$container$mimeSuffix")
    }

    val bitrate = streamInfo?.bitrateKbps?.takeIf { it > 0 } ?: track.bitrateKbps.takeIf { it > 0 }
    if (bitrate != null) {
        DetailLine(
            stringResource(R.string.options_details_bitrate),
            stringResource(R.string.options_bitrate_kbps, bitrate),
        )
    }

    streamInfo?.sampleRateLabel?.let {
        DetailLine(stringResource(R.string.options_details_sample_rate), it)
    }
    streamInfo?.channelLabel?.let {
        DetailLine(stringResource(R.string.options_details_channels), it)
    }
    streamInfo?.loudnessDb?.let { db ->
        DetailLine(
            stringResource(R.string.options_details_loudness),
            stringResource(R.string.options_loudness_db, db),
        )
    }
    streamInfo?.sizeLabel?.let {
        DetailLine(stringResource(R.string.options_details_size), it)
    }
    streamInfo?.itag?.let { tag ->
        DetailLine(
            stringResource(R.string.options_details_itag),
            stringResource(R.string.options_itag_value, tag),
        )
    }
    streamInfo?.deliveryLabel?.takeIf { it.isNotBlank() }?.let { delivery ->
        DetailLine(stringResource(R.string.options_details_delivery), delivery)
    }

    if (track.durationMs > 0L) {
        DetailLine(stringResource(R.string.options_details_duration), formatDuration(track.durationMs))
    }
    if (track.album.isNotBlank()) {
        DetailLine(stringResource(R.string.options_details_album), track.album)
    }
    if (track.folderPath.isNotBlank()) {
        DetailLine(stringResource(R.string.options_details_folder), track.folderPath)
    } else if (track.source == TrackSource.ONLINE || track.source == TrackSource.OFFLINE_DOWNLOAD) {
        val remoteId = track.id.removePrefix("online_")
        if (remoteId.isNotBlank()) {
            DetailLine(stringResource(R.string.options_details_media_id), remoteId)
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    iconTint: Color = PeakRiffTheme.colors.textPrimary,
) {
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .clickable(
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val colors = PeakRiffTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = TabularNumberStyle,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    playlists: List<PlaylistSummary>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (PlaylistSummary) -> Unit,
    onCreateNew: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val smoothDismiss = rememberSmoothSheetDismiss(sheetState)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = sheetContainerColor(),
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.playlist_add_to_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                PeakRiffPillButton(
                    text = stringResource(R.string.playlist_new),
                    icon = PeakRiffIcons.Add,
                    onClick = { smoothDismiss(onCreateNew) },
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (playlists.isEmpty()) {
                Text(
                    text = stringResource(R.string.playlist_empty_picker),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(playlists, key = { _, p -> p.id }) { _, playlist ->
                        PeakRiffCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(12.dp),
                            onClick = { smoothDismiss { onSelectPlaylist(playlist) } },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TrackArtwork(
                                    artworkUri = playlist.coverArtworkUri,
                                    primarySeed = playlist.primarySeed,
                                    secondarySeed = playlist.secondarySeed,
                                    contentDescription = null,
                                    modifier = Modifier.size(46.dp),
                                    shape = PeakRiffShapes.ArtworkSmall,
                                    iconSize = 18.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(R.string.playlist_track_count, playlist.trackCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }
                                Icon(
                                    imageVector = PeakRiffIcons.Add,
                                    contentDescription = null,
                                    tint = PeakRiffTheme.palette.accent,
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
fun PlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val textState = rememberTextFieldState(initialText = initialName)
    val currentText = textState.text.toString()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = PeakRiffShapes.Sheet,
            color = sheetContainerColor(),
            border = BorderStroke(1.dp, colors.outline),
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = CircleShape,
                    color = colors.cardElevated,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (currentText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.playlist_name_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textMuted,
                            )
                        }
                        BasicTextField(
                            state = textState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            onKeyboardAction = {
                                if (currentText.isNotBlank()) onConfirm(currentText.trim())
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    PeakRiffPillButton(
                        text = stringResource(R.string.common_cancel),
                        onClick = onDismiss,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                    PeakRiffPillButton(
                        text = confirmLabel,
                        enabled = currentText.isNotBlank(),
                        onClick = { onConfirm(currentText.trim()) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaylistDetailSheet(
    playlist: PlaylistSummary,
    tracks: List<Track>,
    activeTrackId: String?,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onPlayTrack: (Track, Int) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onExportM3u: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDownloadAll: (() -> Unit)? = null,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = sheetContainerColor(),
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TrackArtwork(
                    artworkUri = playlist.coverArtworkUri,
                    primarySeed = playlist.primarySeed,
                    secondarySeed = playlist.secondarySeed,
                    contentDescription = null,
                    modifier = Modifier.size(62.dp),
                    shape = PeakRiffShapes.ArtworkMedium,
                    iconSize = 24.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.playlist_track_count, tracks.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                PeakRiffPillIconButton(
                    icon = PeakRiffIcons.Edit,
                    contentDescription = stringResource(R.string.common_rename),
                    onClick = onRename,
                    size = 40.dp,
                    iconSize = 18.dp,
                )
                PeakRiffPillIconButton(
                    icon = PeakRiffIcons.Delete,
                    contentDescription = stringResource(R.string.common_delete),
                    onClick = onDelete,
                    size = 40.dp,
                    iconSize = 18.dp,
                    contentColor = MaterialTheme.colorScheme.error,
                )
            }

            if (tracks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PeakRiffPillButton(
                        text = stringResource(R.string.common_play_all),
                        icon = PeakRiffIcons.Play,
                        onClick = { onPlayAll(false) },
                    )
                    PeakRiffPillButton(
                        text = stringResource(R.string.common_shuffle),
                        icon = PeakRiffIcons.Shuffle,
                        onClick = { onPlayAll(true) },
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                    if (onDownloadAll != null && tracks.any { it.source == TrackSource.ONLINE }) {
                        PeakRiffPillButton(
                            text = stringResource(R.string.common_download_all),
                            icon = PeakRiffIcons.Download,
                            onClick = onDownloadAll,
                            containerColor = colors.cardElevated,
                            contentColor = colors.textPrimary,
                            borderColor = colors.outline,
                        )
                    }
                    PeakRiffPillButton(
                        text = stringResource(R.string.common_export_m3u),
                        icon = PeakRiffIcons.Export,
                        onClick = onExportM3u,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (tracks.isEmpty()) {
                Text(
                    text = stringResource(R.string.playlist_empty_tracks),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(tracks, key = { index, t -> "${t.id}_$index" }) { index, track ->
                        val active = track.id == activeTrackId
                        QueueItemRow(
                            track = track,
                            isCurrent = active,
                            isPlaying = active && isPlaying,
                            canMoveUp = index > 0,
                            canMoveDown = index < tracks.lastIndex,
                            onClick = { onPlayTrack(track, index) },
                            onMoveUp = { onMoveTrack(index, index - 1) },
                            onMoveDown = { onMoveTrack(index, index + 1) },
                            onRemove = { onRemoveTrack(index) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderFilterSheet(
    folders: List<AudioFolder>,
    onDismiss: () -> Unit,
    onToggleFolder: (String, Boolean) -> Unit,
    onShowAll: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val hasExcluded = folders.any { it.isExcluded }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = sheetContainerColor(),
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.folders_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.folders_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (hasExcluded) {
                    PeakRiffPillButton(
                        text = stringResource(R.string.folders_show_all),
                        onClick = onShowAll,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (folders.isEmpty()) {
                Text(
                    text = stringResource(R.string.folders_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 22.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(folders, key = { _, f -> f.path }) { _, folder ->
                        val included = !folder.isExcluded
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = PeakRiffShapes.Card,
                            color = colors.cardPrimary,
                            border = BorderStroke(1.dp, colors.outlineSubtle),
                            tonalElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptics.toggle()
                                        onToggleFolder(folder.path, !folder.isExcluded)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (included) {
                                                Brush.linearGradient(
                                                    listOf(palette.primaryGlow, palette.secondaryGlow),
                                                )
                                            } else {
                                                Brush.linearGradient(
                                                    listOf(colors.cardElevated, colors.cardElevated),
                                                )
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (included) PeakRiffIcons.Folder else PeakRiffIcons.FolderOff,
                                        contentDescription = null,
                                        tint = if (included) colors.textPrimary else colors.textMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (included) colors.textPrimary else colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${folder.path} · ${stringResource(R.string.folders_track_count, folder.trackCount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Switch(
                                    checked = included,
                                    onCheckedChange = { shouldInclude ->
                                        haptics.toggle()
                                        onToggleFolder(folder.path, !shouldInclude)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = palette.onAccent,
                                        checkedTrackColor = palette.accent,
                                        uncheckedThumbColor = colors.textSecondary,
                                        uncheckedTrackColor = colors.pillSurface,
                                        uncheckedBorderColor = colors.outline,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
