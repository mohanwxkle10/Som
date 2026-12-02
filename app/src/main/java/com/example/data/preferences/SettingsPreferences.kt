package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.somChatDataStore: DataStore<Preferences> by preferencesDataStore(name = "somchat_settings")

data class LocalSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class SettingsPreferences(private val context: Context) {
    private val languageKey = stringPreferencesKey("app_language")
    private val themeKey = stringPreferencesKey("theme_mode")

    val settingsFlow: Flow<LocalSettings> = context.somChatDataStore.data.map { prefs ->
        LocalSettings(
            language = AppLanguage.fromCode(prefs[languageKey]),
            themeMode = ThemeMode.fromKey(prefs[themeKey])
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.somChatDataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.somChatDataStore.edit { prefs ->
            prefs[themeKey] = mode.storageKey
        }
    }
}
