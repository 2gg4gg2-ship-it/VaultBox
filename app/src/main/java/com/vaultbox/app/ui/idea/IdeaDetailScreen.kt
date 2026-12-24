package com.vaultbox.app.ui.idea

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

/**
 * Карточка идеи: шапка (название, закрепление, меню), компактные чипы проекта и статуса,
 * галерея коллекции, заметка. Видео и фото открываются во встроенном просмотрщике, ссылки — во внешнем приложении.
 */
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
    var showRename by rememberSaveable { mutableStateOf(false) }
    var showProjects by rememberSaveable { mutableStateOf(false) }
    var showMenu by rememberSaveable { mutableStateOf(false) }
    var viewerId by rememberSaveable { mutableStateOf(0L) }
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
    if (showRename) {
        RenameDialog(
            initial = idea.title,
            onDismiss = { showRename = false },
            onConfirm = { value ->
                showRename = false
                viewModel.edit { it.copy(title = value.trim()) }
            }
        )
    }
    val viewerItem = state.items.firstOrNull { it.id == viewerId }
    if (viewerItem != null) {
        MediaViewerDialog(
            item = viewerItem,
            onDismiss = { viewerId = 0L },
            onOpenExternal = { openItem(context, viewerItem) }
        )
    }

    val screenTitle = if (idea.id <= 0) {
        stringResource(R.string.home_new_idea)
    } else {
        idea.title.ifBlank { stringResource(R.string.share_untitled) }
    }
    val project = state.projects.firstOrNull { it.id == idea.projectId }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Шапка: назад, название (тап — переименовать), закрепить, меню
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(
                    text = screenTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showRename = true }
                )
                if (state.saving) {
                    Text(stringResource(R.string.idea_saving), style = MaterialTheme.typography.bodySmall)
                }
                if (idea.id > 0) {
                    IconButton(onClick = { viewModel.edit { it.copy(isPinned = !it.isPinned) } }) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = stringResource(if (idea.isPinned) R.string.idea_unpin else R.string.idea_pin),
                            tint = if (idea.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showRename = true }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_rename))
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_archive)) },
                                onClick = {
                                    showMenu = false
                                    viewModel.archive()
                                    onBack()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_duplicate)) },
                                onClick = {
                                    showMenu = false
                                    viewModel.duplicate { onBack() }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete)) },
                                onClick = {
                                    showMenu = false
                                    viewModel.delete()
                                    onBack()
                                }
                            )
                        }
                    }
                }
            }

            // Компактные чипы: проект (с цветной точкой) и статус
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    AssistChip(
                        onClick = { showProjects = true },
                        label = { Text(project?.name ?: stringResource(R.string.idea_no_project)) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(project?.colorArgb ?: 0xFF888888L))
                            )
                        }
                    )
                    DropdownMenu(expanded = showProjects, onDismissRequest = { showProjects = false }) {
                        state.projects.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                onClick = {
                                    showProjects = false
                                    viewModel.edit { it.copy(projectId = p.id) }
                                }
                            )
                        }
                    }
                }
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

            CollectionSection(
                items = state.items,
                onAddLink = {
                    clipboardPrefill = readClipboardLink(context)
                    showAddLink = true
                },
                onAddMedia = {
                    pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
                onOpen = { item ->
                    if (item.kind == ItemKind.LINK) {
                        openItem(context, item)
                    } else {
                        viewerId = item.id
                    }
                },
                onCopyLink = { item -> item.url?.let { copyToClipboard(context, it) } },
                onSetCover = { item -> viewModel.setCover(item) },
                onDelete = { item -> viewModel.deleteItem(item.id) }
            )

            // Заметка — тонкая карточка без обводки
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                TextField(
                    value = idea.note,
                    onValueChange = { value -> viewModel.edit { it.copy(note = value) } },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.idea_note_hint)) },
                    minLines = 2,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    )
                )
            }

            if (state.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.tags.forEach { tag ->
                        AssistChip(onClick = { }, label = { Text("#${tag.name}") })
                    }
                }
            }

            if (idea.id <= 0) {
                Button(
                    onClick = { viewModel.saveNew { onBack() } },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(percent = 50)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@Composable
private fun RenameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.idea_rename_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/** Ссылка из буфера обмена, если она там есть — подставляется в диалог добавления. */
private fun readClipboardLink(context: Context): String {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
    val clip = manager.primaryClip ?: return ""
    if (clip.itemCount == 0) return ""
    val text = clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
    return UrlParser.extractUrls(text).firstOrNull().orEmpty()
}

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("url", text))
    Toast.makeText(context, R.string.idea_copy_link, Toast.LENGTH_SHORT).show()
}

private fun showAddLinkResult(context: Context, result: AddLinkResult) {
    val messageRes = when (result) {
        AddLinkResult.ADDED -> return
        AddLinkResult.DUPLICATE -> R.string.collection_duplicate
        AddLinkResult.INVALID -> R.string.collection_invalid_link
    }
    Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
}

/** Ссылка открывается во внешнем приложении или браузере, файлы — во внешнем просмотрщике (кнопка в просмотрщике). */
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
