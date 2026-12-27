package com.myhelper.app.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "my_helper_settings")

data class UserSettings(
    val language: String = "en",
    val themeMode: String = "system",
    val downloadFolder: String = "Downloads/MyHelper",
    val wifiOnly: Boolean = false,
    val maxSimultaneous: Int = 2,
    val notificationsEnabled: Boolean = true,
    val defaultQuality: String = "best"
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DOWNLOAD_FOLDER = stringPreferencesKey("download_folder")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val MAX_SIMULTANEOUS = intPreferencesKey("max_simultaneous")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            language = prefs[Keys.LANGUAGE] ?: "en",
            themeMode = prefs[Keys.THEME_MODE] ?: "system",
            downloadFolder = prefs[Keys.DOWNLOAD_FOLDER] ?: "Downloads/MyHelper",
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            maxSimultaneous = (prefs[Keys.MAX_SIMULTANEOUS] ?: 2).coerceIn(1, 3),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: "best"
        )
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setDownloadFolder(folder: String) {
        context.dataStore.edit { it[Keys.DOWNLOAD_FOLDER] = folder }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setMaxSimultaneous(count: Int) {
        context.dataStore.edit { it[Keys.MAX_SIMULTANEOUS] = count.coerceIn(1, 3) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setDefaultQuality(quality: String) {
        context.dataStore.edit { it[Keys.DEFAULT_QUALITY] = quality }
    }
}
