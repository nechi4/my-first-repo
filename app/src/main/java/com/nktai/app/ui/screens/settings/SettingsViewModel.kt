package com.nktai.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nktai.app.data.repository.SettingsRepository
import com.nktai.app.domain.model.SpokenLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val apiKey: String = "",
    val spokenLanguage: SpokenLanguage = SpokenLanguage.AUTO,
    val callRecordingEnabled: Boolean = false,
    val callRecordingConsentGiven: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.apiKey,
        settingsRepository.spokenLanguage,
        settingsRepository.callRecordingEnabled,
        settingsRepository.callRecordingConsentGiven
    ) { apiKey, language, callEnabled, consent ->
        SettingsUiState(apiKey, language, callEnabled, consent)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setApiKey(key: String) {
        viewModelScope.launch { settingsRepository.setApiKey(key) }
    }

    fun setSpokenLanguage(language: SpokenLanguage) {
        viewModelScope.launch { settingsRepository.setSpokenLanguage(language) }
    }

    /** Call only after the user has confirmed the legal-consent dialog. */
    fun enableCallRecordingWithConsent() {
        viewModelScope.launch {
            settingsRepository.setCallRecordingConsentGiven(true)
            settingsRepository.setCallRecordingEnabled(true)
        }
    }

    fun disableCallRecording() {
        viewModelScope.launch { settingsRepository.setCallRecordingEnabled(false) }
    }
}
