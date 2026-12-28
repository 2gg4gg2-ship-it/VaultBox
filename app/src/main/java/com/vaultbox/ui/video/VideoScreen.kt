package com.vaultbox.ui.video

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.db.entity.IdeaLinkEntity
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.NewIdea
import com.vaultbox.domain.model.SystemIds
import com.vaultbox.domain.url.UrlNormalizer
import com.vaultbox.ui.components.CoverImage
import com.vaultbox.ui.components.PlatformBadge
import com.vaultbox.ui.theme.VaultColors
import kotlinx.coroutines.launch

private const val NEW_TARGET = -1L

@Composable
fun VideoScreen(
    ideaRepository: IdeaRepository,
    ideas: List<IdeaEntity>,
    onWatch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val untitled = stringResource(R.string.idea_untitled)
    val newIdeaLabel = stringResource(R.string.video_new_idea)
    val addedText = stringResource(R.string.video_added)
    val invalidText = stringResource(R.string.link_invalid)
    val unknownIdea = stringResource(R.string.video_idea_unknown)

    val videoLinks by ideaRepository.observeVideoLinks()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val ideaTitles = remember(ideas) { ideas.associate { it.id to it.title } }

    var showAdd by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var inputError by rememberSaveable { mutableStateOf(false) }
    var targetId by rememberSaveable { mutableStateOf(NEW_TARGET) }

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
        scope.launch {
            if (target == NEW_TARGET) {
                ideaRepository.save(
                    NewIdea(
                        title = untitled,
                        note = "",
                        url = parsed.originalUrl,
                        normalizedUrl = parsed.normalizedUrl,
                        sourceType = parsed.sourceType,
                        projectId = SystemIds.INBOX_PROJECT_ID,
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
            Button(
                onClick = { showAdd = !showAdd },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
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

                        Button(
                            onClick = { addVideo() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.save))
                        }
                    }
                }
            }
        }

        if (videoLinks.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.video_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultColors.TextSecondary,
                )
            }
        } else {
            items(videoLinks, key = { it.id }) { link ->
                VideoItem(
                    link = link,
                    ideaTitle = ideaTitles[link.ideaId]?.ifBlank { untitled } ?: unknownIdea,
                    onWatch = { onWatch(link.url) },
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
    onWatch: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onWatch,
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
                color = VaultColors.TextPrimary,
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onWatch,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                ) {
                    Text(stringResource(R.string.video_watch))
                }
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(stringResource(R.string.video_remove))
                }
            }
        }
    }
}
