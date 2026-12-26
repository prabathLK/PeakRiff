package com.prabath.peakriff.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.desktop.audio.formatBytes
import com.prabath.peakriff.desktop.data.DesktopPlatform
import com.prabath.peakriff.desktop.theme.PeakRiffAccountAvatar
import com.prabath.peakriff.desktop.theme.PeakRiffAmbientBackdrop
import com.prabath.peakriff.desktop.theme.PeakRiffBadgePill
import com.prabath.peakriff.desktop.theme.PeakRiffCard
import com.prabath.peakriff.desktop.theme.PeakRiffIcons
import com.prabath.peakriff.desktop.theme.PeakRiffLogoMark
import com.prabath.peakriff.desktop.theme.PeakRiffPillButton
import com.prabath.peakriff.desktop.theme.PeakRiffPillChip
import com.prabath.peakriff.desktop.theme.PeakRiffPillIconButton
import com.prabath.peakriff.desktop.theme.PeakRiffTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopSettingsScreen(
    state: DesktopAppState,
    bottomPaddingDp: Int,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val prefs by state.preferences.collectAsState()
    val folders by state.musicFolders.collectAsState()
    val downloads by state.downloads.collectAsState()
    val isSignedIn by state.isSignedIn.collectAsState()
    val accountProfile by state.accountProfile.collectAsState()
    val syncState by state.syncState.collectAsState()
    val errorHistory by state.errorHistory.collectAsState()
    var cacheRefreshTick by remember { mutableIntStateOf(0) }
    val cacheBytes = remember(downloads, cacheRefreshTick, prefs.maxAudioCacheMb) { state.streamProxy.cacheSizeBytes() }
    val imgCacheBytes = remember(downloads, cacheRefreshTick) { state.imageCacheSizeBytes() }
    val dlBytes = remember(downloads, cacheRefreshTick) { state.downloadManager.totalSizeBytes() }
    val hPad = 28.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = (bottomPaddingDp + 24).dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "set_hdr") {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = hPad),
            )
        }

        // Account & Sync
        item(key = "set_account") {
            PeakRiffCard(modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = hPad)) {
                Text("Account & Sync", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.accent)
                Spacer(Modifier.height(12.dp))
                if (isSignedIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        PeakRiffAccountAvatar(profile = accountProfile, size = 46.dp, showOnlineDot = true)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = accountProfile?.displayName?.ifBlank { "Connected Account" } ?: "Connected Account",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = buildList {
                                accountProfile?.handle?.takeIf { it.isNotBlank() }?.let(::add)
                                if (syncState.lastSyncedEpochMs > 0L) {
                                    val fmt = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
                                        .withZone(ZoneId.systemDefault())
                                        .format(Instant.ofEpochMilli(syncState.lastSyncedEpochMs))
                                    add("Last synced $fmt")
                                }
                            }.joinToString(" · ").ifBlank { "Encrypted locally with AES-256-GCM" }
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (syncState.syncedLikesCount > 0 || syncState.syncedPlaylistsCount > 0) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PeakRiffBadgePill("${syncState.syncedLikesCount} liked songs", leadingIcon = PeakRiffIcons.Favorite)
                            PeakRiffBadgePill("${syncState.syncedPlaylistsCount} playlists", leadingIcon = PeakRiffIcons.Playlist)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PeakRiffPillButton(
                            text = if (syncState.isSyncing) "Syncing…" else "Sync Now",
                            icon = if (syncState.isSyncing) null else PeakRiffIcons.Sync,
                            enabled = !syncState.isSyncing,
                            onClick = state::syncAccountNow,
                        )
                        PeakRiffPillButton(
                            text = "Sign Out",
                            icon = PeakRiffIcons.Logout,
                            onClick = state::signOutAccount,
                            containerColor = colors.cardElevated,
                            contentColor = MaterialTheme.colorScheme.error,
                            borderColor = colors.outline,
                        )
                    }
                } else {
                    Text(
                        "Sign in with the same music account used on the PeakRiff mobile app to sync your profile, liked songs, playlists, and personalized Home feed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    PeakRiffPillButton(
                        text = "Sign In to Sync",
                        icon = PeakRiffIcons.Login,
                        onClick = state::openSignInDialog,
                    )
                }
            }
        }

        // Appearance
        item(key = "set_appearance") {
            PeakRiffCard(modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = hPad)) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.accent)
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ThemeMode.DARK to "AMOLED Dark", ThemeMode.LIGHT to "Light", ThemeMode.SYSTEM to "System").forEach { (mode, label) ->
                        PeakRiffPillChip(label = label, selected = prefs.themeMode == mode, onClick = { state.setThemeMode(mode) })
                    }
                }
                Spacer(Modifier.height(14.dp))
                SettingsToggleRow(
                    title = "Dynamic album-art gradients",
                    subtitle = "Tint ambient backdrops & accents from the active track cover",
                    checked = prefs.dynamicGradients,
                    onCheckedChange = state::setDynamicGradients,
                )
            }
        }

        // Playback & Engine
        item(key = "set_playback") {
            PeakRiffCard(modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = hPad)) {
                Text("Playback & Audio Engine", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.accent)
                Spacer(Modifier.height(12.dp))
                Text("Preferred stream quality", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AudioQuality.DATA_SAVER to "Data Saver (~64 kbps)",
                        AudioQuality.NORMAL to "Balanced (~128 kbps)",
                        AudioQuality.HIGH to "High (~192+ kbps)",
                    ).forEach { (q, label) ->
                        PeakRiffPillChip(label = label, selected = prefs.audioQuality == q, onClick = { state.setAudioQuality(q) })
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = colors.outlineSubtle)
                SettingsToggleRow(
                    title = "Autoplay similar songs",
                    subtitle = "Gradually append matching tracks when your queue runs low",
                    checked = prefs.autoplayEnabled,
                    onCheckedChange = state::setAutoplayEnabled,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.outlineSubtle)
                SettingsToggleRow(
                    title = "Skip non-music segments",
                    subtitle = "Use community timestamps to jump past intros and non-music pauses",
                    checked = prefs.sponsorBlockEnabled,
                    onCheckedChange = state::setSponsorBlockEnabled,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.outlineSubtle)
                SettingsToggleRow(
                    title = "Incognito listening",
                    subtitle = "Pause local play history & listening stats recording",
                    checked = prefs.incognitoMode,
                    onCheckedChange = state::setIncognitoMode,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.outlineSubtle)
                SettingsToggleRow(
                    title = "Prefer IPv4 DNS",
                    subtitle = "Improves stream start speed on dual-stack networks",
                    checked = prefs.preferIpv4Dns,
                    onCheckedChange = state::setPreferIpv4Dns,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.outlineSubtle)
                var cfDraft by remember(prefs.crossfadeSeconds) { mutableIntStateOf(prefs.crossfadeSeconds) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Crossfade fade-out", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    Text(if (cfDraft == 0) "Off" else "${cfDraft}s", style = MaterialTheme.typography.labelLarge, color = palette.accent)
                }
                Slider(
                    value = cfDraft.toFloat(),
                    onValueChange = { cfDraft = it.toInt() },
                    onValueChangeFinished = { state.setCrossfadeSeconds(cfDraft) },
                    valueRange = 0f..12f,
                    steps = 11,
                    colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent, inactiveTrackColor = colors.outline),
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PeakRiffPillButton(text = "Equalizer & FX", icon = PeakRiffIcons.Equalizer, onClick = state::openAudioFx)
                    PeakRiffPillButton(
                        text = "Sleep Timer",
                        icon = PeakRiffIcons.SleepTimer,
                        onClick = state::openSleepTimer,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                    PeakRiffPillButton(
                        text = "Music Taste (${prefs.preferredGenres.size})",
                        icon = PeakRiffIcons.Tune,
                        onClick = state::openTastePicker,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                }
            }
        }

        // Local PC Folders
        item(key = "set_folders") {
            PeakRiffCard(modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = hPad)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Local Music Folders", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.accent)
                    PeakRiffPillButton(
                        text = "Add Folder",
                        icon = PeakRiffIcons.Add,
                        onClick = { pickFolderDialog()?.let(state::addMusicFolderAndScan) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (folders.isEmpty()) {
                    Text("No PC music folders added yet.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                } else {
                    folders.forEachIndexed { idx, path ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = colors.outlineSubtle)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(PeakRiffIcons.Folder, null, tint = palette.accent)
                            Text(path, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            PeakRiffPillIconButton(
                                icon = PeakRiffIcons.Delete,
                                contentDescription = "Remove folder",
                                onClick = { state.removeMusicFolderAndScan(path) },
                                size = 32.dp,
                                iconSize = 16.dp,
                                contentColor = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        // Storage & Cache
        item(key = "set_storage") {
            PeakRiffCard(modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = hPad)) {
                Text("Storage & Cache", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.accent)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Stream cache: ${formatBytes(cacheBytes)} · Image cache: ${formatBytes(imgCacheBytes)} · Offline downloads: ${formatBytes(dlBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text("Max audio stream cache", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 40, 80, 160).forEach { mb ->
                        PeakRiffPillChip(
                            label = "$mb MB",
                            selected = prefs.maxAudioCacheMb == mb,
                            onClick = {
                                state.setMaxAudioCacheMb(mb)
                                cacheRefreshTick++
                            },
                        )
                    }
                }
                Text("Image cache is automatically capped at 24 MB.", style = MaterialTheme.typography.labelSmall, color = colors.textMuted, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PeakRiffPillButton(
                        text = "Clear All Cache",
                        icon = PeakRiffIcons.Cleaning,
                        onClick = {
                            state.clearAudioCache()
                            cacheRefreshTick++
                        },
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                    PeakRiffPillButton(
                        text = "Delete All Downloads",
                        icon = PeakRiffIcons.Delete,
                        onClick = state::clearAllDownloads,
                        containerColor = colors.cardElevated,
                        contentColor = MaterialTheme.colorScheme.error,
                        borderColor = colors.outline,
                    )
                    PeakRiffPillButton(
                        text = "Error Log (${errorHistory.size})",
                        icon = PeakRiffIcons.Bug,
                        onClick = state::openErrorLog,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                    )
                }
            }
        }

        // Keyboard shortcuts & About
        item(key = "set_about") {
            PeakRiffCard(modifier = Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(horizontal = hPad), onClick = state::openAbout) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    PeakRiffLogoMark(size = 42.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("About PeakRiff Desktop", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                        Text("v1.0.4 · Open-Source · Keyboard shortcuts & privacy details", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                    Icon(PeakRiffIcons.ChevronRight, null, tint = colors.textMuted)
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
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
fun DesktopAboutScreen(
    onBack: () -> Unit,
    onOpenMobileSite: () -> Unit = {},
    bottomPaddingDp: Int,
) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val hPad = 28.dp

    Box(modifier = Modifier.fillMaxSize()) {
        PeakRiffAmbientBackdrop(modifier = Modifier.fillMaxSize())
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 24.dp, bottom = (bottomPaddingDp + 24).dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "about_top") {
                Row(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = hPad),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PeakRiffPillIconButton(icon = PeakRiffIcons.Back, contentDescription = "Back", onClick = onBack, size = 40.dp)
                    Text("About PeakRiff", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                }
            }
            item(key = "about_hero") {
                PeakRiffCard(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = hPad), contentPadding = PaddingValues(28.dp)) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PeakRiffLogoMark(size = 68.dp)
                        Text("PeakRiff Desktop", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                        PeakRiffBadgePill(text = "Version 1.0.4 · Open Source", leadingIcon = PeakRiffIcons.Verified)
                        Text(
                            text = "Privacy-first desktop & mobile music player built with Kotlin and Compose. All listening stats, playlists, and offline downloads stay locally on your device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        PeakRiffPillButton(
                            text = "Get Mobile App · ${DesktopPlatform.MOBILE_SITE_HOST}",
                            icon = PeakRiffIcons.Mobile,
                            onClick = onOpenMobileSite,
                            containerColor = palette.pillTint,
                            contentColor = palette.accent,
                            borderColor = palette.accent.copy(alpha = 0.40f),
                        )
                    }
                }
            }
            item(key = "about_shortcuts") {
                PeakRiffCard(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = hPad)) {
                    Text("Keyboard Shortcuts", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.accent)
                    Spacer(Modifier.height(10.dp))
                    val shortcuts = listOf(
                        "Ctrl + Space" to "Play / Pause",
                        "Ctrl + Right / Left" to "Next / Previous track",
                        "Ctrl + Up / Down" to "Volume up / down",
                        "Ctrl + M" to "Mute / Unmute",
                        "Ctrl + F" to "Open Explore search",
                        "F11 / Alt + Enter" to "Toggle fullscreen",
                        "Esc" to "Close overlay / Exit fullscreen",
                    )
                    shortcuts.forEachIndexed { idx, (key, desc) ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = colors.outlineSubtle)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            PeakRiffBadgePill(text = key)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}
