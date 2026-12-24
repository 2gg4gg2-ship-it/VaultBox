package com.vaultbox.app.ui.trash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vaultbox.app.R
import com.vaultbox.app.ui.common.EmptyState
import com.vaultbox.app.ui.common.IdeaCard

@Composable
fun TrashScreen(
    onOpenIdea: (Long) -> Unit,
    viewModel: TrashViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    var showClearDialog by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }

    Scaffold { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(stringResource(R.string.tab_trash)) })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text(stringResource(R.string.tab_archive)) })
                if (tab == 0 && state.trash.isNotEmpty()) {
                    TextButton(onClick = { showClearDialog = true }) { Text(stringResource(R.string.action_clear)) }
                }
            }

            val items = if (tab == 0) state.trash else state.archive
            if (items.isEmpty()) {
                EmptyState(
                    title = stringResource(if (tab == 0) R.string.trash_empty_title else R.string.archive_empty_title),
                    text = stringResource(if (tab == 0) R.string.trash_empty_text else R.string.archive_empty_text)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items, key = { it.id }) { idea ->
                        Column {
                            IdeaCard(idea = idea, onClick = { onOpenIdea(idea.id) })
                            Row {
                                if (tab == 0) {
                                    TextButton(onClick = { viewModel.restore(idea.id) }) {
                                        Text(stringResource(R.string.action_restore))
                                    }
                                    TextButton(onClick = { viewModel.deleteForever(idea.id) }) {
                                        Text(stringResource(R.string.action_delete))
                                    }
                                } else {
                                    TextButton(onClick = { viewModel.unarchive(idea.id) }) {
                                        Text(stringResource(R.string.action_restore))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.trash_clear_title)) },
            text = { Text(stringResource(R.string.trash_clear_text)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearTrash()
                    showClearDialog = false
                }) { Text(stringResource(R.string.action_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
