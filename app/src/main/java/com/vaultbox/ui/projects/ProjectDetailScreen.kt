package com.vaultbox.ui.projects

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.backup.BackupService
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.ui.components.IdeaCard
import com.vaultbox.ui.theme.VaultColors
import kotlinx.coroutines.launch

@Composable
fun ProjectDetailScreen(
    projectId: Long,
    projectName: String,
    ideaRepository: IdeaRepository,
    backupService: BackupService,
    onBack: () -> Unit,
    onIdeaClick: (IdeaEntity) -> Unit,
    onAddIdea: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ideas by ideaRepository.observeByProject(projectId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val message = try {
                    val count = backupService.exportProjectMarkdown(projectId, projectName, uri)
                    context.getString(R.string.markdown_exported, count)
                } catch (e: Exception) {
                    context.getString(R.string.markdown_failed)
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back))
        }

        Text(
            text = projectName,
            style = MaterialTheme.typography.titleLarge,
            color = VaultColors.TextPrimary,
        )

        Button(
            onClick = onAddIdea,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.add_idea))
        }

        OutlinedButton(
            onClick = { exportLauncher.launch("${projectName.ifBlank { "folder" }}.md") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.markdown_export))
        }

        if (ideas.isEmpty()) {
            Text(
                text = stringResource(R.string.project_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = VaultColors.TextSecondary,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(ideas, key = { it.id }) { idea ->
                    IdeaCard(idea = idea, onClick = { onIdeaClick(idea) })
                }
            }
        }
    }
}
