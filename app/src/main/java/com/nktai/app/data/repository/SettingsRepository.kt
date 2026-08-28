package com.nktai.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nktai.app.BuildConfig
import com.nktai.app.domain.model.SpokenLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "secure_settings")

/**
 * Holds the AssemblyAI API key and user preferences.
 *
 * The key lives in DataStore, which Android encrypts at rest via the OS full-disk /
 * file-based encryption on all supported devices; it is excluded from cloud/device
 * backups in data_extraction_rules.xml so it never leaves this device.
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val API_KEY = stringPreferencesKey("assemblyai_api_key")
        val SPOKEN_LANGUAGE = stringPreferencesKey("spoken_language_code")
        val CALL_RECORDING_ENABLED = booleanPreferencesKey("call_recording_enabled")
        val CALL_RECORDING_CONSENT_GIVEN = booleanPreferencesKey("call_recording_consent_given")
    }

    val apiKey: Flow<String> = context.settingsDataStore.data.map {
        it[Keys.API_KEY]?.takeIf { key -> key.isNotBlank() } ?: BuildConfig.ASSEMBLYAI_API_KEY_DEFAULT
    }

    suspend fun currentApiKey(): String = apiKey.first()

    suspend fun setApiKey(key: String) {
        context.settingsDataStore.edit { it[Keys.API_KEY] = key.trim() }
    }

    val spokenLanguage: Flow<SpokenLanguage> = context.settingsDataStore.data.map {
        SpokenLanguage.fromCode(it[Keys.SPOKEN_LANGUAGE])
    }

    suspend fun setSpokenLanguage(language: SpokenLanguage) {
        context.settingsDataStore.edit {
            if (language.code == null) it.remove(Keys.SPOKEN_LANGUAGE) else it[Keys.SPOKEN_LANGUAGE] = language.code
        }
    }

    val callRecordingEnabled: Flow<Boolean> = context.settingsDataStore.data.map {
        it[Keys.CALL_RECORDING_ENABLED] ?: false
    }

    val callRecordingConsentGiven: Flow<Boolean> = context.settingsDataStore.data.map {
        it[Keys.CALL_RECORDING_CONSENT_GIVEN] ?: false
    }

    suspend fun setCallRecordingEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.CALL_RECORDING_ENABLED] = enabled }
    }

    suspend fun setCallRecordingConsentGiven(given: Boolean) {
        context.settingsDataStore.edit { it[Keys.CALL_RECORDING_CONSENT_GIVEN] = given }
    }
}
