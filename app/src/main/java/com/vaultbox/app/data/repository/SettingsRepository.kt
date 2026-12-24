package com.vaultbox.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vaultbox.app.domain.model.AppLanguage
import com.vaultbox.app.domain.model.SaveBehavior
import com.vaultbox.app.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "vaultbox_settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val language = stringPreferencesKey("language")
        val saveBehavior = stringPreferencesKey("save_behavior")
        val lastProjectId = longPreferencesKey("last_project_id")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val backupFolderUri = stringPreferencesKey("backup_folder_uri")
        val autoBackup = booleanPreferencesKey("auto_backup")
        val biometric = booleanPreferencesKey("biometric")
        val recentSearches = stringPreferencesKey("recent_searches")
        val cacheBytes = longPreferencesKey("cache_bytes")
        val notificationAsked = booleanPreferencesKey("notification_asked")
        val lastBackupAt = longPreferencesKey("last_backup_at")
    }

    val theme: Flow<ThemeMode> = context.dataStore.data.map {
        runCatching { ThemeMode.valueOf(it[Keys.theme] ?: ThemeMode.DARK.name) }.getOrDefault(ThemeMode.DARK)
    }

    val language: Flow<AppLanguage> = context.dataStore.data.map {
        runCatching { AppLanguage.valueOf(it[Keys.language] ?: AppLanguage.SYSTEM.name) }.getOrDefault(AppLanguage.SYSTEM)
    }

    val saveBehavior: Flow<SaveBehavior> = context.dataStore.data.map {
        runCatching { SaveBehavior.valueOf(it[Keys.saveBehavior] ?: SaveBehavior.LAST_PROJECT.name) }
            .getOrDefault(SaveBehavior.LAST_PROJECT)
    }

    val lastProjectId: Flow<Long> = context.dataStore.data.map { it[Keys.lastProjectId] ?: 1L }
    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[Keys.onboardingDone] ?: false }
    val backupFolderUri: Flow<String?> = context.dataStore.data.map { it[Keys.backupFolderUri] }
    val autoBackup: Flow<Boolean> = context.dataStore.data.map { it[Keys.autoBackup] ?: false }
    val biometric: Flow<Boolean> = context.dataStore.data.map { it[Keys.biometric] ?: false }
    val lastBackupAt: Flow<Long> = context.dataStore.data.map { it[Keys.lastBackupAt] ?: 0L }

    val recentSearches: Flow<List<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.recentSearches].orEmpty().split("\n").filter { it.isNotBlank() }
    }

    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.theme] = mode.name }
    suspend fun setLanguage(language: AppLanguage) = context.dataStore.edit { it[Keys.language] = language.name }
    suspend fun setSaveBehavior(behavior: SaveBehavior) = context.dataStore.edit { it[Keys.saveBehavior] = behavior.name }
    suspend fun setLastProjectId(id: Long) = context.dataStore.edit { it[Keys.lastProjectId] = id }
    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[Keys.onboardingDone] = done }
    suspend fun setBackupFolderUri(uri: String?) = context.dataStore.edit {
        if (uri == null) it.remove(Keys.backupFolderUri) else it[Keys.backupFolderUri] = uri
    }
    suspend fun setAutoBackup(enabled: Boolean) = context.dataStore.edit { it[Keys.autoBackup] = enabled }
    suspend fun setBiometric(enabled: Boolean) = context.dataStore.edit { it[Keys.biometric] = enabled }
    suspend fun setLastBackupAt(time: Long) = context.dataStore.edit { it[Keys.lastBackupAt] = time }
    suspend fun setCacheBytes(bytes: Long) = context.dataStore.edit { it[Keys.cacheBytes] = bytes }

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.recentSearches].orEmpty().split("\n").filter { it.isNotBlank() }
            val updated = (listOf(trimmed) + current.filterNot { it.equals(trimmed, ignoreCase = true) }).take(10)
            prefs[Keys.recentSearches] = updated.joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() = context.dataStore.edit { it.remove(Keys.recentSearches) }
}
