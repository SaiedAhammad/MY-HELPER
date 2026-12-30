package com.myhelper.app.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "my_helper_settings")

data class UserSettings(
    val language: String = "en",
    val themeMode: String = "dark",
    val downloadFolder: String = "Downloads/MyHelper",
    val wifiOnly: Boolean = false,
    val maxSimultaneous: Int = 2,
    val notificationsEnabled: Boolean = true,
    val defaultQuality: String = "best",
    val githubRepo: String = "SaiedAhammad/MY-HELPER",
    val githubToken: String = "",
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val appLockUseBiometric: Boolean = true,
    val lockedAppPackages: Set<String> = emptySet(),
    val userUid: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val userPhotoUrl: String = "",
    val userRefreshToken: String = "",
    // Google-owned AIs default to Chrome Custom Tab so your Google login stays signed in permanently!
    val chromeTabAiIds: Set<String> = DEFAULT_CHROME_TAB_AIS
)

val DEFAULT_CHROME_TAB_AIS = setOf("gemini", "notebooklm")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DOWNLOAD_FOLDER = stringPreferencesKey("download_folder")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val MAX_SIMULTANEOUS = intPreferencesKey("max_simultaneous")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val GITHUB_TOKEN = stringPreferencesKey("github_token")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val APP_LOCK_USE_BIOMETRIC = booleanPreferencesKey("app_lock_use_biometric")
        val LOCKED_APP_PACKAGES = stringSetPreferencesKey("locked_app_packages")
        val USER_UID = stringPreferencesKey("user_uid")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_PHOTO = stringPreferencesKey("user_photo")
        val USER_REFRESH_TOKEN = stringPreferencesKey("user_refresh_token")
        val CHROME_TAB_AI_IDS = stringSetPreferencesKey("chrome_tab_ai_ids")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: "dark"
        val resolvedTheme = if (rawTheme == "light") "light" else "dark"
        UserSettings(
            language = prefs[Keys.LANGUAGE] ?: "en",
            themeMode = resolvedTheme,
            downloadFolder = prefs[Keys.DOWNLOAD_FOLDER] ?: "Downloads/MyHelper",
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            maxSimultaneous = (prefs[Keys.MAX_SIMULTANEOUS] ?: 2).coerceIn(1, 3),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: "best",
            githubRepo = prefs[Keys.GITHUB_REPO]?.takeIf { it.isNotBlank() } ?: "SaiedAhammad/MY-HELPER",
            githubToken = prefs[Keys.GITHUB_TOKEN] ?: "",
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockPinHash = prefs[Keys.APP_LOCK_PIN_HASH] ?: "",
            appLockUseBiometric = prefs[Keys.APP_LOCK_USE_BIOMETRIC] ?: true,
            lockedAppPackages = prefs[Keys.LOCKED_APP_PACKAGES] ?: emptySet(),
            userUid = prefs[Keys.USER_UID] ?: "",
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            userName = prefs[Keys.USER_NAME] ?: "",
            userPhotoUrl = prefs[Keys.USER_PHOTO] ?: "",
            userRefreshToken = prefs[Keys.USER_REFRESH_TOKEN] ?: "",
            chromeTabAiIds = prefs[Keys.CHROME_TAB_AI_IDS] ?: DEFAULT_CHROME_TAB_AIS
        )
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = if (mode == "light") "light" else "dark" }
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

    suspend fun setGithubRepo(repo: String) {
        context.dataStore.edit { it[Keys.GITHUB_REPO] = repo.trim() }
    }

    suspend fun setGithubToken(token: String) {
        context.dataStore.edit { it[Keys.GITHUB_TOKEN] = token.trim() }
    }

    suspend fun setAppLock(enabled: Boolean, pinHash: String? = null, useBiometric: Boolean? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
            if (pinHash != null) prefs[Keys.APP_LOCK_PIN_HASH] = pinHash
            if (useBiometric != null) prefs[Keys.APP_LOCK_USE_BIOMETRIC] = useBiometric
        }
    }

    suspend fun setLockedAppPackages(packages: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCKED_APP_PACKAGES] = packages
        }
    }

    suspend fun saveUserAccount(uid: String, email: String, name: String, photoUrl: String, refreshToken: String) {
        context.dataStore.edit {
            it[Keys.USER_UID] = uid
            it[Keys.USER_EMAIL] = email
            it[Keys.USER_NAME] = name
            it[Keys.USER_PHOTO] = photoUrl
            it[Keys.USER_REFRESH_TOKEN] = refreshToken
        }
    }

    suspend fun clearUserAccount() {
        context.dataStore.edit {
            it.remove(Keys.USER_UID)
            it.remove(Keys.USER_EMAIL)
            it.remove(Keys.USER_NAME)
            it.remove(Keys.USER_PHOTO)
            it.remove(Keys.USER_REFRESH_TOKEN)
        }
    }

    suspend fun toggleAiChromeMode(aiId: String, useChromeTab: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.CHROME_TAB_AI_IDS] ?: DEFAULT_CHROME_TAB_AIS).toMutableSet()
            if (useChromeTab) current.add(aiId) else current.remove(aiId)
            prefs[Keys.CHROME_TAB_AI_IDS] = current
        }
    }
}
