package com.vaultbox.share

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.db.entity.ProjectEntity
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.NewIdea
import com.vaultbox.data.repository.ProjectRepository
import com.vaultbox.domain.model.SourceType
import com.vaultbox.domain.model.SystemIds
import com.vaultbox.domain.url.ParsedLink
import com.vaultbox.ui.components.sourceLabel
import com.vaultbox.ui.theme.VaultBoxTheme
import com.vaultbox.ui.theme.VaultColors
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val NEW_IDEA = -1L
private const val RECENT_IDEAS_LIMIT = 20

@AndroidEntryPoint
class ShareActivity : ComponentActivity() {

    @Inject
    lateinit var ideaRepository: IdeaRepository

    @Inject
    lateinit var projectRepository: ProjectRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val draft = ShareIntentParser.parse(intent)
        if (draft == null) {
            finish()
            return
        }

        setContent {
            VaultBoxTheme {
                ShareSheet(
                    draft = draft,
                    ideaRepository = ideaRepository,
                    projectRepository = projectRepository,
                    onCancel = { finish() },
                    onSaved = { finish() },
                )
            }
        }
    }
}

@Composable
private fun ShareSheet(
    draft: ShareDraft,
    ideaRepository: IdeaRepository,
    projectRepository: ProjectRepository,
    onCancel: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        projectRepository.ensureDefaultProjects()
    }

    val projects by projectRepository.observeActive()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val recentIdeas by ideaRepository.observeRecent(RECENT_IDEAS_LIMIT)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val inboxName = stringResource(R.string.inbox_title)
    val untitled = stringResource(R.string.idea_untitled)
    fun labelOf(project: ProjectEntity): String =
        if (project.isSystem) inboxName else project.name

    var selectedLinkIndex by rememberSaveable { mutableStateOf(0) }
    val selectedLink: ParsedLink? = draft.links.getOrNull(selectedLinkIndex)

    val defaultTitle = if (selectedLink != null) {
        stringResource(R.string.share_found_from, sourceLabel(selectedLink.sourceType))
    } else {
        stringResource(R.string.share_note_default)
    }

    var targetIdeaId by rememberSaveable { mutableStateOf(NEW_IDEA) }
    val isNewIdea = targetIdeaId == NEW_IDEA

    var title by rememberSaveable { mutableStateOf(draft.suggestedTitle) }
    var note by rememberSaveable { mutableStateOf(draft.suggestedNote) }
    var selectedProjectId by rememberSaveable { mutableStateOf(SystemIds.INBOX_PROJECT_ID) }
    var projectInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(projects) {
        if (!projectInitialized) {
            val firstUserProject = projects.firstOrNull { !it.isSystem }
            if (firstUserProject != null) {
                selectedProjectId = firstUserProject.id
                projectInitialized = true
            }
        }
    }

    var duplicateProjectId by remember { mutableStateOf<Long?>(null) }
    var allowDuplicate by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(selectedLink?.normalizedUrl) {
        allowDuplicate = false
        duplicateProjectId = selectedLink?.normalizedUrl?.let { url ->
            ideaRepository.findDuplicates(url).firstOrNull()?.projectId
        }
    }

    val duplicateName = duplicateProjectId?.let { id ->
        projects.firstOrNull { it.id == id }?.let { labelOf(it) }
    }
    val duplicateMessage = if (duplicateName != null) {
        stringResource(R.string.share_duplicate, duplicateName)
    } else {
        stringResource(R.string.share_duplicate_unknown)
    }

    var saving by remember { mutableStateOf(false) }
    val canSave = !saving && if (isNewIdea) {
        duplicateProjectId == null || allowDuplicate
    } else {
        selectedLink != null
    }

    val savedText = stringResource(R.string.share_saved)
    val linkAddedText = stringResource(R.string.share_link_added)
    val needLinkText = stringResource(R.string.share_need_link)
    val failedText = stringResource(R.string.share_save_failed)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCancel,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) { detectTapGestures(onTap = { }) },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = VaultColors.BgCard,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.share_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultColors.TextPrimary,
                )

                if (draft.links.size > 1) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        draft.links.forEachIndexed { index, link ->
                            FilterChip(
                                selected = index == selectedLinkIndex,
                                onClick = { selectedLinkIndex = index },
                                label = {
                                    Text(link.normalizedUrl.substringAfter("://").substringBefore('/'))
                                },
                            )
                        }
                    }
                }

                Text(
                    text = selectedLink?.normalizedUrl ?: stringResource(R.string.share_no_link),
                    style = MaterialTheme.typography.labelMedium,
                    color = VaultColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = stringResource(R.string.share_target_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultColors.TextSecondary,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = isNewIdea,
                        onClick = { targetIdeaId = NEW_IDEA },
                        label = { Text(stringResource(R.string.share_target_new)) },
                    )
                    recentIdeas.forEach { idea ->
                        FilterChip(
                            selected = targetIdeaId == idea.id,
                            onClick = { targetIdeaId = idea.id },
                            label = { Text(idea.title.ifBlank { untitled }) },
                        )
                    }
                }

                if (isNewIdea) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.share_title_hint)) },
                        singleLine = true,
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.share_note_hint)) },
                        minLines = 2,
                        maxLines = 6,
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
                                selected = project.id == selectedProjectId,
                                onClick = { selectedProjectId = project.id },
                                label = { Text(labelOf(project)) },
                            )
                        }
                    }

                    if (duplicateProjectId != null && !allowDuplicate) {
                        Text(
                            text = duplicateMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultColors.Danger,
                        )
                        TextButton(onClick = { allowDuplicate = true }) {
                            Text(stringResource(R.string.share_save_anyway))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.share_cancel))
                    }
                    Button(
                        enabled = canSave,
                        onClick = {
                            saving = true
                            scope.launch {
                                try {
                                    if (isNewIdea) {
                                        ideaRepository.save(
                                            NewIdea(
                                                title = title.trim().ifEmpty { defaultTitle },
                                                note = note.trim(),
                                                url = selectedLink?.originalUrl,
                                                normalizedUrl = selectedLink?.normalizedUrl,
                                                sourceType = selectedLink?.sourceType ?: SourceType.TEXT,
                                                projectId = selectedProjectId,
                                            ),
                                        )
                                        Toast.makeText(context, savedText, Toast.LENGTH_SHORT).show()
                                    } else {
                                        val link = selectedLink
                                        if (link == null) {
                                            saving = false
                                            Toast.makeText(context, needLinkText, Toast.LENGTH_SHORT).show()
                                            return@launch
                                        }
                                        ideaRepository.addLink(targetIdeaId, link)
                                        Toast.makeText(context, linkAddedText, Toast.LENGTH_SHORT).show()
                                    }
                                    onSaved()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    saving = false
                                    Toast.makeText(context, failedText, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(
                                if (isNewIdea) R.string.share_save else R.string.share_save_to_idea,
                            ),
                        )
                    }
                }
            }
        }
    }
}
