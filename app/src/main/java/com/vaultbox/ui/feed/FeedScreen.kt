package com.vaultbox.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vaultbox.R
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.ui.components.EmptyState
import com.vaultbox.ui.components.IdeaCard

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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(ideas, key = { it.id }) { idea ->
            IdeaCard(idea = idea, onClick = { onIdeaClick(idea) })
        }
    }
}
