package com.vaultbox.ui.video

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.db.entity.IdeaLinkEntity
import com.vaultbox.data.db.entity.ProjectEntity
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.NewIdea
import com.vaultbox.domain.model.SystemIds
import com.vaultbox.domain.url.UrlNormalizer
import com.vaultbox.ui.components.CoverImage
import com.vaultbox.ui.components.PlatformBadge
import com.vaultbox.ui.theme.VaultColors
import kotlinx.coroutines.launch

private const val ALL_FOLDERS = -1L
private const val NEW_TARGET = -1L

@Composable
fun VideoScreen(
    ideaRepository: IdeaRepository,
    ideas: List<IdeaEntity>,
    projects: List<ProjectEntity>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val untitled = stringResource(R.string.idea_untitled)
    val inboxName = stringResource(R.string.inbox_title)
    val allLabel = stringResource(R.string.video_filter_all)
    val newIdeaLabel = stringResource(R.string.video_new_idea)
    val addedText = stringResource(R.string.video_added)
    val invalidText = stringResource(R.string.link_invalid)
    val unknownIdea = stringResource(R.string.video_idea_unknown)
    val openFailed = stringResource(R.string.open_failed)
    val emptyClipText = stringResource(R.string.clipboard_empty)

    val videoLinks by ideaRepository.observeVideoLinks()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allIdeas by ideaRepository.observeActive()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val ideaById = remember(allIdeas) { allIdeas.associateBy { it.id } }

    var folderId by rememberSaveable { mutableStateOf(ALL_FOLDERS) }
    val visible = videoLinks.filter { link ->
        folderId == ALL_FOLDERS || ideaById[link.ideaId]?.projectId == folderId
    }

    var showAdd by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var inputError by rememberSaveable { mutableStateOf(false) }
    var targetId by rememberSaveable { mutableStateOf(NEW_TARGET) }

    fun pasteFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?.trim()
        if (text.isNullOrEmpty()) {
            Toast.makeText(context, emptyClipText, Toast.LENGTH_SHORT).show()
        } else {
            input = text
            inputError = false
        }
    }

    fun addVideo() {
        val raw = input.trim()
        val withScheme = if (raw.contains("://")) raw else "https://$raw"
        val parsed = UrlNormalizer.normalize(withScheme)
        if (parsed == null) {
            inputError = true
            return
        }
        inputError = false
        input = ""
        val target = targetId
        val folder = folderId
        scope.launch {
            if (target == NEW_TARGET) {
                ideaRepository.save(
                    NewIdea(
                        title = untitled,
                        note = "",
                        url = parsed.originalUrl,
                        normalizedUrl = parsed.normalizedUrl,
                        sourceType = parsed.sourceType,
                        projectId = if (folder == ALL_FOLDERS) SystemIds.INBOX_PROJECT_ID else folder,
                    ),
                )
            } else {
                ideaRepository.addLink(target, parsed)
            }
            Toast.makeText(context, addedText, Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.video_title),
                style = MaterialTheme.typography.titleLarge,
                color = VaultColors.TextPrimary,
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = folderId == ALL_FOLDERS,
                    onClick = { folderId = ALL_FOLDERS },
                    label = { Text(allLabel) },
                )
                projects.forEach { project ->
                    FilterChip(
                        selected = folderId == project.id,
                        onClick = { folderId = project.id },
                        label = { Text(if (project.isSystem) inboxName else project.name) },
                    )
                }
            }
        }

        item {
            Button(
                onClick = { showAdd = !showAdd },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.video_add))
            }
        }

        if (showAdd) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = VaultColors.BgCard,
                    border = BorderStroke(1.dp, VaultColors.BorderSubtle),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = {
                                input = it
                                inputError = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.video_link_hint)) },
                            singleLine = true,
                            isError = inputError,
                        )
                        if (inputError) {
                            Text(
                                text = invalidText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultColors.Danger,
                            )
                        }

                        Text(
                            text = stringResource(R.string.video_target),
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultColors.TextSecondary,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = targetId == NEW_TARGET,
                                onClick = { targetId = NEW_TARGET },
                                label = { Text(newIdeaLabel) },
                            )
                            ideas.take(10).forEach { idea ->
                                FilterChip(
                                    selected = targetId == idea.id,
                                    onClick = { targetId = idea.id },
                                    label = { Text(idea.title.ifBlank { untitled }) },
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { pasteFromClipboard() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                        ) {
                            Text(stringResource(R.string.clipboard_paste))
                        }
                        Button(
                            onClick = { addVideo() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                        ) {
                            Text(stringResource(R.string.save))
                        }
                    }
                }
            }
        }

        if (visible.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.video_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultColors.TextSecondary,
                )
            }
        } else {
            items(visible, key = { it.id }) { link ->
                VideoItem(
                    link = link,
                    ideaTitle = ideaById[link.ideaId]?.title?.ifBlank { untitled } ?: unknownIdea,
                    openLabel = stringResource(R.string.video_open),
                    refreshLabel = stringResource(R.string.video_cover_refresh),
                    watchedLabel = stringResource(R.string.video_watched),
                    onOpen = { openVideo(context, link.url, openFailed) },
                    onToggleWatched = { checked ->
                        scope.launch { ideaRepository.setWatched(link.id, checked) }
                    },
                    onRefreshCover = { scope.launch { ideaRepository.refreshCover(link.id) } },
                    onDelete = { scope.launch { ideaRepository.deleteLink(link.id) } },
                )
            }
        }
    }
}

@Composable
private fun VideoItem(
    link: IdeaLinkEntity,
    ideaTitle: String,
    openLabel: String,
    refreshLabel: String,
    watchedLabel: String,
    onOpen: () -> Unit,
    onToggleWatched: (Boolean) -> Unit,
    onRefreshCover: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = VaultColors.BgCard,
        border = BorderStroke(1.dp, VaultColors.BorderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CoverImage(
                path = link.thumbnailPath,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp)),
            )
            PlatformBadge(type = link.sourceType)
            Text(
                text = ideaTitle,
                style = MaterialTheme.typography.titleSmall,
                color = if (link.watched) VaultColors.TextMuted else VaultColors.TextPrimary,
                textDecoration = if (link.watched) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = link.url.substringAfter("://").trimEnd('/'),
                style = MaterialTheme.typography.labelMedium,
                color = VaultColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = link.watched,
                    onCheckedChange = onToggleWatched,
                )
                Text(
                    text = watchedLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultColors.TextSecondary,
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = VaultColors.TextSecondary,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(openLabel)
                }
                TextButton(
                    onClick = onRefreshCover,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(refreshLabel)
                }
            }
        }
    }
}

private fun openVideo(context: Context, url: String, failedText: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, failedText, Toast.LENGTH_SHORT).show()
    }
}
