package com.vaultbox.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vaultbox.app.R
import com.vaultbox.app.ui.common.EmptyState
import com.vaultbox.app.ui.common.IdeaCard
import com.vaultbox.app.ui.common.LoadingState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onOpenIdea: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    Scaffold { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = {
                    viewModel.setQuery(it)
                    viewModel.search()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.search_hint)) },
                singleLine = true
            )

            if (state.searching) {
                LoadingState()
                return@Column
            }

            if (!state.hasSearched) {
                if (state.recentSearches.isNotEmpty()) {
                    Text(
                        stringResource(R.string.search_recent),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.recentSearches.take(5).forEach { recent ->
                            AssistChip(onClick = { viewModel.useRecent(recent) }, label = { Text(recent) })
                        }
                    }
                }
                EmptyState(
                    title = stringResource(R.string.search_start_title),
                    text = stringResource(R.string.search_start_text)
                )
                return@Column
            }

            if (state.results.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.search_empty_title),
                    text = stringResource(R.string.search_empty_text)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.results, key = { it.id }) { idea ->
                        IdeaCard(idea = idea, onClick = { onOpenIdea(idea.id) })
                    }
                }
            }
        }
    }
}
