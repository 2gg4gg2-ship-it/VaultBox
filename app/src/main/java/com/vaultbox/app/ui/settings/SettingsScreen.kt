package com.vaultbox.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vaultbox.app.BuildConfig
import com.vaultbox.app.R
import com.vaultbox.app.domain.model.AppLanguage
import com.vaultbox.app.domain.model.SaveBehavior
import com.vaultbox.app.domain.model.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.openOutputStream(it)?.use { stream ->
                    stream.write(viewModel.exportJson().toByteArray())
                }
            }
        }
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        uri?.let {
            runCatching {
                val docs = viewModel.exportMarkdown()
                val content = docs.entries.joinToString("\n\n") { (name, text) -> "# $name\n\n$text" }
                context.contentResolver.openOutputStream(it)?.use { stream -> stream.write(content.toByteArray()) }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                val payload = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }
                if (payload != null) {
                    viewModel.importJson(payload, replace = false) { }
                }
            }
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)

            SettingsCard(title = stringResource(R.string.settings_appearance)) {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.theme == mode,
                            onClick = { viewModel.setTheme(mode) },
                            label = { Text(stringResource(themeLabel(mode))) }
                        )
                    }
                }
            }

            SettingsCard(title = stringResource(R.string.settings_card_language)) {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { language ->
                        FilterChip(
                            selected = state.language == language,
                            onClick = { viewModel.setLanguage(language) },
                            label = { Text(stringResource(languageLabel(language))) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_save_behavior), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SaveBehavior.entries.forEach { behavior ->
                        FilterChip(
                            selected = state.saveBehavior == behavior,
                            onClick = { viewModel.setSaveBehavior(behavior) },
                            label = { Text(stringResource(behaviorLabel(behavior))) }
                        )
                    }
                }
            }

            SettingsCard(title = stringResource(R.string.settings_card_media)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_cache))
                        Text(
                            stringResource(R.string.settings_cache_size, formatBytes(state.cacheBytes)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(onClick = { viewModel.clearCache() }) { Text(stringResource(R.string.action_clear)) }
                }
            }

            SettingsCard(title = stringResource(R.string.settings_card_security)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_biometric), modifier = Modifier.weight(1f))
                    Switch(checked = state.biometric, onCheckedChange = { viewModel.setBiometric(it) })
                }
                Text(stringResource(R.string.settings_export), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = { exportJsonLauncher.launch("vaultbox-backup.json") }) {
                        Text(stringResource(R.string.settings_export_json))
                    }
                    Button(onClick = { exportMarkdownLauncher.launch("vaultbox-backup.md") }) {
                        Text(stringResource(R.string.settings_export_markdown))
                    }
                }
                Text(stringResource(R.string.settings_import), style = MaterialTheme.typography.labelLarge)
                Button(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                    Text(stringResource(R.string.settings_import_merge))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    stringResource(R.string.settings_about_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Карточка настроек: фон #14161B (surfaceVariant), скругление 20 dp, внутренний отступ 16 dp. */
@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

private fun themeLabel(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.DARK -> R.string.settings_theme_dark
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.AMOLED -> R.string.settings_theme_amoled
}

private fun languageLabel(language: AppLanguage): Int = when (language) {
    AppLanguage.SYSTEM -> R.string.settings_language_system
    AppLanguage.RU -> R.string.language_ru
    AppLanguage.EN -> R.string.language_en
    AppLanguage.UK -> R.string.language_uk
}

private fun behaviorLabel(behavior: SaveBehavior): Int = when (behavior) {
    SaveBehavior.LAST_PROJECT -> R.string.settings_save_last
    SaveBehavior.INBOX -> R.string.settings_save_inbox
    SaveBehavior.ASK -> R.string.settings_save_ask
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "${bytes / (1024 * 1024)} MB"
}
