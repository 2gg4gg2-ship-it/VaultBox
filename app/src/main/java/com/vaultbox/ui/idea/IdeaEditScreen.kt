package com.vaultbox.ui.idea

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.db.entity.ProjectEntity
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.ProjectRepository
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.domain.model.PreviewStatus
import com.vaultbox.domain.model.SourceType
import com.vaultbox.domain.url.UrlNormalizer
import com.vaultbox.ui.theme.VaultColors
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun IdeaEditScreen(
    ideaId: Long?,
    initialProjectId: Long,
    ideaRepository: IdeaRepository,
    projectRepository: ProjectRepository,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val projects by projectRepository.observeActive()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val inboxName = stringResource(R.string.inbox_title)
    val untitled = stringResource(R.string.idea_untitled)

    var original by remember { mutableStateOf<IdeaEntity?>(null) }
    var loaded by rememberSaveable { mutableStateOf(ideaId == null) }
    var title by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var projectId by rememberSaveable { mutableStateOf(initialProjectId) }
    var statusName by rememberSaveable { mutableStateOf(IdeaStatus.NEW.name) }
    val status = IdeaStatus.valueOf(statusName)

    LaunchedEffect(ideaId) {
        if (ideaId == null) return@LaunchedEffect
        val existing = ideaRepository.getById(ideaId)
        original = existing
        if (!loaded && existing != null) {
            title = existing.title
            url = existing.url.orEmpty()
            note = existing.note
            projectId = existing.projectId
            statusName = existing.status.name
        }
        loaded = true
    }

    fun save() {
        val rawUrl = url.trim()
        val parsed = if (rawUrl.isEmpty()) null else UrlNormalizer.normalize(rawUrl)
        val finalTitle = title.trim().ifEmpty { untitled }
        val finalUrl = parsed?.originalUrl ?: rawUrl.ifEmpty { null }
        val now = System.currentTimeMillis()
        val current = original

        val entity = if (current == null) {
            IdeaEntity(
                uid = UUID.randomUUID().toString(),
                title = finalTitle,
                url = finalUrl,
                normalizedUrl = parsed?.normalizedUrl,
                sourceType = parsed?.sourceType ?: SourceType.TEXT,
                sourceTitle = null,
                sourceAuthor = null,
                note = note.trim(),
                projectId = projectId,
                folderId = null,
                status = status,
                priority = 0,
                isPinned = false,
                isArchived = false,
                thumbnailPath = null,
                previewStatus = PreviewStatus.PENDING,
                createdAt = now,
                updatedAt = now,
                remindAt = null,
                deletedAt = null,
            )
        } else {
            current.copy(
                title = finalTitle,
                url = finalUrl,
                normalizedUrl = parsed?.normalizedUrl,
                sourceType = parsed?.sourceType ?: SourceType.TEXT,
                note = note.trim(),
                projectId = projectId,
                status = status,
            )
        }

        scope.launch {
            if (current == null) {
                ideaRepository.create(entity)
            } else {
                ideaRepository.update(entity)
            }
            onDone()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onDone) {
            Text(stringResource(R.string.back))
        }

        Text(
            text = stringResource(if (original == null) R.string.idea_new else R.string.idea_edit),
            style = MaterialTheme.typography.titleLarge,
            color = VaultColors.TextPrimary,
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.field_title)) },
            singleLine = true,
        )

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.field_url)) },
            singleLine = true,
        )

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.field_note)) },
            minLines = 3,
            maxLines = 10,
        )

        Text(
            text = stringResource(R.string.share_project_label),
            style = MaterialTheme.typography.labelLarge,
            color = VaultColors.TextSecondary,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            projects.forEach { project ->
                FilterChip(
                    selected = project.id == projectId,
                    onClick = { projectId = project.id },
                    label = { Text(projectLabel(project, inboxName)) },
                )
            }
        }

        Text(
            text = stringResource(R.string.field_status),
            style = MaterialTheme.typography.labelLarge,
            color = VaultColors.TextSecondary,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IdeaStatus.entries.forEach { item ->
                FilterChip(
                    selected = item == status,
                    onClick = { statusName = item.name },
                    label = { Text(statusLabel(item)) },
                )
            }
        }

        Button(
            onClick = { save() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.save))
        }

        val existing = original
        if (existing != null) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        ideaRepository.delete(existing.id)
                        onDone()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.delete))
            }
        }
    }
}

private fun projectLabel(project: ProjectEntity, inboxName: String): String =
    if (project.isSystem) inboxName else project.name

@Composable
private fun statusLabel(status: IdeaStatus): String = when (status) {
    IdeaStatus.NEW -> stringResource(R.string.status_new)
    IdeaStatus.IN_PROGRESS -> stringResource(R.string.status_in_progress)
    IdeaStatus.DONE -> stringResource(R.string.status_done)
    IdeaStatus.REJECTED -> stringResource(R.string.status_rejected)
}
