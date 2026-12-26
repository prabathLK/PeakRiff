package com.prabath.peakriff.desktop.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.desktop.audio.formatDuration
import kotlinx.coroutines.channels.Channel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

object PeakRiffIcons {
    val HomeFilled = Icons.Rounded.Home
    val HomeOutlined = Icons.Outlined.Home
    val ExploreFilled = Icons.Rounded.Explore
    val ExploreOutlined = Icons.Outlined.Explore
    val LibraryFilled = Icons.Rounded.LibraryMusic
    val LibraryOutlined = Icons.Outlined.LibraryMusic
    val SettingsFilled = Icons.Rounded.Settings
    val SettingsOutlined = Icons.Outlined.Settings

    val Play = Icons.Rounded.PlayArrow
    val Pause = Icons.Rounded.Pause
    val SkipNext = Icons.Rounded.SkipNext
    val SkipPrevious = Icons.Rounded.SkipPrevious
    val Shuffle = Icons.Rounded.Shuffle
    val Repeat = Icons.Rounded.Repeat
    val RepeatOne = Icons.Rounded.RepeatOne
    val Favorite = Icons.Rounded.Favorite
    val FavoriteBorder = Icons.Outlined.FavoriteBorder
    val Queue = Icons.AutoMirrored.Rounded.QueueMusic
    val Playlist = Icons.AutoMirrored.Rounded.PlaylistPlay
    val PlaylistAdd = Icons.AutoMirrored.Rounded.PlaylistAdd
    val Lyrics = Icons.Rounded.Lyrics
    val Equalizer = Icons.Rounded.Equalizer
    val GraphicEq = Icons.Rounded.GraphicEq
    val SleepTimer = Icons.Rounded.Bedtime
    val Download = Icons.Rounded.DownloadForOffline
    val DownloadDone = Icons.Rounded.DownloadDone
    val Downloading = Icons.Rounded.Downloading
    val Offline = Icons.Rounded.CloudOff
    val Search = Icons.Rounded.Search
    val Close = Icons.Rounded.Close
    val Back = Icons.AutoMirrored.Rounded.ArrowBack
    val ChevronRight = Icons.AutoMirrored.Rounded.KeyboardArrowRight
    val ChevronDown = Icons.Rounded.KeyboardArrowDown
    val Check = Icons.Rounded.Check
    val MoreVert = Icons.Rounded.MoreVert
    val MusicNote = Icons.Rounded.MusicNote
    val Folder = Icons.Rounded.Folder
    val Add = Icons.Rounded.Add
    val AddToQueue = Icons.Rounded.AddToQueue
    val QueuePlayNext = Icons.Rounded.QueuePlayNext
    val Delete = Icons.Rounded.DeleteOutline
    val Edit = Icons.Rounded.Edit
    val Refresh = Icons.Rounded.Refresh
    val ArrowUp = Icons.Rounded.ArrowUpward
    val ArrowDown = Icons.Rounded.ArrowDownward
    val ClearAll = Icons.Rounded.ClearAll
    val AutoAwesome = Icons.Rounded.AutoAwesome
    val Tune = Icons.Rounded.Tune
    val VolumeUp = Icons.AutoMirrored.Rounded.VolumeUp
    val VolumeOff = Icons.AutoMirrored.Rounded.VolumeOff
    val Cleaning = Icons.Rounded.CleaningServices
    val Export = Icons.Rounded.FileUpload
    val Import = Icons.Rounded.FileDownload
    val TextIncrease = Icons.Rounded.TextIncrease
    val TextDecrease = Icons.Rounded.TextDecrease
    val Restart = Icons.Rounded.RestartAlt
    val WifiOff = Icons.Rounded.WifiOff
    val Shield = Icons.Rounded.Shield
    val Lock = Icons.Rounded.Lock
    val Info = Icons.Rounded.Info
    val Insights = Icons.Rounded.Insights
    val Trophy = Icons.Rounded.EmojiEvents
    val History = Icons.Rounded.History
    val Verified = Icons.Rounded.Verified
    val Expand = Icons.Rounded.OpenInFull
    val Account = Icons.Rounded.AccountCircle
    val Login = Icons.AutoMirrored.Rounded.Login
    val Logout = Icons.AutoMirrored.Rounded.Logout
    val Sync = Icons.Rounded.Sync
    val Fullscreen = Icons.Rounded.Fullscreen
    val FullscreenExit = Icons.Rounded.FullscreenExit
    val Copy = Icons.Rounded.ContentCopy
    val Paste = Icons.Rounded.ContentPaste
    val Error = Icons.Rounded.ErrorOutline
    val Bug = Icons.Rounded.BugReport
    val OpenInNew = Icons.AutoMirrored.Rounded.OpenInNew
    val Mobile = Icons.Rounded.Smartphone
}

// ---- Backdrops ----

private data class AmbientSpec(
    val canvas: Color,
    val primary: Color,
    val deep: Color,
    val secondary: Color,
    val bloom: Color,
)

@Composable
fun PeakRiffAmbientBackdrop(modifier: Modifier = Modifier) {
    val extended = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val canvas = extended.canvas
    val dyn = palette.isDynamic
    val target = AmbientSpec(
        canvas = canvas,
        primary = if (dyn) palette.primaryGlow else canvas,
        deep = if (dyn) palette.deepGlow else canvas,
        secondary = if (dyn) palette.secondaryGlow else canvas,
        bloom = if (dyn) palette.secondaryAccent.copy(alpha = if (extended.isDark) 0.22f else 0.16f) else Color.Transparent,
    )
    var current by remember { mutableStateOf(target) }
    var previous by remember { mutableStateOf<AmbientSpec?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(target) {
        if (target != current) {
            previous = current
            current = target
            progress.snapTo(0f)
            progress.animateTo(1f, tween(PeakRiffMotion.PaletteTransitionMs, easing = FastOutSlowInEasing))
            previous = null
        }
    }

    Box(modifier = modifier) {
        previous?.let { prev -> AmbientLayer(prev) { 1f } }
        AmbientLayer(current) { if (previous != null) progress.value else 1f }
    }
}

@Composable
private fun AmbientLayer(spec: AmbientSpec, alphaProvider: () -> Float) {
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = alphaProvider() }
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val fadeEndY = h * 0.86f
                val canvasTail = if (spec.canvas == PitchBlack) Color(0xFF050505) else spec.canvas
                val verticalWash = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to spec.primary,
                        0.16f to lerp(spec.primary, spec.deep, 0.54f),
                        0.34f to spec.deep,
                        0.54f to lerp(spec.secondary, canvasTail, 0.44f),
                        0.72f to lerp(spec.secondary, canvasTail, 0.78f),
                        0.88f to lerp(canvasTail, spec.canvas, 0.65f),
                        1.00f to spec.canvas,
                    ),
                    startY = 0f,
                    endY = fadeEndY,
                )
                val topRightBloom = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to spec.bloom,
                        0.38f to spec.bloom.copy(alpha = spec.bloom.alpha * 0.42f),
                        0.72f to spec.bloom.copy(alpha = spec.bloom.alpha * 0.10f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(w * 0.86f, h * 0.10f),
                    radius = max(w, h) * 0.58f,
                )
                val washSize = size.copy(height = fadeEndY + 2f)
                onDrawBehind {
                    drawRect(color = spec.canvas)
                    drawRect(brush = verticalWash, size = washSize)
                    if (spec.bloom.alpha > 0.001f) {
                        drawRect(brush = topRightBloom)
                    }
                }
            },
    )
}

@Composable
fun PeakRiffNowPlayingBackdrop(modifier: Modifier = Modifier) {
    val extended = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val canvas = extended.canvas
    val dyn = palette.isDynamic
    val target = AmbientSpec(
        canvas = canvas,
        primary = if (dyn) lerp(canvas, palette.primaryGlow, if (extended.isDark) 0.96f else 0.90f) else canvas,
        deep = if (dyn) lerp(canvas, palette.deepGlow, if (extended.isDark) 0.88f else 0.70f) else canvas,
        secondary = if (dyn) lerp(canvas, palette.secondaryGlow, if (extended.isDark) 0.72f else 0.62f) else canvas,
        bloom = if (dyn) palette.accent.copy(alpha = if (extended.isDark) 0.34f else 0.24f) else Color.Transparent,
    )
    var current by remember { mutableStateOf(target) }
    var previous by remember { mutableStateOf<AmbientSpec?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(target) {
        if (target != current) {
            previous = current
            current = target
            progress.snapTo(0f)
            progress.animateTo(1f, tween(PeakRiffMotion.PaletteTransitionMs, easing = FastOutSlowInEasing))
            previous = null
        }
    }

    Box(modifier = modifier) {
        previous?.let { prev -> NowPlayingBackdropLayer(prev, palette.tertiaryAccent, extended.isDark, dyn) { 1f } }
        NowPlayingBackdropLayer(current, palette.tertiaryAccent, extended.isDark, dyn) { if (previous != null) progress.value else 1f }
    }
}

@Composable
private fun NowPlayingBackdropLayer(
    spec: AmbientSpec,
    tertiary: Color,
    isDark: Boolean,
    isDynamic: Boolean,
    alphaProvider: () -> Float,
) {
    val lowBloom = if (isDynamic) tertiary.copy(alpha = if (isDark) 0.22f else 0.15f) else Color.Transparent
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = alphaProvider() }
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val canvasTail = if (isDark) Color(0xFF050505) else spec.canvas
                val mainWash = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to spec.primary,
                        0.18f to lerp(spec.primary, spec.deep, 0.52f),
                        0.38f to spec.deep,
                        0.58f to lerp(spec.secondary, canvasTail, 0.34f),
                        0.76f to lerp(spec.secondary, canvasTail, 0.72f),
                        0.90f to canvasTail,
                        1.00f to spec.canvas,
                    ),
                    startY = 0f,
                    endY = h,
                )
                val spotA = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to spec.bloom,
                        0.38f to spec.bloom.copy(alpha = spec.bloom.alpha * 0.42f),
                        0.72f to spec.bloom.copy(alpha = spec.bloom.alpha * 0.10f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(w * 0.22f, h * 0.24f),
                    radius = max(w, h) * 0.58f,
                )
                val spotB = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to lowBloom,
                        0.38f to lowBloom.copy(alpha = lowBloom.alpha * 0.38f),
                        0.72f to lowBloom.copy(alpha = lowBloom.alpha * 0.09f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(w * 0.82f, h * 0.70f),
                    radius = max(w, h) * 0.56f,
                )
                onDrawBehind {
                    drawRect(spec.canvas)
                    drawRect(mainWash)
                    if (spec.bloom.alpha > 0.001f) drawRect(spotA)
                    if (lowBloom.alpha > 0.001f) drawRect(spotB)
                }
            },
    )
}

@Composable
fun PeakRiffSatinCardBackdrop(
    start: Color,
    end: Color,
    glow: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val base = Brush.linearGradient(listOf(start, end))
            val sheen = Brush.radialGradient(
                colors = listOf(glow, Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.2f),
                radius = max(size.width, size.height) * 0.85f,
            )
            val edge = Color.White.copy(alpha = if (isDark) 0.04f else 0.25f)
            onDrawBehind {
                drawRect(base)
                if (glow.alpha > 0.005f) drawRect(sheen)
                drawLine(edge, Offset(0f, 0.5f), Offset(size.width, 0.5f), strokeWidth = 1f)
            }
        },
    )
}

// ---- Pointer Touch Glow (matches Android PeakRiffTouchGlowHost) ----

private class PointerGlowSlot {
    var x: Float = 0f
    var y: Float = 0f
    var alpha: Float = 0f
    var scale: Float = 0.78f
    var held: Boolean = false
    var active: Boolean = false
}

@Composable
fun PeakRiffTouchGlowHost(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val slot = remember { PointerGlowSlot() }
    val visible = remember { mutableStateOf(false) }
    val drawTick = remember { mutableIntStateOf(0) }
    val wakeChannel = remember { Channel<Unit>(Channel.CONFLATED) }

    DisposableEffect(Unit) {
        onDispose { wakeChannel.close() }
    }

    LaunchedEffect(Unit) {
        for (ignored in wakeChannel) {
            if (!slot.active) {
                visible.value = false
                continue
            }
            visible.value = true
            var lastNanos = 0L
            while (true) {
                val alive = withFrameNanos { now ->
                    val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    lastNanos = now
                    if (slot.held) {
                        slot.alpha += (1f - slot.alpha) * (1f - exp(-dt * 18f))
                        slot.scale += (0.96f - slot.scale) * (1f - exp(-dt * 14f))
                        drawTick.intValue++
                        true
                    } else {
                        slot.alpha += (0f - slot.alpha) * (1f - exp(-dt * 6.8f))
                        slot.scale += (1.18f - slot.scale) * (1f - exp(-dt * 4.6f))
                        drawTick.intValue++
                        if (slot.alpha <= 0.006f) {
                            slot.alpha = 0f
                            slot.active = false
                            false
                        } else {
                            true
                        }
                    }
                }
                if (!alive) {
                    visible.value = false
                    break
                }
            }
        }
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val first = event.changes.firstOrNull()
                    val releasedOrExited = event.type == PointerEventType.Exit || event.type == PointerEventType.Release
                    if (first != null && !releasedOrExited && first.pressed) {
                        slot.x = first.position.x
                        slot.y = first.position.y
                        if (!slot.held) {
                            slot.alpha = 0.42f
                            slot.scale = 0.76f
                        }
                        slot.held = true
                        slot.active = true
                        wakeChannel.trySend(Unit)
                    } else if (slot.held) {
                        slot.held = false
                        wakeChannel.trySend(Unit)
                    }
                }
            }
        },
    ) {
        content()
        if (visible.value) {
            val palette = PeakRiffTheme.palette
            val isDark = PeakRiffTheme.colors.isDark
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { }
                    .drawWithCache {
                        val r = 114.dp.toPx()
                        val peak = if (isDark) 0.26f else 0.18f
                        val brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to palette.accent.copy(alpha = peak),
                                0.28f to palette.accent.copy(alpha = peak * 0.65f),
                                0.54f to palette.secondaryAccent.copy(alpha = peak * 0.30f),
                                1.00f to Color.Transparent,
                            ),
                            center = Offset.Zero,
                            radius = r,
                        )
                        onDrawBehind {
                            drawTick.intValue
                            if (slot.active && slot.alpha > 0.006f) {
                                withTransform({
                                    translate(slot.x, slot.y)
                                    scale(slot.scale, slot.scale, pivot = Offset.Zero)
                                }) {
                                    drawCircle(brush = brush, radius = r, alpha = slot.alpha.coerceIn(0f, 1f), center = Offset.Zero)
                                }
                            }
                        }
                    },
            )
        }
    }
}

// ---- Alpha-Masked Scroll Fades (Zero Black Bars) ----

@Composable
fun Modifier.horizontalFadeEdge(listState: LazyListState, edgeWidth: Dp = 28.dp): Modifier {
    val start by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val end by remember(listState) { derivedStateOf { listState.canScrollForward } }
    return horizontalFadeEdge(start, end, edgeWidth)
}

@Composable
fun Modifier.horizontalFadeEdge(scrollState: ScrollState, edgeWidth: Dp = 28.dp): Modifier {
    val start by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    val end by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    return horizontalFadeEdge(start, end, edgeWidth)
}

@Composable
fun Modifier.horizontalFadeEdge(fadeStart: Boolean, fadeEnd: Boolean, edgeWidth: Dp = 28.dp): Modifier {
    val ls = animateFloatAsState(if (fadeStart) 1f else 0f, tween(180), label = "h_fade_l")
    val rs = animateFloatAsState(if (fadeEnd) 1f else 0f, tween(180), label = "h_fade_r")
    return this
        .graphicsLayer {
            compositingStrategy = if (ls.value > 0.005f || rs.value > 0.005f) {
                CompositingStrategy.Offscreen
            } else {
                CompositingStrategy.Auto
            }
        }
        .drawWithCache {
            val w = size.width
            val h = size.height
            val edgePx = edgeWidth.toPx().coerceIn(0f, w * 0.40f)
            val leftMask = if (edgePx > 0.5f) {
                Brush.horizontalGradient(
                    colorStops = arrayOf(0f to Color.Black, 0.42f to Color.Black.copy(alpha = 0.54f), 1f to Color.Transparent),
                    startX = 0f,
                    endX = edgePx,
                )
            } else null
            val rightMask = if (edgePx > 0.5f) {
                Brush.horizontalGradient(
                    colorStops = arrayOf(0f to Color.Transparent, 0.58f to Color.Black.copy(alpha = 0.54f), 1f to Color.Black),
                    startX = w - edgePx,
                    endX = w,
                )
            } else null
            val edgeSize = Size(edgePx, h)
            val rightTop = Offset(w - edgePx, 0f)
            onDrawWithContent {
                drawContent()
                if (ls.value > 0.005f && leftMask != null) {
                    drawRect(leftMask, Offset.Zero, edgeSize, alpha = ls.value, blendMode = BlendMode.DstOut)
                }
                if (rs.value > 0.005f && rightMask != null) {
                    drawRect(rightMask, rightTop, edgeSize, alpha = rs.value, blendMode = BlendMode.DstOut)
                }
            }
        }
}

fun Modifier.verticalFadeEdge(edgeFraction: Float = 0.17f): Modifier {
    val clamped = edgeFraction.coerceIn(0.06f, 0.35f)
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithCache {
            val mask = Brush.verticalGradient(
                0.00f to Color.Transparent,
                clamped to Color.Black,
                (1f - clamped) to Color.Black,
                1.00f to Color.Transparent,
            )
            onDrawWithContent {
                drawContent()
                drawRect(brush = mask, blendMode = BlendMode.DstIn)
            }
        }
}

// ---- Core PeakRiff Components ----

/**
 * 100% exact replica of the mobile launcher icon (`ic_launcher_background.xml` + `ic_launcher_foreground.xml`):
 * 108x108 linear gradient (0,0)->(108,108) and exact foreground vector paths cropped to the 72x72 (18..90) viewport.
 */
@Composable
fun PeakRiffLogoMark(modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val shape = RoundedCornerShape(size * 0.25f)
    Canvas(modifier = modifier.size(size).clip(shape)) {
        val scale = this.size.minDimension / 72f
        val tx = -18f * scale
        val ty = -18f * scale
        val grad = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to PeakRiffLogoStart,
                0.5f to PeakRiffAccentPrimary,
                1.0f to PeakRiffAccentSecondary,
            ),
            start = Offset(tx, ty),
            end = Offset(tx + 108f * scale, ty + 108f * scale),
        )
        drawRect(brush = grad)

        val bw = 7f * scale
        val r = CornerRadius(bw / 2f, bw / 2f)
        drawRoundRect(
            color = Color(0xB8FFFFFF),
            topLeft = Offset(tx + 29f * scale, ty + 53f * scale),
            size = Size(bw, 21f * scale),
            cornerRadius = r,
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(tx + 72f * scale, ty + 47f * scale),
            size = Size(bw, 27f * scale),
            cornerRadius = r,
        )
        val peakPath = Path().apply {
            moveTo(tx + 40f * scale, ty + 70f * scale)
            lineTo(tx + 50f * scale, ty + 36f * scale)
            lineTo(tx + 57.5f * scale, ty + 58f * scale)
            lineTo(tx + 63f * scale, ty + 45f * scale)
            lineTo(tx + 68f * scale, ty + 70f * scale)
        }
        drawPath(
            path = peakPath,
            color = Color.White,
            style = Stroke(width = 6.4f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * Sleek desktop pill slider matching the mobile `PeakRiffPillSlider` (gradient active track,
 * expands gently with a smooth thumb on hover or drag, compact vertical height with zero M3 bloat).
 */
@Composable
fun PeakRiffPillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
    touchHeight: Dp = 24.dp,
    restTrackHeight: Dp = 5.dp,
    activeTrackHeight: Dp = 8.dp,
    enabled: Boolean = true,
) {
    val palette = PeakRiffTheme.palette
    val colors = PeakRiffTheme.colors
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    val displayed = if (isDragging) dragFraction else value.coerceIn(0f, 1f)
    val engaged = (hovered || isDragging) && enabled

    val trackHeight by animateDpAsState(
        targetValue = if (engaged) activeTrackHeight else restTrackHeight,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "ds_th",
    )
    val thumbRadius by animateDpAsState(
        targetValue = when {
            isDragging -> 7.dp
            engaged -> 5.5.dp
            else -> 0.dp
        },
        animationSpec = PeakRiffMotion.bouncySpring(),
        label = "ds_tr",
    )
    val inactiveColor = if (colors.isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.14f)
    val activeStart = palette.accent
    val activeEnd = palette.secondaryAccent
    val thumbColor = palette.onAccent

    Box(
        modifier = modifier
            .height(touchHeight)
            .hoverable(interaction)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    val startFrac = (down.position.x / widthPx).coerceIn(0f, 1f)
                    dragFraction = startFrac
                    latestOnChange(startFrac)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            val frac = (change.position.x / widthPx).coerceIn(0f, 1f)
                            dragFraction = frac
                            latestOnChange(frac)
                        }
                    } finally {
                        isDragging = false
                        latestOnFinished()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(touchHeight)) {
            val barH = trackHeight.toPx()
            val top = (size.height - barH) / 2f
            val corner = CornerRadius(barH / 2f, barH / 2f)
            drawRoundRect(color = inactiveColor, topLeft = Offset(0f, top), size = Size(size.width, barH), cornerRadius = corner)
            if (displayed > 0.002f) {
                val filledW = (size.width * displayed).coerceIn(barH.coerceAtMost(size.width), size.width)
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(activeStart, activeEnd)),
                    topLeft = Offset(0f, top),
                    size = Size(filledW, barH),
                    cornerRadius = corner,
                )
            }
            val r = thumbRadius.toPx()
            if (r > 0.4f) {
                val cx = (size.width * displayed).coerceIn(r, (size.width - r).coerceAtLeast(r))
                drawCircle(color = activeEnd, radius = r + 1.4.dp.toPx(), center = Offset(cx, size.height / 2f))
                drawCircle(color = thumbColor, radius = r, center = Offset(cx, size.height / 2f))
            }
        }
    }
}

private val SignedInDotColor = Color(0xFF22C55E)

@Composable
fun PeakRiffAccountAvatar(
    profile: AccountProfile?,
    size: Dp = 30.dp,
    showOnlineDot: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val initial = profile?.displayName?.trim()?.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.accent, palette.secondaryAccent)))
                .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (initial != null) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = (size.value * 0.44f).coerceIn(11f, 22f).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.onAccent,
                    maxLines = 1,
                )
            } else {
                Icon(PeakRiffIcons.Account, null, tint = palette.onAccent, modifier = Modifier.size(size * 0.62f))
            }
            val avatarUrl = profile?.avatarUrl
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = profile.displayName.ifBlank { "Account avatar" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            }
        }
        if (showOnlineDot) {
            val dot = (size * 0.30f).coerceIn(8.dp, 12.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dot)
                    .clip(CircleShape)
                    .background(colors.canvas)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(SignedInDotColor),
            )
        }
    }
}

@Composable
fun PeakRiffCard(
    modifier: Modifier = Modifier,
    shape: Shape = PeakRiffShapes.Card,
    containerColor: Color = PeakRiffTheme.colors.cardPrimary,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val defaultBorder = when {
        borderColor != null -> BorderStroke(1.dp, borderColor)
        !colors.isDark -> BorderStroke(0.5.dp, colors.outlineSubtle)
        else -> null
    }
    if (onClick == null) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = defaultBorder,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
        }
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 0.982f
            hovered -> 1.006f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.gentleBounceSpring(),
        label = "card_s",
    )
    val resolvedBg by animateColorAsState(
        targetValue = if (hovered || pressed) lerp(containerColor, colors.cardElevated, 0.55f) else containerColor,
        animationSpec = tween(150),
        label = "card_bg",
    )
    val resolvedBorder = borderColor?.let {
        val accent = PeakRiffTheme.palette.accent
        BorderStroke(1.dp, if (hovered || pressed) lerp(it, accent, 0.36f) else it)
    } ?: if (!colors.isDark) BorderStroke(0.5.dp, colors.outlineSubtle) else null

    Box(
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
            shape = shape,
            color = resolvedBg,
            border = resolvedBorder,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun PeakRiffPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = PeakRiffTheme.palette.accent,
    contentColor: Color = PeakRiffTheme.palette.onAccent,
    borderColor: Color? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(
        targetValue = when {
            pressed && enabled -> 0.94f
            hovered && enabled -> 1.025f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.bouncySpring(),
        label = "btn_s",
    )
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = if (enabled) 1f else 0.45f
                },
            shape = CircleShape,
            color = containerColor,
            border = borderColor?.let { BorderStroke(1.dp, it) },
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (icon != null) {
                    Icon(icon, null, tint = contentColor, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun PeakRiffPillIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    containerColor: Color = PeakRiffTheme.colors.pillSurface,
    contentColor: Color = PeakRiffTheme.colors.textPrimary,
    borderColor: Color? = PeakRiffTheme.colors.outlineSubtle,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 0.91f
            hovered -> 1.05f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.bouncySpring(),
        label = "ibtn_s",
    )
    Box(
        modifier = modifier
            .size(size)
            .pointerHoverIcon(PointerIcon.Hand)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
            shape = CircleShape,
            color = containerColor,
            border = borderColor?.let { BorderStroke(1.dp, it) },
            tonalElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription, tint = contentColor, modifier = Modifier.size(iconSize))
            }
        }
    }
}

@Composable
fun PeakRiffPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 0.94f
            hovered -> 1.03f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.bouncySpring(),
        label = "chip_s",
    )
    val bg by animateColorAsState(
        when {
            selected -> palette.pillTint
            hovered -> colors.cardElevated
            else -> colors.cardElevated.copy(alpha = if (colors.isDark) 0.56f else 0.86f)
        },
        tween(160),
        label = "chip_bg",
    )
    val fg by animateColorAsState(if (selected) palette.accent else colors.textSecondary, tween(160), label = "chip_fg")

    Row(
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = fg, modifier = Modifier.size(15.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun PeakRiffBadgePill(
    text: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    containerColor: Color = PeakRiffTheme.colors.cardElevated,
    contentColor: Color = PeakRiffTheme.colors.textPrimary,
    borderColor: Color = PeakRiffTheme.colors.outlineSubtle,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = contentColor, modifier = Modifier.size(14.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = contentColor, maxLines = 1)
    }
}

@Composable
fun PeakRiffSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = PeakRiffTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun TrackArtwork(
    artworkUri: String?,
    primarySeed: Long = 0xFF5B6CFFL,
    secondarySeed: Long = 0xFF1EC8A5L,
    tertiarySeed: Long = 0xFF9333EAL,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    shape: Shape = PeakRiffShapes.ArtworkSmall,
    iconSize: Dp = 22.dp,
) {
    val gradient = remember(primarySeed, secondarySeed, tertiarySeed) {
        Brush.linearGradient(listOf(Color(primarySeed), Color(secondarySeed), Color(tertiarySeed)))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(gradient),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = PeakRiffIcons.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(iconSize),
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleOverride: String? = null,
    indexBadge: Int? = null,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 0.982f
            hovered -> 1.006f
            else -> 1f
        },
        animationSpec = PeakRiffMotion.gentleBounceSpring(),
        label = "row_s",
    )
    val rowBg by animateColorAsState(
        targetValue = when {
            isActive -> palette.pillTint.copy(alpha = 0.50f)
            hovered -> colors.cardElevated.copy(alpha = 0.65f)
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "row_bg",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick, onLongClick = onMoreClick),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
            shape = RoundedCornerShape(14.dp),
            color = rowBg,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            if (indexBadge != null) {
                Text(
                    text = "$indexBadge",
                    style = TabularNumberStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isActive) palette.accent else colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(24.dp),
                )
            }
            Box(contentAlignment = Alignment.Center) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    primarySeed = track.primarySeed,
                    secondarySeed = track.secondarySeed,
                    tertiarySeed = track.tertiarySeed,
                    contentDescription = track.title,
                    modifier = Modifier.size(46.dp),
                    shape = PeakRiffShapes.ArtworkSmall,
                    iconSize = 18.dp,
                )
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(PeakRiffShapes.ArtworkSmall)
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White, barCount = 3)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isActive) palette.accent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleOverride ?: track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
            if (track.durationMs > 0L) {
                Text(
                    text = formatDuration(track.durationMs),
                    style = TabularNumberStyle,
                    color = colors.textMuted,
                )
            }
            PeakRiffPillIconButton(
                icon = PeakRiffIcons.MoreVert,
                contentDescription = "Options",
                onClick = onMoreClick,
                size = 32.dp,
                iconSize = 17.dp,
                containerColor = Color.Transparent,
                contentColor = colors.textMuted,
                borderColor = null,
            )
            }
        }
    }
}

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = PeakRiffTheme.palette.onAccent,
    barCount: Int = 3,
    barWidth: Dp = 2.8.dp,
    maxHeight: Dp = 14.dp,
    spacing: Dp = 2.2.dp,
) {
    val totalWidth = barWidth * barCount + spacing * (barCount - 1)
    if (!isPlaying) {
        Canvas(modifier = modifier.size(totalWidth, maxHeight)) {
            val bw = barWidth.toPx()
            val sp = spacing.toPx()
            val r = CornerRadius(bw / 2f, bw / 2f)
            val idle = floatArrayOf(0.38f, 0.72f, 0.48f, 0.34f)
            for (i in 0 until barCount) {
                val h = size.height * idle[i % idle.size]
                drawRoundRect(color, Offset(i * (bw + sp), size.height - h), Size(bw, h), r)
            }
        }
        return
    }
    val infinite = rememberInfiniteTransition(label = "eq")
    val phase = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "eq_p",
    )
    Canvas(modifier = modifier.size(totalWidth, maxHeight)) {
        val bw = barWidth.toPx()
        val sp = spacing.toPx()
        val r = CornerRadius(bw / 2f, bw / 2f)
        val p = phase.value
        for (i in 0 until barCount) {
            val wave = abs(sin(p * (1f + i * 0.28f) + i * 1.15f))
            val h = size.height * (0.24f + 0.76f * wave)
            drawRoundRect(color, Offset(i * (bw + sp), size.height - h), Size(bw, h), r)
        }
    }
}

@Composable
fun PeakRiffPulseBars(
    isPlaying: Boolean,
    accent: Color = PeakRiffTheme.palette.accent,
    secondary: Color = PeakRiffTheme.palette.secondaryAccent,
    barCount: Int = 9,
    barWidth: Dp = 3.dp,
    barSpacing: Dp = 3.dp,
    maxHeight: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    val totalWidth = barWidth * barCount + barSpacing * (barCount - 1)
    if (!isPlaying) {
        Canvas(modifier = modifier.size(totalWidth, maxHeight)) {
            val bw = barWidth.toPx()
            val sp = barSpacing.toPx()
            val r = CornerRadius(bw / 2f, bw / 2f)
            for (i in 0 until barCount) {
                val centerFactor = 1f - abs(i - (barCount - 1) / 2f) / ((barCount + 1) / 2f)
                val bh = size.height * (0.20f + 0.24f * centerFactor)
                val c = lerp(accent, secondary, i.toFloat() / (barCount - 1).coerceAtLeast(1))
                drawRoundRect(c, Offset(i * (bw + sp), (size.height - bh) / 2f), Size(bw, bh), r)
            }
        }
        return
    }
    val energyProvider = LocalAudioEnergyProvider.current
    val infinite = rememberInfiniteTransition(label = "pulse")
    val phase = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse_p",
    )
    Canvas(modifier = modifier.size(totalWidth, maxHeight)) {
        val bw = barWidth.toPx()
        val sp = barSpacing.toPx()
        val r = CornerRadius(bw / 2f, bw / 2f)
        val energy = if (isPlaying) energyProvider().coerceIn(0.18f, 1f) else 0.14f
        val p = if (isPlaying) phase.value else 0f
        for (i in 0 until barCount) {
            val centerFactor = 1f - abs(i - (barCount - 1) / 2f) / ((barCount + 1) / 2f)
            val wave = if (isPlaying) abs(sin(p * (1f + (i % 3) * 0.35f) + i * 0.85f)) else 0.4f
            val frac = (0.18f + 0.82f * energy * (0.45f + 0.55f * wave) * (0.55f + 0.45f * centerFactor)).coerceIn(0.15f, 1f)
            val bh = size.height * frac
            val c = lerp(accent, secondary, i.toFloat() / (barCount - 1).coerceAtLeast(1))
            drawRoundRect(c, Offset(i * (bw + sp), (size.height - bh) / 2f), Size(bw, bh), r)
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
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    PeakRiffCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(28.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier.size(54.dp).clip(CircleShape).background(palette.pillTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = palette.accent, modifier = Modifier.size(26.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary, textAlign = TextAlign.Center)
            Text(description, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, textAlign = TextAlign.Center)
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(Modifier.height(4.dp))
                PeakRiffPillButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}
