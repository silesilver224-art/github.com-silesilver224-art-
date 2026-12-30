package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import com.example.data.model.VoicePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "personally_music_prefs"
)

data class StudioSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultLanguage: String = "English",
    val defaultVoice: VoicePreference = VoicePreference.ANY,
    val defaultDurationSeconds: Int = 180,
    val artistName: String = "My Studio"
)

class StudioPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val DEFAULT_VOICE = stringPreferencesKey("default_voice")
        val DEFAULT_DURATION_SECONDS = intPreferencesKey("default_duration_seconds")
        val ARTIST_NAME = stringPreferencesKey("artist_name")
        val LEGACY_ENDPOINT = stringPreferencesKey("custom_music_endpoint")
        val LEGACY_TOKEN = stringPreferencesKey("backend_auth_token")
        val AUTO_WIZARD_DRAFT_JSON = stringPreferencesKey("auto_wizard_draft_json")
    }

    val autoWizardDraftJson: Flow<String> = context.studioDataStore.data.map { prefs ->
        prefs[Keys.AUTO_WIZARD_DRAFT_JSON].orEmpty()
    }

    val settings: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE] ?: "English",
            defaultVoice = prefs[Keys.DEFAULT_VOICE]
                ?.let { runCatching { VoicePreference.valueOf(it) }.getOrNull() }
                ?: VoicePreference.ANY,
            defaultDurationSeconds = prefs[Keys.DEFAULT_DURATION_SECONDS] ?: 180,
            artistName = prefs[Keys.ARTIST_NAME] ?: "My Studio"
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultLanguage(language: String) {
        context.studioDataStore.edit { it[Keys.DEFAULT_LANGUAGE] = language }
    }

    suspend fun setDefaultVoice(voice: VoicePreference) {
        context.studioDataStore.edit { it[Keys.DEFAULT_VOICE] = voice.name }
    }

    suspend fun setDefaultDurationSeconds(seconds: Int) {
        context.studioDataStore.edit { it[Keys.DEFAULT_DURATION_SECONDS] = seconds.coerceIn(30, 300) }
    }

    suspend fun setArtistName(name: String) {
        context.studioDataStore.edit { it[Keys.ARTIST_NAME] = name.trim().ifBlank { "My Studio" } }
    }

    suspend fun saveAutoWizardDraftJson(json: String) {
        context.studioDataStore.edit { it[Keys.AUTO_WIZARD_DRAFT_JSON] = json }
    }

    suspend fun clearAutoWizardDraft() {
        context.studioDataStore.edit { it.remove(Keys.AUTO_WIZARD_DRAFT_JSON) }
    }

    /** Clears any legacy Cloud Run URL or token stored by earlier builds. */
    suspend fun purgeLegacyCloudCredentials() {
        context.studioDataStore.edit { prefs ->
            prefs.remove(Keys.LEGACY_ENDPOINT)
            prefs.remove(Keys.LEGACY_TOKEN)
        }
    }
}
