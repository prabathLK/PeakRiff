package com.prabath.peakriff.core.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabath.peakriff.core.common.estimateAudioBytes
import com.prabath.peakriff.core.common.formatByteProgress
import com.prabath.peakriff.core.common.formatBytes
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillChip
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.ui.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

val DefaultGenrePresets: List<String> = listOf(
    "Phonk / Funk",
    "Sinhala",
    "Pop",
    "Hip-Hop / Rap",
    "Lo-Fi & Chill",
    "Electronic / EDM",
    "Rock",
    "Indie",
    "R&B / Soul",
    "Acoustic",
    "Classical",
    "Instrumental",
    "South Asian",
    "Synthwave",
    "Metal",
    "Jazz",
    "K-Pop",
    "Workout / Bass",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadQualitySheet(
    title: String,
    trackCount: Int,
    totalDurationMs: Long,
    defaultQuality: AudioQuality,
    onDismiss: () -> Unit,
    onConfirm: (AudioQuality) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val smoothDismiss = rememberSmoothSheetDismiss(sheetState)
    var selected by remember(defaultQuality) { mutableStateOf(defaultQuality) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = if (palette.isDynamic) {
            lerp(colors.floatingBar, palette.primaryGlow, if (colors.isDark) 0.24f else 0.12f)
        } else {
            colors.floatingBar
        },
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.download_quality_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                )
                val subtitle = if (trackCount > 1) {
                    stringResource(R.string.download_quality_subtitle_multi, title, trackCount)
                } else {
                    title
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            AudioQuality.entries.forEach { quality ->
                val isSelected = quality == selected
                val estimatedBytes = remember(totalDurationMs, quality) {
                    estimateAudioBytes(totalDurationMs, quality.estimatedKbps)
                }
                val (labelRes, descRes) = when (quality) {
                    AudioQuality.DATA_SAVER -> R.string.quality_data_saver to R.string.quality_data_saver_desc
                    AudioQuality.NORMAL -> R.string.quality_normal to R.string.quality_normal_desc
                    AudioQuality.HIGH -> R.string.quality_high to R.string.quality_high_desc
                }
                val bitrateText = stringResource(R.string.quality_kbps_approx, quality.estimatedKbps)
                val sizeSuffix = if (estimatedBytes > 0L) " · ~${formatBytes(estimatedBytes)}" else ""

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PeakRiffShapes.Card,
                    color = if (isSelected) palette.pillTint else colors.cardPrimary,
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) palette.accent else colors.outlineSubtle,
                    ),
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) {
                                haptics.toggle()
                                selected = quality
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "$bitrateText$sizeSuffix",
                            style = TabularNumberStyle,
                            color = if (isSelected) palette.accent else colors.textSecondary,
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) palette.accent else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) palette.accent else colors.outline,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = PeakRiffIcons.Check,
                                    contentDescription = null,
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            val confirmLabel = if (trackCount > 1) {
                stringResource(R.string.download_quality_confirm_multi, trackCount)
            } else {
                stringResource(R.string.download_quality_confirm_single)
            }
            PeakRiffPillButton(
                text = confirmLabel,
                icon = PeakRiffIcons.Download,
                onClick = { smoothDismiss { onConfirm(selected) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun SideDownloadIndicator(
    downloadsFlow: StateFlow<Map<String, DownloadRecord>>,
    onCancelDownload: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val downloads by downloadsFlow.collectAsStateWithLifecycle()
    val active = remember(downloads) {
        downloads.values
            .filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
            .sortedWith(
                compareBy<DownloadRecord> { if (it.status == DownloadStatus.DOWNLOADING) 0 else 1 }
                    .thenBy { it.updatedAtEpochMs },
            )
    }
    var expanded by remember { mutableStateOf(false) }
    var showSavedBadge by remember { mutableStateOf(false) }
    var hadActive by remember { mutableStateOf(false) }
    var lastCompletedCount by remember { mutableStateOf(0) }
    val completedCount = remember(downloads) {
        downloads.values.count { it.status == DownloadStatus.COMPLETED }
    }

    LaunchedEffect(active.isNotEmpty(), completedCount) {
        if (active.isNotEmpty()) {
            hadActive = true
            showSavedBadge = false
        } else {
            expanded = false
            if (hadActive && completedCount > lastCompletedCount) {
                showSavedBadge = true
                hadActive = false
                delay(2_200L)
                showSavedBadge = false
            } else {
                hadActive = false
            }
        }
        lastCompletedCount = completedCount
    }

    val visible = active.isNotEmpty() || showSavedBadge
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    val totalDone = active.sumOf { it.bytesDownloaded.coerceAtLeast(0L) }
    val totalKnown = active.sumOf { it.totalBytes.coerceAtLeast(0L) }
    val overallProgress = if (totalKnown > 0L) (totalDone.toFloat() / totalKnown.toFloat()).coerceIn(0f, 1f) else -1f

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            animationSpec = tween(260, easing = PeakRiffMotion.EmphasizedDecelerate),
            initialOffsetX = { it + 48 },
        ) + fadeIn(tween(200)),
        exit = slideOutHorizontally(
            animationSpec = tween(200, easing = PeakRiffMotion.EmphasizedAccelerate),
            targetOffsetX = { it + 48 },
        ) + fadeOut(tween(160)),
        modifier = modifier,
    ) {
        val cardBg = if (colors.isDark) {
            lerp(Color(0xFF101219), palette.primaryGlow, if (palette.isDynamic) 0.22f else 0f)
        } else {
            colors.floatingBar
        }
        val cardBorder = if (palette.isDynamic) palette.accent.copy(alpha = 0.42f) else colors.outline

        AnimatedContent(
            targetState = expanded && active.isNotEmpty(),
            transitionSpec = {
                fadeIn(tween(180)).togetherWith(fadeOut(tween(130)))
            },
            label = "side_download_expand",
        ) { isExpanded ->
            if (!isExpanded) {
                Surface(
                    shape = CircleShape,
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = if (colors.isDark) 0.dp else 4.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(CircleShape)
                            .clickable(enabled = active.isNotEmpty(), role = Role.Button) {
                                haptics.tap()
                                expanded = true
                            }
                            .padding(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (active.isEmpty() && showSavedBadge) {
                            Icon(
                                imageVector = PeakRiffIcons.DownloadDone,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.download_saved_pill),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                                maxLines = 1,
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (overallProgress >= 0f) {
                                    CircularProgressIndicator(
                                        progress = { overallProgress },
                                        color = palette.accent,
                                        trackColor = colors.outline.copy(alpha = 0.35f),
                                        strokeWidth = 2.4.dp,
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier.size(22.dp),
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        trackColor = colors.outline.copy(alpha = 0.35f),
                                        strokeWidth = 2.4.dp,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Icon(
                                    imageVector = PeakRiffIcons.Download,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            val byteLabel = if (totalDone == 0L && totalKnown == 0L) {
                                stringResource(R.string.download_queued_short)
                            } else {
                                formatByteProgress(totalDone, totalKnown)
                            }
                            val countSuffix = if (active.size > 1) " · ${active.size}" else ""
                            Text(
                                text = "$byteLabel$countSuffix",
                                style = TabularNumberStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.widthIn(min = 236.dp, max = 276.dp),
                    shape = PeakRiffShapes.Card,
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = if (colors.isDark) 0.dp else 6.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.download_panel_title, active.size),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = formatByteProgress(totalDone, totalKnown),
                                    style = TabularNumberStyle,
                                    color = palette.accent,
                                    maxLines = 1,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        haptics.tap()
                                        expanded = false
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = PeakRiffIcons.ChevronDown,
                                    contentDescription = stringResource(R.string.common_close),
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = active,
                                key = { it.trackId },
                                contentType = { "active_download" },
                            ) { record ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = record.displayTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = if (record.status == DownloadStatus.QUEUED && record.bytesDownloaded == 0L) {
                                                stringResource(R.string.download_queued_short)
                                            } else {
                                                formatByteProgress(record.bytesDownloaded, record.totalBytes)
                                            },
                                            style = TabularNumberStyle,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .clickable(role = Role.Button) {
                                                    haptics.tap()
                                                    onCancelDownload(record.trackId)
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = PeakRiffIcons.Close,
                                                contentDescription = stringResource(R.string.download_cancel_cd),
                                                tint = colors.textMuted,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                    if (record.totalBytes > 0L && record.status == DownloadStatus.DOWNLOADING) {
                                        LinearProgressIndicator(
                                            progress = { record.progress },
                                            color = palette.accent,
                                            trackColor = colors.outline.copy(alpha = 0.28f),
                                            strokeCap = StrokeCap.Round,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp),
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            color = palette.accent,
                                            trackColor = colors.outline.copy(alpha = 0.28f),
                                            strokeCap = StrokeCap.Round,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionRationaleSheet(
    icon: ImageVector,
    title: String,
    description: String,
    privacyNote: String,
    allowLabel: String,
    skipLabel: String,
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val smoothDismiss = rememberSmoothSheetDismiss(sheetState)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = colors.floatingBar,
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(palette.pillTint)
                    .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.cardElevated)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = PeakRiffIcons.Lock,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = privacyNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            PeakRiffPillButton(
                text = allowLabel,
                onClick = { smoothDismiss(onAllow) },
                modifier = Modifier.fillMaxWidth(),
            )
            PeakRiffPillButton(
                text = skipLabel,
                onClick = { smoothDismiss(onDismiss) },
                containerColor = colors.cardElevated,
                contentColor = colors.textPrimary,
                borderColor = colors.outline,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasteGenresPickerContent(
    selectedGenres: List<String>,
    onToggleGenre: (String) -> Unit,
    onAddCustomGenre: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString().trim()
    val selectedKeys = remember(selectedGenres) {
        selectedGenres.mapTo(HashSet(selectedGenres.size)) { it.lowercase() }
    }
    val customSelected = remember(selectedGenres) {
        val presetKeys = DefaultGenrePresets.mapTo(HashSet()) { it.lowercase() }
        selectedGenres.filter { it.lowercase() !in presetKeys }
    }
    val filteredPresets = remember(query) {
        if (query.isEmpty()) {
            DefaultGenrePresets
        } else {
            DefaultGenrePresets.filter { it.contains(query, ignoreCase = true) }
        }
    }
    val canAddCustom = query.length >= 2 &&
        selectedGenres.size < 16 &&
        DefaultGenrePresets.none { it.equals(query, ignoreCase = true) } &&
        query.lowercase() !in selectedKeys

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = colors.cardElevated,
            border = BorderStroke(
                1.dp,
                if (query.isNotEmpty()) palette.accent.copy(alpha = 0.55f) else colors.outlineSubtle,
            ),
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = PeakRiffIcons.Search,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(19.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.taste_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        state = searchState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        onKeyboardAction = {
                            if (canAddCustom) {
                                onAddCustomGenre(query)
                                searchState.clearText()
                            } else if (filteredPresets.size == 1) {
                                onToggleGenre(filteredPresets.first())
                                searchState.clearText()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = PeakRiffIcons.Close,
                        contentDescription = stringResource(R.string.common_clear),
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { searchState.clearText() },
                    )
                }
            }
        }

        if (canAddCustom) {
            PeakRiffPillChip(
                label = stringResource(R.string.taste_add_custom, query),
                selected = false,
                leadingIcon = PeakRiffIcons.Add,
                onClick = {
                    onAddCustomGenre(query)
                    searchState.clearText()
                },
            )
        }

        if (customSelected.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                customSelected.forEach { genre ->
                    PeakRiffPillChip(
                        label = genre,
                        selected = true,
                        leadingIcon = PeakRiffIcons.Check,
                        onClick = { onToggleGenre(genre) },
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filteredPresets.forEach { genre ->
                val isSelected = genre.lowercase() in selectedKeys
                PeakRiffPillChip(
                    label = genre,
                    selected = isSelected,
                    leadingIcon = if (isSelected) PeakRiffIcons.Check else null,
                    onClick = { onToggleGenre(genre) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TastePickerSheet(
    initialGenres: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val smoothDismiss = rememberSmoothSheetDismiss(sheetState)
    var selected by remember(initialGenres) { mutableStateOf(initialGenres) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = colors.floatingBar,
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.taste_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.taste_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                TasteGenresPickerContent(
                    selectedGenres = selected,
                    onToggleGenre = { genre ->
                        val exists = selected.any { it.equals(genre, ignoreCase = true) }
                        selected = if (exists) {
                            selected.filterNot { it.equals(genre, ignoreCase = true) }
                        } else if (selected.size < 16) {
                            selected + genre
                        } else {
                            selected
                        }
                    },
                    onAddCustomGenre = { custom ->
                        val clean = custom.trim()
                        if (clean.length >= 2 && selected.size < 16 && selected.none { it.equals(clean, ignoreCase = true) }) {
                            selected = selected + clean
                        }
                    },
                )
            }
            val saveLabel = if (selected.isNotEmpty()) {
                "${stringResource(R.string.common_save)} (${selected.size})"
            } else {
                stringResource(R.string.common_save)
            }
            PeakRiffPillButton(
                text = saveLabel,
                onClick = { smoothDismiss { onSave(selected) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
