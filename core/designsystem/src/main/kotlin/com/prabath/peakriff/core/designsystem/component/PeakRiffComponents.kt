package com.prabath.peakriff.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffSpacing
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme

@Composable
fun PeakRiffCard(
    modifier: Modifier = Modifier,
    shape: Shape = PeakRiffShapes.Card,
    containerColor: Color = PeakRiffTheme.colors.cardPrimary,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(PeakRiffSpacing.Base),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptics = rememberPeakRiffHaptics()
    val colors = PeakRiffTheme.colors
    val resolvedBorder = when {
        borderColor != null -> BorderStroke(1.dp, borderColor)
        !colors.isDark -> BorderStroke(0.5.dp, colors.outlineSubtle)
        else -> null
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = resolvedBorder,
        tonalElevation = 0.dp,
        shadowElevation = if (colors.isDark) 0.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClick = {
                                haptics.tap()
                                onClick()
                            },
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(contentPadding),
            content = content,
        )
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
    val haptics = rememberPeakRiffHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale = animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "btn_scale",
    )

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .graphicsLayer {
                val s = pressScale.value
                scaleX = s
                scaleY = s
            },
        shape = CircleShape,
        color = if (enabled) containerColor else PeakRiffTheme.colors.pillSurface,
        contentColor = if (enabled) contentColor else PeakRiffTheme.colors.textMuted,
        border = borderColor?.let { BorderStroke(1.dp, it) },
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    enabled = enabled,
                    role = Role.Button,
                    onClick = {
                        haptics.tap()
                        onClick()
                    },
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PeakRiffPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    containerColor: Color = PeakRiffTheme.colors.pillSurface,
    contentColor: Color = PeakRiffTheme.colors.textPrimary,
    borderColor: Color? = PeakRiffTheme.colors.outlineSubtle,
) {
    val haptics = rememberPeakRiffHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale = animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = PeakRiffMotion.snappySpring(),
        label = "icon_btn_scale",
    )

    Surface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val s = pressScale.value
                scaleX = s
                scaleY = s
            },
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = borderColor?.let { BorderStroke(1.dp, it) },
        tonalElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier.clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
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
                modifier = Modifier.size(iconSize),
            )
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
    val haptics = rememberPeakRiffHaptics()

    val background = if (selected) palette.pillTint else colors.cardElevated.copy(alpha = if (colors.isDark) 0.72f else 0.92f)
    val content = if (selected) palette.accent else colors.textSecondary

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(
                role = Role.Tab,
                onClick = {
                    haptics.toggle()
                    onClick()
                },
            )
            .padding(horizontal = 15.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
    val haptics = rememberPeakRiffHaptics()
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClick = {
                            haptics.tap()
                            onClick()
                        },
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PeakRiffSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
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
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = trailing,
            )
        }
    }
}
