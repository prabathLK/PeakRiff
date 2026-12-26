package com.prabath.peakriff.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.common.formatDuration
import com.prabath.peakriff.core.designsystem.component.AnimatedEqualizerBars
import com.prabath.peakriff.core.designsystem.component.PeakRiffCard
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.ui.R

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMoreClick: (() -> Unit)? = null,
    showFormat: Boolean = false,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    val container = if (isActive) palette.pillTint.copy(alpha = if (colors.isDark) 0.42f else 0.55f) else Color.Transparent

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp),
        shape = PeakRiffShapes.ArtworkMedium,
        color = container,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .combinedClickable(
                    role = Role.Button,
                    onClick = {
                        haptics.tap()
                        onClick()
                    },
                    onLongClick = if (onMoreClick != null) {
                        {
                            haptics.confirm()
                            onMoreClick()
                        }
                    } else {
                        null
                    },
                )
                .padding(start = 8.dp, end = if (onMoreClick != null) 4.dp else 10.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TrackArtwork(
                artworkUri = track.artworkUri,
                contentUri = track.contentUri,
                primarySeed = track.primarySeed,
                secondarySeed = track.secondarySeed,
                tertiarySeed = track.tertiarySeed,
                contentDescription = stringResource(R.string.player_artwork_description, track.title),
                modifier = Modifier.size(50.dp),
                shape = PeakRiffShapes.ArtworkSmall,
                iconSize = 20.dp,
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isActive) palette.accent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = if (showFormat && track.formatLabel.isNotBlank()) {
                    "${track.artist} · ${track.formatLabel}"
                } else {
                    track.artist
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            if (isActive) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedEqualizerBars(
                        isPlaying = isPlaying,
                        color = palette.onAccent,
                        barCount = 3,
                        barWidth = 2.8.dp,
                        maxHeight = 13.dp,
                        spacing = 2.dp,
                    )
                }
            } else if (track.durationMs > 0L) {
                Text(
                    text = formatDuration(track.durationMs),
                    style = TabularNumberStyle,
                    color = colors.textMuted,
                    maxLines = 1,
                )
            }

            if (onMoreClick != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.common_more_options),
                            onClick = {
                                haptics.tap()
                                onMoreClick()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = PeakRiffIcons.MoreVert,
                        contentDescription = stringResource(R.string.common_more_options),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun QuickPickPillCard(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    Surface(
        modifier = modifier.defaultMinSize(minHeight = 56.dp),
        shape = PeakRiffShapes.MiniPlayer,
        color = if (isActive) palette.pillTint else colors.cardElevated.copy(alpha = if (colors.isDark) 0.78f else 0.96f),
        border = if (!colors.isDark && !isActive) BorderStroke(0.5.dp, colors.outlineSubtle) else null,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    role = Role.Button,
                    onClick = {
                        haptics.tap()
                        onClick()
                    },
                )
                .padding(start = 6.dp, top = 6.dp, bottom = 6.dp, end = 12.dp),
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
                    contentDescription = stringResource(R.string.player_artwork_description, track.title),
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    iconSize = 18.dp,
                )
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.50f)),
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
                    style = MaterialTheme.typography.labelLarge,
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

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    accentColor: Color = PeakRiffTheme.palette.accent,
) {
    val colors = PeakRiffTheme.colors
    PeakRiffCard(
        modifier = modifier.fillMaxWidth(),
        shape = PeakRiffShapes.HeroCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (colors.isDark) 0.16f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                PeakRiffPillButton(
                    text = actionLabel,
                    onClick = onAction,
                )
            }
            if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
                Spacer(modifier = Modifier.height(10.dp))
                PeakRiffPillButton(
                    text = secondaryActionLabel,
                    onClick = onSecondaryAction,
                    containerColor = colors.cardElevated,
                    contentColor = colors.textPrimary,
                    borderColor = colors.outline,
                )
            }
        }
    }
}

@Composable
fun trackSourceLabel(source: TrackSource): String = when (source) {
    TrackSource.LOCAL -> stringResource(R.string.player_source_local)
    TrackSource.OFFLINE_DOWNLOAD -> stringResource(R.string.player_source_offline)
    TrackSource.ONLINE -> stringResource(R.string.player_source_online)
    TrackSource.PREVIEW -> stringResource(R.string.player_source_preview)
}
