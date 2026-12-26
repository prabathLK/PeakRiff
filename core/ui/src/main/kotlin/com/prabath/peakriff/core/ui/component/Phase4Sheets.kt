package com.prabath.peakriff.core.ui.component

import android.media.audiofx.PresetReverb
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabath.peakriff.core.common.formatDuration
import com.prabath.peakriff.core.designsystem.component.PeakRiffBadgePill
import com.prabath.peakriff.core.designsystem.component.PeakRiffCard
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillChip
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillSlider
import com.prabath.peakriff.core.designsystem.component.horizontalFadeEdge
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.LocalPerformanceClass
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.TabularNumberStyle
import com.prabath.peakriff.core.model.AudioFxState
import com.prabath.peakriff.core.model.AudioVibePreset
import com.prabath.peakriff.core.model.EqPresets
import com.prabath.peakriff.core.model.LyricsDocument
import com.prabath.peakriff.core.model.SleepTimerState
import com.prabath.peakriff.core.model.StorageStats
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.ui.R
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsBottomSheet(
    track: Track,
    lyrics: LyricsDocument?,
    isLoading: Boolean,
    fontScale: Float,
    positionMsFlow: StateFlow<Long>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    isPlaying: Boolean = true,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.lyrics_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PeakRiffPillIconButton(
                    icon = PeakRiffIcons.TextDecrease,
                    contentDescription = stringResource(R.string.lyrics_font_smaller),
                    onClick = { onChangeFontScale((fontScale - 0.1f).coerceAtLeast(0.75f)) },
                    size = 38.dp,
                    iconSize = 18.dp,
                )
                PeakRiffPillIconButton(
                    icon = PeakRiffIcons.TextIncrease,
                    contentDescription = stringResource(R.string.lyrics_font_larger),
                    onClick = { onChangeFontScale((fontScale + 0.1f).coerceAtMost(1.6f)) },
                    size = 38.dp,
                    iconSize = 18.dp,
                )
                PeakRiffPillIconButton(
                    icon = PeakRiffIcons.Refresh,
                    contentDescription = stringResource(R.string.lyrics_refresh),
                    onClick = onRefresh,
                    size = 38.dp,
                    iconSize = 18.dp,
                )
            }

            if (lyrics != null && !lyrics.isEmpty) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (lyrics.source.isNotBlank()) {
                        PeakRiffBadgePill(text = lyrics.source)
                    }
                    if (lyrics.isCachedOffline) {
                        PeakRiffBadgePill(text = stringResource(R.string.lyrics_cached))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when {
                isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(color = palette.accent)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.lyrics_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }

                lyrics == null || lyrics.isEmpty -> {
                    EmptyStateCard(
                        icon = PeakRiffIcons.Lyrics,
                        title = stringResource(R.string.lyrics_not_found),
                        description = "${track.artist} — ${track.title}",
                        actionLabel = stringResource(R.string.lyrics_retry),
                        onAction = onRefresh,
                    )
                }

                lyrics.isSynced -> {
                    Text(
                        text = stringResource(R.string.lyrics_tap_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    SmoothSyncedLyrics(
                        lines = lyrics.syncedLines,
                        fontScale = fontScale,
                        positionMsFlow = positionMsFlow,
                        onSeekMs = { ms ->
                            haptics.tap()
                            onSeekMs(ms)
                        },
                        isPlaying = isPlaying,
                        centered = false,
                        baseFontSp = 23f,
                        fadeBackgroundColor = colors.floatingBar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 280.dp, max = 480.dp),
                    )
                }

                else -> {
                    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .verticalFadeEdge(
                                fadeBackgroundColor = colors.floatingBar,
                                isLowPerf = isLowPerf,
                                edgeFraction = 0.14f,
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 24.dp),
                    ) {
                        Text(
                            text = lyrics.plainText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = (18f * fontScale).sp,
                                lineHeight = (28f * fontScale).sp,
                            ),
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudioFxBottomSheet(
    fx: AudioFxState,
    onDismiss: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSelectVibe: (AudioVibePreset) -> Unit,
    onSelectEqPreset: (String) -> Unit,
    onSetBandDb: (Int, Float) -> Unit,
    onSetBassBoost: (Float) -> Unit,
    onSetReverbPreset: (Int) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.fx_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                PeakRiffPillButton(
                    text = stringResource(R.string.common_reset),
                    icon = PeakRiffIcons.Restart,
                    onClick = onReset,
                    containerColor = colors.cardElevated,
                    contentColor = colors.textPrimary,
                    borderColor = colors.outline,
                )
            }

            PeakRiffCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.fx_enable),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = fx.enabled,
                        onCheckedChange = onSetEnabled,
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

            Column {
                Text(
                    text = stringResource(R.string.fx_vibes),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AudioVibePreset.entries.forEach { vibe ->
                        PeakRiffPillChip(
                            label = stringResource(vibeLabelRes(vibe)),
                            selected = fx.vibe == vibe,
                            onClick = { onSelectVibe(vibe) },
                        )
                    }
                }
            }

            PeakRiffCard(modifier = Modifier.fillMaxWidth()) {
                val speedLabel = stringResource(R.string.fx_speed)
                LabeledFxSlider(
                    label = speedLabel,
                    valueText = "%.2fx".format(fx.speed),
                    fraction = ((fx.speed - 0.5f) / 1.5f).coerceIn(0f, 1f),
                    onFraction = { f ->
                        val stepped = (0.5f + f * 1.5f)
                        onSetSpeed((stepped * 20f).roundToInt() / 20f)
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                val pitchLabel = stringResource(R.string.fx_pitch)
                LabeledFxSlider(
                    label = pitchLabel,
                    valueText = "%.2fx".format(fx.pitch),
                    fraction = ((fx.pitch - 0.5f) / 1.0f).coerceIn(0f, 1f),
                    onFraction = { f ->
                        val stepped = (0.5f + f * 1.0f)
                        onSetPitch((stepped * 20f).roundToInt() / 20f)
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                val bassLabel = stringResource(R.string.fx_bass)
                LabeledFxSlider(
                    label = bassLabel,
                    valueText = "${(fx.bassBoost * 100f).roundToInt()}%",
                    fraction = fx.bassBoost.coerceIn(0f, 1f),
                    onFraction = onSetBassBoost,
                )
            }

            Column {
                Text(
                    text = stringResource(R.string.fx_reverb),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                val reverbOptions = listOf(
                    0 to R.string.fx_reverb_off,
                    PresetReverb.PRESET_SMALLROOM.toInt() to R.string.fx_reverb_room,
                    PresetReverb.PRESET_MEDIUMHALL.toInt() to R.string.fx_reverb_hall,
                    PresetReverb.PRESET_LARGEHALL.toInt() to R.string.fx_reverb_large,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    reverbOptions.forEach { (preset, labelRes) ->
                        PeakRiffPillChip(
                            label = stringResource(labelRes),
                            selected = fx.reverbPreset == preset,
                            onClick = { onSetReverbPreset(preset) },
                        )
                    }
                }
            }

            Column {
                Text(
                    text = stringResource(R.string.fx_eq_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                val eqPresetsScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadeEdge(eqPresetsScroll, edgeWidth = 26.dp)
                        .horizontalScroll(eqPresetsScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EqPresets.all.forEach { preset ->
                        PeakRiffPillChip(
                            label = stringResource(eqPresetLabelRes(preset.id)),
                            selected = fx.activePresetId == preset.id,
                            onClick = { onSelectEqPreset(preset.id) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                PeakRiffCard(modifier = Modifier.fillMaxWidth()) {
                    EqPresets.bandLabels.forEachIndexed { index, hzLabel ->
                        val db = fx.eqBandsDb.getOrElse(index) { 0f }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = hzLabel,
                                style = TabularNumberStyle,
                                color = colors.textSecondary,
                                modifier = Modifier.width(34.dp),
                            )
                            PeakRiffPillSlider(
                                value = ((db + 10f) / 20f).coerceIn(0f, 1f),
                                onValueChange = { f -> onSetBandDb(index, (f * 20f) - 10f) },
                                onValueChangeFinished = { f -> onSetBandDb(index, ((f * 20f) - 10f).roundToInt().toFloat()) },
                                contentDescription = "$hzLabel Hz",
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "%+.0f".format(db),
                                style = TabularNumberStyle,
                                color = if (db == 0f) colors.textMuted else palette.accent,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(30.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledFxSlider(
    label: String,
    valueText: String,
    fraction: Float,
    onFraction: (Float) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(text = valueText, style = TabularNumberStyle, color = palette.accent)
        }
        PeakRiffPillSlider(
            value = fraction,
            onValueChange = onFraction,
            onValueChangeFinished = onFraction,
            contentDescription = label,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerBottomSheet(
    state: SleepTimerState,
    onDismiss: () -> Unit,
    onStartMinutes: (Int) -> Unit,
    onStartEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val smoothDismiss = rememberSmoothSheetDismiss(sheetState)

    val initialMinutes = remember {
        if (state.isActive && !state.stopAtEndOfTrack && state.remainingMs > 0L) {
            ((state.remainingMs + 59_999L) / 60_000L).toInt().coerceIn(1, 779)
        } else {
            30
        }
    }
    var showCustom by remember { mutableStateOf(false) }
    var customHours by remember { mutableIntStateOf(initialMinutes / 60) }
    var customMinutes by remember { mutableIntStateOf(initialMinutes % 60) }
    val totalCustomMinutes = customHours * 60 + customMinutes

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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.sleep_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.sleep_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 4.dp),
            )

            if (state.isActive) {
                Spacer(modifier = Modifier.height(14.dp))
                PeakRiffCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = palette.pillTint,
                    borderColor = palette.accent.copy(alpha = 0.5f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (state.stopAtEndOfTrack) {
                                stringResource(R.string.sleep_active_eot)
                            } else {
                                stringResource(R.string.sleep_active_remaining, formatDuration(state.remainingMs))
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        PeakRiffPillButton(
                            text = stringResource(R.string.common_cancel),
                            onClick = {
                                onCancel()
                                smoothDismiss(onDismiss)
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                listOf(5, 10, 15, 30, 45, 60, 90).forEach { minutes ->
                    val label = when {
                        minutes == 60 -> stringResource(R.string.sleep_hours_only, 1)
                        minutes > 60 -> stringResource(R.string.sleep_hours_minutes, minutes / 60, minutes % 60)
                        else -> stringResource(R.string.sleep_minutes, minutes)
                    }
                    PeakRiffPillChip(
                        label = label,
                        selected = false,
                        onClick = {
                            onStartMinutes(minutes)
                            smoothDismiss(onDismiss)
                        },
                    )
                }
                PeakRiffPillChip(
                    label = stringResource(R.string.sleep_custom),
                    selected = showCustom,
                    leadingIcon = PeakRiffIcons.Tune,
                    onClick = { showCustom = !showCustom },
                )
            }

            AnimatedVisibility(
                visible = showCustom,
                enter = expandVertically(
                    animationSpec = tween(280, easing = PeakRiffMotion.PageSlideEasing),
                ) + fadeIn(tween(220)),
                exit = shrinkVertically(
                    animationSpec = tween(240, easing = PeakRiffMotion.PageSlideEasing),
                ) + fadeOut(tween(160)),
            ) {
                val durationLabel = when {
                    customHours > 0 && customMinutes > 0 ->
                        stringResource(R.string.sleep_hours_minutes, customHours, customMinutes)
                    customHours > 0 ->
                        stringResource(R.string.sleep_hours_only, customHours)
                    else ->
                        stringResource(R.string.sleep_minutes, customMinutes)
                }
                val stopsAtText = remember(totalCustomMinutes, is24Hour) {
                    if (totalCustomMinutes <= 0) {
                        null
                    } else {
                        val formatter = DateTimeFormatter.ofPattern(
                            if (is24Hour) "HH:mm" else "h:mm a",
                            Locale.getDefault(),
                        )
                        LocalTime.now().plusMinutes(totalCustomMinutes.toLong()).format(formatter)
                    }
                }
                val wheelScrollBlocker = remember {
                    object : NestedScrollConnection {
                        override fun onPostScroll(
                            consumed: Offset,
                            available: Offset,
                            source: NestedScrollSource,
                        ): Offset = Offset(0f, available.y)

                        override suspend fun onPostFling(
                            consumed: Velocity,
                            available: Velocity,
                        ): Velocity = Velocity(0f, available.y)
                    }
                }

                Column(modifier = Modifier.padding(top = 14.dp)) {
                    PeakRiffCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = if (colors.isDark) {
                            colors.cardPrimary
                        } else {
                            palette.pillTint.copy(alpha = 0.25f)
                        },
                        borderColor = palette.accent.copy(alpha = 0.34f),
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.sleep_custom_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                            )
                            if (stopsAtText != null) {
                                PeakRiffBadgePill(
                                    text = stringResource(R.string.sleep_stops_at, stopsAtText),
                                    containerColor = palette.pillTint,
                                    contentColor = palette.accent,
                                    borderColor = palette.accent.copy(alpha = 0.35f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .nestedScroll(wheelScrollBlocker),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SleepClockWheel(
                                initialValue = customHours,
                                range = 0..12,
                                label = stringResource(R.string.sleep_hours_label),
                                onValueChange = { customHours = it },
                            )
                            Text(
                                text = ":",
                                style = TabularNumberStyle.copy(
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 22.dp),
                            )
                            SleepClockWheel(
                                initialValue = customMinutes,
                                range = 0..59,
                                label = stringResource(R.string.sleep_minutes_label),
                                onValueChange = { customMinutes = it },
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        PeakRiffPillButton(
                            text = if (totalCustomMinutes > 0) {
                                stringResource(R.string.sleep_start_custom, durationLabel)
                            } else {
                                stringResource(R.string.sleep_select_duration)
                            },
                            icon = PeakRiffIcons.SleepTimer,
                            enabled = totalCustomMinutes > 0,
                            onClick = {
                                if (totalCustomMinutes > 0) {
                                    onStartMinutes(totalCustomMinutes)
                                    smoothDismiss(onDismiss)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            PeakRiffPillButton(
                text = stringResource(R.string.sleep_end_of_track),
                icon = PeakRiffIcons.SleepTimer,
                onClick = {
                    onStartEndOfTrack()
                    smoothDismiss(onDismiss)
                },
                containerColor = colors.cardElevated,
                contentColor = colors.textPrimary,
                borderColor = colors.outline,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SleepClockWheel(
    initialValue: Int,
    range: IntRange,
    label: String,
    onValueChange: (Int) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val scope = rememberCoroutineScope()
    val values = remember(range) { range.toList() }
    val startIdx = remember(values, initialValue) {
        values.indexOf(initialValue).coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIdx)
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    val latestOnChange by rememberUpdatedState(onValueChange)

    val centeredIndex by remember(listState, values.size) {
        derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) {
                listState.firstVisibleItemIndex.coerceIn(0, (values.size - 1).coerceAtLeast(0))
            } else {
                val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
                visible.minBy { abs((it.offset + it.size / 2) - center) }.index
            }
        }
    }

    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(centeredIndex) {
        val next = values.getOrNull(centeredIndex) ?: return@LaunchedEffect
        if (initialized) {
            haptics.tap()
        } else {
            initialized = true
        }
        latestOnChange(next)
    }

    val itemHeight = 46.dp
    val wheelHeight = itemHeight * 3

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(88.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.sleep_increase),
                ) {
                    val nextIdx = (centeredIndex + 1) % values.size
                    scope.launch { listState.animateScrollToItem(nextIdx) }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = PeakRiffIcons.ChevronDown,
                contentDescription = stringResource(R.string.sleep_increase),
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = 180f },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(wheelHeight),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accent.copy(alpha = if (colors.isDark) 0.16f else 0.11f))
                    .border(
                        width = 1.dp,
                        color = palette.accent.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(14.dp),
                    ),
            )

            LazyColumn(
                state = listState,
                flingBehavior = fling,
                contentPadding = PaddingValues(vertical = itemHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(wheelHeight)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val edgePx = size.height * 0.30f
                        val topMask = Brush.verticalGradient(
                            0f to Color.Black,
                            1f to Color.Transparent,
                            startY = 0f,
                            endY = edgePx,
                        )
                        val bottomMask = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black,
                            startY = size.height - edgePx,
                            endY = size.height,
                        )
                        val edgeSize = Size(size.width, edgePx)
                        onDrawWithContent {
                            drawContent()
                            drawRect(topMask, Offset.Zero, edgeSize, blendMode = BlendMode.DstOut)
                            drawRect(bottomMask, Offset(0f, size.height - edgePx), edgeSize, blendMode = BlendMode.DstOut)
                        }
                    },
            ) {
                itemsIndexed(
                    items = values,
                    key = { _, v -> v },
                ) { idx, num ->
                    val selected = idx == centeredIndex
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                            ) {
                                if (!selected) {
                                    scope.launch { listState.animateScrollToItem(idx) }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "%02d".format(num),
                            style = TabularNumberStyle.copy(
                                fontSize = if (selected) 30.sp else 21.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.sleep_decrease),
                ) {
                    val prevIdx = (centeredIndex - 1 + values.size) % values.size
                    scope.launch { listState.animateScrollToItem(prevIdx) }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = PeakRiffIcons.ChevronDown,
                contentDescription = stringResource(R.string.sleep_decrease),
                tint = colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.textMuted,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StorageManagerSheet(
    stats: StorageStats,
    maxImageCacheMb: Int,
    maxAudioCacheMb: Int,
    onDismiss: () -> Unit,
    onSetMaxImageMb: (Int) -> Unit,
    onSetMaxAudioMb: (Int) -> Unit,
    onClearImageCache: () -> Unit,
    onDeleteAllDownloads: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val imageMb = stats.imageCacheBytes / (1024f * 1024f)
    val audioMb = stats.audioCacheBytes / (1024f * 1024f)
    val downloadsMb = stats.downloadsBytes / (1024f * 1024f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.storage_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )

            PeakRiffCard(modifier = Modifier.fillMaxWidth()) {
                StorageStatRow(
                    label = stringResource(R.string.storage_image_cache),
                    value = stringResource(R.string.storage_mb, imageMb),
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.outlineSubtle)
                StorageStatRow(
                    label = stringResource(R.string.storage_audio_cache),
                    value = stringResource(R.string.storage_mb, audioMb),
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.outlineSubtle)
                StorageStatRow(
                    label = stringResource(R.string.storage_downloads, stats.downloadCount),
                    value = stringResource(R.string.storage_mb, downloadsMb),
                )
            }

            Column {
                Text(
                    text = stringResource(R.string.storage_max_image),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(10, 16, 32, 64).forEach { mb ->
                        PeakRiffPillChip(
                            label = stringResource(R.string.storage_limit_mb, mb),
                            selected = maxImageCacheMb == mb,
                            onClick = { onSetMaxImageMb(mb) },
                        )
                    }
                }
            }

            Column {
                Text(
                    text = stringResource(R.string.storage_max_audio),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(16, 32, 64, 128).forEach { mb ->
                        val label = if (mb >= 1024) {
                            stringResource(R.string.storage_limit_gb, mb / 1024)
                        } else {
                            stringResource(R.string.storage_limit_mb, mb)
                        }
                        PeakRiffPillChip(
                            label = label,
                            selected = maxAudioCacheMb == mb,
                            onClick = { onSetMaxAudioMb(mb) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PeakRiffPillButton(
                    text = stringResource(R.string.storage_clear_images),
                    icon = PeakRiffIcons.Cleaning,
                    onClick = onClearImageCache,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (stats.downloadCount > 0 || stats.downloadsBytes > 0L) {
                    PeakRiffPillButton(
                        text = stringResource(R.string.storage_clear_downloads),
                        icon = PeakRiffIcons.Delete,
                        onClick = onDeleteAllDownloads,
                        containerColor = colors.cardElevated,
                        contentColor = MaterialTheme.colorScheme.error,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageStatRow(label: String, value: String) {
    val colors = PeakRiffTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
        Text(text = value, style = TabularNumberStyle, color = colors.textPrimary)
    }
}

@StringRes
private fun vibeLabelRes(vibe: AudioVibePreset): Int = when (vibe) {
    AudioVibePreset.NORMAL -> R.string.fx_vibe_normal
    AudioVibePreset.SLOWED_REVERB -> R.string.fx_vibe_slowed
    AudioVibePreset.NIGHTCORE -> R.string.fx_vibe_nightcore
    AudioVibePreset.VOCAL -> R.string.fx_vibe_vocal
}

@StringRes
private fun eqPresetLabelRes(id: String): Int = when (id) {
    "bass" -> R.string.fx_preset_bass
    "vocal" -> R.string.fx_preset_vocal
    "acoustic" -> R.string.fx_preset_acoustic
    "pop" -> R.string.fx_preset_pop
    "electronic" -> R.string.fx_preset_electronic
    "rock" -> R.string.fx_preset_rock
    "night" -> R.string.fx_preset_night
    else -> R.string.fx_preset_flat
}
