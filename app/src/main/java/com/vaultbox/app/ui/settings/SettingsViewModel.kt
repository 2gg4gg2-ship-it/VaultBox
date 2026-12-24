package com.vaultbox.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.repository.BackupRepository
import com.vaultbox.app.data.repository.SettingsRepository
import com.vaultbox.app.data.storage.AttachmentStore
import com.vaultbox.app.domain.model.AppLanguage
import com.vaultbox.app.domain.model.SaveBehavior
import com.vaultbox.app.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val theme: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val saveBehavior: SaveBehavior = SaveBehavior.LAST_PROJECT,
    val cacheBytes: Long = 0L,
    val biometric: Boolean = false,
    val autoBackup: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val backup: BackupRepository,
    private val attachments: AttachmentStore
) : ViewModel() {

    private val cacheBytes = MutableStateFlow(attachments.cacheSizeBytes())
    private val message = MutableStateFlow<String?>(null)
    val messages: StateFlow<String?> = message

    val state: StateFlow<SettingsUiState> = combine(
        combine(settings.theme, settings.language, settings.saveBehavior) { theme, language, behavior ->
            SettingsUiState(theme = theme, language = language, saveBehavior = behavior)
        },
        cacheBytes,
        settings.biometric,
        settings.autoBackup
    ) { base, cache, biometric, autoBackup ->
        base.copy(cacheBytes = cache, biometric = biometric, autoBackup = autoBackup)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setTheme(mode) }
    fun setLanguage(language: AppLanguage) = viewModelScope.launch { settings.setLanguage(language) }
    fun setSaveBehavior(behavior: SaveBehavior) = viewModelScope.launch { settings.setSaveBehavior(behavior) }
    fun setBiometric(enabled: Boolean) = viewModelScope.launch { settings.setBiometric(enabled) }
    fun setAutoBackup(enabled: Boolean) = viewModelScope.launch { settings.setAutoBackup(enabled) }

    fun clearCache() {
        attachments.clearPreviewCache()
        cacheBytes.value = attachments.cacheSizeBytes()
        message.value = "cache_cleared"
    }

    fun exportJson(): String = runCatching { kotlinx.coroutines.runBlocking { backup.exportJson(null) } }.getOrDefault("{}")

    fun exportMarkdown(): Map<String, String> =
        runCatching { kotlinx.coroutines.runBlocking { backup.exportMarkdown(null) } }.getOrDefault(emptyMap())

    fun importJson(payload: String, replace: Boolean, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val report = backup.importJson(payload, replace)
            onResult("added=${report.added},skipped=${report.skipped},errors=${report.errors}")
        }
    }

    fun consumeMessage() { message.value = null }
}
