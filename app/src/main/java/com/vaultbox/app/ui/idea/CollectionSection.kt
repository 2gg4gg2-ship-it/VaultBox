package com.vaultbox.app.ui.idea

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.vaultbox.app.R
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.entity.IdeaItemEntity
import com.vaultbox.app.data.local.entity.ItemKind
import java.io.File

/** Блок «Коллекция референсов»: ссылки и локальные видео/фото внутри одной идеи. */
@Composable
fun CollectionSection(
    items: List<IdeaItemEntity>,
    onAddLink: () -> Unit,
    onAddMedia: () -> Unit,
    onOpen: (IdeaItemEntity) -> Unit,
    onSetCover: (IdeaItemEntity) -> Unit,
    onDelete: (IdeaItemEntity) -> Unit
) {
    var gridMode by rememberSaveable { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.collection_title, items.size),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = !gridMode,
                onClick = { gridMode = false },
                label = { Text(stringResource(R.string.project_view_list)) }
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = gridMode,
                onClick = { gridMode = true },
                label = { Text(stringResource(R.string.project_view_grid)) }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAddLink, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.collection_add_link))
            }
            OutlinedButton(onClick = onAddMedia, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.collection_add_media))
            }
        }

        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.collection_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (gridMode) {
            items.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { item ->
                        CollectionTile(item, Modifier.weight(1f), onOpen, onSetCover, onDelete)
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            items.forEach { item ->
                CollectionRow(item, onOpen, onSetCover, onDelete)
            }
        }
    }
}

/** Диалог добавления ссылки. Поле заполняется ссылкой из буфера, если она там есть. */
@Composable
fun AddLinkDialog(
    prefill: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by rememberSaveable { mutableStateOf(prefill) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.collection_add_link)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.collection_link_hint)) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun CollectionTile(
    item: IdeaItemEntity,
    modifier: Modifier,
    onOpen: (IdeaItemEntity) -> Unit,
    onSetCover: (IdeaItemEntity) -> Unit,
    onDelete: (IdeaItemEntity) -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onOpen(item) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            ItemPreview(item)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = itemTitle(item),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = itemSubtitle(item),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ItemMenu(item, onSetCover, onDelete)
        }
    }
}

@Composable
private fun CollectionRow(
    item: IdeaItemEntity,
    onOpen: (IdeaItemEntity) -> Unit,
    onSetCover: (IdeaItemEntity) -> Unit,
    onDelete: (IdeaItemEntity) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onOpen(item) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            ItemPreview(item)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = itemTitle(item),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = itemSubtitle(item),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        ItemMenu(item, onSetCover, onDelete)
    }
}

@Composable
private fun ItemMenu(
    item: IdeaItemEntity,
    onSetCover: (IdeaItemEntity) -> Unit,
    onDelete: (IdeaItemEntity) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (!item.thumbnailPath.isNullOrBlank()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.collection_set_cover)) },
                    onClick = {
                        expanded = false
                        onSetCover(item)
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.collection_remove)) },
                onClick = {
                    expanded = false
                    onDelete(item)
                }
            )
        }
    }
}

@Composable
private fun BoxScope.ItemPreview(item: IdeaItemEntity) {
    val thumb = item.thumbnailPath
    if (!thumb.isNullOrBlank()) {
        AsyncImage(
            model = File(thumb),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Icon(
            imageVector = if (item.kind == ItemKind.LINK) Icons.Default.Link else Icons.Default.Image,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (item.kind == ItemKind.VIDEO) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
        }
        item.durationMs?.let { ms ->
            Text(
                text = formatDuration(ms),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            )
        }
    }
}

@Composable
private fun itemTitle(item: IdeaItemEntity): String = when {
    item.title.isNotBlank() -> item.title
    item.kind == ItemKind.LINK -> UrlParser.hostOf(item.url.orEmpty()).ifEmpty { item.url.orEmpty() }
    item.kind == ItemKind.VIDEO -> stringResource(R.string.share_video)
    else -> stringResource(R.string.share_image)
}

private fun itemSubtitle(item: IdeaItemEntity): String = when (item.kind) {
    ItemKind.LINK -> item.sourceType
    ItemKind.VIDEO -> item.durationMs?.let { formatDuration(it) } ?: "VIDEO"
    else -> "IMAGE"
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
