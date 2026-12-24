package com.vaultbox.app.ui.project

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.vaultbox.app.R
import com.vaultbox.app.ui.common.EmptyState
import com.vaultbox.app.ui.common.IdeaCard

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ProjectScreen(
    projectId: Long,
    onOpenIdea: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: ProjectViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val ideas = viewModel.ideas.collectAsLazyPagingItems()
    var showFolderDialog by remember { mutableStateOf(false) }

    Scaffold { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Шапка
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(state.project?.colorArgb ?: 0xFF3B6FF6))
                )
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.project?.name ?: stringResource(R.string.inbox_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.home_ideas_count, ideas.itemCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showFolderDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.project_folder_new))
                }
            }

            // Папки
            if (state.folders.isNotEmpty()) {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = state.selectedFolderId == null,
                            onClick = { viewModel.selectFolder(null) },
                            label = { Text(stringResource(R.string.tab_ideas)) }
                        )
                    }
                    items(state.folders.size, key = { state.folders[it].id }) { index ->
                        val folder = state.folders[index]
                        FilterChip(
                            selected = state.selectedFolderId == folder.id,
                            onClick = { viewModel.selectFolder(folder.id) },
                            label = { Text(folder.name) }
                        )
                    }
                }
            }

            if (ideas.itemCount == 0) {
                EmptyState(
                    title = stringResource(R.string.project_empty_title),
                    text = stringResource(R.string.project_empty_text)
                )
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(ideas.itemCount) { index ->
                        val idea = ideas[index] ?: return@items
                        val selected = idea.id in state.selectedIds
                        IdeaCard(
                            idea = idea,
                            onClick = {
                                if (state.selectedIds.isNotEmpty()) viewModel.toggleSelection(idea.id)
                                else onOpenIdea(idea.id)
                            },
                            selected = selected,
                            onLongClick = { viewModel.toggleSelection(idea.id) }
                        )
                    }
                }
            }
        }
    }

    if (state.selectedIds.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(onClick = { viewModel.archiveSelected(true) }, label = { Text(stringResource(R.string.action_archive)) })
            AssistChip(onClick = { viewModel.deleteSelected() }, label = { Text(stringResource(R.string.action_delete)) })
            AssistChip(onClick = { viewModel.statusSelected("DONE") }, label = { Text(stringResource(R.string.status_done)) })
            AssistChip(onClick = { viewModel.moveSelected(1L) }, label = { Text(stringResource(R.string.project_move)) })
        }
    }

    if (showFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text(stringResource(R.string.project_folder_new)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.project_folder_name)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFolder(name)
                        showFolderDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text(stringResource(R.string.action_create)) }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
