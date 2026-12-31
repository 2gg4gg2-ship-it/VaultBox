package com.vaultbox.ui.settings

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vaultbox.R
import com.vaultbox.data.backup.AutoBackup
import com.vaultbox.data.backup.BackupService
import com.vaultbox.data.backup.ImportMode
import com.vaultbox.ui.theme.VaultColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    onOpenTrash: () -> Unit,
    backupService: BackupService,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = remember { appVersion(context) }

    var status by remember { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<ImportMode?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }
    var autoFolder by remember { mutableStateOf(AutoBackup.folder(context)) }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            AutoBackup.enable(context, uri)
            autoFolder = AutoBackup.folder(context)
            status = context.getString(R.string.auto_backup_enabled)
        }
    }

    val createLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                status = try {
                    val report = backupService.export(uri)
                    context.getString(R.string.backup_exported, report.ideas, report.covers)
                } catch (e: Exception) {
                    context.getString(R.string.backup_failed)
                }
            }
        }
    }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val mode = pendingImport
        pendingImport = null
        if (uri != null && mode != null) {
            scope.launch {
                status = try {
                    val report = backupService.import(uri, mode)
                    context.getString(R.string.backup_imported, report.ideasAdded, report.ideasSkipped)
                } catch (e: Exception) {
                    context.getString(R.string.backup_failed)
                }
            }
        }
    }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text(stringResource(R.string.backup_replace_title)) },
            text = { Text(stringResource(R.string.backup_replace_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReplace = false
                    pendingImport = ImportMode.REPLACE
                    openLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                }) {
                    Text(stringResource(R.string.backup_replace_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplace = false }) {
                    Text(stringResource(R.string.share_cancel))
                }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.tab_settings),
            style = MaterialTheme.typography.titleLarge,
            color = VaultColors.TextPrimary,
        )

        SettingsRow(title = stringResource(R.string.settings_trash), onClick = onOpenTrash)

        ThemeChooser()

        Text(
            text = stringResource(R.string.backup_title),
            style = MaterialTheme.typography.labelLarge,
            color = VaultColors.TextSecondary,
        )
        Button(
            onClick = { createLauncher.launch("vaultbox-backup.zip") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.backup_export))
        }
        OutlinedButton(
            onClick = {
                pendingImport = ImportMode.MERGE
                openLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.backup_import_merge))
        }
        OutlinedButton(
            onClick = { confirmReplace = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.backup_import_replace))
        }

        if (status.isNotEmpty()) {
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = VaultColors.TextSecondary,
            )
        }

        Text(
            text = stringResource(R.string.auto_backup_title),
            style = MaterialTheme.typography.labelLarge,
            color = VaultColors.TextSecondary,
        )
        Text(
            text = if (autoFolder == null) {
                stringResource(R.string.auto_backup_off)
            } else {
                stringResource(R.string.auto_backup_on)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = VaultColors.TextMuted,
        )
        OutlinedButton(
            onClick = { folderLauncher.launch(null) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.auto_backup_choose))
        }
        if (autoFolder != null) {
            TextButton(onClick = {
                AutoBackup.disable(context)
                autoFolder = null
                status = context.getString(R.string.auto_backup_disabled)
            }) {
                Text(stringResource(R.string.auto_backup_disable))
            }
        }

        Text(
            text = stringResource(R.string.settings_version, version),
            style = MaterialTheme.typography.bodyMedium,
            color = VaultColors.TextMuted,
        )
    }
}

@Composable
private fun SettingsRow(title: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = VaultColors.BgCard,
        border = BorderStroke(1.dp, VaultColors.BorderSubtle),
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = VaultColors.TextPrimary,
        )
    }
}

@Suppress("DEPRECATION")
private fun appVersion(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
} catch (e: Exception) {
    ""
}
