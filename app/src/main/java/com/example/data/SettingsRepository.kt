package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AnalysisBackendMode
import com.example.domain.AnnouncementVerbosity
import com.example.domain.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "basira_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val VERBOSITY = stringPreferencesKey("announcement_verbosity")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val VOICE_COMMANDS_ENABLED = booleanPreferencesKey("voice_commands_enabled")
        val BACKEND_MODE = stringPreferencesKey("backend_mode")
        val PROXY_BASE_URL = stringPreferencesKey("proxy_base_url")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val UPLOAD_CONSENT_GRANTED = booleanPreferencesKey("upload_consent_granted")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val verbosity = runCatching {
            AnnouncementVerbosity.valueOf(prefs[Keys.VERBOSITY] ?: AnnouncementVerbosity.FULL.name)
        }.getOrDefault(AnnouncementVerbosity.FULL)

        val backendMode = runCatching {
            AnalysisBackendMode.valueOf(prefs[Keys.BACKEND_MODE] ?: AnalysisBackendMode.FIREBASE_AI.name)
        }.getOrDefault(AnalysisBackendMode.FIREBASE_AI)

        AppSettings(
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.8f),
            announcementVerbosity = verbosity,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            voiceCommandsEnabled = prefs[Keys.VOICE_COMMANDS_ENABLED] ?: true,
            backendMode = backendMode,
            proxyBaseUrl = prefs[Keys.PROXY_BASE_URL]?.takeIf { it.isNotBlank() } ?: "http://10.0.2.2:3000",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            uploadConsentGranted = prefs[Keys.UPLOAD_CONSENT_GRANTED] ?: false
        )
    }

    suspend fun setSpeechRate(rate: Float) {
        context.settingsDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setVerbosity(verbosity: AnnouncementVerbosity) {
        context.settingsDataStore.edit { it[Keys.VERBOSITY] = verbosity.name }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setVoiceCommandsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VOICE_COMMANDS_ENABLED] = enabled }
    }

    suspend fun setBackendMode(mode: AnalysisBackendMode) {
        context.settingsDataStore.edit { it[Keys.BACKEND_MODE] = mode.name }
    }

    suspend fun setProxyBaseUrl(url: String) {
        context.settingsDataStore.edit { it[Keys.PROXY_BASE_URL] = url.trim() }
    }

    suspend fun markOnboardingCompleted() {
        context.settingsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = true }
    }

    suspend fun setUploadConsentGranted(granted: Boolean) {
        context.settingsDataStore.edit { it[Keys.UPLOAD_CONSENT_GRANTED] = granted }
    }
}
