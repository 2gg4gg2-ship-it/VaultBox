package com.vaultbox.ui.idea

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.db.entity.IdeaLinkEntity
import com.vaultbox.data.db.entity.ProjectEntity
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.ProjectRepository
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.domain.model.PreviewStatus
import com.vaultbox.domain.model.SourceType
import com.vaultbox.domain.url.ParsedLink
import com.vaultbox.domain.url.UrlNormalizer
import com.vaultbox.ui.components.CoverImage
import com.vaultbox.ui.components.PlatformBadge
import com.vaultbox.ui.theme.VaultColors
import java.util.UUID
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private data class ShownLink(
    val url: String,
    val sourceType: SourceType,
    val dbId: Long?,
    val thumbnailPath: String?,
)

@Composable
fun IdeaEditScreen(
    ideaId: Long?,
    initialProjectId: Long,
    ideaRepository: IdeaRepository,
    projectRepository: ProjectRepository,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val projects by projectRepository.observeActive()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val inboxName = stringResource(R.string.inbox_title)
    val untitled = stringResource(R.string.idea_untitled)
    val openFailed = stringResource(R.string.open_failed)

    val linksFlow = remember(ideaId) {
        if (ideaId == null) flowOf(emptyList<IdeaLinkEntity>()) else ideaRepository.observeLinks(ideaId)
    }
    val dbLinks by linksFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var original by remember { mutableStateOf<IdeaEntity?>(null) }
    var loaded by rememberSaveable { mutableStateOf(ideaId == null) }
    var title by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var projectId by rememberSaveable { mutableStateOf(initialProjectId) }
    var statusName by rememberSaveable { mutableStateOf(IdeaStatus.NEW.name) }
    var linkInput by rememberSaveable { mutableStateOf("") }
    var linkError by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf(listOf<ParsedLink>()) }
    var tags by remember { mutableStateOf(listOf<String>()) }
    var tagInput by rememberSaveable { mutableStateOf("") }
    val status = IdeaStatus.valueOf(statusName)

    LaunchedEffect(ideaId) {
        if (ideaId == null) return@LaunchedEffect
        val existing = ideaRepository.getById(ideaId)
        original = existing
        if (!loaded && existing != null) {
            title = existing.title
            note = existing.note
            projectId = existing.projectId
            statusName = existing.status.name
            tags = ideaRepository.tagsFor(ideaId).map { it.name }
        }
        loaded = true
    }

    val shown: List<ShownLink> = if (ideaId == null) {
        pending.map { ShownLink(it.originalUrl, it.sourceType, null, null) }
    } else {
        dbLinks.map { ShownLink(it.url, it.sourceType, it.id, it.thumbnailPath) }
    }

    fun openLink(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, openFailed, Toast.LENGTH_SHORT).show()
        }
    }

    fun addLink() {
        val raw = linkInput.trim()
        val withScheme = if (raw.contains("://")) raw else "https://$raw"
        val parsed = UrlNormalizer.normalize(withScheme)
        if (parsed == null) {
            linkError = true
            return
        }
        linkError = false
        linkInput = ""
        val id = ideaId
        if (id == null) {
            pending = pending + parsed
        } else {
            scope.launch { ideaRepository.addLink(id, parsed) }
        }
    }

    fun removeLink(index: Int, dbId: Long?) {
        if (dbId == null) {
            pending = pending.filterIndexed { i, _ -> i != index }
        } else {
            scope.launch { ideaRepository.deleteLink(dbId) }
        }
    }

    fun addTag() {
        val name = tagInput.trim().removePrefix("#").trim()
        if (name.isEmpty()) return
        if (tags.none { it.equals(name, ignoreCase = true) }) {
            tags = tags + name
        }
        tagInput = ""
    }

    fun save() {
        val now = System.currentTimeMillis()
        val finalTitle = title.trim().ifEmpty { untitled }
        val noteText = note.trim()
        val chosenStatus = status
        val chosenProject = projectId
        val links = pending
        val tagsSnapshot = tags
        val id = ideaId
        scope.launch {
            if (id == null) {
                val first = links.firstOrNull()
                val newId = ideaRepository.create(
                    IdeaEntity(
                        uid = UUID.randomUUID().toString(),
                        title = finalTitle,
                        url = first?.originalUrl,
                        normalizedUrl = first?.normalizedUrl,
                        sourceType = first?.sourceType ?: SourceType.TEXT,
                        sourceTitle = null,
                        sourceAuthor = null,
                        note = noteText,
                        projectId = chosenProject,
                        folderId = null,
                        status = chosenStatus,
                        priority = 0,
                        isPinned = false,
                        isArchived = false,
                        thumbnailPath = null,
                        previewStatus = PreviewStatus.PENDING,
                        createdAt = now,
                        updatedAt = now,
                        remindAt = null,
                        deletedAt = null,
                    ),
                    links,
                )
                ideaRepository.setTags(newId, tagsSnapshot)
            } else {
                val base = original ?: return@launch
                ideaRepository.update(
                    base.copy(
                        title = finalTitle,
                        note = noteText,
                        projectId = chosenProject,
                        status = chosenStatus,
                    ),
                )
                ideaRepository.setTags(base.id, tagsSnapshot)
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

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.field_title)) },
            singleLine = true,
        )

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

        Text(
            text = stringResource(R.string.field_project),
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
            text = stringResource(R.string.field_tags),
            style = MaterialTheme.typography.labelLarge,
            color = VaultColors.TextSecondary,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tags.forEach { tag ->
                FilterChip(
                    selected = true,
                    onClick = { tags = tags - tag },
                    label = { Text("#$tag") },
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = tagInput,
                onValueChange = { tagInput = it },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.field_tag)) },
                singleLine = true,
            )
            OutlinedButton(onClick = { addTag() }) {
                Text(stringResource(R.string.add_tag))
            }
        }

        Text(
            text = stringResource(R.string.links_title, shown.size),
            style = MaterialTheme.typography.titleSmall,
            color = VaultColors.TextPrimary,
        )

        shown.forEachIndexed { index, link ->
            LinkRow(
                link = link,
                onOpen = { openLink(link.url) },
                onDelete = { removeLink(index, link.dbId) },
            )
        }

        OutlinedTextField(
            value = linkInput,
            onValueChange = {
                linkInput = it
                linkError = false
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.field_link)) },
            singleLine = true,
            isError = linkError,
        )
        if (linkError) {
            Text(
                text = stringResource(R.string.link_invalid),
                style = MaterialTheme.typography.bodyMedium,
                color = VaultColors.Danger,
            )
        }
        OutlinedButton(
            onClick = { addLink() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.add_link))
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.field_note)) },
            minLines = 3,
            maxLines = 10,
        )

        Button(
            onClick = { save() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.save))
        }

        if (ideaId != null) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        ideaRepository.delete(ideaId)
                        onDone()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.delete_idea))
            }
        }
    }
}

@Composable
private fun LinkRow(link: ShownLink, onOpen: () -> Unit, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = VaultColors.BgElevated,
        border = BorderStroke(1.dp, VaultColors.BorderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CoverImage(
                path = link.thumbnailPath,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlatformBadge(type = link.sourceType)
                Text(
                    text = link.url.substringAfter("://").trimEnd('/'),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Text(stringResource(R.string.open))
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.delete),
                    tint = VaultColors.TextSecondary,
                )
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
