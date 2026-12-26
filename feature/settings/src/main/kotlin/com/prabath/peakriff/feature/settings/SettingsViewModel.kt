package com.prabath.peakriff.feature.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prabath.peakriff.core.datastore.EncryptedSessionStore
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val isSignedIn: Boolean = false,
    val accountProfile: AccountProfile? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    sessionStore: EncryptedSessionStore,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        sessionStore.isSignedIn,
        sessionStore.accountProfile,
    ) { prefs, signedIn, profile ->
        SettingsUiState(
            preferences = prefs,
            isSignedIn = signedIn,
            accountProfile = if (signedIn) profile else null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Lazily,
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDynamicGradients(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicGradients(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setIncognitoMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setIncognitoMode(enabled) }
    }

    fun setPreferIpv4Dns(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPreferIpv4Dns(enabled) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWifiOnlyDownloads(enabled) }
    }

    fun setAudioQuality(quality: AudioQuality) {
        viewModelScope.launch { preferencesRepository.setAudioQuality(quality) }
    }

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSkipSilence(enabled) }
    }

    fun setIgnoreAudioFocus(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setIgnoreAudioFocus(enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setCrossfadeSeconds(seconds) }
    }

    fun setSponsorBlock(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSponsorBlockEnabled(enabled) }
    }

    fun setNormalizeAudio(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNormalizeAudio(enabled) }
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoplayEnabled(enabled) }
    }
}
