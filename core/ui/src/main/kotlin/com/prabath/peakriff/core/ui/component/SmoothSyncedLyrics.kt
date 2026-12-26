package com.prabath.peakriff.core.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.LocalPerformanceClass
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.model.LyricLine
import com.prabath.peakriff.core.model.LyricWord
import com.prabath.peakriff.core.stream.LrcParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val LyricsScrollEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

fun Modifier.verticalFadeEdge(
    fadeBackgroundColor: Color,
    isLowPerf: Boolean = false,
    edgeFraction: Float = 0.17f,
    bottomEdgeFraction: Float = edgeFraction,
): Modifier {
    val topClamped = edgeFraction.coerceIn(0.05f, 0.35f)
    val botClamped = bottomEdgeFraction.coerceIn(0.05f, 0.35f)
    return if (isLowPerf) {
        val solidBg = fadeBackgroundColor.copy(alpha = 1f)
        this.drawWithCache {
            val topEdgePx = (size.height * topClamped).coerceAtLeast(1f)
            val botEdgePx = (size.height * botClamped).coerceAtLeast(1f)
            val topBrush = Brush.verticalGradient(
                colors = listOf(solidBg, Color.Transparent),
                startY = 0f,
                endY = topEdgePx,
            )
            val bottomBrush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, solidBg),
                startY = (size.height - botEdgePx).coerceAtLeast(0f),
                endY = size.height,
            )
            onDrawWithContent {
                drawContent()
                drawRect(
                    brush = topBrush,
                    topLeft = Offset.Zero,
                    size = Size(size.width, topEdgePx),
                )
                drawRect(
                    brush = bottomBrush,
                    topLeft = Offset(0f, size.height - botEdgePx),
                    size = Size(size.width, botEdgePx),
                )
            }
        }
    } else {
        this
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithCache {
                val maskBrush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    topClamped to Color.Black,
                    (1f - botClamped) to Color.Black,
                    1.00f to Color.Transparent,
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                }
            }
    }
}

/**
 * 60–120 FPS zero-recomposition playback clock derived from the 200–250ms [positionMsFlow] ticks.
 * Only read inside GPU draw/layer scopes and [derivedStateOf] so scrolling and word illumination
 * stay locked to the display refresh rate with zero per-frame composition overhead.
 */
@Composable
private fun rememberSmoothPlaybackPosition(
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
fun SmoothSyncedLyrics(
    lines: List<LyricLine>,
    fontScale: Float,
    positionMsFlow: StateFlow<Long>,
    onSeekMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    centered: Boolean = false,
    baseFontSp: Float = 21f,
    @Suppress("UNUSED_PARAMETER") fadeBackgroundColor: Color = PeakRiffTheme.colors.floatingBar,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW

    val smoothPosState = rememberSmoothPlaybackPosition(positionMsFlow, isPlaying)
    val activeIndex by remember(lines, smoothPosState) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, smoothPosState.longValue) }
    }
    val initialIndex = remember(lines) {
        LrcParser.findActiveLineIndex(lines, positionMsFlow.value).coerceAtLeast(0)
    }
    val listState = remember(lines) {
        LazyListState(firstVisibleItemIndex = initialIndex)
    }

    var previousActiveIndex by remember(lines) { mutableIntStateOf(initialIndex) }
    var cascadeGeneration by remember(lines) { mutableIntStateOf(0) }
    LaunchedEffect(activeIndex) {
        if (activeIndex == previousActiveIndex + 1 && activeIndex >= 0) {
            cascadeGeneration++
        }
        previousActiveIndex = activeIndex
    }

    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    var userTouchedScroll by remember(lines) { mutableStateOf(false) }
    var autoScrollPaused by remember(lines) { mutableStateOf(false) }
    LaunchedEffect(isUserDragging, listState.isScrollInProgress, lines) {
        if (isUserDragging) {
            userTouchedScroll = true
            autoScrollPaused = true
        } else if (userTouchedScroll && !listState.isScrollInProgress) {
            delay(2_600L)
            userTouchedScroll = false
            autoScrollPaused = false
        }
    }

    val litColor = remember(colors.isDark, colors.textPrimary) {
        if (colors.isDark) Color.White else colors.textPrimary
    }
    val dimActiveColor = remember(colors.isDark, colors.textPrimary) {
        if (colors.isDark) Color.White.copy(alpha = 0.38f) else colors.textPrimary.copy(alpha = 0.28f)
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
        // Upper-third focal anchor (~24% from top) for clear sightline of upcoming lines
        val topPad = (viewportHeight * 0.24f).coerceAtLeast(32.dp)
        val bottomPad = (viewportHeight * 0.62f).coerceAtLeast(110.dp)
        var hasSnapped by remember(lines) { mutableStateOf(false) }

        LaunchedEffect(lines, activeIndex, autoScrollPaused, isLowPerf, viewportHeight) {
            if (activeIndex < 0) {
                hasSnapped = true
                return@LaunchedEffect
            }
            if (activeIndex !in lines.indices || autoScrollPaused) return@LaunchedEffect

            var layoutInfo = listState.layoutInfo
            if (layoutInfo.viewportSize.height <= 0) {
                snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
                layoutInfo = listState.layoutInfo
            }

            val viewportH = layoutInfo.viewportSize.height
            val focalTopOffset = layoutInfo.viewportStartOffset + (viewportH * 0.24f).toInt()
            val targetItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIndex }
            val distance = abs(activeIndex - listState.firstVisibleItemIndex)
            val needsInstantSnap = !hasSnapped || (targetItem == null && distance > 8)

            if (needsInstantSnap) {
                listState.scrollToItem(index = activeIndex, scrollOffset = -(viewportH * 0.24f).toInt())
                withFrameNanos { }
                val refreshed = listState.layoutInfo
                val measured = refreshed.visibleItemsInfo.firstOrNull { it.index == activeIndex }
                if (measured != null) {
                    val targetY = refreshed.viewportStartOffset + (refreshed.viewportSize.height * 0.24f).toInt()
                    val delta = (measured.offset - targetY).toFloat()
                    if (abs(delta) > 1f) {
                        listState.scrollBy(delta)
                    }
                }
                hasSnapped = true
                return@LaunchedEffect
            }

            if (targetItem != null) {
                val delta = (targetItem.offset - focalTopOffset).toFloat()
                if (abs(delta) > 3f) {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = tween(
                            durationMillis = if (isLowPerf) 240 else 420,
                            easing = LyricsScrollEasing,
                        ),
                    )
                }
            } else {
                listState.animateScrollToItem(index = activeIndex, scrollOffset = -(viewportH * 0.24f).toInt())
                val refreshed = listState.layoutInfo
                val measured = refreshed.visibleItemsInfo.firstOrNull { it.index == activeIndex }
                if (measured != null) {
                    val targetY = refreshed.viewportStartOffset + (refreshed.viewportSize.height * 0.24f).toInt()
                    val delta = (measured.offset - targetY).toFloat()
                    if (abs(delta) > 3f) {
                        listState.animateScrollBy(
                            value = delta,
                            animationSpec = tween(
                                durationMillis = if (isLowPerf) 150 else 260,
                                easing = LyricsScrollEasing,
                            ),
                        )
                    }
                }
            }
        }

        val showIntroDots = activeIndex < 0 && lines.isNotEmpty()
        val itemIndexOffset = if (showIntroDots) 1 else 0

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topPad,
                bottom = bottomPad,
                start = if (centered) 10.dp else 6.dp,
                end = if (centered) 10.dp else 10.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(if (baseFontSp <= 19.5f) 16.dp else 20.dp),
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            if (showIntroDots) {
                item(key = "intro_wait_dots", contentType = "intro_dots") {
                    AnimatedVisibility(
                        visible = showIntroDots,
                        enter = fadeIn(tween(260)),
                        exit = fadeOut(tween(200)),
                    ) {
                        InstrumentalPulseDots(
                            color = litColor,
                            centered = centered,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            itemsIndexed(
                items = lines,
                key = { idx, line -> "${line.timeMs}_$idx" },
                contentType = { _, _ -> "lyric_line" },
            ) { index, line ->
                val isActive = index == activeIndex
                val isPast = activeIndex >= 0 && index < activeIndex
                val distance = if (activeIndex < 0) {
                    (index + 1).coerceAtMost(5)
                } else {
                    abs(index - activeIndex).coerceAtMost(5)
                }
                val resolvedWords = remember(lines, index) {
                    LrcParser.resolveWordsForLine(lines, index)
                }
                KineticLyricLineItem(
                    text = line.text,
                    words = resolvedWords,
                    listState = listState,
                    listItemIndex = index + itemIndexOffset,
                    isActive = isActive,
                    isPast = isPast,
                    distance = distance,
                    cascadeGeneration = cascadeGeneration,
                    revealAll = autoScrollPaused,
                    isLowPerf = isLowPerf,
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
                        userTouchedScroll = false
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
private fun KineticLyricLineItem(
    text: String,
    words: List<LyricWord>,
    listState: LazyListState,
    listItemIndex: Int,
    isActive: Boolean,
    isPast: Boolean,
    distance: Int,
    cascadeGeneration: Int,
    revealAll: Boolean,
    isLowPerf: Boolean,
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

    // Staggered elastic wave cascade on line advance (pure graphicsLayer translationY, zero layout)
    val waveOffsetPx = remember { Animatable(0f) }
    val baseWaveLagPx = with(density) { (distance.coerceIn(1, 3) * 2.5f).dp.toPx() }
    LaunchedEffect(cascadeGeneration) {
        if (cascadeGeneration <= 0 || isLowPerf) return@LaunchedEffect
        if (!isPast && !isActive && distance in 1..3) {
            waveOffsetPx.snapTo(baseWaveLagPx)
            delay(distance * 24L)
            waveOffsetPx.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 260f),
            )
        }
    }

    // Crisp blur-free opacity & subtle scale hierarchy matching the reference style
    val targetAlpha = when {
        isActive -> 1.0f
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
        isPast -> 0.96f
        distance == 1 -> 0.975f
        distance == 2 -> 0.96f
        distance == 3 -> 0.945f
        else -> 0.935f
    }

    val scaleState = animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (isLowPerf) {
            tween(180, easing = PeakRiffMotion.StandardEasing)
        } else {
            spring(dampingRatio = 0.84f, stiffness = 280f)
        },
        label = "lyric_scale",
    )
    val alphaState = animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(
            durationMillis = if (isLowPerf) 180 else 380,
            easing = LyricsScrollEasing,
        ),
        label = "lyric_alpha",
    )

    val interactionSource = remember { MutableInteractionSource() }
    val lineHeightSp = fontSizeSp * 1.24f

    // Background-agnostic per-item edge fade inside graphicsLayer (zero offscreen FBO, zero blur)
    val containerModifier = Modifier
        .fillMaxWidth()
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
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
        .padding(horizontal = 6.dp, vertical = 4.dp)

    if (isActive && words.isNotEmpty()) {
        val wordGap = (fontSizeSp * 0.27f).dp
        val rowGap = (fontSizeSp * 0.14f).dp
        val liftMaxPx = with(density) { 2.2.dp.toPx() }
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
        val litStyle = remember(titleLarge, fontSizeSp, lineHeightSp, litColor, glowColor, isLowPerf) {
            titleLarge.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.02).em,
                color = litColor,
                shadow = if (isLowPerf) {
                    null
                } else {
                    Shadow(
                        color = glowColor.copy(alpha = 0.44f),
                        offset = Offset.Zero,
                        blurRadius = 14f,
                    )
                },
            )
        }

        FlowRow(
            modifier = containerModifier,
            horizontalArrangement = if (centered) {
                Arrangement.spacedBy(wordGap, Alignment.CenterHorizontally)
            } else {
                Arrangement.spacedBy(wordGap, Alignment.Start)
            },
            verticalArrangement = Arrangement.spacedBy(rowGap),
        ) {
            words.forEach { word ->
                KineticSungWord(
                    word = word,
                    dimStyle = dimStyle,
                    litStyle = litStyle,
                    liftMaxPx = liftMaxPx,
                    isLowPerf = isLowPerf,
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
            modifier = containerModifier,
        )
    }
}

/**
 * Pure draw-phase word illumination: BOTH dim and radiant-glow Text layers are shaped ONCE per line.
 * Playback time is only read inside [graphicsLayer] and [drawWithContent] — zero recomposition,
 * zero HarfBuzz re-layout, and zero shadow re-rasterization per frame.
 */
@Composable
private fun KineticSungWord(
    word: LyricWord,
    dimStyle: TextStyle,
    litStyle: TextStyle,
    liftMaxPx: Float,
    isLowPerf: Boolean,
    positionProvider: () -> Long,
) {
    val duration = remember(word.startMs, word.endMs) {
        (word.endMs - word.startMs).coerceAtLeast(90L).toFloat()
    }
    val layerPaint = remember { Paint() }
    val maskColors = remember { listOf(Color.Black, Color.Transparent) }

    Box(
        modifier = Modifier.graphicsLayer {
            if (!isLowPerf) {
                val p = ((positionProvider() - word.startMs) / duration).coerceIn(0f, 1f)
                val peak = if (p in 0.001f..0.999f) sin(p * PI).toFloat() else 0f
                translationY = -liftMaxPx * (p * 0.42f + peak * 0.58f)
                val s = 1f + peak * 0.022f
                scaleX = s
                scaleY = s
            }
        },
    ) {
        // Static base dim word
        Text(text = word.text, style = dimStyle)

        // Static lit + glow word revealed smoothly in draw phase only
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
                val glowPad = 20f
                if (isLowPerf) {
                    clipRect(
                        left = -glowPad,
                        top = -glowPad,
                        right = (size.width + glowPad) * p,
                        bottom = size.height + glowPad,
                    ) {
                        this@drawWithContent.drawContent()
                    }
                } else {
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
                }
            },
        )
    }
}

@Composable
private fun InstrumentalPulseDots(
    color: Color,
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "lyric_intro_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_500),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dot_phase",
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (centered) {
            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        } else {
            Arrangement.spacedBy(8.dp, Alignment.Start)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            val dist = abs(phase - i).coerceAtMost(abs(phase - (i + 3)))
            val emphasis = (1f - dist.coerceIn(0f, 1f))
            val alpha = 0.28f + emphasis * 0.64f
            val scale = 0.82f + emphasis * 0.30f
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
