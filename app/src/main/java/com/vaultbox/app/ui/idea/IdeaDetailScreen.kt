package com.vaultbox.app.ui.idea

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.vaultbox.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeaDetailScreen(
    navController: NavHostController,
    ideaId: Long,
    viewModel: IdeaDetailViewModel = hiltViewModel()
) {
    val idea by viewModel.idea.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val saved by viewModel.savedIndicator.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(ideaId) { viewModel.markOpened() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (saved) stringResource(R.string.idea_saved) else stringResource(R.string.idea_saving),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Outlined.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.delete() }) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.action_delete))
                    }
                }
            )
        }
    ) { padding ->
        val current = idea
        if (current == null) {
            Text(
                stringResource(R.string.error_load),
                modifier = Modifier.padding(padding).padding(24.dp)
            )
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = current.title,
                onValueChange = viewModel::onTitleChanged,
                label = { Text(stringResource(R.string.idea_title_hint)) },
                modifier = Modifier.fillMaxWidth()
            )
            if (current.url != null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(current.url, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(current.url)))
                                    }
                                },
                                label = { Text(stringResource(R.string.action_open)) },
                                leadingIcon = { Icon(Icons.Outlined.OpenInNew, null) }
                            )
                            AssistChip(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, current.url)
                                    }
                                    context.startActivity(Intent.createChooser(share, null))
                                },
                                label = { Text(stringResource(R.string.action_share)) },
                                leadingIcon = { Icon(Icons.Outlined.Share, null) }
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = current.note,
                onValueChange = viewModel::onNoteChanged,
                label = { Text(stringResource(R.string.idea_note_hint)) },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            if (tags.isNotEmpty()) {
                Text(stringResource(R.string.idea_tags), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tags.forEach { tag -> AssistChip(onClick = {}, label = { Text("#${tag.name}") }) }
                }
            }
            Button(
                onClick = { viewModel.duplicate { newId -> navController.navigate("idea/$newId") } },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.ContentCopy, null)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.action_duplicate))
            }
            Button(
                onClick = { viewModel.archive() },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text(stringResource(R.string.action_archive)) }
        }
    }
}
