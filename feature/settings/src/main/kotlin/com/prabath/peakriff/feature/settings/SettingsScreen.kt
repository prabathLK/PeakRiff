package com.prabath.peakriff.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabath.peakriff.core.designsystem.component.LocalBottomOverlayPadding
import com.prabath.peakriff.core.designsystem.component.PeakRiffBadgePill
import com.prabath.peakriff.core.designsystem.component.PeakRiffCard
import com.prabath.peakriff.core.designsystem.component.PeakRiffCollapsibleTopBar
import com.prabath.peakriff.core.designsystem.component.PeakRiffLogoMark
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillChip
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillSlider
import com.prabath.peakriff.core.designsystem.component.PeakRiffWindowLayout
import com.prabath.peakriff.core.designsystem.component.rememberPeakRiffHaptics
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.model.AccountSyncState
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.core.ui.component.AccountAvatar
import com.prabath.peakriff.core.ui.component.AccountProfilePill
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    windowLayout: PeakRiffWindowLayout,
    onOpenAbout: () -> Unit,
    onOpenFolders: () -> Unit,
    onRequestScan: () -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenStorage: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportM3u: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOutPurge: () -> Unit,
    syncStateFlow: StateFlow<AccountSyncState> = MutableStateFlow(AccountSyncState()),
    onSyncNow: () -> Unit = {},
    onOpenTastePicker: () -> Unit = {},
    onOpenLinkDesktop: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState,
        windowLayout = windowLayout,
        syncStateFlow = syncStateFlow,
        onSyncNow = onSyncNow,
        onOpenTastePicker = onOpenTastePicker,
        onOpenLinkDesktop = onOpenLinkDesktop,
        onThemeModeChange = viewModel::setThemeMode,
        onDynamicGradientsChange = viewModel::setDynamicGradients,
        onHapticsChange = viewModel::setHapticsEnabled,
        onIncognitoChange = viewModel::setIncognitoMode,
        onSkipSilenceChange = viewModel::setSkipSilence,
        onIgnoreAudioFocusChange = viewModel::setIgnoreAudioFocus,
        onCrossfadeChange = viewModel::setCrossfadeSeconds,
        onSponsorBlockChange = viewModel::setSponsorBlock,
        onNormalizeChange = viewModel::setNormalizeAudio,
        onAutoplayChange = viewModel::setAutoplayEnabled,
        onPreferIpv4Change = viewModel::setPreferIpv4Dns,
        onWifiOnlyChange = viewModel::setWifiOnlyDownloads,
        onAudioQualityChange = viewModel::setAudioQuality,
        onOpenFolders = onOpenFolders,
        onRequestScan = onRequestScan,
        onOpenAudioFx = onOpenAudioFx,
        onOpenSleepTimer = onOpenSleepTimer,
        onOpenStorage = onOpenStorage,
        onExportBackup = onExportBackup,
        onImportBackup = onImportBackup,
        onImportM3u = onImportM3u,
        onOpenSignIn = onOpenSignIn,
        onSignOutPurge = onSignOutPurge,
        onOpenAbout = onOpenAbout,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    windowLayout: PeakRiffWindowLayout,
    syncStateFlow: StateFlow<AccountSyncState>,
    onSyncNow: () -> Unit,
    onOpenTastePicker: () -> Unit,
    onOpenLinkDesktop: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicGradientsChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onIncognitoChange: (Boolean) -> Unit,
    onSkipSilenceChange: (Boolean) -> Unit,
    onIgnoreAudioFocusChange: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onSponsorBlockChange: (Boolean) -> Unit,
    onNormalizeChange: (Boolean) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onPreferIpv4Change: (Boolean) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onAudioQualityChange: (AudioQuality) -> Unit,
    onOpenFolders: () -> Unit,
    onRequestScan: () -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenStorage: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportM3u: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOutPurge: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val horizontalPadding = windowLayout.horizontalContentPadding
    val bottomPadding = LocalBottomOverlayPadding.current + 16.dp
    val prefs = uiState.preferences
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette

    val showCompactAvatar by remember(uiState.isSignedIn, windowLayout.isCompactHeight, scrollBehavior) {
        derivedStateOf {
            uiState.isSignedIn && (windowLayout.isCompactHeight || scrollBehavior.state.collapsedFraction > 0.35f)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PeakRiffCollapsibleTopBar(
                title = stringResource(R.string.settings_title),
                scrollBehavior = scrollBehavior,
                isCompactHeight = windowLayout.isCompactHeight,
                expandedTopContent = {
                    if (uiState.isSignedIn) {
                        AccountProfilePill(
                            profile = uiState.accountProfile,
                            onClick = {},
                        )
                    }
                },
                actions = {
                    if (showCompactAvatar) {
                        AccountProfilePill(
                            profile = uiState.accountProfile,
                            onClick = {},
                            showName = false,
                            avatarSize = 30.dp,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                    }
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
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "group_appearance") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_appearance),
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.settings_theme_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.settings_theme_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ThemeModeOption(
                                label = stringResource(R.string.settings_theme_dark),
                                icon = PeakRiffIcons.DarkMode,
                                selected = prefs.themeMode == ThemeMode.DARK,
                                onClick = { onThemeModeChange(ThemeMode.DARK) },
                            )
                            ThemeModeOption(
                                label = stringResource(R.string.settings_theme_light),
                                icon = PeakRiffIcons.LightMode,
                                selected = prefs.themeMode == ThemeMode.LIGHT,
                                onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                            )
                            ThemeModeOption(
                                label = stringResource(R.string.settings_theme_system),
                                icon = PeakRiffIcons.SystemTheme,
                                selected = prefs.themeMode == ThemeMode.SYSTEM,
                                onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                            )
                        }
                    }

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.Palette,
                        title = stringResource(R.string.settings_dynamic_gradients),
                        subtitle = stringResource(R.string.settings_dynamic_gradients_desc),
                        checked = prefs.dynamicGradients,
                        onCheckedChange = onDynamicGradientsChange,
                    )

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.Haptics,
                        title = stringResource(R.string.settings_haptics),
                        subtitle = stringResource(R.string.settings_haptics_desc),
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = onHapticsChange,
                    )

                    SettingsDivider()

                    val tasteSubtitle = if (prefs.preferredGenres.isEmpty()) {
                        stringResource(R.string.settings_taste_empty)
                    } else {
                        val preview = prefs.preferredGenres.take(3).joinToString(", ")
                        val extra = prefs.preferredGenres.size - 3
                        if (extra > 0) "$preview (+$extra)" else preview
                    }
                    SettingsActionRow(
                        icon = PeakRiffIcons.MusicNote,
                        title = stringResource(R.string.settings_taste_title),
                        subtitle = tasteSubtitle,
                        onClick = onOpenTastePicker,
                    )
                }
            }

            item(key = "group_privacy") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_privacy),
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        shape = PeakRiffShapes.Card,
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)),
                        tonalElevation = 0.dp,
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (uiState.isSignedIn) {
                                    AccountAvatar(
                                        profile = uiState.accountProfile,
                                        size = 44.dp,
                                        showOnlineDot = true,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = PeakRiffIcons.Verified,
                                            contentDescription = null,
                                            tint = palette.onAccent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val profile = uiState.accountProfile
                                    val displayName = profile?.displayName?.takeIf { it.isNotBlank() }
                                    val handle = profile?.handle?.takeIf { it.isNotBlank() }
                                    val cardTitle = when {
                                        uiState.isSignedIn && displayName != null -> displayName
                                        uiState.isSignedIn -> stringResource(R.string.settings_signed_in_title)
                                        else -> stringResource(R.string.settings_guest_title)
                                    }
                                    val cardSubtitle = when {
                                        uiState.isSignedIn && handle != null ->
                                            stringResource(R.string.settings_signed_in_handle, handle)
                                        uiState.isSignedIn -> stringResource(R.string.settings_signed_in_desc)
                                        else -> stringResource(R.string.settings_guest_desc)
                                    }
                                    Text(
                                        text = cardTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = cardSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(top = 3.dp),
                                    )
                                }
                            }
                            if (uiState.isSignedIn) {
                                Spacer(modifier = Modifier.height(10.dp))
                                AccountSyncControls(
                                    syncStateFlow = syncStateFlow,
                                    savedLastSyncMs = prefs.lastAccountSyncEpochMs,
                                    onSyncNow = onSyncNow,
                                    onSignOutPurge = onSignOutPurge,
                                )
                            }
                        }
                    }

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.Incognito,
                        title = stringResource(R.string.settings_incognito),
                        subtitle = stringResource(R.string.settings_incognito_desc),
                        checked = prefs.incognitoMode,
                        onCheckedChange = onIncognitoChange,
                    )

                    if (uiState.isSignedIn) {
                        SettingsDivider()
                        SettingsActionRow(
                            icon = PeakRiffIcons.Devices,
                            title = stringResource(R.string.settings_link_desktop),
                            subtitle = stringResource(R.string.settings_link_desktop_desc),
                            onClick = onOpenLinkDesktop,
                        )
                    } else {
                        SettingsDivider()
                        SettingsActionRow(
                            icon = PeakRiffIcons.Login,
                            title = stringResource(R.string.settings_optional_account),
                            subtitle = stringResource(R.string.settings_optional_account_desc),
                            onClick = onOpenSignIn,
                        )
                    }
                }
            }

            item(key = "group_playback") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_playback),
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                ) {
                    SettingsActionRow(
                        icon = PeakRiffIcons.Equalizer,
                        title = stringResource(R.string.settings_audio_fx),
                        subtitle = stringResource(R.string.settings_audio_fx_desc),
                        onClick = onOpenAudioFx,
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        icon = PeakRiffIcons.SleepTimer,
                        title = stringResource(R.string.settings_sleep_timer),
                        subtitle = stringResource(R.string.settings_sleep_timer_desc),
                        onClick = onOpenSleepTimer,
                    )

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.VolumeOff,
                        title = stringResource(R.string.settings_skip_silence),
                        subtitle = stringResource(R.string.settings_skip_silence_desc),
                        checked = prefs.skipSilence,
                        onCheckedChange = onSkipSilenceChange,
                    )

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.VolumeUp,
                        title = stringResource(R.string.settings_normalize),
                        subtitle = stringResource(R.string.settings_normalize_desc),
                        checked = prefs.normalizeAudio,
                        onCheckedChange = onNormalizeChange,
                    )

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.Queue,
                        title = stringResource(R.string.settings_autoplay),
                        subtitle = stringResource(R.string.settings_autoplay_desc),
                        checked = prefs.autoplayEnabled,
                        onCheckedChange = onAutoplayChange,
                    )

                    SettingsDivider()

                    var pendingFade by remember(prefs.crossfadeSeconds) {
                        mutableIntStateOf(prefs.crossfadeSeconds)
                    }
                    val crossfadeLabel = stringResource(R.string.settings_crossfade)
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = crossfadeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            PeakRiffBadgePill(
                                text = if (pendingFade == 0) {
                                    stringResource(R.string.settings_crossfade_off)
                                } else {
                                    stringResource(R.string.settings_crossfade_seconds, pendingFade)
                                },
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_crossfade_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                        )
                        PeakRiffPillSlider(
                            value = (pendingFade / 12f).coerceIn(0f, 1f),
                            onValueChange = { fraction -> pendingFade = (fraction * 12f).roundToInt() },
                            onValueChangeFinished = { fraction ->
                                val sec = (fraction * 12f).roundToInt().coerceIn(0, 12)
                                pendingFade = sec
                                onCrossfadeChange(sec)
                            },
                            contentDescription = crossfadeLabel,
                        )
                    }

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.SkipNext,
                        title = stringResource(R.string.settings_sponsorblock),
                        subtitle = stringResource(R.string.settings_sponsorblock_desc),
                        checked = prefs.sponsorBlockEnabled,
                        onCheckedChange = onSponsorBlockChange,
                    )

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.Tune,
                        title = stringResource(R.string.settings_ignore_focus),
                        subtitle = stringResource(R.string.settings_ignore_focus_desc),
                        checked = prefs.ignoreAudioFocus,
                        onCheckedChange = onIgnoreAudioFocusChange,
                    )

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = PeakRiffIcons.Network,
                        title = stringResource(R.string.settings_ipv4_dns),
                        subtitle = stringResource(R.string.settings_ipv4_dns_desc),
                        checked = prefs.preferIpv4Dns,
                        onCheckedChange = onPreferIpv4Change,
                    )

                    SettingsDivider()

                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = PeakRiffIcons.Quality,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_audio_quality),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AudioQuality.entries.forEach { quality ->
                                PeakRiffPillChip(
                                    label = stringResource(
                                        when (quality) {
                                            AudioQuality.DATA_SAVER -> R.string.settings_quality_saver
                                            AudioQuality.NORMAL -> R.string.settings_quality_normal
                                            AudioQuality.HIGH -> R.string.settings_quality_high
                                        },
                                    ),
                                    selected = prefs.audioQuality == quality,
                                    onClick = { onAudioQualityChange(quality) },
                                )
                            }
                        }
                    }

                    SettingsDivider()

                    SettingsActionRow(
                        icon = PeakRiffIcons.Folder,
                        title = stringResource(R.string.settings_manage_folders),
                        subtitle = stringResource(R.string.settings_manage_folders_desc),
                        onClick = onOpenFolders,
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        icon = PeakRiffIcons.Refresh,
                        title = stringResource(R.string.settings_rescan),
                        subtitle = stringResource(R.string.settings_rescan_desc),
                        onClick = onRequestScan,
                    )
                }
            }

            item(key = "group_storage") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_storage),
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                ) {
                    SettingsToggleRow(
                        icon = PeakRiffIcons.Wifi,
                        title = stringResource(R.string.settings_wifi_only),
                        subtitle = stringResource(R.string.settings_wifi_only_desc),
                        checked = prefs.wifiOnlyDownloads,
                        onCheckedChange = onWifiOnlyChange,
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        icon = PeakRiffIcons.Storage,
                        title = stringResource(R.string.settings_storage),
                        subtitle = stringResource(R.string.settings_storage_desc),
                        onClick = onOpenStorage,
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        icon = PeakRiffIcons.Export,
                        title = stringResource(R.string.settings_export_backup),
                        subtitle = stringResource(R.string.settings_export_backup_desc),
                        onClick = onExportBackup,
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        icon = PeakRiffIcons.Import,
                        title = stringResource(R.string.settings_import_backup),
                        subtitle = stringResource(R.string.settings_import_backup_desc),
                        onClick = onImportBackup,
                    )

                    SettingsDivider()

                    SettingsActionRow(
                        icon = PeakRiffIcons.Playlist,
                        title = stringResource(R.string.settings_import_m3u),
                        subtitle = stringResource(R.string.settings_import_m3u_desc),
                        onClick = onImportM3u,
                    )
                }
            }

            item(key = "group_about") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_about),
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                ) {
                    val haptics = rememberPeakRiffHaptics()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 72.dp)
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    haptics.tap()
                                    onOpenAbout()
                                },
                            )
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        PeakRiffLogoMark(size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_about_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.settings_about_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = PeakRiffIcons.ChevronRight,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountSyncControls(
    syncStateFlow: StateFlow<AccountSyncState>,
    savedLastSyncMs: Long,
    onSyncNow: () -> Unit,
    onSignOutPurge: () -> Unit,
) {
    val syncState by syncStateFlow.collectAsStateWithLifecycle()
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val effectiveLastMs = maxOf(syncState.lastSyncedEpochMs, savedLastSyncMs)
    val statusText = when {
        syncState.isSyncing -> stringResource(R.string.settings_syncing)
        syncState.hasError -> stringResource(R.string.settings_sync_failed)
        syncState.syncedLikesCount > 0 || syncState.syncedPlaylistsCount > 0 ->
            stringResource(R.string.settings_sync_summary, syncState.syncedLikesCount, syncState.syncedPlaylistsCount)
        effectiveLastMs > 0L -> formatRelativeSyncTime(effectiveLastMs)
        else -> stringResource(R.string.settings_sync_never)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (syncState.isSyncing) {
            CircularProgressIndicator(
                color = palette.accent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(14.dp),
            )
        } else {
            Icon(
                imageVector = if (syncState.hasError) PeakRiffIcons.Error else PeakRiffIcons.Sync,
                contentDescription = null,
                tint = if (syncState.hasError) MaterialTheme.colorScheme.error else palette.accent,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelMedium,
            color = if (syncState.hasError) MaterialTheme.colorScheme.error else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(modifier = Modifier.height(10.dp))
    PeakRiffPillButton(
        text = stringResource(if (syncState.isSyncing) R.string.settings_syncing else R.string.settings_sync_now),
        icon = PeakRiffIcons.Sync,
        enabled = !syncState.isSyncing,
        onClick = onSyncNow,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    PeakRiffPillButton(
        text = stringResource(R.string.settings_sign_out_purge),
        icon = PeakRiffIcons.Logout,
        onClick = onSignOutPurge,
        containerColor = colors.cardPrimary,
        contentColor = MaterialTheme.colorScheme.error,
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun formatRelativeSyncTime(epochMs: Long): String {
    val diffMs = (System.currentTimeMillis() - epochMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1L -> stringResource(R.string.settings_sync_just_now)
        minutes < 60L -> stringResource(R.string.settings_sync_minutes_ago, minutes.toInt())
        hours < 24L -> stringResource(R.string.settings_sync_hours_ago, hours.toInt())
        else -> stringResource(R.string.settings_sync_days_ago, days.toInt())
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = PeakRiffTheme.palette
    Column(
        modifier = modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth(),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = palette.accent,
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
        )
        PeakRiffCard(
            modifier = Modifier.fillMaxWidth(),
            shape = PeakRiffShapes.HeroCard,
            contentPadding = PaddingValues(0.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = PeakRiffTheme.colors.outlineSubtle,
    )
}

@Composable
private fun ThemeModeOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()
    val bg = if (selected) palette.accent else colors.cardElevated
    val fg = if (selected) palette.onAccent else colors.textPrimary

    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 42.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                role = Role.RadioButton,
                onClick = {
                    haptics.toggle()
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val haptics = rememberPeakRiffHaptics()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clickable(
                role = Role.Switch,
                onClick = {
                    haptics.toggle()
                    onCheckedChange(!checked)
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.cardElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) palette.accent else colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                haptics.toggle()
                onCheckedChange(it)
            },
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

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val haptics = rememberPeakRiffHaptics()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clickable(
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.cardElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(
            imageVector = PeakRiffIcons.ChevronRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(22.dp),
        )
    }
}
