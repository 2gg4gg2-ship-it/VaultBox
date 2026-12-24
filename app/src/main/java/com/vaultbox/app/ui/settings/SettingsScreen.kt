package com.vaultbox.app.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vaultbox.app.BuildConfig
import com.vaultbox.app.R
import com.vaultbox.app.data.repository.AppSettings
import com.vaultbox.app.data.repository.DefaultProjectMode
import com.vaultbox.app.data.repository.ThemeMode
import com.vaultbox.app.domain.usecase.ExportUseCase
import com.vaultbox.app.domain.usecase.ImportUseCase
import com.vaultbox.app.ui.SettingsViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val exportUseCase: ExportUseCase,
    private val importUseCase: ImportUseCase
) : androidx.lifecycle.ViewModel() {
    suspend fun exportJson(): String = exportUseCase.exportJson()
    suspend fun exportMarkdown(): String = exportUseCase.exportMarkdown()
    suspend fun importJson(raw: String, replace: Boolean) =
        importUseCase.parse(raw).mapCatching { importUseCase.import(it, replace) }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    settingsViewModel: SettingsViewModel,
    backupViewModel: BackupViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = backupViewModel.exportJson()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                }
                status = context.getString(R.string.settings_export_done)
            }
        }
    }

    val saveMdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = backupViewModel.exportMarkdown()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                }
                status = context.getString(R.string.settings_export_done)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = backupViewModel.importJson(raw, replace = false)
                status = result.fold(
                    onSuccess = { context.getString(R.string.settings_import_report, it.added, it.skipped, it.errors) },
                    onFailure = { context.getString(R.string.settings_import_failed) }
                )
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)

        Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ThemeMode.DARK to R.string.settings_theme_dark,
                ThemeMode.AMOLED to R.string.settings_theme_amoled,
                ThemeMode.LIGHT to R.string.settings_theme_light,
                ThemeMode.SYSTEM to R.string.settings_theme_system
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = settings.theme == mode,
                    onClick = { settingsViewModel.setTheme(mode) },
                    label = { Text(stringResource(label)) }
                )
            }
        }

        Text(stringResource(R.string.settings_default_project), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                DefaultProjectMode.LAST to R.string.settings_default_last,
                DefaultProjectMode.INBOX to R.string.settings_default_inbox,
                DefaultProjectMode.ASK to R.string.settings_default_ask
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = settings.defaultProjectMode == mode,
                    onClick = { settingsViewModel.setDefaultProjectMode(mode) },
                    label = { Text(stringResource(label)) }
                )
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.settings_biometric), modifier = Modifier.weight(1f))
            Switch(
                checked = settings.biometricLock,
                onCheckedChange = { settingsViewModel.setBiometric(it) }
            )
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.settings_notifications), modifier = Modifier.weight(1f))
            Switch(
                checked = settings.notificationsEnabled,
                onCheckedChange = { settingsViewModel.setNotifications(it) }
            )
        }

        Text(stringResource(R.string.settings_export), style = MaterialTheme.typography.titleMedium)
        Button(
            onClick = { saveJsonLauncher.launch("vaultbox-backup.json") },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.settings_export_json)) }
        Button(
            onClick = { saveMdLauncher.launch("vaultbox-backup.md") },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.settings_export_markdown)) }

        Text(stringResource(R.string.settings_import), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.settings_import_file)) }

        status?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }

        Text(
            stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            stringResource(R.string.settings_about_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
