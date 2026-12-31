package com.vaultbox.ui.buildtz

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.db.entity.ProjectEntity
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.domain.model.SystemIds
import com.vaultbox.domain.prompt.PromptBuilder
import com.vaultbox.domain.prompt.PromptItem
import com.vaultbox.ui.theme.VaultColors
import kotlinx.coroutines.launch

@Composable
fun BuildTzScreen(
    projects: List<ProjectEntity>,
    ideaRepository: IdeaRepository,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inboxName = stringResource(R.string.inbox_title)
    val untitled = stringResource(R.string.idea_untitled)
    val copiedText = stringResource(R.string.build_copied)
    val statusLabels = mapOf(
        IdeaStatus.NEW to stringResource(R.string.status_new),
        IdeaStatus.IN_PROGRESS to stringResource(R.string.status_in_progress),
        IdeaStatus.DONE to stringResource(R.string.status_done),
        IdeaStatus.REJECTED to stringResource(R.string.status_rejected),
    )

    var selectedProjectId by rememberSaveable { mutableStateOf(SystemIds.INBOX_PROJECT_ID) }
    val activeProject = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()
    val activeId = activeProject?.id ?: SystemIds.INBOX_PROJECT_ID

    val ideasFlow = remember(activeId) { ideaRepository.observeByProject(activeId) }
    val ideas by ideasFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var prompt by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(activeId) {
        selectedIds = emptySet()
        prompt = ""
    }

    fun generate() {
        val project = activeProject ?: return
        val chosen = ideas.filter { it.id in selectedIds }
        if (chosen.isEmpty()) return
        val projectName = if (project.isSystem) inboxName else project.name
        scope.launch {
            val items = chosen.map { idea ->
                PromptItem(
                    title = idea.title.ifBlank { untitled },
                    statusLabel = statusLabels[idea.status].orEmpty(),
                    note = idea.note,
                    links = ideaRepository.linksFor(idea.id).map { it.url },
                    tags = ideaRepository.tagsFor(idea.id).map { it.name },
                )
            }
            prompt = PromptBuilder.build(projectName, items)
        }
    }

    fun copyPrompt() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("VaultBox", prompt))
        Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
    }

    fun sharePrompt() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, prompt)
        }
        context.startActivity(Intent.createChooser(send, null))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.tab_build),
            style = MaterialTheme.typography.titleLarge,
            color = VaultColors.TextPrimary,
        )

        Text(
            text = stringResource(R.string.build_select_project),
            style = MaterialTheme.typography.labelLarge,
            color = VaultColors.TextSecondary,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            projects.forEach { project ->
                FilterChip(
                    selected = project.id == activeId,
                    onClick = { selectedProjectId = project.id },
                    label = { Text(if (project.isSystem) inboxName else project.name) },
                )
            }
        }

        if (ideas.isEmpty()) {
            Text(
                text = stringResource(R.string.build_none),
                style = MaterialTheme.typography.bodyMedium,
                color = VaultColors.TextSecondary,
            )
        } else {
            ideas.forEach { idea ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = idea.id in selectedIds,
                        onCheckedChange = { checked ->
                            selectedIds = if (checked) selectedIds + idea.id else selectedIds - idea.id
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = idea.title.ifBlank { untitled },
                            style = MaterialTheme.typography.bodyLarge,
                            color = VaultColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = statusLabels[idea.status].orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultColors.TextMuted,
                        )
                    }
                }
            }
        }

        Button(
            onClick = { generate() },
            enabled = selectedIds.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.build_generate))
        }

        if (prompt.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VaultColors.BgCard,
                border = BorderStroke(1.dp, VaultColors.BorderSubtle),
            ) {
                Text(
                    text = prompt,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = VaultColors.TextPrimary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { copyPrompt() },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                ) {
                    Text(stringResource(R.string.build_copy))
                }
                Button(
                    onClick = { sharePrompt() },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                ) {
                    Text(stringResource(R.string.build_share))
                }
            }
        }
    }
}
