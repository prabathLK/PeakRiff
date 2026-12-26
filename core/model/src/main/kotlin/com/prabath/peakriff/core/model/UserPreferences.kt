package com.prabath.peakriff.core.model

import androidx.compose.runtime.Immutable

@Immutable
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicGradients: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val incognitoMode: Boolean = false,
    val preferIpv4Dns: Boolean = true,
    val wifiOnlyDownloads: Boolean = true,
    val audioQuality: AudioQuality = AudioQuality.NORMAL,
    val skipSilence: Boolean = false,
    val ignoreAudioFocus: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val sponsorBlockEnabled: Boolean = false,
    val normalizeAudio: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val lyricsFontScale: Float = 1.0f,
    val maxImageCacheMb: Int = 16,
    val maxAudioCacheMb: Int = 32,
    val lastQueueIndex: Int = 0,
    val lastQueuePositionMs: Long = 0L,
    val onboardingCompleted: Boolean = false,
    val preferredGenres: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val lastAccountSyncEpochMs: Long = 0L,
)

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}
