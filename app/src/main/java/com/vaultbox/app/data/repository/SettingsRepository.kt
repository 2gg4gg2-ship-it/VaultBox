package com.vaultbox.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "vaultbox_settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT, AMOLED }
enum class DefaultProjectMode { LAST, INBOX, ASK }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    val accentColor: Long = 0xFF6C8CFF,
    val language: String = "system",
    val defaultProjectMode: DefaultProjectMode = DefaultProjectMode.LAST,
    val lastProjectId: Long = 1L,
    val onboardingDone: Boolean = false,
    val biometricLock: Boolean = false,
    val backupFolderUri: String? = null,
    val autoBackup: Boolean = false,
    val notificationsEnabled: Boolean = true
)

@Singleton
class SettingsRepository @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context
) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val accent = longPreferencesKey("accent")
        val language = stringPreferencesKey("language")
        val defaultProjectMode = stringPreferencesKey("default_project_mode")
        val lastProjectId = longPreferencesKey("last_project_id")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val biometricLock = booleanPreferencesKey("biometric_lock")
        val backupFolderUri = stringPreferencesKey("backup_folder_uri")
        val autoBackup = booleanPreferencesKey("auto_backup")
        val notifications = booleanPreferencesKey("notifications_enabled")
        val recentQueries = stringPreferencesKey("recent_queries")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            theme = runCatching { ThemeMode.valueOf(prefs[Keys.theme] ?: ThemeMode.DARK.name) }.getOrDefault(ThemeMode.DARK),
            accentColor = prefs[Keys.accent] ?: 0xFF6C8CFF,
            language = prefs[Keys.language] ?: "system",
            defaultProjectMode = runCatching { DefaultProjectMode.valueOf(prefs[Keys.defaultProjectMode] ?: DefaultProjectMode.LAST.name) }
                .getOrDefault(DefaultProjectMode.LAST),
            lastProjectId = prefs[Keys.lastProjectId] ?: 1L,
            onboardingDone = prefs[Keys.onboardingDone] ?: false,
            biometricLock = prefs[Keys.biometricLock] ?: false,
            backupFolderUri = prefs[Keys.backupFolderUri],
            autoBackup = prefs[Keys.autoBackup] ?: false,
            notificationsEnabled = prefs[Keys.notifications] ?: true
        )
    }

    val recentQueries: Flow<List<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.recentQueries]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
    }

    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.theme] = mode.name }

    suspend fun lastProjectIdOnce(): Long = context.dataStore.data.map { it[Keys.lastProjectId] ?: 1L }.first()

    suspend fun onboardingDoneOnce(): Boolean = context.dataStore.data.map { it[Keys.onboardingDone] ?: false }.first()
    suspend fun setAccent(color: Long) = context.dataStore.edit { it[Keys.accent] = color }
    suspend fun setLanguage(lang: String) = context.dataStore.edit { it[Keys.language] = lang }
    suspend fun setDefaultProjectMode(mode: DefaultProjectMode) = context.dataStore.edit { it[Keys.defaultProjectMode] = mode.name }
    suspend fun setLastProject(id: Long) = context.dataStore.edit { it[Keys.lastProjectId] = id }
    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[Keys.onboardingDone] = done }
    suspend fun setBiometricLock(enabled: Boolean) = context.dataStore.edit { it[Keys.biometricLock] = enabled }
    suspend fun setBackupFolder(uri: String?) = context.dataStore.edit {
        if (uri == null) it.remove(Keys.backupFolderUri) else it[Keys.backupFolderUri] = uri
    }
    suspend fun setAutoBackup(enabled: Boolean) = context.dataStore.edit { it[Keys.autoBackup] = enabled }
    suspend fun setNotifications(enabled: Boolean) = context.dataStore.edit { it[Keys.notifications] = enabled }

    suspend fun addRecentQuery(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.recentQueries]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
            val updated = (listOf(clean) + current.filter { !it.equals(clean, ignoreCase = true) }).take(10)
            prefs[Keys.recentQueries] = updated.joinToString("\n")
        }
    }
}
