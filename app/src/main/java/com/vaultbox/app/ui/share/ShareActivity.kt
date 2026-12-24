package com.vaultbox.app.ui.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vaultbox.app.R
import com.vaultbox.app.data.repository.ThemeMode
import com.vaultbox.app.ui.MainActivity
import com.vaultbox.app.ui.theme.VaultBoxTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedText = extractText(intent)
        val uris = extractUris(intent)
        val mimes = extractMimes(intent)
        setContent {
            VaultBoxTheme(themeMode = ThemeMode.DARK) {
                val vm: ShareViewModel = hiltViewModel()
                LaunchedEffect(sharedText, uris) { vm.init(sharedText, uris, mimes) }
                val state by vm.state.collectAsState()
                ShareBottomSheet(
                    state = state,
                    onSelectProject = vm::selectProject,
                    onSelectLink = vm::selectLink,
                    onNoteChange = vm::updateNote,
                    onSave = { open ->
                        vm.save(open) { ideaId ->
                            android.widget.Toast.makeText(
                                this@ShareActivity,
                                getString(R.string.share_saved_toast, vm.savedProjectName()),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            if (open) {
                                startActivity(
                                    Intent(this@ShareActivity, MainActivity::class.java)
                                        .putExtra(MainActivity.EXTRA_OPEN_IDEA, ideaId)
                                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                )
                            }
                            finish()
                        }
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun extractText(intent: Intent?): String? {
        if (intent == null) return null
        val direct = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        if (!direct.isNullOrBlank()) return direct
        val html = intent.getStringExtra(Intent.EXTRA_HTML_TEXT)
        return html
    }

    private fun extractUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val single = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        if (single != null) return listOf(single)
        val multiple = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
        return multiple.orEmpty()
    }

    private fun extractMimes(intent: Intent?): List<String> {
        val type = intent?.type ?: return emptyList()
        return if (type.contains("/")) listOf(type) else emptyList()
    }

    companion object {
        fun intentForTest(context: Context, text: String): Intent =
            Intent(context, ShareActivity::class.java).apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
    }
}

@Composable
private fun ShareBottomSheet(
    state: ShareUiState,
    onSelectProject: (Long) -> Unit,
    onSelectLink: (Int) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var showDuplicateDialog by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxWidth().heightIn(min = 420.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.share_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.cd_close))
                }
            }

            if (state.loading) {
                Text(stringResource(R.string.share_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                if (state.links.size > 1) {
                    Text(stringResource(R.string.share_links_title), style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.links.size) { index ->
                            FilterChip(
                                selected = state.selectedLinkIndex == index,
                                onClick = { onSelectLink(index) },
                                label = { Text(state.links[index].take(36), maxLines = 1) }
                            )
                        }
                    }
                } else if (state.links.size == 1) {
                    Text(
                        state.links.first(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }

                if (state.attachmentCount > 0) {
                    Text(
                        "Вложений: ${state.attachmentCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(stringResource(R.string.share_project), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.projects, key = { it.id }) { project ->
                        FilterChip(
                            selected = project.id == state.selectedProjectId,
                            onClick = { onSelectProject(project.id) },
                            label = { Text(project.name) },
                            leadingIcon = {
                                Box(
                                    Modifier.height(10.dp)
                                ) {
                                    Text("●", color = Color(project.colorArgb))
                                }
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = state.note,
                    onValueChange = onNoteChange,
                    label = { Text(stringResource(R.string.share_note_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp, max = 140.dp)
                )

                if (state.duplicateProjectName != null) {
                    Text(
                        stringResource(R.string.share_duplicate_title, state.duplicateProjectName),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) { Text(stringResource(R.string.action_cancel)) }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { onSave(true) },
                        enabled = !state.saving,
                        modifier = Modifier.height(48.dp)
                    ) { Text(stringResource(R.string.share_save_and_open)) }
                }
                Button(
                    onClick = {
                        if (state.duplicateProjectName != null) showDuplicateDialog = true else onSave(false)
                    },
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text(
                        if (state.saving) stringResource(R.string.share_saving) else stringResource(R.string.share_save),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showDuplicateDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicateDialog = false },
            title = { Text(stringResource(R.string.share_duplicate_title, state.duplicateProjectName.orEmpty())) },
            confirmButton = {
                TextButton(onClick = {
                    showDuplicateDialog = false
                    onSave(false)
                }) { Text(stringResource(R.string.share_duplicate_save_anyway)) }
            },
            dismissButton = {
                TextButton(onClick = { showDuplicateDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
    }
}
