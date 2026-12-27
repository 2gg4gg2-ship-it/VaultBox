package com.vaultbox.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.ui.theme.VaultColors
import kotlinx.coroutines.launch

@Composable
fun TrashScreen(
    ideaRepository: IdeaRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val deleted by ideaRepository.observeDeleted()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val untitled = stringResource(R.string.idea_untitled)
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.back))
        }

        Text(
            text = stringResource(R.string.trash_title),
            style = MaterialTheme.typography.titleLarge,
            color = VaultColors.TextPrimary,
        )

        if (deleted.isEmpty()) {
            Text(
                text = stringResource(R.string.trash_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = VaultColors.TextSecondary,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(deleted, key = { it.id }) { idea ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = VaultColors.BgCard,
                        border = BorderStroke(1.dp, VaultColors.BorderSubtle),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = idea.title.ifBlank { untitled },
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { scope.launch { ideaRepository.restore(idea.id) } },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp),
                                ) {
                                    Text(stringResource(R.string.restore))
                                }
                                OutlinedButton(
                                    onClick = { scope.launch { ideaRepository.deleteForever(idea.id) } },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp),
                                ) {
                                    Text(stringResource(R.string.delete_forever))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
