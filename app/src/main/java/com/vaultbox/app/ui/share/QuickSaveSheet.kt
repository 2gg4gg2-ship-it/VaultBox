package com.vaultbox.app.ui.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.vaultbox.app.R
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickSaveSheet(
    state: ShareUiState,
    onSelectProject: (Long) -> Unit,
    onSelectTarget: (Long?) -> Unit,
    onNoteChange: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onSelectLink: (Int) -> Unit,
    onSave: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.share_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_cancel))
            }
        }

        if (state.loading) {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        // Превью: локальная миниатюра (путь) или удалённая обложка (URL)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                val image = state.previewImage
                if (image != null) {
                    AsyncImage(
                        model = if (image.startsWith("/")) File(image) else image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(72.dp)
                    )
                } else if (state.previewLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val title = state.title.ifBlank { state.previewTitle ?: stringResource(R.string.share_untitled) }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.sourceType.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.mediaCount > 0) {
                    Text(
                        text = stringResource(R.string.share_media_count, state.mediaCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.links.size > 1) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.share_link_choice), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.links.forEachIndexed { index, link ->
                    FilterChip(
                        selected = index == state.selectedLinkIndex,
                        onClick = { onSelectLink(index) },
                        label = { Text(link.take(28), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.share_project), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.projects.forEach { project ->
                val selected = project.id == state.selectedProjectId
                AssistChip(
                    onClick = { onSelectProject(project.id) },
                    label = { Text(project.name) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(project.colorArgb))
                        )
                    },
                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                )
            }
        }

        // Куда сохранить: новая идея или одна из последних идей выбранного проекта
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.share_target), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = state.targetIdeaId == null,
                onClick = { onSelectTarget(null) },
                label = { Text(stringResource(R.string.share_target_new)) }
            )
            state.recentIdeas.forEach { idea ->
                FilterChip(
                    selected = state.targetIdeaId == idea.id,
                    onClick = { onSelectTarget(idea.id) },
                    label = {
                        Text(
                            text = idea.title.ifBlank { stringResource(R.string.share_untitled) },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.idea_title_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.note,
            onValueChange = onNoteChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp, max = 160.dp),
            label = { Text(stringResource(R.string.share_note_hint)) },
            maxLines = 5
        )

        if (state.duplicateProjectName != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.share_duplicate_title), fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.share_duplicate_text, state.duplicateProjectName ?: ""))
                }
            }
        }

        if (state.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.share_error_save),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { onSave(true) },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.action_save_open), maxLines = 2) }
            Button(
                onClick = { onSave(false) },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.action_save)) }
        }
    }
}
