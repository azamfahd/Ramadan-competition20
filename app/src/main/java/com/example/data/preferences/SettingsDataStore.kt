package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ramadan_quiz_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CONTESTANT_COUNT = intPreferencesKey("contestant_count")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val DEFAULT_TIMER = intPreferencesKey("default_timer_seconds")
        val COMPETITION_NAME = stringPreferencesKey("competition_name")
        val ORGANIZER_NAME = stringPreferencesKey("organizer_name")
        val HIJRI_YEAR = stringPreferencesKey("hijri_year")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        readSettings(prefs)
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val next = transform(readSettings(prefs))
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.DARK_THEME] = next.themeMode == ThemeMode.DARK || next.isDarkTheme
            prefs[Keys.CONTESTANT_COUNT] = next.contestantCount.coerceIn(2, 30)
            prefs[Keys.SOUND_ENABLED] = next.soundEnabled
            prefs[Keys.DEFAULT_TIMER] = next.defaultTimerSeconds
            prefs[Keys.COMPETITION_NAME] = next.competitionName.ifBlank { "المسابقة الرمضانية" }
            prefs[Keys.ORGANIZER_NAME] = next.organizerName.ifBlank { "حمزة الفهيدي" }
            prefs[Keys.HIJRI_YEAR] = next.hijriYear.ifBlank { "1447هـ" }
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        update {
            it.copy(
                isDarkTheme = enabled,
                themeMode = if (enabled) ThemeMode.DARK else ThemeMode.LIGHT
            )
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        update { it.copy(soundEnabled = enabled) }
    }

    suspend fun setDefaultTimerSeconds(seconds: Int) {
        update { it.copy(defaultTimerSeconds = seconds) }
    }

    private fun readSettings(prefs: Preferences): AppSettings {
        val legacyDark = prefs[Keys.DARK_THEME] ?: false
        val mode = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: if (legacyDark) ThemeMode.DARK else ThemeMode.SYSTEM

        return AppSettings(
            themeMode = mode,
            isDarkTheme = mode == ThemeMode.DARK,
            contestantCount = prefs[Keys.CONTESTANT_COUNT] ?: 12,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            defaultTimerSeconds = prefs[Keys.DEFAULT_TIMER] ?: 30,
            competitionName = prefs[Keys.COMPETITION_NAME] ?: "المسابقة الرمضانية",
            organizerName = prefs[Keys.ORGANIZER_NAME] ?: "حمزة الفهيدي",
            hijriYear = prefs[Keys.HIJRI_YEAR] ?: "1447هـ"
        )
    }
}
