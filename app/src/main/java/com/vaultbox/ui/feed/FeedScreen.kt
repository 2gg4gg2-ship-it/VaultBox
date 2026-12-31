package com.vaultbox.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vaultbox.R
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.ui.components.EmptyState
import com.vaultbox.ui.components.IdeaCard
import com.vaultbox.ui.theme.VaultColors

@Composable
fun FeedScreen(
    ideas: List<IdeaEntity>,
    searchExtras: Map<Long, String>,
    onIdeaClick: (IdeaEntity) -> Unit,
    onAddIdea: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (ideas.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.empty_title),
                subtitle = stringResource(R.string.empty_subtitle),
            )
        } else {
            FeedList(ideas = ideas, searchExtras = searchExtras, onIdeaClick = onIdeaClick)
        }

        FloatingActionButton(
            onClick = onAddIdea,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.add_idea),
            )
        }
    }
}

@Composable
private fun FeedList(
    ideas: List<IdeaEntity>,
    searchExtras: Map<Long, String>,
    onIdeaClick: (IdeaEntity) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(ideas, searchExtras, query) {
        filterIdeas(ideas, searchExtras, query)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            singleLine = true,
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (visible.isEmpty()) {
            Text(
                text = stringResource(R.string.search_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = VaultColors.TextSecondary,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visible, key = { it.id }) { idea ->
                    IdeaCard(idea = idea, onClick = { onIdeaClick(idea) })
                }
            }
        }
    }
}

/** Поиск по названию, заметке, ссылкам, тегам и адресу. Регистр и «ё» не важны. */
private fun filterIdeas(
    ideas: List<IdeaEntity>,
    searchExtras: Map<Long, String>,
    query: String,
): List<IdeaEntity> {
    val needle = normalizeText(query)
    if (needle.isEmpty()) return ideas
    return ideas.filter { idea ->
        val haystack = listOf(
            idea.title,
            idea.note,
            idea.normalizedUrl.orEmpty(),
            idea.url.orEmpty(),
            searchExtras[idea.id].orEmpty(),
        )
        haystack.any { normalizeText(it).contains(needle) }
    }
}

private fun normalizeText(text: String): String =
    text.lowercase().replace('ё', 'е').trim()
