package com.prabath.peakriff.core.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prabath.peakriff.core.designsystem.component.PeakRiffLogoMark
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.ui.R
import com.prabath.peakriff.core.ui.model.TopLevelDestination

@Composable
fun FloatingPillBottomBar(
    currentDestination: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val fontScale = LocalDensity.current.fontScale
    val destinations = TopLevelDestination.entries
    val selectedIndex = destinations.indexOf(currentDestination).coerceAtLeast(0)

    val dockBg = if (colors.isDark) {
        lerp(Color(0xFF0E0E13), palette.primaryGlow, if (palette.isDynamic) 0.16f else 0f)
    } else {
        lerp(Color(0xFFFFFFFF), palette.primaryGlow, if (palette.isDynamic) 0.08f else 0f)
    }
    val dockBorder = remember(palette.isDynamic, palette.accent, palette.secondaryAccent, colors.isDark, colors.outline) {
        if (palette.isDynamic) {
            Brush.horizontalGradient(
                listOf(
                    colors.outline,
                    palette.accent.copy(alpha = if (colors.isDark) 0.42f else 0.30f),
                    palette.secondaryAccent.copy(alpha = if (colors.isDark) 0.34f else 0.24f),
                    colors.outline,
                ),
            )
        } else {
            Brush.horizontalGradient(listOf(colors.outline, colors.outline))
        }
    }
    val indicatorFill = remember(palette.accent, palette.secondaryAccent, colors.isDark) {
        Brush.linearGradient(
            listOf(
                palette.accent.copy(alpha = if (colors.isDark) 0.24f else 0.18f),
                palette.secondaryAccent.copy(alpha = if (colors.isDark) 0.16f else 0.12f),
            ),
        )
    }

    Surface(
        modifier = modifier
            .widthIn(max = 500.dp)
            .fillMaxWidth()
            .height(64.dp),
        shape = RoundedCornerShape(30.dp),
        color = dockBg,
        border = BorderStroke(1.dp, dockBorder),
        tonalElevation = 0.dp,
        shadowElevation = if (colors.isDark) 0.dp else 3.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            val density = LocalDensity.current
            val count = destinations.size
            val tabWidth = maxWidth / count
            val tabWidthPx = with(density) { tabWidth.toPx() }
            val showLabels = maxWidth >= 260.dp && fontScale <= 1.6f
            val indicatorX = animateFloatAsState(
                targetValue = tabWidthPx * selectedIndex,
                animationSpec = PeakRiffMotion.tabIndicatorSpring(),
                label = "nav_indicator",
            )
            val indicatorBorder = palette.accent.copy(alpha = if (colors.isDark) 0.50f else 0.36f)

            Box(
                modifier = Modifier
                    .graphicsLayer { translationX = indicatorX.value }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(indicatorFill)
                    .border(0.9.dp, indicatorBorder, RoundedCornerShape(24.dp)),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { destination ->
                    BottomDockItem(
                        destination = destination,
                        selected = destination == currentDestination,
                        showLabel = showLabels,
                        onClick = { onSelect(destination) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomDockItem(
    destination: TopLevelDestination,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val label = stringResource(destination.labelRes)
    val interactionSource = remember { MutableInteractionSource() }

    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 0.96f,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 460f),
        label = "nav_icon_scale",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            if (colors.isDark) lerp(palette.accent, Color.White, 0.25f) else palette.accent
        } else {
            colors.textSecondary
        },
        animationSpec = tween(180),
        label = "nav_color",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .semantics(mergeDescendants = true) {
                this.selected = selected
                this.contentDescription = label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = {
                    if (!selected) {
                        haptics.toggle()
                        onClick()
                    }
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FloatingPillNavigationRail(
    currentDestination: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
    expanded: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    Surface(
        modifier = modifier.widthIn(min = 72.dp, max = if (expanded) 216.dp else 80.dp),
        shape = PeakRiffShapes.Sheet,
        color = colors.floatingBar,
        border = BorderStroke(1.dp, colors.outline),
        tonalElevation = 0.dp,
        shadowElevation = if (colors.isDark) 0.dp else 3.dp,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (expanded) 6.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center,
            ) {
                PeakRiffLogoMark(size = 40.dp)
                if (expanded) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.common_brand_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            TopLevelDestination.entries.forEach { destination ->
                val isSelected = destination == currentDestination
                val label = stringResource(destination.labelRes)
                val bg = if (isSelected) palette.accent.copy(alpha = if (colors.isDark) 0.24f else 0.18f) else Color.Transparent
                val fg = if (isSelected) {
                    if (colors.isDark) lerp(palette.accent, Color.White, 0.22f) else palette.accent
                } else {
                    colors.textSecondary
                }
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.10f else 1f,
                    animationSpec = PeakRiffMotion.snappySpring(),
                    label = "rail_scale",
                )

                Row(
                    modifier = Modifier
                        .then(if (expanded) Modifier.fillMaxWidth() else Modifier)
                        .defaultMinSize(minWidth = 50.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .background(bg)
                        .then(
                            if (isSelected) {
                                Modifier.border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape)
                            } else {
                                Modifier
                            },
                        )
                        .semantics(mergeDescendants = true) {
                            this.selected = isSelected
                            this.contentDescription = label
                        }
                        .clickable(
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptics.toggle()
                                    onSelect(destination)
                                }
                            },
                        )
                        .padding(horizontal = if (expanded) 16.dp else 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                    )
                    if (expanded) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
