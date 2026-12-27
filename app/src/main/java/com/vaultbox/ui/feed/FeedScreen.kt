package com.vaultbox.ui.feed

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vaultbox.R
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.ui.components.EmptyState
import com.vaultbox.ui.components.IdeaCard
import com.vaultbox.ui.theme.VaultColors

private const val ALL_FILTER = "ALL"

@Composable
fun FeedScreen(
    ideas: List<IdeaEntity>,
    onIdeaClick: (IdeaEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (ideas.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.empty_title),
            subtitle = stringResource(R.string.empty_subtitle),
            modifier = modifier,
        )
        return
    }

    var query by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf(ALL_FILTER) }
    val visible = remember(ideas, query, statusFilter) {
        filterIdeas(ideas, query, statusFilter)
    }

    Column(
        modifier = modifier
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
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = statusFilter == ALL_FILTER,
                onClick = { statusFilter = ALL_FILTER },
                label = { Text(stringResource(R.string.filter_all)) },
            )
            IdeaStatus.entries.forEach { item ->
                FilterChip(
                    selected = statusFilter == item.name,
                    onClick = { statusFilter = item.name },
                    label = { Text(statusLabel(item)) },
                )
            }
        }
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
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visible, key = { it.id }) { idea ->
                    IdeaCard(idea = idea, onClick = { onIdeaClick(idea) })
                }
            }
        }
    }
}

private fun filterIdeas(ideas: List<IdeaEntity>, query: String, statusFilter: String): List<IdeaEntity> {
    val needle = normalizeText(query)
    return ideas.filter { idea ->
        val statusOk = statusFilter == ALL_FILTER || idea.status.name == statusFilter
        val queryOk = needle.isEmpty() || listOf(idea.title, idea.note, idea.normalizedUrl.orEmpty(), idea.url.orEmpty())
            .any { normalizeText(it).contains(needle) }
        statusOk && queryOk
    }
}

private fun normalizeText(text: String): String =
    text.lowercase().replace('ё', 'е').trim()

@Composable
private fun statusLabel(status: IdeaStatus): String = when (status) {
    IdeaStatus.NEW -> stringResource(R.string.status_new)
    IdeaStatus.IN_PROGRESS -> stringResource(R.string.status_in_progress)
    IdeaStatus.DONE -> stringResource(R.string.status_done)
    IdeaStatus.REJECTED -> stringResource(R.string.status_rejected)
}
