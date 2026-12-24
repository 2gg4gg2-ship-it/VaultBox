package com.vaultbox.app.ui.idea

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vaultbox.app.R
import com.vaultbox.app.ui.common.EmptyState
import com.vaultbox.app.ui.common.LoadingState

@Composable
fun IdeaDetailScreen(
    ideaId: Long,
    isNew: Boolean,
    onBack: () -> Unit,
    viewModel: IdeaDetailViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()

    LaunchedEffect(ideaId) {
        viewModel.attach(context)
        viewModel.load(ideaId)
    }

    val idea = state.idea
    if (idea == null) {
        LoadingState()
        return
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(
                    text = if (isNew) stringResource(R.string.home_new_idea) else stringResource(R.string.idea_title_hint),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (state.saving) {
                    Text(stringResource(R.string.idea_saving), style = MaterialTheme.typography.bodySmall)
                } else if (!isNew) {
                    Text(stringResource(R.string.idea_saved), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            OutlinedTextField(
                value = idea.title,
                onValueChange = { value -> viewModel.edit { it.copy(title = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.idea_title_hint)) },
                singleLine = true
            )

            OutlinedTextField(
                value = idea.url.orEmpty(),
                onValueChange = { value -> viewModel.edit { it.copy(url = value.takeIf { v -> v.isNotBlank() }) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.idea_url_hint)) },
                singleLine = true
            )

            OutlinedTextField(
                value = idea.note,
                onValueChange = { value -> viewModel.edit { it.copy(note = value) } },
                modifier = Modifier.fillMaxWidth().height(180.dp),
                label = { Text(stringResource(R.string.idea_note_hint)) }
            )

            Text(stringResource(R.string.idea_project), style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.projects.forEach { project ->
                    FilterChip(
                        selected = project.id == idea.projectId,
                        onClick = { viewModel.edit { it.copy(projectId = project.id) } },
                        label = { Text(project.name) }
                    )
                }
            }

            Text(stringResource(R.string.idea_status), style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("NEW" to R.string.status_new, "IN_PROGRESS" to R.string.status_in_progress, "DONE" to R.string.status_done, "REJECTED" to R.string.status_rejected)
                    .forEach { (value, label) ->
                        FilterChip(
                            selected = idea.status == value,
                            onClick = { viewModel.edit { it.copy(status = value) } },
                            label = { Text(stringResource(label)) }
                        )
                    }
            }

            if (state.tags.isNotEmpty()) {
                Text(stringResource(R.string.idea_tags), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.tags.forEach { tag ->
                        AssistChip(onClick = { }, label = { Text("#${tag.name}") })
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isNew) {
                    TextButton(onClick = {
                        viewModel.saveNew { onBack() }
                    }) { Text(stringResource(R.string.action_save)) }
                } else {
                    TextButton(onClick = { viewModel.archive() }) { Text(stringResource(R.string.action_archive)) }
                    TextButton(onClick = { viewModel.duplicate { onBack() } }) { Text(stringResource(R.string.action_duplicate)) }
                    TextButton(onClick = {
                        viewModel.delete()
                        onBack()
                    }) { Text(stringResource(R.string.action_delete)) }
                }
            }
        }
    }
}
