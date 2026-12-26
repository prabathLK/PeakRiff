package com.prabath.peakriff.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.AudioVibePreset
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.model.EqPresets
import com.prabath.peakriff.core.model.LyricLine
import com.prabath.peakriff.core.model.LyricWord
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.RepeatMode
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.LanPairingServer
import com.prabath.peakriff.core.stream.LrcParser
import com.prabath.peakriff.desktop.audio.estimateAudioBytes
import com.prabath.peakriff.desktop.audio.formatByteProgress
import com.prabath.peakriff.desktop.audio.formatBytes
import com.prabath.peakriff.desktop.audio.formatDuration
import com.prabath.peakriff.desktop.data.AppErrorReport
import com.prabath.peakriff.desktop.data.DesktopPlatform
import com.prabath.peakriff.desktop.data.DesktopSessionStore
import com.prabath.peakriff.desktop.theme.PeakRiffAccountAvatar
import com.prabath.peakriff.desktop.theme.PeakRiffAmbientBackdrop
import com.prabath.peakriff.desktop.theme.PeakRiffBadgePill
import com.prabath.peakriff.desktop.theme.PeakRiffCard
import com.prabath.peakriff.desktop.theme.PeakRiffIcons
import com.prabath.peakriff.desktop.theme.PeakRiffLogoMark
import com.prabath.peakriff.desktop.theme.PeakRiffMotion
import com.prabath.peakriff.desktop.theme.PeakRiffNowPlayingBackdrop
import com.prabath.peakriff.desktop.theme.PeakRiffPillButton
import com.prabath.peakriff.desktop.theme.PeakRiffPillChip
import com.prabath.peakriff.desktop.theme.PeakRiffPillIconButton
import com.prabath.peakriff.desktop.theme.PeakRiffPillSlider
import com.prabath.peakriff.desktop.theme.PeakRiffPulseBars
import com.prabath.peakriff.desktop.theme.PeakRiffShapes
import com.prabath.peakriff.desktop.theme.PeakRiffTheme
import com.prabath.peakriff.desktop.theme.TabularNumberStyle
import com.prabath.peakriff.desktop.theme.TrackArtwork
import com.prabath.peakriff.desktop.theme.TrackRow
import com.prabath.peakriff.desktop.theme.horizontalFadeEdge
import com.prabath.peakriff.desktop.theme.verticalFadeEdge
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

// ---- Kinetic Word-Glow Synced Lyrics (matches Mobile word sweep, glow, depth blur & elastic wave) ----

private val DesktopLyricsScrollEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
private fun rememberDesktopSmoothPosition(
    positionMsFlow: StateFlow<Long>,
    isPlaying: Boolean,
): MutableLongState {
    val smoothPosMs = remember(positionMsFlow) { mutableLongStateOf(positionMsFlow.value) }
    val playingState = rememberUpdatedState(isPlaying)
    val anchorPosMs = remember(positionMsFlow) { mutableLongStateOf(positionMsFlow.value) }
    val anchorNanos = remember(positionMsFlow) { mutableLongStateOf(System.nanoTime()) }

    LaunchedEffect(positionMsFlow) {
        positionMsFlow.collect { rawPosMs ->
            val now = System.nanoTime()
            val cur = smoothPosMs.longValue
            val delta = rawPosMs - cur
            if (!playingState.value || delta < -180L || delta > 450L) {
                smoothPosMs.longValue = rawPosMs
                anchorPosMs.longValue = rawPosMs
                anchorNanos.longValue = now
            } else {
                // Softly pull anchor toward hardware audio clock without ever stalling or stepping backwards
                val blended = (cur + (delta * 0.45)).toLong().coerceAtLeast(cur)
                anchorPosMs.longValue = blended
                anchorNanos.longValue = now
            }
        }
    }

    LaunchedEffect(positionMsFlow, isPlaying) {
        val current = positionMsFlow.value
        smoothPosMs.longValue = current
        anchorPosMs.longValue = current
        anchorNanos.longValue = System.nanoTime()
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            withFrameNanos {
                // Always use System.nanoTime() (same monotonic clock domain as anchorNanos across Windows/macOS/Linux!)
                val now = System.nanoTime()
                val elapsedMs = ((now - anchorNanos.longValue) / 1_000_000L).coerceIn(0L, 450L)
                val projected = anchorPosMs.longValue + elapsedMs
                if (projected > smoothPosMs.longValue) {
                    smoothPosMs.longValue = projected
                }
            }
        }
    }
    return smoothPosMs
}

@Composable
fun DesktopSmoothSyncedLyrics(
    lines: List<LyricLine>,
    fontScale: Float,
    positionMsFlow: StateFlow<Long>,
    onSeekMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    centered: Boolean = false,
    baseFontSp: Float = 23f,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val smoothPosState = rememberDesktopSmoothPosition(positionMsFlow, isPlaying)
    val activeIndex by remember(lines, smoothPosState) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, smoothPosState.longValue) }
    }
    val initialIndex = remember(lines) { LrcParser.findActiveLineIndex(lines, positionMsFlow.value).coerceAtLeast(0) }
    val listState = remember(lines) { LazyListState(firstVisibleItemIndex = initialIndex) }

    var previousActiveIndex by remember(lines) { mutableIntStateOf(initialIndex) }
    var cascadeGeneration by remember(lines) { mutableIntStateOf(0) }
    LaunchedEffect(activeIndex) {
        if (activeIndex == previousActiveIndex + 1 && activeIndex >= 0) {
            cascadeGeneration++
        }
        previousActiveIndex = activeIndex
    }

    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    var isProgrammaticScroll by remember(lines) { mutableStateOf(false) }
    var userTouched by remember(lines) { mutableStateOf(false) }
    var autoScrollPaused by remember(lines) { mutableStateOf(false) }
    LaunchedEffect(isUserDragging, listState.isScrollInProgress, lines) {
        if (isUserDragging || (listState.isScrollInProgress && !isProgrammaticScroll)) {
            userTouched = true
            autoScrollPaused = true
        } else if (userTouched && !listState.isScrollInProgress) {
            delay(2_600L)
            userTouched = false
            autoScrollPaused = false
        }
    }

    val litColor = remember(colors.isDark, colors.textPrimary) {
        if (colors.isDark) Color.White else colors.textPrimary
    }
    val dimActiveColor = remember(colors.isDark, colors.textPrimary) {
        if (colors.isDark) Color.White.copy(alpha = 0.36f) else colors.textPrimary.copy(alpha = 0.28f)
    }
    val inactiveColor = remember(colors.isDark, colors.textPrimary) {
        if (colors.isDark) Color.White else colors.textPrimary
    }
    val glowColor = remember(colors.isDark, palette.accent) {
        if (colors.isDark) Color.White else palette.accent
    }
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start
    val origin = remember(centered) { TransformOrigin(if (centered) 0.5f else 0f, 0.5f) }

    BoxWithConstraints(modifier = modifier) {
        val viewportHeight = maxHeight
        val topPad = (viewportHeight * 0.24f).coerceAtLeast(36.dp)
        val bottomPad = (viewportHeight * 0.62f).coerceAtLeast(120.dp)
        var hasSnapped by remember(lines) { mutableStateOf(false) }

        LaunchedEffect(lines, activeIndex, autoScrollPaused, viewportHeight) {
            if (activeIndex < 0) {
                hasSnapped = true
                return@LaunchedEffect
            }
            if (activeIndex !in lines.indices || autoScrollPaused) return@LaunchedEffect
            var info = listState.layoutInfo
            if (info.viewportSize.height <= 0) {
                snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
                info = listState.layoutInfo
            }
            val viewportH = info.viewportSize.height
            val focalTopOffset = info.viewportStartOffset + (viewportH * 0.24f).toInt()
            val targetItem = info.visibleItemsInfo.firstOrNull { it.index == activeIndex }
            val dist = abs(activeIndex - listState.firstVisibleItemIndex)
            isProgrammaticScroll = true
            try {
                if (!hasSnapped || (targetItem == null && dist > 8)) {
                    listState.scrollToItem(activeIndex, -(viewportH * 0.24f).toInt())
                    withFrameNanos { }
                    val refreshed = listState.layoutInfo
                    val measured = refreshed.visibleItemsInfo.firstOrNull { it.index == activeIndex }
                    if (measured != null) {
                        val targetY = refreshed.viewportStartOffset + (refreshed.viewportSize.height * 0.24f).toInt()
                        val delta = (measured.offset - targetY).toFloat()
                        if (abs(delta) > 1f) listState.scrollBy(delta)
                    }
                    hasSnapped = true
                    return@LaunchedEffect
                }
                if (targetItem != null) {
                    val delta = (targetItem.offset - focalTopOffset).toFloat()
                    if (abs(delta) > 3f) {
                        listState.animateScrollBy(delta, tween(420, easing = DesktopLyricsScrollEasing))
                    }
                } else {
                    listState.animateScrollToItem(activeIndex, -(viewportH * 0.24f).toInt())
                    val refreshed = listState.layoutInfo
                    val measured = refreshed.visibleItemsInfo.firstOrNull { it.index == activeIndex }
                    if (measured != null) {
                        val targetY = refreshed.viewportStartOffset + (refreshed.viewportSize.height * 0.24f).toInt()
                        val delta = (measured.offset - targetY).toFloat()
                        if (abs(delta) > 3f) listState.animateScrollBy(delta, tween(220, easing = DesktopLyricsScrollEasing))
                    }
                }
            } finally {
                isProgrammaticScroll = false
            }
        }

        val showIntroDots = activeIndex < 0 && lines.isNotEmpty()
        val itemIndexOffset = if (showIntroDots) 1 else 0

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPad, bottom = bottomPad, start = 10.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            if (showIntroDots) {
                item(key = "desk_intro_dots", contentType = "intro_dots") {
                    AnimatedVisibility(visible = showIntroDots, enter = fadeIn(tween(260)), exit = fadeOut(tween(200))) {
                        DesktopInstrumentalDots(color = litColor, centered = centered, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

            itemsIndexed(
                items = lines,
                key = { idx, line -> "${line.timeMs}_$idx" },
                contentType = { _, _ -> "lyric_line" },
            ) { idx, line ->
                val isActive = idx == activeIndex
                val isPast = activeIndex >= 0 && idx < activeIndex
                val distance = if (activeIndex < 0) (idx + 1).coerceAtMost(5) else abs(idx - activeIndex).coerceAtMost(5)
                val resolvedWords = remember(lines, idx) { LrcParser.resolveWordsForLine(lines, idx) }

                DesktopKineticLyricLine(
                    text = line.text,
                    words = resolvedWords,
                    listState = listState,
                    listItemIndex = idx + itemIndexOffset,
                    isActive = isActive,
                    isPast = isPast,
                    distance = distance,
                    cascadeGeneration = cascadeGeneration,
                    revealAll = autoScrollPaused,
                    fontSizeSp = baseFontSp * fontScale,
                    litColor = litColor,
                    dimActiveColor = dimActiveColor,
                    inactiveColor = inactiveColor,
                    glowColor = glowColor,
                    centered = centered,
                    textAlign = textAlign,
                    transformOrigin = origin,
                    positionProvider = { smoothPosState.longValue },
                    onClick = {
                        userTouched = false
                        autoScrollPaused = false
                        onSeekMs(line.timeMs)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopKineticLyricLine(
    text: String,
    words: List<LyricWord>,
    listState: LazyListState,
    listItemIndex: Int,
    isActive: Boolean,
    isPast: Boolean,
    distance: Int,
    cascadeGeneration: Int,
    revealAll: Boolean,
    fontSizeSp: Float,
    litColor: Color,
    dimActiveColor: Color,
    inactiveColor: Color,
    glowColor: Color,
    centered: Boolean,
    textAlign: TextAlign,
    transformOrigin: TransformOrigin,
    positionProvider: () -> Long,
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    val waveOffsetPx = remember { Animatable(0f) }
    val baseWaveLagPx = with(density) { (distance.coerceIn(1, 3) * 2.5f).dp.toPx() }
    LaunchedEffect(cascadeGeneration) {
        if (cascadeGeneration <= 0) return@LaunchedEffect
        // Never snap the active line backwards; only apply a gentle trailing wave on upcoming lines below
        if (!isPast && !isActive && distance in 1..3) {
            waveOffsetPx.snapTo(baseWaveLagPx)
            delay(distance * 24L)
            waveOffsetPx.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 260f))
        }
    }

    // Crisp blur-free opacity & subtle scale hierarchy (zero Modifier.blur GPU overhead)
    val targetAlpha = when {
        isActive -> 1.0f
        hovered -> 0.88f
        revealAll -> if (isPast) 0.62f else 0.78f
        isPast -> if (distance == 1) 0.24f else 0.10f
        else -> when (distance) {
            1 -> 0.54f
            2 -> 0.40f
            3 -> 0.28f
            4 -> 0.19f
            else -> 0.12f
        }
    }
    val targetScale = when {
        isActive -> 1.0f
        hovered -> 0.99f
        isPast -> 0.96f
        distance == 1 -> 0.975f
        distance == 2 -> 0.96f
        distance == 3 -> 0.945f
        else -> 0.935f
    }

    val scaleState = animateFloatAsState(targetScale, spring(dampingRatio = 0.84f, stiffness = 280f), label = "dls")
    val alphaState = animateFloatAsState(targetAlpha, tween(380, easing = DesktopLyricsScrollEasing), label = "dla")

    val lineHeightSp = fontSizeSp * 1.24f
    val rowModifier = Modifier
        .fillMaxWidth()
        .pointerHoverIcon(PointerIcon.Hand)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
            translationY = waveOffsetPx.value
            this.transformOrigin = transformOrigin

            var edgeAlpha = 1f
            val info = listState.layoutInfo
            val vh = info.viewportSize.height
            if (vh > 0) {
                val item = info.visibleItemsInfo.firstOrNull { it.index == listItemIndex }
                if (item != null) {
                    val centerY = (item.offset - info.viewportStartOffset) + item.size * 0.5f
                    val topZone = vh * 0.16f
                    val botStart = vh * 0.78f
                    val topFade = if (centerY < topZone) (centerY / topZone).coerceIn(0f, 1f) else 1f
                    val botFade = if (centerY > botStart) ((vh - centerY) / (vh - botStart)).coerceIn(0f, 1f) else 1f
                    edgeAlpha = minOf(topFade, botFade)
                }
            }
            alpha = (alphaState.value * edgeAlpha).coerceIn(0f, 1f)
        }
        .padding(horizontal = 8.dp, vertical = 4.dp)

    if (isActive && words.isNotEmpty()) {
        val wordGap = (fontSizeSp * 0.27f).dp
        val rowGap = (fontSizeSp * 0.14f).dp
        val liftMaxPx = with(density) { 2.4.dp.toPx() }
        val titleLarge = MaterialTheme.typography.titleLarge
        val dimStyle = remember(titleLarge, fontSizeSp, lineHeightSp, dimActiveColor) {
            titleLarge.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.02).em,
                color = dimActiveColor,
            )
        }
        val litStyle = remember(titleLarge, fontSizeSp, lineHeightSp, litColor, glowColor) {
            titleLarge.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.02).em,
                color = litColor,
                shadow = Shadow(color = glowColor.copy(alpha = 0.44f), offset = Offset.Zero, blurRadius = 15f),
            )
        }
        FlowRow(
            modifier = rowModifier,
            horizontalArrangement = if (centered) Arrangement.spacedBy(wordGap, Alignment.CenterHorizontally) else Arrangement.spacedBy(wordGap, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(rowGap),
        ) {
            words.forEach { word ->
                DesktopKineticSungWord(
                    word = word,
                    dimStyle = dimStyle,
                    litStyle = litStyle,
                    liftMaxPx = liftMaxPx,
                    positionProvider = positionProvider,
                )
            }
        }
    } else {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.02).em,
            ),
            color = inactiveColor,
            textAlign = textAlign,
            modifier = rowModifier,
        )
    }
}

@Composable
private fun DesktopKineticSungWord(
    word: LyricWord,
    dimStyle: TextStyle,
    litStyle: TextStyle,
    liftMaxPx: Float,
    positionProvider: () -> Long,
) {
    val duration = remember(word.startMs, word.endMs) {
        (word.endMs - word.startMs).coerceAtLeast(90L).toFloat()
    }
    val layerPaint = remember { Paint() }
    val maskColors = remember { listOf(Color.Black, Color.Transparent) }

    Box(
        modifier = Modifier.graphicsLayer {
            val p = ((positionProvider() - word.startMs) / duration).coerceIn(0f, 1f)
            val peak = if (p in 0.001f..0.999f) sin(p * PI).toFloat() else 0f
            translationY = -liftMaxPx * (p * 0.42f + peak * 0.58f)
            val s = 1f + peak * 0.022f
            scaleX = s
            scaleY = s
        },
    ) {
        Text(text = word.text, style = dimStyle)
        Text(
            text = word.text,
            style = litStyle,
            modifier = Modifier.drawWithContent {
                val p = ((positionProvider() - word.startMs) / duration).coerceIn(0f, 1f)
                if (p <= 0.002f) return@drawWithContent
                if (p >= 0.998f) {
                    drawContent()
                    return@drawWithContent
                }
                val glowPad = 18f
                val totalW = size.width + glowPad * 2f
                val featherPx = (size.width * 0.34f).coerceAtLeast(18f)
                val headX = -glowPad + p * (totalW + featherPx)
                val trailX = headX - featherPx
                val bounds = Rect(-glowPad, -glowPad, size.width + glowPad, size.height + glowPad)
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(bounds, layerPaint)
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = maskColors,
                            startX = trailX,
                            endX = headX,
                        ),
                        topLeft = Offset(-glowPad, -glowPad),
                        size = Size(totalW, size.height + glowPad * 2f),
                        blendMode = BlendMode.DstIn,
                    )
                    canvas.restore()
                }
            },
        )
    }
}

@Composable
private fun DesktopInstrumentalDots(
    color: Color,
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "d_lyric_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1_500), AnimRepeatMode.Restart),
        label = "d_dot_phase",
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (centered) Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(8.dp, Alignment.Start),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            val dist = abs(phase - i).coerceAtMost(abs(phase - (i + 3)))
            val emphasis = 1f - dist.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .graphicsLayer {
                        val s = 0.82f + emphasis * 0.30f
                        scaleX = s
                        scaleY = s
                        alpha = 0.28f + emphasis * 0.64f
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

// ---- Full-Screen Now Playing Overlay (Widescreen Split: Artwork/Controls + Live Lyrics/Queue) ----

@Composable
fun DesktopNowPlayingOverlay(
    state: DesktopAppState,
    expandProgress: () -> Float,
    isExpanded: Boolean = true,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val playback by state.playback.collectAsState()
    val track = playback.currentTrack ?: return
    val streamInfo by state.activeStreamInfo.collectAsState()
    val lyrics by state.lyricsDocument.collectAsState()
    val isLoadingLyrics by state.isLoadingLyrics.collectAsState()
    val prefs by state.preferences.collectAsState()
    val sleep by state.sleepTimer.collectAsState()
    val fx by state.audioFx.collectAsState()
    val downloads by state.downloads.collectAsState()
    val volume by state.volume.collectAsState()
    val isMuted by state.isMuted.collectAsState()

    // Lyrics side panel stays ON by default; persisted on appState so toggling fullscreen keeps user's choice.
    val showSidePanel by state.nowPlayingShowSidePanel.collectAsState()
    val rightPanelTab by state.nowPlayingRightTab.collectAsState() // 0 = Lyrics, 1 = Up Next
    LaunchedEffect(track.id, rightPanelTab, showSidePanel) {
        if (showSidePanel && rightPanelTab == 0) state.loadLyricsForCurrent(false)
    }

    val backdropClick = remember { MutableInteractionSource() }
    val playCorner by animateDpAsState(if (playback.isPlaying) 18.dp else 36.dp, PeakRiffMotion.bouncySpring(), label = "np_pc")
    val playBrush = remember(palette.accent, palette.secondaryAccent) { Brush.linearGradient(listOf(palette.accent, palette.secondaryAccent)) }
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playHovered by playInteraction.collectIsHoveredAsState()
    val playScale = animateFloatAsState(
        targetValue = when {
            playPressed -> 0.91f
            playHovered -> 1.05f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.bouncySpring(),
        label = "np_ps",
    )
    val matchedInfo = streamInfo?.takeIf { it.trackId == track.id }
    val dlStatus = downloads[track.id]?.status
    val isDownloaded = track.source == TrackSource.OFFLINE_DOWNLOAD || dlStatus == DownloadStatus.COMPLETED

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = expandProgress().coerceIn(0f, 1f)
                val h = size.height.coerceAtLeast(1f)
                translationY = (1f - p) * h
                val s = 0.96f + p * 0.04f
                scaleX = s
                scaleY = s
                alpha = (p * 4.5f).coerceIn(0f, 1f)
            }
            // Only intercept background clicks while actively expanded so collapsing NEVER eats clicks!
            .then(
                if (isExpanded) {
                    Modifier.clickable(interactionSource = backdropClick, indication = null, onClick = {})
                } else {
                    Modifier
                },
            ),
    ) {
        PeakRiffNowPlayingBackdrop(modifier = Modifier.fillMaxSize())

        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 14.dp)) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                PeakRiffPillIconButton(
                    icon = PeakRiffIcons.ChevronDown,
                    contentDescription = "Collapse",
                    onClick = state::collapsePlayer,
                    size = 38.dp,
                    containerColor = colors.cardElevated.copy(alpha = 0.80f),
                )
                matchedInfo?.compactBadge?.let { badge ->
                    PeakRiffBadgePill(
                        text = badge,
                        leadingIcon = PeakRiffIcons.GraphicEq,
                        containerColor = colors.cardElevated.copy(alpha = 0.80f),
                        borderColor = palette.accent.copy(alpha = 0.36f),
                    )
                } ?: Spacer(Modifier.width(1.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!showSidePanel) {
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Lyrics,
                            contentDescription = "Show lyrics",
                            onClick = { state.setNowPlayingRightTab(0); state.setNowPlayingShowSidePanel(true) },
                            size = 38.dp,
                            containerColor = palette.pillTint,
                            contentColor = palette.accent,
                            borderColor = palette.accent.copy(alpha = 0.45f),
                        )
                    }
                    PeakRiffPillIconButton(
                        icon = if (isFullscreen) PeakRiffIcons.FullscreenExit else PeakRiffIcons.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen (F11)",
                        onClick = onToggleFullscreen,
                        size = 38.dp,
                        containerColor = colors.cardElevated.copy(alpha = 0.80f),
                        contentColor = if (isFullscreen) palette.accent else colors.textPrimary,
                    )
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.MoreVert,
                        contentDescription = "Track options",
                        onClick = { state.openTrackOptions(track) },
                        size = 38.dp,
                        containerColor = colors.cardElevated.copy(alpha = 0.80f),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Main Split / Centered Full-Screen Area (strict vertical height budget so bottom chips never clip!)
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val panelVisible = showSidePanel && maxWidth >= 680.dp
                val compactH = maxHeight < 590.dp
                val tightH = maxHeight < 500.dp
                val gapSm = if (tightH) 4.dp else if (compactH) 7.dp else 10.dp
                val gapMd = if (tightH) 6.dp else if (compactH) 10.dp else 13.dp
                val playBtnDp = if (tightH) 54.dp else if (compactH) 60.dp else 66.dp
                val skipBtnDp = if (tightH) 42.dp else if (compactH) 46.dp else 52.dp
                val reservedChrome = if (tightH) 256.dp else if (compactH) 292.dp else 334.dp
                val maxArtByH = (maxHeight - reservedChrome).coerceAtLeast(108.dp)
                val maxArtByW = if (panelVisible) maxWidth * 0.30f else maxWidth * 0.44f
                val targetArtDp = minOf(maxArtByH, maxArtByW).coerceIn(108.dp, if (panelVisible) 320.dp else 420.dp)
                val artSize by animateDpAsState(targetArtDp, PeakRiffMotion.fluidSpring(), label = "np_art_sz")
                val controlsMaxW = if (panelVisible) 460.dp else 540.dp

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(if (panelVisible) 32.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left / Centered column: Artwork + Controls
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AnimatedContent(
                            targetState = track.id,
                            transitionSpec = {
                                (fadeIn(tween(260)) + scaleIn(PeakRiffMotion.fluidSpring(), initialScale = 0.90f))
                                    .togetherWith(fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.94f))
                            },
                            label = "np_art_swap",
                        ) { _ ->
                            val artScale by animateFloatAsState(if (playback.isPlaying) 1f else 0.93f, PeakRiffMotion.gentleBounceSpring(), label = "as")
                            TrackArtwork(
                                artworkUri = track.artworkUri,
                                primarySeed = track.primarySeed,
                                secondarySeed = track.secondarySeed,
                                tertiarySeed = track.tertiarySeed,
                                contentDescription = track.title,
                                modifier = Modifier
                                    .size(artSize)
                                    .graphicsLayer { scaleX = artScale; scaleY = artScale },
                                shape = PeakRiffShapes.ArtworkLarge,
                                iconSize = 68.dp,
                            )
                        }

                        Spacer(Modifier.height(gapMd))
                        PeakRiffPulseBars(isPlaying = playback.isPlaying, barCount = 13, maxHeight = if (tightH) 14.dp else 18.dp)
                        Spacer(Modifier.height(gapSm))

                        // Title + Favorite
                        Row(
                            modifier = Modifier.widthIn(max = controlsMaxW).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    style = (if (tightH) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium).copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            PeakRiffPillIconButton(
                                icon = if (track.isFavorite) PeakRiffIcons.Favorite else PeakRiffIcons.FavoriteBorder,
                                contentDescription = "Favorite",
                                onClick = { state.toggleFavorite(track) },
                                size = if (tightH) 38.dp else 42.dp,
                                containerColor = if (track.isFavorite) palette.pillTint else colors.cardElevated.copy(alpha = 0.80f),
                                contentColor = if (track.isFavorite) palette.accent else colors.textPrimary,
                                borderColor = if (track.isFavorite) palette.accent.copy(alpha = 0.50f) else colors.outline,
                            )
                        }

                        Spacer(Modifier.height(gapSm))

                        // Isolated Seekbar (prevents 5Hz full-screen recomposition)
                        NowPlayingSeekBar(
                            trackId = track.id,
                            durationMs = track.durationMs,
                            positionFlow = state.playbackPositionMs,
                            onSeekFraction = state.audioPlayer::seekToFraction,
                            modifier = Modifier.widthIn(max = controlsMaxW).fillMaxWidth(),
                        )

                        Spacer(Modifier.height(gapMd))

                        // Transport Controls
                        Row(
                            modifier = Modifier.widthIn(max = if (panelVisible) 420.dp else 460.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.Shuffle,
                                contentDescription = "Shuffle",
                                onClick = state.audioPlayer::toggleShuffle,
                                size = 40.dp,
                                containerColor = if (playback.shuffleEnabled) palette.pillTint else Color.Transparent,
                                contentColor = if (playback.shuffleEnabled) palette.accent else colors.textSecondary,
                                borderColor = null,
                            )
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.SkipPrevious,
                                contentDescription = "Previous",
                                onClick = state.audioPlayer::skipPrevious,
                                size = skipBtnDp,
                                iconSize = 24.dp,
                                containerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.cardElevated.copy(alpha = 0.85f),
                                borderColor = null,
                            )
                            Box(
                                modifier = Modifier
                                    .size(playBtnDp)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable(interactionSource = playInteraction, indication = null, role = Role.Button) { state.audioPlayer.togglePlayPause() }
                                    .graphicsLayer { scaleX = playScale.value; scaleY = playScale.value }
                                    .clip(RoundedCornerShape(playCorner))
                                    .background(playBrush)
                                    .border(1.2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(playCorner)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (playback.isBuffering) {
                                    CircularProgressIndicator(color = palette.onAccent, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
                                } else {
                                    Icon(
                                        imageVector = if (playback.isPlaying) PeakRiffIcons.Pause else PeakRiffIcons.Play,
                                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.SkipNext,
                                contentDescription = "Next",
                                onClick = state.audioPlayer::skipNext,
                                size = skipBtnDp,
                                iconSize = 24.dp,
                                containerColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.cardElevated.copy(alpha = 0.85f),
                                borderColor = null,
                            )
                            PeakRiffPillIconButton(
                                icon = if (playback.repeatMode == RepeatMode.ONE) PeakRiffIcons.RepeatOne else PeakRiffIcons.Repeat,
                                contentDescription = "Repeat",
                                onClick = state.audioPlayer::cycleRepeatMode,
                                size = 40.dp,
                                containerColor = if (playback.repeatMode != RepeatMode.OFF) palette.pillTint else Color.Transparent,
                                contentColor = if (playback.repeatMode != RepeatMode.OFF) palette.accent else colors.textSecondary,
                                borderColor = null,
                            )
                        }

                        Spacer(Modifier.height(gapSm))

                        // Volume row
                        Row(
                            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PeakRiffPillIconButton(
                                icon = if (isMuted || volume <= 0.01f) PeakRiffIcons.VolumeOff else PeakRiffIcons.VolumeUp,
                                contentDescription = "Mute",
                                onClick = state.audioPlayer::toggleMute,
                                size = 28.dp,
                                iconSize = 17.dp,
                                containerColor = Color.Transparent,
                                borderColor = null,
                            )
                            PeakRiffPillSlider(
                                value = if (isMuted) 0f else volume,
                                onValueChange = state.audioPlayer::setVolume,
                                touchHeight = 24.dp,
                                restTrackHeight = 5.dp,
                                activeTrackHeight = 8.dp,
                                modifier = Modifier.weight(1f),
                            )
                            Text("${((if (isMuted) 0f else volume) * 100).roundToInt()}%", style = TabularNumberStyle, color = colors.textSecondary, modifier = Modifier.width(36.dp))
                        }

                        Spacer(Modifier.height(gapMd))

                        // Borderless secondary action controls (soft tonal pill fill only when active)
                        val qaScroll = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .widthIn(max = controlsMaxW)
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                                .horizontalFadeEdge(qaScroll, edgeWidth = 24.dp)
                                .horizontalScroll(qaScroll),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, if (panelVisible) Alignment.Start else Alignment.CenterHorizontally),
                        ) {
                            if (!panelVisible) {
                                NowPlayingActionControl(
                                    label = "Lyrics",
                                    icon = PeakRiffIcons.Lyrics,
                                    active = false,
                                    onClick = {
                                        if (this@BoxWithConstraints.maxWidth >= 680.dp) {
                                            state.setNowPlayingRightTab(0); state.setNowPlayingShowSidePanel(true)
                                        } else {
                                            state.openLyricsDialog()
                                        }
                                    },
                                )
                                NowPlayingActionControl(
                                    label = "Up Next",
                                    icon = PeakRiffIcons.Queue,
                                    active = false,
                                    onClick = {
                                        if (this@BoxWithConstraints.maxWidth >= 680.dp) {
                                            state.setNowPlayingRightTab(1); state.setNowPlayingShowSidePanel(true)
                                        } else {
                                            state.openQueue()
                                        }
                                    },
                                )
                            }
                            NowPlayingActionControl("Audio FX", PeakRiffIcons.Equalizer, fx.enabled, state::openAudioFx)
                            val sleepLbl = when {
                                !sleep.isActive -> "Sleep"
                                sleep.stopAtEndOfTrack -> "End"
                                else -> formatDuration(sleep.remainingMs)
                            }
                            NowPlayingActionControl(sleepLbl, PeakRiffIcons.SleepTimer, sleep.isActive, state::openSleepTimer)
                            NowPlayingActionControl(
                                label = if (isDownloaded) "Saved" else "Download",
                                icon = if (isDownloaded) PeakRiffIcons.DownloadDone else PeakRiffIcons.Download,
                                active = isDownloaded,
                                onClick = { state.toggleDownloadForTrack(track) },
                            )
                            NowPlayingActionControl("Playlist", PeakRiffIcons.PlaylistAdd, false, { state.openAddToPlaylist(track) })
                        }
                    }

                    // Right column: Collapsible Live Synced Lyrics / Up Next Queue Panel (ON by default)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = panelVisible,
                        enter = fadeIn(tween(240)) +
                            expandHorizontally(PeakRiffMotion.fluidSpring(), expandFrom = Alignment.End) +
                            slideInHorizontally(PeakRiffMotion.fluidSpring()) { it / 3 },
                        exit = fadeOut(tween(180)) +
                            shrinkHorizontally(PeakRiffMotion.fluidSpring(), shrinkTowards = Alignment.End) +
                            slideOutHorizontally(tween(200)) { it / 3 },
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Surface(
                            modifier = Modifier.width((this@BoxWithConstraints.maxWidth * 0.47f).coerceIn(320.dp, 640.dp)).fillMaxHeight(),
                            shape = PeakRiffShapes.HeroCard,
                            color = colors.cardPrimary.copy(alpha = if (colors.isDark) 0.56f else 0.88f),
                            border = if (!colors.isDark) BorderStroke(0.5.dp, colors.outlineSubtle) else null,
                        ) {
                            Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        NowPlayingActionControl("Lyrics", PeakRiffIcons.Lyrics, rightPanelTab == 0, { state.setNowPlayingRightTab(0) })
                                        NowPlayingActionControl("Up Next (${playback.queue.size})", PeakRiffIcons.Queue, rightPanelTab == 1, { state.setNowPlayingRightTab(1) })
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (rightPanelTab == 0) {
                                            PeakRiffPillIconButton(PeakRiffIcons.TextDecrease, "Smaller text", { state.setLyricsFontScale(prefs.lyricsFontScale - 0.1f) }, size = 32.dp, iconSize = 16.dp, containerColor = Color.Transparent, borderColor = null)
                                            PeakRiffPillIconButton(PeakRiffIcons.TextIncrease, "Larger text", { state.setLyricsFontScale(prefs.lyricsFontScale + 0.1f) }, size = 32.dp, iconSize = 16.dp, containerColor = Color.Transparent, borderColor = null)
                                            PeakRiffPillIconButton(PeakRiffIcons.Refresh, "Refresh lyrics", { state.loadLyricsForCurrent(true) }, size = 32.dp, iconSize = 16.dp, containerColor = Color.Transparent, borderColor = null)
                                        } else {
                                            NowPlayingActionControl("Clear", PeakRiffIcons.ClearAll, false, state.audioPlayer::clearUpcoming)
                                        }
                                        PeakRiffPillIconButton(
                                            icon = PeakRiffIcons.Close,
                                            contentDescription = "Hide panel",
                                            onClick = { state.setNowPlayingShowSidePanel(false) },
                                            size = 32.dp,
                                            iconSize = 17.dp,
                                            containerColor = Color.Transparent,
                                            borderColor = null,
                                        )
                                    }
                                }

                                Spacer(Modifier.height(14.dp))

                                AnimatedContent(
                                    targetState = rightPanelTab,
                                    transitionSpec = {
                                        fadeIn(tween(200)).togetherWith(fadeOut(tween(140)))
                                    },
                                    label = "np_side_tab",
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                ) { tab ->
                                    if (tab == 0) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            val activeLyrics = lyrics?.takeIf { it.trackId == track.id }
                                            when {
                                                isLoadingLyrics -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.6.dp)
                                                    Text("Finding synced lyrics…", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                                }
                                                activeLyrics == null || activeLyrics.isEmpty -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Text("No lyrics found for this track", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                                    PeakRiffPillButton("Retry", onClick = { state.loadLyricsForCurrent(true) }, icon = PeakRiffIcons.Refresh)
                                                }
                                                activeLyrics.isSynced -> DesktopSmoothSyncedLyrics(
                                                    lines = activeLyrics.syncedLines,
                                                    fontScale = prefs.lyricsFontScale,
                                                    positionMsFlow = state.playbackPositionMs,
                                                    onSeekMs = state.audioPlayer::seekTo,
                                                    isPlaying = playback.isPlaying,
                                                    centered = false,
                                                    baseFontSp = 23f,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                                else -> Column(modifier = Modifier.fillMaxSize().verticalFadeEdge(0.14f).verticalScroll(rememberScrollState()).padding(vertical = 24.dp)) {
                                                    Text(
                                                        text = activeLyrics.plainText,
                                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = (17f * prefs.lyricsFontScale).sp, lineHeight = (26f * prefs.lyricsFontScale).sp),
                                                        color = colors.textPrimary,
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            PeakRiffCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("Autoplay similar songs", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                                                        Text("Keep similar music queued automatically", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                                    }
                                                    Switch(
                                                        checked = prefs.autoplayEnabled,
                                                        onCheckedChange = state::setAutoplayEnabled,
                                                        colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent),
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(10.dp))
                                            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                itemsIndexed(playback.queue, key = { i, t -> "npq_${t.id}_$i" }) { idx, qTrack ->
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        TrackRow(
                                                            track = qTrack,
                                                            isActive = idx == playback.currentIndex,
                                                            isPlaying = idx == playback.currentIndex && playback.isPlaying,
                                                            onClick = { state.audioPlayer.playTrackAt(idx) },
                                                            onMoreClick = { state.openTrackOptions(qTrack) },
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        PeakRiffPillIconButton(PeakRiffIcons.Close, "Remove", { state.audioPlayer.removeFromQueue(idx) }, size = 30.dp, iconSize = 15.dp, containerColor = Color.Transparent, borderColor = null)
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
    }
}

@Composable
private fun NowPlayingActionControl(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 0.93f
            hovered -> 1.03f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.bouncySpring(),
        label = "npa_s",
    )
    val bg by animateColorAsState(
        targetValue = when {
            active -> palette.pillTint
            pressed -> if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
            hovered -> if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
            else -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "npa_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) palette.accent else if (hovered) colors.textPrimary else colors.textPrimary.copy(alpha = 0.84f),
        animationSpec = tween(150),
        label = "npa_fg",
    )

    Row(
        modifier = Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun NowPlayingSeekBar(
    trackId: String,
    durationMs: Long,
    positionFlow: StateFlow<Long>,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val livePos by positionFlow.collectAsState()
    val dur = durationMs.coerceAtLeast(1L)
    var scrubbing by remember(trackId) { mutableStateOf(false) }
    var scrubVal by remember(trackId) { mutableFloatStateOf(0f) }
    val frac = if (scrubbing) scrubVal else (livePos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    Column(modifier = modifier) {
        PeakRiffPillSlider(
            value = frac,
            onValueChange = { scrubbing = true; scrubVal = it },
            onValueChangeFinished = { onSeekFraction(scrubVal); scrubbing = false },
            touchHeight = 24.dp,
            restTrackHeight = 6.dp,
            activeTrackHeight = 9.dp,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(if (scrubbing) (scrubVal * dur).toLong() else livePos), style = TabularNumberStyle, color = colors.textSecondary)
            Text(formatDuration(durationMs), style = TabularNumberStyle, color = colors.textSecondary)
        }
    }
}

// ---- Custom Hours:Minutes Sleep Timer Dialog ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopSleepTimerDialog(state: DesktopAppState, onDismiss: () -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val sleep by state.sleepTimer.collectAsState()
    val initMins = remember {
        if (sleep.isActive && !sleep.stopAtEndOfTrack && sleep.remainingMs > 0L) ((sleep.remainingMs + 59_999L) / 60_000L).toInt().coerceIn(1, 779) else 30
    }
    var showCustom by remember { mutableStateOf(false) }
    var hours by remember { mutableIntStateOf(initMins / 60) }
    var mins by remember { mutableIntStateOf(initMins % 60) }
    val totalMins = hours * 60 + mins

    PeakRiffDialogShell(title = "Smart Sleep Timer", subtitle = "Playback fades out smoothly over the final 15 seconds.", onDismiss = onDismiss) {
        if (sleep.isActive) {
            PeakRiffCard(containerColor = palette.pillTint, borderColor = palette.accent.copy(alpha = 0.5f), contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (sleep.stopAtEndOfTrack) "Pausing at end of track" else "Pausing in ${formatDuration(sleep.remainingMs)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    PeakRiffPillButton("Turn off", onClick = { state.audioPlayer.cancelSleepTimer(); onDismiss() })
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30, 45, 60, 90).forEach { m ->
                val label = when {
                    m == 60 -> "1h"
                    m > 60 -> "${m / 60}h ${m % 60}m"
                    else -> "$m min"
                }
                PeakRiffPillChip(label, selected = false, onClick = { state.audioPlayer.startSleepTimerMinutes(m); onDismiss() })
            }
            PeakRiffPillChip("Custom", selected = showCustom, leadingIcon = PeakRiffIcons.Tune, onClick = { showCustom = !showCustom })
        }

        AnimatedVisibility(
            visible = showCustom,
            enter = expandVertically(tween(260, easing = PeakRiffMotion.PageSlideEasing)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(220, easing = PeakRiffMotion.PageSlideEasing)) + fadeOut(tween(150)),
        ) {
            val durLabel = when {
                hours > 0 && mins > 0 -> "${hours}h ${mins}m"
                hours > 0 -> "${hours}h"
                else -> "$mins min"
            }
            val stopsAt = remember(totalMins) {
                if (totalMins <= 0) null
                else LocalTime.now().plusMinutes(totalMins.toLong()).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
            }
            PeakRiffCard(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                borderColor = palette.accent.copy(alpha = 0.35f),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Custom timer", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                    if (stopsAt != null) {
                        PeakRiffBadgePill("Stops at $stopsAt", containerColor = palette.pillTint, contentColor = palette.accent, borderColor = palette.accent.copy(alpha = 0.35f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    DesktopClockWheel(hours, 0..12, "HOURS") { hours = it }
                    Text(":", style = TabularNumberStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold), color = palette.accent, modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 20.dp))
                    DesktopClockWheel(mins, 0..59, "MIN") { mins = it }
                }
                Spacer(Modifier.height(14.dp))
                PeakRiffPillButton(
                    text = if (totalMins > 0) "Start · $durLabel" else "Pick a duration",
                    icon = PeakRiffIcons.SleepTimer,
                    enabled = totalMins > 0,
                    onClick = { if (totalMins > 0) { state.audioPlayer.startSleepTimerMinutes(totalMins); onDismiss() } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        PeakRiffPillButton(
            text = "End of current track",
            icon = PeakRiffIcons.SleepTimer,
            onClick = { state.audioPlayer.startSleepTimerEndOfTrack(); onDismiss() },
            containerColor = colors.cardElevated,
            contentColor = colors.textPrimary,
            borderColor = colors.outline,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DesktopClockWheel(initialValue: Int, range: IntRange, label: String, onValueChange: (Int) -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val scope = rememberCoroutineScope()
    val values = remember(range) { range.toList() }
    val startIdx = remember(values, initialValue) { values.indexOf(initialValue).coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIdx)
    val fling = rememberSnapFlingBehavior(listState)
    val latestCb by rememberUpdatedState(onValueChange)

    val centered by remember(listState, values.size) {
        derivedStateOf {
            val info = listState.layoutInfo
            val vis = info.visibleItemsInfo
            if (vis.isEmpty()) listState.firstVisibleItemIndex.coerceIn(0, values.lastIndex)
            else {
                val c = (info.viewportStartOffset + info.viewportEndOffset) / 2
                vis.minBy { abs((it.offset + it.size / 2) - c) }.index
            }
        }
    }
    LaunchedEffect(centered) { values.getOrNull(centered)?.let(latestCb) }

    val itemH = 42.dp
    val wheelH = itemH * 3

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(84.dp)) {
        PeakRiffPillIconButton(
            icon = PeakRiffIcons.ChevronDown,
            contentDescription = "Increase",
            onClick = { scope.launch { listState.animateScrollToItem((centered + 1) % values.size) } },
            size = 30.dp,
            iconSize = 18.dp,
            containerColor = Color.Transparent,
            borderColor = null,
            modifier = Modifier.graphicsLayer { rotationZ = 180f },
        )
        Box(modifier = Modifier.fillMaxWidth().height(wheelH), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemH)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accent.copy(alpha = 0.15f))
                    .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
            )
            LazyColumn(
                state = listState,
                flingBehavior = fling,
                contentPadding = PaddingValues(vertical = itemH),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(wheelH)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val edgePx = size.height * 0.30f
                        val topM = Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = 0f, endY = edgePx)
                        val botM = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = size.height - edgePx, endY = size.height)
                        val sz = Size(size.width, edgePx)
                        onDrawWithContent {
                            drawContent()
                            drawRect(topM, Offset.Zero, sz, blendMode = BlendMode.DstOut)
                            drawRect(botM, Offset(0f, size.height - edgePx), sz, blendMode = BlendMode.DstOut)
                        }
                    },
            ) {
                itemsIndexed(values, key = { _, v -> v }) { idx, v ->
                    val sel = idx == centered
                    Box(
                        modifier = Modifier.fillMaxWidth().height(itemH).clickable { scope.launch { listState.animateScrollToItem(idx) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "%02d".format(v),
                            style = TabularNumberStyle.copy(fontSize = if (sel) 28.sp else 19.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                            color = if (sel) colors.textPrimary else colors.textSecondary,
                        )
                    }
                }
            }
        }
        PeakRiffPillIconButton(
            icon = PeakRiffIcons.ChevronDown,
            contentDescription = "Decrease",
            onClick = { scope.launch { listState.animateScrollToItem((centered - 1 + values.size) % values.size) } },
            size = 30.dp,
            iconSize = 18.dp,
            containerColor = Color.Transparent,
            borderColor = null,
        )
        Text(label, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold), color = colors.textMuted)
    }
}

// ---- Audio FX (10-Band EQ + Bass Boost) Dialog ----

@Composable
fun DesktopAudioFxDialog(state: DesktopAppState, onDismiss: () -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val fx by state.audioFx.collectAsState()

    PeakRiffDialogShell(title = "Audio FX & Equalizer", subtitle = "Real-time 10-band DSP equalizer & bass boost.", onDismiss = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Enable Equalizer", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PeakRiffPillButton("Reset", onClick = state.audioPlayer::resetFx, containerColor = colors.cardElevated, contentColor = colors.textPrimary, borderColor = colors.outline)
                Switch(checked = fx.enabled, onCheckedChange = state.audioPlayer::setFxEnabled, colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent))
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Vibe", style = MaterialTheme.typography.labelLarge, color = palette.accent)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(AudioVibePreset.NORMAL to "Normal", AudioVibePreset.SLOWED_REVERB to "Deep", AudioVibePreset.NIGHTCORE to "Bright", AudioVibePreset.VOCAL to "Vocal").forEach { (v, lbl) ->
                PeakRiffPillChip(lbl, fx.vibe == v, { state.audioPlayer.applyVibe(v) })
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("EQ Presets", style = MaterialTheme.typography.labelLarge, color = palette.accent)
        Spacer(Modifier.height(6.dp))
        val eqScroll = rememberScrollState()
        Row(
            modifier = Modifier.fillMaxWidth().horizontalFadeEdge(eqScroll, edgeWidth = 26.dp).horizontalScroll(eqScroll),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EqPresets.all.forEach { preset ->
                PeakRiffPillChip(preset.id.replaceFirstChar { it.uppercase() }, fx.activePresetId == preset.id, { state.audioPlayer.applyEqPreset(preset.id) })
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Bass Boost", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text("${(fx.bassBoost * 100).roundToInt()}%", style = TabularNumberStyle, color = palette.accent)
        }
        Slider(
            value = fx.bassBoost,
            onValueChange = state.audioPlayer::setBassBoost,
            colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent, inactiveTrackColor = colors.outline),
        )

        Spacer(Modifier.height(8.dp))
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EqPresets.bandLabels.forEachIndexed { idx, hz ->
                val db = fx.eqBandsDb.getOrElse(idx) { 0f }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(hz, style = TabularNumberStyle, color = colors.textSecondary, modifier = Modifier.width(34.dp))
                    Slider(
                        value = db,
                        onValueChange = { state.audioPlayer.setEqBandDb(idx, it) },
                        valueRange = -12f..12f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent, inactiveTrackColor = colors.outline),
                    )
                    Text("${if (db >= 0f) "+" else ""}${db.roundToInt()} dB", style = TabularNumberStyle, color = colors.textPrimary, modifier = Modifier.width(46.dp))
                }
            }
        }
    }
}

// ---- Queue, Lyrics, Download Quality, Track Options, Playlist, Taste Dialogs ----

@Composable
fun DesktopQueueDialog(state: DesktopAppState, onDismiss: () -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val playback by state.playback.collectAsState()
    val prefs by state.preferences.collectAsState()

    PeakRiffDialogShell(title = "Up Next (${playback.queue.size})", onDismiss = onDismiss) {
        PeakRiffCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Autoplay similar songs", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                    Text("Automatically queue matching tracks", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                Switch(checked = prefs.autoplayEnabled, onCheckedChange = state::setAutoplayEnabled, colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent))
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(playback.queue, key = { i, t -> "qd_${t.id}_$i" }) { idx, track ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TrackRow(
                        track = track,
                        isActive = idx == playback.currentIndex,
                        isPlaying = idx == playback.currentIndex && playback.isPlaying,
                        onClick = { state.audioPlayer.playTrackAt(idx) },
                        onMoreClick = { state.openTrackOptions(track) },
                        modifier = Modifier.weight(1f),
                    )
                    PeakRiffPillIconButton(PeakRiffIcons.ArrowUp, "Up", { if (idx > 0) state.audioPlayer.moveQueueItem(idx, idx - 1) }, size = 28.dp, iconSize = 14.dp, containerColor = Color.Transparent, borderColor = null)
                    PeakRiffPillIconButton(PeakRiffIcons.ArrowDown, "Down", { if (idx < playback.queue.lastIndex) state.audioPlayer.moveQueueItem(idx, idx + 1) }, size = 28.dp, iconSize = 14.dp, containerColor = Color.Transparent, borderColor = null)
                    PeakRiffPillIconButton(PeakRiffIcons.Close, "Remove", { state.audioPlayer.removeFromQueue(idx) }, size = 28.dp, iconSize = 14.dp, containerColor = Color.Transparent, borderColor = null)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        PeakRiffPillButton("Clear upcoming", onClick = state.audioPlayer::clearUpcoming, containerColor = colors.cardElevated, contentColor = colors.textPrimary, borderColor = colors.outline, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun DesktopLyricsDialog(state: DesktopAppState, onDismiss: () -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val playback by state.playback.collectAsState()
    val track = playback.currentTrack ?: return
    val lyrics by state.lyricsDocument.collectAsState()
    val loading by state.isLoadingLyrics.collectAsState()
    val prefs by state.preferences.collectAsState()

    PeakRiffDialogShell(title = track.title, subtitle = track.artist, onDismiss = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            PeakRiffPillIconButton(PeakRiffIcons.TextDecrease, "Smaller", { state.setLyricsFontScale(prefs.lyricsFontScale - 0.1f) }, size = 34.dp, iconSize = 17.dp)
            Spacer(Modifier.width(6.dp))
            PeakRiffPillIconButton(PeakRiffIcons.TextIncrease, "Larger", { state.setLyricsFontScale(prefs.lyricsFontScale + 0.1f) }, size = 34.dp, iconSize = 17.dp)
            Spacer(Modifier.width(6.dp))
            PeakRiffPillIconButton(PeakRiffIcons.Refresh, "Refresh", { state.loadLyricsForCurrent(true) }, size = 34.dp, iconSize = 17.dp)
        }
        Spacer(Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) {
            val doc = lyrics?.takeIf { it.trackId == track.id }
            when {
                loading -> CircularProgressIndicator(color = palette.accent)
                doc == null || doc.isEmpty -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("No lyrics found", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    PeakRiffPillButton("Retry", onClick = { state.loadLyricsForCurrent(true) }, icon = PeakRiffIcons.Refresh)
                }
                doc.isSynced -> DesktopSmoothSyncedLyrics(
                    lines = doc.syncedLines,
                    fontScale = prefs.lyricsFontScale,
                    positionMsFlow = state.playbackPositionMs,
                    onSeekMs = state.audioPlayer::seekTo,
                    isPlaying = playback.isPlaying,
                    centered = false,
                    baseFontSp = 22f,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> Column(modifier = Modifier.fillMaxSize().verticalFadeEdge(0.14f).verticalScroll(rememberScrollState()).padding(vertical = 20.dp)) {
                    Text(doc.plainText, style = MaterialTheme.typography.bodyLarge.copy(fontSize = (16f * prefs.lyricsFontScale).sp), color = colors.textPrimary)
                }
            }
        }
    }
}

@Composable
fun DesktopDownloadQualityDialog(request: PendingDownloadRequest, defaultQuality: AudioQuality, onDismiss: () -> Unit, onConfirm: (AudioQuality) -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    var selected by remember(defaultQuality) { mutableStateOf(defaultQuality) }
    val totalDur = remember(request.tracks) { request.tracks.sumOf { if (it.durationMs > 0L) it.durationMs else 200_000L } }

    PeakRiffDialogShell(
        title = "Choose Download Quality",
        subtitle = if (request.tracks.size > 1) "${request.title} · ${request.tracks.size} tracks" else request.title,
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple(AudioQuality.DATA_SAVER, "Data Saver (~64 kbps)", "Compact size, great for large playlists"),
                Triple(AudioQuality.NORMAL, "Balanced (~128 kbps)", "Crisp Opus / AAC quality"),
                Triple(AudioQuality.HIGH, "High (~192+ kbps)", "Maximum available stream bitrate"),
            ).forEach { (q, title, desc) ->
                val isSel = selected == q
                val est = formatBytes(estimateAudioBytes(totalDur, q.estimatedKbps))
                PeakRiffCard(
                    containerColor = if (isSel) palette.pillTint else colors.cardPrimary,
                    borderColor = if (isSel) palette.accent else colors.outlineSubtle,
                    contentPadding = PaddingValues(14.dp),
                    onClick = { selected = q },
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = if (isSel) palette.accent else colors.textPrimary)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        PeakRiffBadgePill(text = "~$est")
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            PeakRiffPillButton(
                text = if (request.tracks.size > 1) "Download ${request.tracks.size} tracks" else "Download",
                icon = PeakRiffIcons.Download,
                onClick = { onConfirm(selected) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun DesktopTrackOptionsDialog(track: Track, state: DesktopAppState, onDismiss: () -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val downloads by state.downloads.collectAsState()
    val saved = track.source == TrackSource.OFFLINE_DOWNLOAD || downloads[track.id]?.status == DownloadStatus.COMPLETED

    PeakRiffDialogShell(title = track.title, subtitle = track.artist, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OptionRow(PeakRiffIcons.QueuePlayNext, "Play next") { onDismiss(); state.audioPlayer.playNext(track); state.showToast("Playing next") }
            OptionRow(PeakRiffIcons.AddToQueue, "Add to queue") { onDismiss(); state.audioPlayer.addToQueue(track); state.showToast("Added to queue") }
            OptionRow(PeakRiffIcons.PlaylistAdd, "Add to playlist") { onDismiss(); state.openAddToPlaylist(track) }
            OptionRow(
                if (track.isFavorite) PeakRiffIcons.Favorite else PeakRiffIcons.FavoriteBorder,
                if (track.isFavorite) "Remove from Favorites" else "Add to Favorites",
                if (track.isFavorite) palette.accent else colors.textPrimary,
            ) { onDismiss(); state.toggleFavorite(track) }
            if (track.source == TrackSource.ONLINE || track.source == TrackSource.OFFLINE_DOWNLOAD) {
                OptionRow(
                    if (saved) PeakRiffIcons.Delete else PeakRiffIcons.Download,
                    if (saved) "Remove offline copy" else "Download for offline",
                    if (saved) MaterialTheme.colorScheme.error else colors.textPrimary,
                ) { onDismiss(); state.toggleDownloadForTrack(track) }
            }
        }
    }
}

@Composable
private fun OptionRow(icon: ImageVector, label: String, tint: Color = PeakRiffTheme.colors.textPrimary, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = tint)
    }
}

@Composable
fun DesktopAddToPlaylistDialog(playlists: List<PlaylistSummary>, onDismiss: () -> Unit, onSelect: (PlaylistSummary) -> Unit, onCreateNew: () -> Unit) {
    val colors = PeakRiffTheme.colors
    PeakRiffDialogShell(title = "Add to Playlist", onDismiss = onDismiss) {
        PeakRiffPillButton("Create New Playlist", icon = PeakRiffIcons.Add, onClick = onCreateNew, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        if (playlists.isEmpty()) {
            Text("No playlists yet.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(playlists, key = { _, p -> p.id }) { _, pl ->
                    PeakRiffCard(contentPadding = PaddingValues(12.dp), onClick = { onSelect(pl) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TrackArtwork(pl.coverArtworkUri, pl.primarySeed, pl.secondarySeed, modifier = Modifier.size(44.dp), shape = PeakRiffShapes.ArtworkSmall)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text("${pl.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DesktopPlaylistNameDialog(title: String, initialName: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    var text by remember(initialName) { mutableStateOf(initialName) }
    PeakRiffDialogShell(title = title, onDismiss = onDismiss) {
        Surface(shape = CircleShape, color = colors.cardElevated, border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.50f))) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (text.isEmpty()) Text("Playlist name…", style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            PeakRiffPillButton("Cancel", onClick = onDismiss, containerColor = colors.cardElevated, contentColor = colors.textPrimary, borderColor = colors.outline)
            PeakRiffPillButton(confirmLabel, onClick = { if (text.isNotBlank()) onConfirm(text.trim()) }, enabled = text.isNotBlank())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopTastePickerDialog(initialGenres: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    var selected by remember(initialGenres) { mutableStateOf(initialGenres) }
    var customInput by remember { mutableStateOf("") }

    PeakRiffDialogShell(title = "What do you love listening to?", subtitle = "Shapes your Home feed & Explore recommendations.", onDismiss = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(modifier = Modifier.weight(1f), shape = CircleShape, color = colors.cardElevated, border = BorderStroke(1.dp, colors.outline)) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (customInput.isEmpty()) Text("Search or add custom genre…", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    BasicTextField(
                        value = customInput,
                        onValueChange = { customInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            PeakRiffPillButton(
                text = "Add",
                enabled = customInput.trim().length >= 2,
                onClick = {
                    val clean = customInput.trim()
                    if (clean.length >= 2 && selected.none { it.equals(clean, true) }) selected = selected + clean
                    customInput = ""
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        val pool = remember(selected, customInput) {
            val merged = (DefaultTasteGenres + selected).distinctBy { it.lowercase() }
            val q = customInput.trim()
            if (q.isBlank()) merged else merged.filter { it.contains(q, true) }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pool.forEach { genre ->
                val isSel = selected.any { it.equals(genre, true) }
                PeakRiffPillChip(genre, isSel, {
                    selected = if (isSel) selected.filterNot { it.equals(genre, true) } else (selected + genre).take(16)
                })
            }
        }
        Spacer(Modifier.height(16.dp))
        PeakRiffPillButton(
            text = if (selected.isNotEmpty()) "Save (${selected.size})" else "Save",
            onClick = { onSave(selected) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---- First-Run Desktop Onboarding (Zero flash on return launches!) ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopOnboardingScreen(
    initialQuality: AudioQuality,
    isSignedIn: Boolean = false,
    accountProfile: AccountProfile? = null,
    onOpenSignIn: () -> Unit = {},
    onOpenMobileSite: () -> Unit = {},
    onComplete: (genres: List<String>, quality: AudioQuality, scanLocal: Boolean) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    var step by remember { mutableIntStateOf(0) }
    var selectedGenres by remember { mutableStateOf(listOf("Phonk / Funk")) }
    var customGenre by remember { mutableStateOf("") }
    var quality by remember { mutableStateOf(initialQuality) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            PeakRiffCard(
                modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                shape = PeakRiffShapes.HeroCard,
                contentPadding = PaddingValues(28.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PeakRiffLogoMark(size = 46.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Welcome to PeakRiff", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                        Text("Step ${step + 1} of 3 · Open-Source Desktop Music Player", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    }
                }
                Spacer(Modifier.height(18.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (targetState >= initialState) 1 else -1
                        (slideInHorizontally(PeakRiffMotion.fluidSpring()) { (it * 0.2f).toInt() * dir } + fadeIn(tween(200)))
                            .togetherWith(slideOutHorizontally(tween(180)) { -(it * 0.2f).toInt() * dir } + fadeOut(tween(140)))
                    },
                    label = "onb_step",
                ) { s ->
                    when (s) {
                        0 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Sync your library or start right away", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                            Text(
                                "Sign in with the same music account as the PeakRiff mobile app to sync your profile, liked songs, playlists, and recommendations — or browse privately as a guest.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                            if (isSignedIn) {
                                PeakRiffCard(
                                    containerColor = palette.pillTint,
                                    borderColor = palette.accent.copy(alpha = 0.45f),
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        PeakRiffAccountAvatar(profile = accountProfile, size = 38.dp, showOnlineDot = true)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(accountProfile?.displayName?.ifBlank { "Account connected" } ?: "Account connected", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                                            Text("Synced across desktop & mobile", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                        }
                                        Icon(PeakRiffIcons.Verified, null, tint = palette.accent)
                                    }
                                }
                                PeakRiffPillButton("Continue", onClick = { step = 1 }, modifier = Modifier.fillMaxWidth())
                            } else {
                                PeakRiffPillButton(
                                    text = "Sign in to Sync Account",
                                    icon = PeakRiffIcons.Login,
                                    onClick = onOpenSignIn,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                PeakRiffPillButton(
                                    text = "Continue without an account",
                                    onClick = { step = 1 },
                                    containerColor = colors.cardElevated,
                                    contentColor = colors.textPrimary,
                                    borderColor = colors.outline,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Spacer(Modifier.height(4.dp))
                            PeakRiffCard(
                                containerColor = colors.cardElevated.copy(alpha = 0.85f),
                                borderColor = palette.accent.copy(alpha = 0.30f),
                                contentPadding = PaddingValues(14.dp),
                                onClick = onOpenMobileSite,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.pillTint),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(PeakRiffIcons.Mobile, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Also available on mobile", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                                        Text(
                                            "Get the PeakRiff mobile app anytime at ${DesktopPlatform.MOBILE_SITE_HOST}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                    PeakRiffBadgePill(
                                        text = DesktopPlatform.MOBILE_SITE_HOST,
                                        leadingIcon = PeakRiffIcons.OpenInNew,
                                        containerColor = palette.pillTint,
                                        contentColor = palette.accent,
                                        borderColor = palette.accent.copy(alpha = 0.35f),
                                    )
                                }
                            }
                        }
                        1 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Pick your favorite music vibes", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                            Text("Your Home feed will be tailored right away — Phonk / Funk is ready at the top.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(modifier = Modifier.weight(1f), shape = CircleShape, color = colors.cardElevated, border = BorderStroke(1.dp, colors.outline)) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        if (customGenre.isEmpty()) Text("Search or add custom genre…", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                                        BasicTextField(
                                            value = customGenre,
                                            onValueChange = { customGenre = it },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                            cursorBrush = SolidColor(palette.accent),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                PeakRiffPillButton(
                                    text = "Add",
                                    enabled = customGenre.trim().length >= 2,
                                    onClick = {
                                        val c = customGenre.trim()
                                        if (c.length >= 2 && selectedGenres.none { it.equals(c, true) }) selectedGenres = selectedGenres + c
                                        customGenre = ""
                                    },
                                )
                            }
                            val pool = (DefaultTasteGenres + selectedGenres).distinctBy { it.lowercase() }
                                .filter { customGenre.isBlank() || it.contains(customGenre.trim(), true) }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                pool.forEach { g ->
                                    val sel = selectedGenres.any { it.equals(g, true) }
                                    PeakRiffPillChip(g, sel, {
                                        selectedGenres = if (sel) selectedGenres.filterNot { it.equals(g, true) } else (selectedGenres + g).take(16)
                                    })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                PeakRiffPillButton("Back", onClick = { step = 0 }, containerColor = colors.cardElevated, contentColor = colors.textPrimary, borderColor = colors.outline)
                                PeakRiffPillButton("Continue", onClick = { step = 2 })
                            }
                        }
                        else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Preferred Audio Quality", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                            Text("You can change this anytime in Settings or before downloading.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            listOf(
                                Triple(AudioQuality.DATA_SAVER, "Data Saver (~64 kbps)", "Light bandwidth & minimal storage"),
                                Triple(AudioQuality.NORMAL, "Balanced (~128 kbps)", "Crisp Opus / AAC — Recommended"),
                                Triple(AudioQuality.HIGH, "High (~192+ kbps)", "Maximum available stream fidelity"),
                            ).forEach { (q, title, desc) ->
                                val sel = quality == q
                                PeakRiffCard(
                                    containerColor = if (sel) palette.pillTint else colors.cardElevated,
                                    borderColor = if (sel) palette.accent else colors.outlineSubtle,
                                    contentPadding = PaddingValues(14.dp),
                                    onClick = { quality = q },
                                ) {
                                    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = if (sel) palette.accent else colors.textPrimary)
                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                PeakRiffPillButton("Back", onClick = { step = 1 }, containerColor = colors.cardElevated, contentColor = colors.textPrimary, borderColor = colors.outline)
                                PeakRiffPillButton("Start Listening", icon = PeakRiffIcons.Play, onClick = { onComplete(selectedGenres, quality, true) })
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- Non-Intrusive Floating Side Download Indicator (Live KB / MB + Saved state) ----

@Composable
fun DesktopSideDownloadIndicator(
    downloadsFlow: StateFlow<Map<String, DownloadRecord>>,
    onCancel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val downloads by downloadsFlow.collectAsState()
    val active = remember(downloads) {
        downloads.values.filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING }
    }
    val completedCount = remember(downloads) {
        downloads.values.count { it.status == DownloadStatus.COMPLETED }
    }
    var expanded by remember { mutableStateOf(false) }
    var showSavedBadge by remember { mutableStateOf(false) }
    var hadActive by remember { mutableStateOf(false) }
    var lastCompletedCount by remember { mutableIntStateOf(completedCount) }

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

    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette

    AnimatedVisibility(
        visible = active.isNotEmpty() || showSavedBadge,
        enter = fadeIn(tween(220)) + scaleIn(tween(240), initialScale = 0.88f),
        exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.88f),
        modifier = modifier,
    ) {
        val lead = active.firstOrNull()
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.floatingBar,
            border = if (!colors.isDark) BorderStroke(0.5.dp, colors.outlineSubtle) else BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.32f)),
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(min = if (lead != null) 220.dp else 160.dp, max = 310.dp),
        ) {
            if (lead == null) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(PeakRiffIcons.DownloadDone, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Text("Saved offline", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                }
            } else {
                Column(modifier = Modifier.clickable { expanded = !expanded }.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(PeakRiffIcons.Downloading, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (active.size > 1) "Downloading ${active.size} songs" else lead.displayTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(formatByteProgress(lead.bytesDownloaded, lead.totalBytes), style = TabularNumberStyle, color = palette.accent)
                        }
                        PeakRiffPillIconButton(PeakRiffIcons.Close, "Cancel", { onCancel(lead.trackId) }, size = 26.dp, iconSize = 14.dp, containerColor = colors.pillSurface, borderColor = null)
                    }
                    LinearProgressIndicator(
                        progress = { lead.progress },
                        color = palette.accent,
                        trackColor = colors.outlineSubtle,
                        modifier = Modifier.fillMaxWidth().clip(CircleShape),
                    )
                    if (expanded && active.size > 1) {
                        HorizontalDivider(color = colors.outlineSubtle)
                        active.drop(1).take(4).forEach { rec ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(rec.displayTitle, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(formatByteProgress(rec.bytesDownloaded, rec.totalBytes), style = TabularNumberStyle, color = colors.textMuted)
                                Icon(PeakRiffIcons.Close, "Cancel", tint = colors.textMuted, modifier = Modifier.size(14.dp).clip(CircleShape).clickable { onCancel(rec.trackId) })
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- Easy & Secure Account Sign-In Dialog (Encrypted Mobile Wi-Fi Pairing + File Import + Advanced Fallback) ----

@Composable
fun DesktopSignInDialog(
    state: DesktopAppState,
    onDismiss: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val isSigningIn by state.isSigningIn.collectAsState()
    val signInError by state.signInError.collectAsState()
    val pairing by state.lanPairingState.collectAsState()

    var selectedMethod by remember { mutableIntStateOf(0) } // 0 = Link from Mobile, 1 = Import / Browser
    var showAdvancedPaste by remember { mutableStateOf(false) }
    var sessionInput by remember { mutableStateOf("") }
    var remainingSec by remember { mutableIntStateOf(180) }

    DisposableEffect(selectedMethod) {
        if (selectedMethod == 0) {
            state.startLanPairing()
        } else {
            state.stopLanPairing()
        }
        onDispose { state.stopLanPairing() }
    }

    LaunchedEffect(pairing.expiresAtEpochMs, pairing.isActive) {
        while (pairing.isActive && pairing.expiresAtEpochMs > 0L) {
            remainingSec = ((pairing.expiresAtEpochMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            if (remainingSec <= 0) break
            delay(1_000L)
        }
    }

    PeakRiffDialogShell(
        title = "Sign in & Sync",
        subtitle = "ECDH P-256 + Mutual PIN Proof + AES-256-GCM · Zero cloud servers",
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Mode Switcher Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.cardElevated.copy(alpha = 0.72f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    Triple(0, PeakRiffIcons.Mobile, "Link from Mobile"),
                    Triple(1, PeakRiffIcons.Import, "File / Browser"),
                ).forEach { (idx, icon, label) ->
                    val sel = selectedMethod == idx
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clip(CircleShape)
                            .background(if (sel) palette.pillTint else Color.Transparent)
                            .clickable(role = Role.Tab) { selectedMethod = idx; state.clearSignInError() }
                            .padding(vertical = 9.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, null, tint = if (sel) palette.accent else colors.textSecondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                            color = if (sel) palette.accent else colors.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (selectedMethod == 0) {
                // Method 1 (Easiest): 1-Tap Local Encrypted Wi-Fi Pairing from PeakRiff Mobile
                PeakRiffCard(
                    containerColor = colors.cardElevated.copy(alpha = 0.85f),
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when {
                            pairing.errorMessage != null -> {
                                Icon(PeakRiffIcons.Error, null, tint = Color(0xFFFF5C72), modifier = Modifier.size(28.dp))
                                Text(pairing.errorMessage ?: "", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, textAlign = TextAlign.Center)
                                PeakRiffPillButton("Try Again", icon = PeakRiffIcons.Refresh, onClick = state::startLanPairing)
                            }
                            pairing.status == LanPairingServer.Status.VERIFYING || isSigningIn -> {
                                CircularProgressIndicator(color = palette.accent, strokeWidth = 2.6.dp, modifier = Modifier.size(28.dp))
                                Text("Encrypted session received — syncing account…", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            }
                            pairing.status == LanPairingServer.Status.EXPIRED || pairing.status == LanPairingServer.Status.LOCKED || remainingSec <= 0 -> {
                                Text(
                                    if (pairing.status == LanPairingServer.Status.LOCKED) "Code locked after too many wrong tries" else "Pairing code expired",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                PeakRiffPillButton("Generate New Code", icon = PeakRiffIcons.Refresh, onClick = state::startLanPairing)
                            }
                            else -> {
                                Text("6-DIGIT PAIRING CODE", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp), color = colors.textMuted)
                                Text(
                                    text = pairing.pinFormatted.ifBlank { "··· ···" },
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = 36.sp,
                                        letterSpacing = 4.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = palette.accent,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "${pairing.deviceName} · ${pairing.addressLabel}",
                                        style = TabularNumberStyle,
                                        color = colors.textSecondary,
                                    )
                                    PeakRiffPillIconButton(
                                        icon = PeakRiffIcons.Copy,
                                        contentDescription = "Copy address",
                                        onClick = {
                                            if (DesktopPlatform.copyToClipboard(pairing.addressLabel)) {
                                                state.showToast("PC address copied")
                                            }
                                        },
                                        size = 26.dp,
                                        iconSize = 14.dp,
                                        containerColor = Color.Transparent,
                                        borderColor = null,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val mins = remainingSec / 60
                                    val secs = remainingSec % 60
                                    Text(
                                        text = "Waiting on Wi-Fi · expires in %d:%02d".format(mins, secs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted,
                                    )
                                    PeakRiffPillIconButton(
                                        icon = PeakRiffIcons.Refresh,
                                        contentDescription = "New code",
                                        onClick = state::startLanPairing,
                                        size = 26.dp,
                                        iconSize = 14.dp,
                                        containerColor = Color.Transparent,
                                        borderColor = null,
                                    )
                                }
                            }
                        }
                    }
                }

                StepHint(1, "Open PeakRiff on your phone (connected to the same Wi-Fi) → Settings → Link Desktop PC.")
                StepHint(2, "Tap \"${pairing.deviceName.ifBlank { "this PC" }}\" and enter the 6-digit code above. Both devices verify the PIN with ephemeral ECDH P-256 before any session data is sent.")

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(PeakRiffIcons.Shield, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Text(
                        "Forward-secret ECDH P-256 + AES-256-GCM. Wrong PIN or rogue Wi-Fi hosts never receive your session.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
            } else {
                // Method 2: 1-Click cookies.txt File Import + Collapsible Advanced Manual Paste
                Text(
                    "Don't have PeakRiff Mobile handy? Export a cookies.txt file from your browser (or paste a session header below). Stored strictly locally with AES-256-GCM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PeakRiffPillButton(
                        text = if (isSigningIn) "Verifying…" else "Import cookies.txt",
                        icon = PeakRiffIcons.Import,
                        enabled = !isSigningIn,
                        onClick = {
                            DesktopPlatform.pickCookiesFile()?.let(state::signInFromCookiesFile)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    PeakRiffPillButton(
                        text = "Open Web App",
                        icon = PeakRiffIcons.OpenInNew,
                        enabled = !isSigningIn,
                        onClick = { state.openExternalUrl(DesktopSessionStore.SIGN_IN_ENTRY_URL) },
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showAdvancedPaste = !showAdvancedPaste }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Advanced: Paste cURL / Cookie Header",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                    Icon(
                        imageVector = PeakRiffIcons.ChevronDown,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (showAdvancedPaste) 180f else 0f },
                    )
                }

                AnimatedVisibility(visible = showAdvancedPaste) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "In your signed-in browser tab: DevTools (F12) → Network → filter 'browse' → Copy as cURL or Copy as fetch, then paste below.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PeakRiffPillButton(
                                text = "Paste from Clipboard",
                                icon = PeakRiffIcons.Paste,
                                enabled = !isSigningIn,
                                onClick = {
                                    val clip = DesktopPlatform.readClipboardText()
                                    if (clip.isNullOrBlank()) state.showToast("Clipboard is empty")
                                    else {
                                        sessionInput = clip
                                        state.clearSignInError()
                                    }
                                },
                                containerColor = palette.pillTint,
                                contentColor = palette.accent,
                            )
                            if (sessionInput.isNotBlank() && !isSigningIn) {
                                PeakRiffPillButton(
                                    text = "Clear",
                                    onClick = { sessionInput = ""; state.clearSignInError() },
                                    containerColor = colors.cardElevated,
                                    contentColor = colors.textSecondary,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.cardElevated,
                            border = if (signInError != null) BorderStroke(1.dp, Color(0xFFFF5C72)) else null,
                            modifier = Modifier.fillMaxWidth().height(84.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                if (sessionInput.isEmpty()) {
                                    Text(
                                        "Paste cURL, fetch, cookies.txt, or Cookie header…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted,
                                    )
                                }
                                BasicTextField(
                                    value = sessionInput,
                                    onValueChange = { sessionInput = it; state.clearSignInError() },
                                    enabled = !isSigningIn,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
                                    cursorBrush = SolidColor(palette.accent),
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        PeakRiffPillButton(
                            text = if (isSigningIn) "Verifying…" else "Connect & Sync",
                            icon = if (isSigningIn) null else PeakRiffIcons.Sync,
                            enabled = !isSigningIn && sessionInput.isNotBlank(),
                            onClick = { state.signInWithSessionInput(sessionInput) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            signInError?.let { err ->
                val errColor = Color(0xFFFF5C72)
                PeakRiffCard(
                    containerColor = errColor.copy(alpha = 0.10f),
                    borderColor = errColor.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(PeakRiffIcons.Error, null, tint = errColor, modifier = Modifier.size(18.dp))
                        Text(err.summary, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, modifier = Modifier.weight(1f))
                        PeakRiffPillIconButton(
                            icon = PeakRiffIcons.Copy,
                            contentDescription = "Copy error",
                            onClick = {
                                if (DesktopPlatform.copyToClipboard(err.toCopyableText())) {
                                    state.showToast("Sanitized error copied")
                                }
                            },
                            size = 28.dp,
                            iconSize = 14.dp,
                            containerColor = colors.cardElevated,
                            borderColor = null,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(err.realReason, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun TrustRow(icon: ImageVector, text: String) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(palette.pillTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = palette.accent, modifier = Modifier.size(15.dp))
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, modifier = Modifier.weight(1f).padding(top = 4.dp))
    }
}

@Composable
private fun StepHint(number: Int, text: String) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(palette.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = palette.onAccent)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary, modifier = Modifier.weight(1f).padding(top = 2.dp))
    }
}

// ---- Sanitized, Copyable Error Details & History Log Dialogs ----

@Composable
fun DesktopErrorDetailsDialog(
    report: AppErrorReport,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val errColor = Color(0xFFFF5C72)
    var copied by remember(report.id) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000L)
            copied = false
        }
    }

    PeakRiffDialogShell(
        title = report.title,
        subtitle = "${report.category.label} · ${report.timestampIso}",
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PeakRiffBadgePill(
                text = "Sensitive data automatically redacted",
                leadingIcon = PeakRiffIcons.Shield,
                containerColor = palette.pillTint,
                contentColor = palette.accent,
                borderColor = palette.accent.copy(alpha = 0.35f),
            )
            Text("What happened", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = errColor)
            Text(report.realReason, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)

            Text("Copyable diagnostic report", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.textSecondary)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.cardElevated,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SelectionContainer {
                    Text(
                        text = report.toCopyableText(),
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                        color = colors.textSecondary,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PeakRiffPillButton(
                    text = "Close",
                    onClick = onDismiss,
                    containerColor = colors.cardElevated,
                    contentColor = colors.textPrimary,
                    borderColor = colors.outline,
                )
                PeakRiffPillButton(
                    text = if (copied) "Copied!" else "Copy Error Report",
                    icon = if (copied) PeakRiffIcons.Check else PeakRiffIcons.Copy,
                    onClick = {
                        onCopy()
                        copied = true
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun DesktopErrorLogDialog(
    state: DesktopAppState,
    onDismiss: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val history by state.errorHistory.collectAsState()

    PeakRiffDialogShell(
        title = "Error Log (${history.size})",
        subtitle = "Sanitized reports — cookies, tokens & paths are never included",
        onDismiss = onDismiss,
    ) {
        if (history.isEmpty()) {
            Text("No errors recorded in this session.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(history, key = { i, r -> "${r.id}_$i" }) { _, report ->
                    PeakRiffCard(
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onDismiss(); state.inspectError(report) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(PeakRiffIcons.Error, null, tint = Color(0xFFFF5C72), modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(report.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(report.summary, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${report.category.label} · ${report.timestampIso}", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            }
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.Copy,
                                contentDescription = "Copy",
                                onClick = {
                                    if (DesktopPlatform.copyToClipboard(report.toCopyableText())) {
                                        state.showToast("Error report copied")
                                    }
                                },
                                size = 30.dp,
                                iconSize = 15.dp,
                                containerColor = colors.cardElevated,
                                borderColor = null,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PeakRiffPillButton(
                text = "Clear Log",
                icon = PeakRiffIcons.ClearAll,
                onClick = state::clearErrorLog,
                containerColor = colors.cardElevated,
                contentColor = palette.accent,
                borderColor = colors.outline,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PeakRiffDialogShell(
    title: String,
    subtitle: String = "",
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 380.dp, max = 520.dp)
                .fillMaxWidth()
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            shape = PeakRiffShapes.HeroCard,
            color = colors.floatingBar,
            border = BorderStroke(1.dp, colors.outline),
            tonalElevation = 0.dp,
            shadowElevation = 18.dp,
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (subtitle.isNotBlank()) {
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    PeakRiffPillIconButton(PeakRiffIcons.Close, "Close", onDismiss, size = 34.dp, iconSize = 18.dp, containerColor = Color.Transparent, borderColor = null)
                }
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}
