package com.prabath.peakriff.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.ui.R

private val SignedInDotColor = Color(0xFF22C55E)

@Composable
fun AccountAvatar(
    profile: AccountProfile?,
    size: Dp = 28.dp,
    showOnlineDot: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val initial = profile?.displayName
        ?.trim()
        ?.firstOrNull { it.isLetterOrDigit() }
        ?.uppercaseChar()
        ?.toString()

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(palette.accent, palette.secondaryAccent),
                    ),
                )
                .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (initial != null) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = (size.value * 0.44f).coerceIn(11f, 20f).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.onAccent,
                    maxLines = 1,
                )
            } else {
                Icon(
                    imageVector = PeakRiffIcons.Account,
                    contentDescription = null,
                    tint = palette.onAccent,
                    modifier = Modifier.size(size * 0.58f),
                )
            }

            val avatarUrl = profile?.avatarUrl
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = profile.displayName.ifBlank {
                        stringResource(R.string.account_profile_cd)
                    },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            }
        }

        if (showOnlineDot) {
            val dotSize = (size * 0.30f).coerceIn(8.dp, 12.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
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
fun AccountProfilePill(
    profile: AccountProfile?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showName: Boolean = true,
    avatarSize: Dp = 28.dp,
    maxNameWidth: Dp = 132.dp,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val label = profile?.displayName?.trim()?.ifBlank { null }
        ?: stringResource(R.string.account_signed_in_short)
    val contentDesc = stringResource(R.string.account_profile_cd)

    if (!showName) {
        Box(
            modifier = modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = contentDesc,
                    onClick = {
                        haptics.tap()
                        onClick()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            AccountAvatar(profile = profile, size = avatarSize, showOnlineDot = true)
        }
        return
    }

    Surface(
        modifier = modifier.defaultMinSize(minHeight = 38.dp),
        shape = CircleShape,
        color = colors.cardElevated.copy(alpha = if (colors.isDark) 0.92f else 0.96f),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.36f)),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    role = Role.Button,
                    onClickLabel = contentDesc,
                    onClick = {
                        haptics.tap()
                        onClick()
                    },
                )
                .padding(start = 5.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AccountAvatar(profile = profile, size = avatarSize, showOnlineDot = true)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = maxNameWidth),
            )
        }
    }
}
