package com.prabath.peakriff.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataStoreUserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            val cacheMigrated = (prefs[Keys.CACHE_DEFAULTS_VERSION] ?: 0) >= CURRENT_CACHE_DEFAULTS_VERSION
            val resolvedMaxImageMb = if (cacheMigrated) {
                (prefs[Keys.MAX_IMAGE_CACHE_MB] ?: 16).coerceIn(8, 256)
            } else {
                val legacyImg = prefs[Keys.MAX_IMAGE_CACHE_MB]
                if (legacyImg == null || legacyImg >= 50) 16 else legacyImg.coerceIn(8, 256)
            }
            val resolvedMaxAudioMb = if (cacheMigrated) {
                (prefs[Keys.MAX_AUDIO_CACHE_MB] ?: 32).coerceIn(16, 512)
            } else {
                val legacyAudio = prefs[Keys.MAX_AUDIO_CACHE_MB]
                if (legacyAudio == null || legacyAudio >= 250) 32 else legacyAudio.coerceIn(16, 512)
            }
            UserPreferences(
                themeMode = prefs[Keys.THEME_MODE]
                    ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                    ?: ThemeMode.DARK,
                dynamicGradients = prefs[Keys.DYNAMIC_GRADIENTS] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                incognitoMode = prefs[Keys.INCOGNITO_MODE] ?: false,
                preferIpv4Dns = prefs[Keys.PREFER_IPV4_DNS] ?: true,
                wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: true,
                audioQuality = prefs[Keys.AUDIO_QUALITY]
                    ?.let { name -> AudioQuality.entries.firstOrNull { it.name == name } }
                    ?: AudioQuality.NORMAL,
                skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
                ignoreAudioFocus = prefs[Keys.IGNORE_AUDIO_FOCUS] ?: false,
                crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
                sponsorBlockEnabled = prefs[Keys.SPONSOR_BLOCK] ?: false,
                normalizeAudio = prefs[Keys.NORMALIZE_AUDIO] ?: false,
                autoplayEnabled = prefs[Keys.AUTOPLAY_ENABLED] ?: true,
                lyricsFontScale = (prefs[Keys.LYRICS_FONT_SCALE] ?: 1.0f).coerceIn(0.75f, 1.6f),
                maxImageCacheMb = resolvedMaxImageMb,
                maxAudioCacheMb = resolvedMaxAudioMb,
                lastQueueIndex = (prefs[Keys.LAST_QUEUE_INDEX] ?: 0).coerceAtLeast(0),
                lastQueuePositionMs = (prefs[Keys.LAST_QUEUE_POSITION_MS] ?: 0L).coerceAtLeast(0L),
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                preferredGenres = decodeStringList(prefs[Keys.PREFERRED_GENRES]),
                recentSearches = decodeStringList(prefs[Keys.RECENT_SEARCHES]).take(MAX_RECENT_SEARCHES),
                lastAccountSyncEpochMs = (prefs[Keys.LAST_ACCOUNT_SYNC] ?: 0L).coerceAtLeast(0L),
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setDynamicGradients(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_GRADIENTS] = enabled }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    override suspend fun setIncognitoMode(enabled: Boolean) {
        dataStore.edit { it[Keys.INCOGNITO_MODE] = enabled }
    }

    override suspend fun setPreferIpv4Dns(enabled: Boolean) {
        dataStore.edit { it[Keys.PREFER_IPV4_DNS] = enabled }
    }

    override suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        dataStore.edit { it[Keys.WIFI_ONLY_DOWNLOADS] = enabled }
    }

    override suspend fun setAudioQuality(quality: AudioQuality) {
        dataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
    }

    override suspend fun setSkipSilence(enabled: Boolean) {
        dataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    override suspend fun setIgnoreAudioFocus(enabled: Boolean) {
        dataStore.edit { it[Keys.IGNORE_AUDIO_FOCUS] = enabled }
    }

    override suspend fun setCrossfadeSeconds(seconds: Int) {
        dataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
    }

    override suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SPONSOR_BLOCK] = enabled }
    }

    override suspend fun setNormalizeAudio(enabled: Boolean) {
        dataStore.edit { it[Keys.NORMALIZE_AUDIO] = enabled }
    }

    override suspend fun setAutoplayEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTOPLAY_ENABLED] = enabled }
    }

    override suspend fun setLyricsFontScale(scale: Float) {
        dataStore.edit { it[Keys.LYRICS_FONT_SCALE] = scale.coerceIn(0.75f, 1.6f) }
    }

    override suspend fun setMaxImageCacheMb(mb: Int) {
        dataStore.edit {
            it[Keys.CACHE_DEFAULTS_VERSION] = CURRENT_CACHE_DEFAULTS_VERSION
            it[Keys.MAX_IMAGE_CACHE_MB] = mb.coerceIn(8, 256)
        }
    }

    override suspend fun setMaxAudioCacheMb(mb: Int) {
        dataStore.edit {
            it[Keys.CACHE_DEFAULTS_VERSION] = CURRENT_CACHE_DEFAULTS_VERSION
            it[Keys.MAX_AUDIO_CACHE_MB] = mb.coerceIn(16, 512)
        }
    }

    override suspend fun savePlaybackBookmark(index: Int, positionMs: Long) {
        dataStore.edit {
            it[Keys.LAST_QUEUE_INDEX] = index.coerceAtLeast(0)
            it[Keys.LAST_QUEUE_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setPreferredGenres(genres: List<String>) {
        val cleaned = normalizeList(genres, MAX_PREFERRED_GENRES)
        dataStore.edit { it[Keys.PREFERRED_GENRES] = encodeStringList(cleaned) }
    }

    override suspend fun addRecentSearch(query: String) {
        val clean = query.trim().replace(LIST_SEP, " ").replace(Regex("\\s+"), " ")
        if (clean.length < 2) return
        dataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.RECENT_SEARCHES])
            val updated = buildList {
                add(clean)
                current.forEach { existing ->
                    if (!existing.equals(clean, ignoreCase = true) && size < MAX_RECENT_SEARCHES) {
                        add(existing)
                    }
                }
            }
            prefs[Keys.RECENT_SEARCHES] = encodeStringList(updated)
        }
    }

    override suspend fun removeRecentSearch(query: String) {
        val target = query.trim()
        dataStore.edit { prefs ->
            val updated = decodeStringList(prefs[Keys.RECENT_SEARCHES])
                .filterNot { it.equals(target, ignoreCase = true) }
            prefs[Keys.RECENT_SEARCHES] = encodeStringList(updated)
        }
    }

    override suspend fun clearRecentSearches() {
        dataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    override suspend fun setLastAccountSyncEpochMs(epochMs: Long) {
        dataStore.edit { it[Keys.LAST_ACCOUNT_SYNC] = epochMs.coerceAtLeast(0L) }
    }

    private fun normalizeList(raw: List<String>, maxItems: Int): List<String> {
        val seen = HashSet<String>()
        val out = ArrayList<String>(raw.size.coerceAtMost(maxItems))
        for (item in raw) {
            val clean = item.trim().replace(LIST_SEP, " ").replace(Regex("\\s+"), " ")
            if (clean.isEmpty() || clean.length > 48) continue
            if (seen.add(clean.lowercase())) {
                out.add(clean)
                if (out.size >= maxItems) break
            }
        }
        return out
    }

    private fun encodeStringList(items: List<String>): String =
        items.joinToString(LIST_SEP) { it.replace(LIST_SEP, " ").trim() }

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP).map { it.trim() }.filter { it.isNotEmpty() }
    }

    private companion object {
        const val LIST_SEP = "\u001F"
        const val MAX_RECENT_SEARCHES = 5
        const val MAX_PREFERRED_GENRES = 16
        const val CURRENT_CACHE_DEFAULTS_VERSION = 1
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_GRADIENTS = booleanPreferencesKey("dynamic_gradients")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val INCOGNITO_MODE = booleanPreferencesKey("incognito_mode")
        val PREFER_IPV4_DNS = booleanPreferencesKey("prefer_ipv4_dns")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val IGNORE_AUDIO_FOCUS = booleanPreferencesKey("ignore_audio_focus")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val SPONSOR_BLOCK = booleanPreferencesKey("sponsor_block")
        val NORMALIZE_AUDIO = booleanPreferencesKey("normalize_audio")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
        val LYRICS_FONT_SCALE = floatPreferencesKey("lyrics_font_scale")
        val MAX_IMAGE_CACHE_MB = intPreferencesKey("max_image_cache_mb")
        val MAX_AUDIO_CACHE_MB = intPreferencesKey("max_audio_cache_mb")
        val CACHE_DEFAULTS_VERSION = intPreferencesKey("cache_defaults_version")
        val LAST_QUEUE_INDEX = intPreferencesKey("last_queue_index")
        val LAST_QUEUE_POSITION_MS = longPreferencesKey("last_queue_position_ms")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PREFERRED_GENRES = stringPreferencesKey("preferred_genres")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val LAST_ACCOUNT_SYNC = longPreferencesKey("last_account_sync_ms")
    }
}
