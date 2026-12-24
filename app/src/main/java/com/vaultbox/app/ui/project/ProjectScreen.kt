package com.vaultbox.app.ui.project

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.paging.compose.collectAsLazyPagingItems
import com.vaultbox.app.R
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.ui.Routes
import com.vaultbox.app.ui.theme.ProjectPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectScreen(
    navController: NavHostController,
    projectId: Long,
    folderId: Long?,
    viewModel: ProjectViewModel = hiltViewModel()
) {
    val project by viewModel.project.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val currentFolder by viewModel.folderId.collectAsState()
    val ideas = viewModel.ideas.collectAsLazyPagingItems()
    val context = androidx.compose.ui.platform.LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(project?.name ?: stringResource(R.string.project_inbox_name), fontWeight = FontWeight.SemiBold)
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Outlined.ArrowBack, stringResource(R.string.action_back))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    context.startActivity(
                        android.content.Intent(
                            context,
                            com.vaultbox.app.ui.share.ShareActivity::class.java
                        ).apply {
                            action = android.content.Intent.ACTION_SEND
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, "")
                        }
                    )
                }
            ) {
                Icon(Icons.Outlined.Add, stringResource(R.string.home_new_idea))
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (folders.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        AssistChip(
                            onClick = { viewModel.openFolder(null) },
                            label = { Text(stringResource(R.string.project_all_ideas)) },
                            leadingIcon = { Icon(Icons.Outlined.Folder, null) }
                        )
                    }
                    items(folders, key = { it.id }) { folder ->
                        AssistChip(
                            onClick = { viewModel.openFolder(folder.id) },
                            label = { Text(folder.name) },
                            leadingIcon = { Icon(Icons.Outlined.Folder, null) }
                        )
                    }
                }
            }

            if (ideas.itemCount == 0) {
                EmptyProject()
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(ideas.itemCount, key = { ideas[it]?.id ?: it }) { index ->
                        val idea = ideas[index]
                        if (idea != null) {
                            IdeaCard(
                                idea = idea,
                                onClick = { navController.navigate(Routes.idea(idea.id)) },
                                onRetryPreview = { viewModel.retryPreview(idea.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IdeaCard(idea: IdeaEntity, onClick: () -> Unit, onRetryPreview: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Lightbulb, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(idea.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(
                    idea.sourceType.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (idea.previewStatus.name == "FAILED") {
                IconButton(onClick = onRetryPreview) {
                    Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun EmptyProject() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Outlined.Lightbulb, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(R.string.home_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
