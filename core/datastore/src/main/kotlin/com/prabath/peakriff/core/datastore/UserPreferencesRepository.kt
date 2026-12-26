package com.prabath.peakriff.core.datastore

import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicGradients(enabled: Boolean)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setIncognitoMode(enabled: Boolean)
    suspend fun setPreferIpv4Dns(enabled: Boolean)
    suspend fun setWifiOnlyDownloads(enabled: Boolean)
    suspend fun setAudioQuality(quality: AudioQuality)
    suspend fun setSkipSilence(enabled: Boolean)
    suspend fun setIgnoreAudioFocus(enabled: Boolean)
    suspend fun setCrossfadeSeconds(seconds: Int)
    suspend fun setSponsorBlockEnabled(enabled: Boolean)
    suspend fun setNormalizeAudio(enabled: Boolean)
    suspend fun setAutoplayEnabled(enabled: Boolean)
    suspend fun setLyricsFontScale(scale: Float)
    suspend fun setMaxImageCacheMb(mb: Int)
    suspend fun setMaxAudioCacheMb(mb: Int)
    suspend fun savePlaybackBookmark(index: Int, positionMs: Long)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setPreferredGenres(genres: List<String>)
    suspend fun addRecentSearch(query: String)
    suspend fun removeRecentSearch(query: String)
    suspend fun clearRecentSearches()
    suspend fun setLastAccountSyncEpochMs(epochMs: Long)
}
