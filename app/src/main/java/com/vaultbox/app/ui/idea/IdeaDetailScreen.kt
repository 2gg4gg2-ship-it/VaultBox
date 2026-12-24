package com.vaultbox.app.ui.idea

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.vaultbox.app.R
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.entity.IdeaItemEntity
import com.vaultbox.app.data.local.entity.ItemKind
import com.vaultbox.app.ui.common.LoadingState
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdeaDetailScreen(
    ideaId: Long,
    isNew: Boolean,
    onBack: () -> Unit,
    viewModel: IdeaDetailViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    var showAddLink by rememberSaveable { mutableStateOf(false) }
    var clipboardPrefill by rememberSaveable { mutableStateOf("") }
    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris -> viewModel.addMedia(uris) }

    LaunchedEffect(ideaId) { viewModel.load(ideaId) }

    val idea = state.idea
    if (idea == null) {
        LoadingState()
        return
    }

    if (showAddLink) {
        AddLinkDialog(
            prefill = clipboardPrefill,
            onDismiss = { showAddLink = false },
            onConfirm = { text ->
                showAddLink = false
                viewModel.addLink(text) { result -> showAddLinkResult(context, result) }
            }
        )
    }

    // Заголовок в шапке — реальное название идеи (раньше здесь был статичный «Заголовок»)
    val screenTitle = if (idea.id <= 0) {
        stringResource(R.string.home_new_idea)
    } else {
        idea.title.ifBlank { stringResource(R.string.share_untitled) }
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
                    text = screenTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (state.saving) {
                    Text(stringResource(R.string.idea_saving), style = MaterialTheme.typography.bodySmall)
                } else if (!isNew) {
                    Text(
                        stringResource(R.string.idea_saved),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = idea.title,
                onValueChange = { value -> viewModel.edit { it.copy(title = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.idea_title_hint)) },
                singleLine = true
            )

            CollectionSection(
                items = state.items,
                onAddLink = {
                    clipboardPrefill = readClipboardLink(context)
                    showAddLink = true
                },
                onAddMedia = {
                    pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
                onOpen = { item -> openItem(context, item) },
                onSetCover = { item -> viewModel.setCover(item) },
                onDelete = { item -> viewModel.deleteItem(item.id) }
            )

            OutlinedTextField(
                value = idea.note,
                onValueChange = { value -> viewModel.edit { it.copy(note = value) } },
                modifier = Modifier.fillMaxWidth().height(180.dp),
                label = { Text(stringResource(R.string.idea_note_hint)) }
            )

            Text(stringResource(R.string.idea_project), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "NEW" to R.string.status_new,
                    "IN_PROGRESS" to R.string.status_in_progress,
                    "DONE" to R.string.status_done,
                    "REJECTED" to R.string.status_rejected
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = idea.status == value,
                        onClick = { viewModel.edit { it.copy(status = value) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }

            if (state.tags.isNotEmpty()) {
                Text(stringResource(R.string.idea_tags), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.tags.forEach { tag ->
                        AssistChip(onClick = { }, label = { Text("#${tag.name}") })
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isNew && idea.id <= 0) {
                    TextButton(onClick = { viewModel.saveNew { onBack() } }) {
                        Text(stringResource(R.string.action_save))
                    }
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

/** Ссылка из буфера обмена, если она там есть — подставляется в диалог добавления. */
private fun readClipboardLink(context: Context): String {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
    val clip = manager.primaryClip ?: return ""
    if (clip.itemCount == 0) return ""
    val text = clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
    return UrlParser.extractUrls(text).firstOrNull().orEmpty()
}

private fun showAddLinkResult(context: Context, result: AddLinkResult) {
    val messageRes = when (result) {
        AddLinkResult.ADDED -> return
        AddLinkResult.DUPLICATE -> R.string.collection_duplicate
        AddLinkResult.INVALID -> R.string.collection_invalid_link
    }
    Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
}

/** Ссылка открывается во внешнем приложении или браузере, файл — системным плеером или просмотрщиком. */
private fun openItem(context: Context, item: IdeaItemEntity) {
    val intent = try {
        if (item.kind == ItemKind.LINK) {
            val url = item.url ?: return
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        } else {
            val path = item.path ?: return
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, item.mime ?: "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } catch (e: Exception) {
        Toast.makeText(context, R.string.collection_open_failed, Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.collection_open_failed, Toast.LENGTH_SHORT).show()
    }
}
