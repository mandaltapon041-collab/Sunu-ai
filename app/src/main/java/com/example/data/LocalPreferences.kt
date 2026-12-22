package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sunuPrefs: DataStore<Preferences> by preferencesDataStore(name = "sunu_control_center")

data class LocalControlPrefs(
    val wakeWordEnabled: Boolean = false,
    val wakeWordPhrase: String = "Hello Maya",
    val voiceMuted: Boolean = false,
    val autoSpeakReplies: Boolean = true,
    val musicApiEndpoint: String = "",
    val musicApiKey: String = "",
    val customAiEndpoint: String = "",
    val customAiApiKey: String = "",
    val customAiModel: String = "",
    val memoryEnabled: Boolean = true,
    val localOnboardingDone: Boolean = false
)

class LocalPreferences(private val context: Context) {
    private object Keys {
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_PHRASE = stringPreferencesKey("wake_word_phrase")
        val VOICE_MUTED = booleanPreferencesKey("voice_muted")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val MUSIC_API_ENDPOINT = stringPreferencesKey("music_api_endpoint")
        val MUSIC_API_KEY = stringPreferencesKey("music_api_key")
        val CUSTOM_AI_ENDPOINT = stringPreferencesKey("custom_ai_endpoint")
        val CUSTOM_AI_KEY = stringPreferencesKey("custom_ai_key")
        val CUSTOM_AI_MODEL = stringPreferencesKey("custom_ai_model")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val LOCAL_ONBOARDING_DONE = booleanPreferencesKey("local_onboarding_done")
    }

    val prefsFlow: Flow<LocalControlPrefs> = context.sunuPrefs.data.map { p ->
        LocalControlPrefs(
            wakeWordEnabled = p[Keys.WAKE_WORD_ENABLED] ?: false,
            wakeWordPhrase = p[Keys.WAKE_WORD_PHRASE] ?: "Hello Maya",
            voiceMuted = p[Keys.VOICE_MUTED] ?: false,
            autoSpeakReplies = p[Keys.AUTO_SPEAK] ?: true,
            musicApiEndpoint = p[Keys.MUSIC_API_ENDPOINT] ?: "",
            musicApiKey = p[Keys.MUSIC_API_KEY] ?: "",
            customAiEndpoint = p[Keys.CUSTOM_AI_ENDPOINT] ?: "",
            customAiApiKey = p[Keys.CUSTOM_AI_KEY] ?: "",
            customAiModel = p[Keys.CUSTOM_AI_MODEL] ?: "",
            memoryEnabled = p[Keys.MEMORY_ENABLED] ?: true,
            localOnboardingDone = p[Keys.LOCAL_ONBOARDING_DONE] ?: false
        )
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.sunuPrefs.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakeWordPhrase(phrase: String) {
        context.sunuPrefs.edit { it[Keys.WAKE_WORD_PHRASE] = phrase.trim().ifBlank { "Hello Maya" }.take(40) }
    }

    suspend fun setVoiceMuted(muted: Boolean) {
        context.sunuPrefs.edit { it[Keys.VOICE_MUTED] = muted }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.sunuPrefs.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.sunuPrefs.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    suspend fun setMusicApiConfig(endpoint: String, apiKey: String) {
        context.sunuPrefs.edit {
            it[Keys.MUSIC_API_ENDPOINT] = endpoint.trim()
            it[Keys.MUSIC_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setCustomAiConfig(endpoint: String, apiKey: String, model: String) {
        context.sunuPrefs.edit {
            it[Keys.CUSTOM_AI_ENDPOINT] = endpoint.trim()
            it[Keys.CUSTOM_AI_KEY] = apiKey.trim()
            it[Keys.CUSTOM_AI_MODEL] = model.trim()
        }
    }

    suspend fun setLocalOnboardingDone(done: Boolean) {
        context.sunuPrefs.edit { it[Keys.LOCAL_ONBOARDING_DONE] = done }
    }
}
