package com.prabath.peakriff.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.LocalPerformanceClass
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeakRiffCollapsibleTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    isCompactHeight: Boolean = false,
    expandedTopContent: @Composable () -> Unit = {},
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = PeakRiffTheme.colors
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val state = scrollBehavior.state
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val statusBarTopPx = with(density) { statusBarTop.roundToPx() }
    val featherDp = 28.dp
    val featherPx = with(density) { featherDp.roundToPx() }

    if (isCompactHeight) {
        SideEffect {
            if (state.heightOffsetLimit != 0f) state.heightOffsetLimit = 0f
        }
        val compactThresholdPx = with(density) { 28.dp.toPx() }
        val rowHeight = 56.dp
        val rowHeightPx = with(density) { rowHeight.roundToPx() }
        val totalBarPx = statusBarTopPx + rowHeightPx

        Layout(
            modifier = modifier.fillMaxWidth(),
            content = {
                SeamlessTopBarBackdrop(
                    featherDp = featherDp,
                    alphaProvider = { ((-state.contentOffset) / compactThresholdPx).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxSize()
                        .layoutId(SLOT_BACKDROP),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .padding(horizontal = 4.dp)
                        .layoutId(SLOT_COMPACT_ROW),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.Center) { navigationIcon() }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        content = actions,
                    )
                }
            },
        ) { measurables, constraints ->
            val totalWidth = constraints.maxWidth
            val backdropPlaceable = measurables.first { it.layoutId == SLOT_BACKDROP }
                .measure(Constraints.fixed(totalWidth, totalBarPx + featherPx))
            val rowPlaceable = measurables.first { it.layoutId == SLOT_COMPACT_ROW }
                .measure(Constraints.fixed(totalWidth, rowHeightPx))
            layout(totalWidth, totalBarPx) {
                backdropPlaceable.placeRelative(0, 0)
                rowPlaceable.placeRelative(0, statusBarTopPx)
            }
        }
        return
    }

    val collapsedHeight = 60.dp
    val expandedHeight = if (fontScale > 1.3f) 144.dp else 132.dp
    val collapseRangePx = with(density) { (expandedHeight - collapsedHeight).toPx() }
    val collapsedHeightPx = with(density) { collapsedHeight.toPx() }

    SideEffect {
        if (state.heightOffsetLimit != -collapseRangePx) {
            state.heightOffsetLimit = -collapseRangePx
            if (state.heightOffset < -collapseRangePx) {
                state.heightOffset = -collapseRangePx
            }
        }
    }

    val contentThresholdPx = with(density) { 36.dp.toPx() }

    val expandedFontSp = if (fontScale > 1.3f) 28f else 32f
    val collapsedFontSp = 20f
    val collapsedScale = collapsedFontSp / expandedFontSp

    val horizontalPadPx = with(density) { 18.dp.toPx() }
    val navStartPx = with(density) { 6.dp.toPx() }
    val navGapPx = with(density) { 8.dp.toPx() }
    val actionsGapPx = with(density) { 10.dp.toPx() }
    val expandedBottomPadPx = with(density) { 14.dp.toPx() }

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            SeamlessTopBarBackdrop(
                featherDp = featherDp,
                alphaProvider = {
                    val fraction = state.collapsedFraction.coerceIn(0f, 1f)
                    val contentAlpha = ((-state.contentOffset) / contentThresholdPx).coerceIn(0f, 1f)
                    max(fraction * 1.15f, contentAlpha).coerceIn(0f, 1f)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .layoutId(SLOT_BACKDROP),
            )
            Box(
                modifier = Modifier.layoutId(SLOT_NAV),
                contentAlignment = Alignment.Center,
            ) {
                navigationIcon()
            }
            Box(
                modifier = Modifier.layoutId(SLOT_EXPANDED_TOP),
                contentAlignment = Alignment.CenterStart,
            ) {
                expandedTopContent()
            }
            Row(
                modifier = Modifier.layoutId(SLOT_ACTIONS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                content = actions,
            )
            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    (fadeIn(tween(240, easing = PeakRiffMotion.PageSlideEasing)) +
                        slideInVertically(tween(240, easing = PeakRiffMotion.PageSlideEasing)) { it / 6 })
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "top_bar_title",
                modifier = Modifier.layoutId(SLOT_TITLE),
            ) { currentTitle ->
                Text(
                    text = currentTitle,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = expandedFontSp.sp,
                        lineHeight = (expandedFontSp * 1.30f).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4f).sp,
                    ),
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) { measurables, constraints ->
        val fraction = state.collapsedFraction.coerceIn(0f, 1f)
        val expandedTopAlpha = (1f - fraction * 2.4f).coerceIn(0f, 1f)
        val currentHeightPx = (collapsedHeightPx + collapseRangePx * (1f - fraction)).roundToInt()
        val totalWidth = constraints.maxWidth
        val rowMaxH = collapsedHeightPx.roundToInt()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)

        val navPlaceable = measurables.first { it.layoutId == SLOT_NAV }
            .measure(loose.copy(maxHeight = rowMaxH))
        val actionsPlaceable = measurables.first { it.layoutId == SLOT_ACTIONS }
            .measure(loose.copy(maxHeight = rowMaxH))

        val hasNav = navPlaceable.width > 0
        val expandedTopStart = if (hasNav) navStartPx + navPlaceable.width + navGapPx else horizontalPadPx
        val expandedTopMaxW = (totalWidth - expandedTopStart - actionsPlaceable.width - actionsGapPx)
            .roundToInt()
            .coerceAtLeast(0)
        val expandedTopPlaceable = measurables.first { it.layoutId == SLOT_EXPANDED_TOP }
            .measure(loose.copy(maxWidth = expandedTopMaxW, maxHeight = rowMaxH))

        val scale = lerp(1f, collapsedScale, fraction)
        val expandedStart = horizontalPadPx
        val collapsedStart = if (hasNav) navStartPx + navPlaceable.width + navGapPx else horizontalPadPx
        val expandedAvailW = (totalWidth - expandedStart - horizontalPadPx).coerceAtLeast(80f)
        val collapsedAvailW = (totalWidth - collapsedStart - actionsPlaceable.width - actionsGapPx)
            .coerceAtLeast(60f)
        val targetVisualW = lerp(expandedAvailW, collapsedAvailW, fraction)
        val titleMeasureMaxW = (targetVisualW / scale).roundToInt().coerceAtLeast(1)

        val titlePlaceable = measurables.first { it.layoutId == SLOT_TITLE }
            .measure(loose.copy(maxWidth = titleMeasureMaxW, maxHeight = constraints.maxHeight))

        val contentHeight = max(currentHeightPx, rowMaxH)
        val totalBarHeight = statusBarTopPx + contentHeight
        val backdropPlaceable = measurables.first { it.layoutId == SLOT_BACKDROP }
            .measure(Constraints.fixed(totalWidth, totalBarHeight + featherPx))

        layout(totalWidth, totalBarHeight) {
            backdropPlaceable.placeRelative(0, 0)
            if (hasNav) {
                navPlaceable.placeRelative(
                    x = navStartPx.roundToInt(),
                    y = statusBarTopPx + ((collapsedHeightPx - navPlaceable.height) / 2f).roundToInt(),
                )
            }
            if (expandedTopPlaceable.width > 0 && expandedTopAlpha > 0.01f) {
                expandedTopPlaceable.placeRelativeWithLayer(
                    x = expandedTopStart.roundToInt(),
                    y = statusBarTopPx + ((collapsedHeightPx - expandedTopPlaceable.height) / 2f).roundToInt(),
                ) {
                    alpha = expandedTopAlpha
                    translationY = -fraction * 10f
                }
            }
            actionsPlaceable.placeRelative(
                x = (totalWidth - actionsPlaceable.width).coerceAtLeast(0),
                y = statusBarTopPx + ((collapsedHeightPx - actionsPlaceable.height) / 2f).roundToInt(),
            )

            val titleX = lerp(expandedStart, collapsedStart, fraction)
            val expandedCenterY = (contentHeight - expandedBottomPadPx - titlePlaceable.height / 2f)
                .coerceAtLeast(collapsedHeightPx / 2f)
            val collapsedCenterY = collapsedHeightPx / 2f
            val titleCenterY = lerp(expandedCenterY, collapsedCenterY, fraction)
            val titleY = statusBarTopPx + titleCenterY - titlePlaceable.height / 2f

            titlePlaceable.placeRelativeWithLayer(
                x = titleX.roundToInt(),
                y = titleY.roundToInt(),
            ) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
        }
    }
}

/**
 * Matches [com.prabath.peakriff.core.designsystem.theme.PeakRiffAmbientBackdrop] at the exact
 * top-of-screen coordinates and feathers smoothly into transparency below the bar with no divider
 * line or seam.
 */
@Composable
private fun SeamlessTopBarBackdrop(
    featherDp: Dp,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
    val windowSize = LocalWindowInfo.current.containerSize
    val screenW = windowSize.width.toFloat().coerceAtLeast(1f)
    val screenH = windowSize.height.toFloat().coerceAtLeast(1f)
    val canvas = colors.canvas
    val isDark = colors.isDark
    val dyn = palette.isDynamic
    val primary = if (dyn) palette.primaryGlow else canvas
    val deep = if (dyn) palette.deepGlow else canvas
    val secondary = if (dyn) palette.secondaryGlow else canvas
    val useBloomMask = dyn && !isLowPerf
    val bloom = if (useBloomMask) {
        palette.secondaryAccent.copy(alpha = if (isDark) 0.22f else 0.16f)
    } else {
        Color.Transparent
    }

    Spacer(
        modifier = modifier
            .graphicsLayer {
                alpha = alphaProvider().coerceIn(0f, 1f)
                compositingStrategy = if (useBloomMask) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
            }
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val totalH = size.height.coerceAtLeast(1f)
                val featherPx = featherDp.toPx().coerceAtMost(totalH * 0.5f)
                val barH = (totalH - featherPx).coerceAtLeast(1f)
                val barFrac = (barH / totalH).coerceIn(0.05f, 0.99f)
                val rem = 1f - barFrac
                val fullW = max(screenW, w)
                val fullH = max(screenH, totalH)
                val fadeEndY = fullH * 0.68f

                if (useBloomMask) {
                    val verticalWash = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to primary,
                            0.30f to deep,
                            0.62f to secondary,
                            1.00f to canvas,
                        ),
                        startY = 0f,
                        endY = fadeEndY,
                    )
                    val topRightBloom = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to bloom,
                            0.55f to bloom.copy(alpha = bloom.alpha * 0.26f),
                            1.0f to Color.Transparent,
                        ),
                        center = Offset(w - fullW * 0.12f, fullH * 0.08f),
                        radius = max(fullW, fullH) * 0.56f,
                    )
                    val maskBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Black,
                            barFrac to Color.Black,
                            (barFrac + rem * 0.35f) to Color.Black.copy(alpha = 0.72f),
                            (barFrac + rem * 0.72f) to Color.Black.copy(alpha = 0.24f),
                            1.00f to Color.Transparent,
                        ),
                        startY = 0f,
                        endY = totalH,
                    )
                    val washSize = Size(w, fadeEndY + 2f)
                    onDrawBehind {
                        if (alphaProvider() <= 0.005f) return@onDrawBehind
                        drawRect(color = canvas)
                        drawRect(brush = verticalWash, size = washSize)
                        drawRect(brush = topRightBloom, size = washSize)
                        drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                    }
                } else {
                    fun sampleWash(yPx: Float): Color {
                        if (!dyn) return canvas
                        val t = (yPx / fadeEndY).coerceIn(0f, 1f)
                        return when {
                            t <= 0.30f -> lerp(primary, deep, t / 0.30f)
                            t <= 0.62f -> lerp(deep, secondary, (t - 0.30f) / 0.32f)
                            else -> lerp(secondary, canvas, (t - 0.62f) / 0.38f)
                        }
                    }
                    val midY = barH + featherPx * 0.35f
                    val lowY = barH + featherPx * 0.72f
                    val barBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to sampleWash(0f),
                            barFrac to sampleWash(barH),
                            (barFrac + rem * 0.35f) to sampleWash(midY).copy(alpha = 0.72f),
                            (barFrac + rem * 0.72f) to sampleWash(lowY).copy(alpha = 0.24f),
                            1.00f to sampleWash(totalH).copy(alpha = 0f),
                        ),
                        startY = 0f,
                        endY = totalH,
                    )
                    onDrawBehind {
                        if (alphaProvider() <= 0.005f) return@onDrawBehind
                        drawRect(brush = barBrush, size = size)
                    }
                }
            },
    )
}

private const val SLOT_BACKDROP = "top_bar_backdrop"
private const val SLOT_COMPACT_ROW = "top_bar_compact_row"
private const val SLOT_NAV = "top_bar_nav"
private const val SLOT_EXPANDED_TOP = "top_bar_expanded_top"
private const val SLOT_ACTIONS = "top_bar_actions"
private const val SLOT_TITLE = "top_bar_title"
