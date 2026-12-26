package com.prabath.peakriff.feature.settings

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.prabath.peakriff.core.designsystem.component.LocalBottomOverlayPadding
import com.prabath.peakriff.core.designsystem.component.PeakRiffBadgePill
import com.prabath.peakriff.core.designsystem.component.PeakRiffCard
import com.prabath.peakriff.core.designsystem.component.PeakRiffCollapsibleTopBar
import com.prabath.peakriff.core.designsystem.component.PeakRiffLogoMark
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffWindowLayout
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffAmbientBackdrop
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutPeakRiffScreen(
    versionName: String,
    windowLayout: PeakRiffWindowLayout,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val horizontalPadding = windowLayout.horizontalContentPadding
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = LocalBottomOverlayPadding.current + navBottom + 20.dp
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val context = LocalContext.current
    val websiteUrl = stringResource(R.string.about_website_url)

    Box(modifier = modifier.fillMaxSize()) {
        PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PeakRiffCollapsibleTopBar(
                title = stringResource(R.string.about_title),
                scrollBehavior = scrollBehavior,
                isCompactHeight = windowLayout.isCompactHeight,
                navigationIcon = {
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Back,
                        contentDescription = stringResource(UiR.string.common_back),
                        onClick = onBack,
                        size = 42.dp,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "about_hero") {
                val start = lerp(colors.cardPrimary, palette.primaryGlow, if (colors.isDark) 0.48f else 0.36f)
                val end = lerp(colors.cardPrimary, palette.secondaryGlow, if (colors.isDark) 0.24f else 0.18f)

                Surface(
                    modifier = Modifier
                        .padding(horizontal = horizontalPadding)
                        .widthIn(max = 760.dp)
                        .fillMaxWidth(),
                    shape = PeakRiffShapes.Sheet,
                    color = colors.cardPrimary,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)),
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(start, end)))
                            .padding(horizontal = 22.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PeakRiffLogoMark(size = 86.dp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(UiR.string.common_brand_name),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PeakRiffBadgePill(
                            text = stringResource(R.string.about_version, versionName),
                            containerColor = colors.cardPrimary.copy(alpha = 0.88f),
                            contentColor = colors.textPrimary,
                            borderColor = colors.outline,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.about_crafted_line),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        PeakRiffBadgePill(
                            text = stringResource(R.string.about_badge_trust),
                            leadingIcon = PeakRiffIcons.Verified,
                            containerColor = palette.accent.copy(alpha = if (colors.isDark) 0.22f else 0.16f),
                            contentColor = colors.textPrimary,
                            borderColor = palette.accent.copy(alpha = 0.45f),
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        PeakRiffPillButton(
                            text = stringResource(R.string.about_visit_website),
                            icon = PeakRiffIcons.OpenInNew,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, websiteUrl.toUri()),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            item(key = "about_metadata") {
                PeakRiffCard(
                    modifier = Modifier
                        .padding(horizontal = horizontalPadding)
                        .widthIn(max = 760.dp)
                        .fillMaxWidth(),
                    shape = PeakRiffShapes.HeroCard,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MetadataRow(
                        label = stringResource(R.string.about_creator_label),
                        value = stringResource(R.string.about_creator_value),
                    )
                    AboutDivider()
                    MetadataRow(
                        label = stringResource(R.string.about_origin_label),
                        value = stringResource(R.string.about_origin_value),
                    )
                    AboutDivider()
                    MetadataRow(
                        label = stringResource(R.string.about_website_label),
                        value = stringResource(R.string.about_website_value),
                    )
                    AboutDivider()
                    MetadataRow(
                        label = stringResource(R.string.about_package_label),
                        value = stringResource(R.string.about_package_value),
                    )
                }
            }

            item(key = "about_trust") {
                PeakRiffCard(
                    modifier = Modifier
                        .padding(horizontal = horizontalPadding)
                        .widthIn(max = 760.dp)
                        .fillMaxWidth(),
                    shape = PeakRiffShapes.HeroCard,
                ) {
                    Text(
                        text = stringResource(R.string.about_trust_card_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    TrustBulletRow(
                        icon = PeakRiffIcons.OpenSource,
                        text = stringResource(R.string.about_trust_original),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TrustBulletRow(
                        icon = PeakRiffIcons.Shield,
                        text = stringResource(R.string.about_trust_zero_tracking),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TrustBulletRow(
                        icon = PeakRiffIcons.Lock,
                        text = stringResource(R.string.about_trust_local_first),
                    )
                }
            }

            item(key = "about_disclaimer") {
                PeakRiffCard(
                    modifier = Modifier
                        .padding(horizontal = horizontalPadding)
                        .widthIn(max = 760.dp)
                        .fillMaxWidth(),
                    shape = PeakRiffShapes.HeroCard,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = PeakRiffIcons.Info,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.about_disclaimer_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.about_disclaimer_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun MetadataRow(
    label: String,
    value: String,
) {
    val colors = PeakRiffTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(0.45f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f),
        )
    }
}

@Composable
private fun TrustBulletRow(
    icon: ImageVector,
    text: String,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(palette.pillTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier
                .weight(1f)
                .padding(top = 4.dp),
        )
    }
}

@Composable
private fun AboutDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp),
        thickness = 1.dp,
        color = PeakRiffTheme.colors.outlineSubtle,
    )
}
