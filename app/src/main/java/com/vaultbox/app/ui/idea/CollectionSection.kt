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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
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
import com.vaultbox.app.ui.theme.Surface2
import com.vaultbox.app.ui.theme.TextPrimary
import java.io.File

/** Галерея «Коллекция референсов»: сетка 9:13 по умолчанию или список. */
@Composable
fun CollectionSection(
    items: List<IdeaItemEntity>,
    onAddLink: () -> Unit,
    onAddMedia: () -> Unit,
    onOpen: (IdeaItemEntity) -> Unit,
    onCopyLink: (IdeaItemEntity) -> Unit,
    onSetCover: (IdeaItemEntity) -> Unit,
    onDelete: (IdeaItemEntity) -> Unit
) {
    var gridMode by rememberSaveable { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.collection_title, items.size),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = gridMode,
                onClick = { gridMode = true },
                label = { Text(stringResource(R.string.project_view_grid)) }
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = !gridMode,
                onClick = { gridMode = false },
                label = { Text(stringResource(R.string.project_view_list)) }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onAddLink,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(percent = 50)
            ) {
                Text(stringResource(R.string.collection_add_link))
            }
            Button(
                onClick = onAddMedia,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(containerColor = Surface2, contentColor = TextPrimary)
            ) {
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
                        CollectionTile(item, Modifier.weight(1f), onOpen, onCopyLink, onSetCover, onDelete)
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            items.forEach { item ->
                CollectionRow(item, onOpen, onCopyLink, onSetCover, onDelete)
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
    onCopyLink: (IdeaItemEntity) -> Unit,
    onSetCover: (IdeaItemEntity) -> Unit,
    onDelete: (IdeaItemEntity) -> Unit
) {
    val title = itemTitle(item)
    Box(
        modifier = modifier
            .aspectRatio(9f / 13f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onOpen(item) }
    ) {
        ItemThumb(item)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(150.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
        )
        if (item.kind == ItemKind.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
            }
        }
        SourceBadge(item, Modifier.align(Alignment.TopStart).padding(8.dp))
        ItemMenu(
            item = item,
            modifier = Modifier.align(Alignment.TopEnd),
            tint = Color.White,
            onCopyLink = onCopyLink,
            onSetCover = onSetCover,
            onDelete = onDelete
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            if (item.kind == ItemKind.VIDEO) {
                item.durationMs?.let { ms ->
                    Text(formatDuration(ms), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CollectionRow(
    item: IdeaItemEntity,
    onOpen: (IdeaItemEntity) -> Unit,
    onCopyLink: (IdeaItemEntity) -> Unit,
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
            ItemThumb(item)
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
        ItemMenu(
            item = item,
            modifier = Modifier,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onCopyLink = onCopyLink,
            onSetCover = onSetCover,
            onDelete = onDelete
        )
    }
}

@Composable
private fun ItemMenu(
    item: IdeaItemEntity,
    modifier: Modifier,
    tint: Color,
    onCopyLink: (IdeaItemEntity) -> Unit,
    onSetCover: (IdeaItemEntity) -> Unit,
    onDelete: (IdeaItemEntity) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = tint)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (item.kind == ItemKind.LINK && !item.url.isNullOrBlank()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.collection_copy_link)) },
                    onClick = {
                        expanded = false
                        onCopyLink(item)
                    }
                )
            }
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
private fun SourceBadge(item: IdeaItemEntity, modifier: Modifier) {
    val label = when (item.kind) {
        ItemKind.LINK -> item.sourceType
        ItemKind.VIDEO -> stringResource(R.string.share_video)
        else -> stringResource(R.string.share_image)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color.Black.copy(alpha = 0.6f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun BoxScope.ItemThumb(item: IdeaItemEntity) {
    val thumb = item.thumbnailPath
    if (!thumb.isNullOrBlank()) {
        AsyncImage(
            model = File(thumb),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    } else {
        Icon(
            imageVector = if (item.kind == ItemKind.LINK) Icons.Default.Link else Icons.Default.Image,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.Center).size(40.dp)
        )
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
