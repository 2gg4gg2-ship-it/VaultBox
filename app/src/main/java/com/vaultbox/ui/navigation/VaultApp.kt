package com.vaultbox.ui.navigation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.backup.BackupService
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.ProjectRepository
import com.vaultbox.domain.model.SystemIds
import com.vaultbox.ui.feed.FeedScreen
import com.vaultbox.ui.idea.IdeaEditScreen
import com.vaultbox.ui.projects.ProjectDetailScreen
import com.vaultbox.ui.projects.ProjectsScreen
import com.vaultbox.ui.settings.SettingsScreen
import com.vaultbox.ui.settings.TrashScreen
import com.vaultbox.ui.theme.ProjectAccents
import com.vaultbox.ui.theme.VaultColors
import com.vaultbox.ui.video.VideoScreen
import kotlinx.coroutines.launch

enum class MainTab(@StringRes val labelRes: Int, val icon: ImageVector) {
    FEED(R.string.tab_feed, Icons.Default.Home),
    VIDEO(R.string.tab_video, Icons.Default.PlayArrow),
    PROJECTS(R.string.tab_projects, Icons.Default.List),
    SETTINGS(R.string.tab_settings, Icons.Default.Settings),
}

sealed interface Screen {
    data object Tabs : Screen
    data class ProjectDetail(val projectId: Long) : Screen
    data class IdeaEdit(val ideaId: Long?, val projectId: Long, val fromProjectId: Long?) : Screen
    data object Trash : Screen
}

private const val RECENT_LIMIT = 5000

@Composable
fun VaultApp(
    ideaRepository: IdeaRepository,
    projectRepository: ProjectRepository,
    backupService: BackupService,
) {
    var tabIndex by rememberSaveable { mutableStateOf(0) }
    var screen by remember { mutableStateOf<Screen>(Screen.Tabs) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ideas by ideaRepository.observeRecent(RECENT_LIMIT)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val projects by projectRepository.observeActive()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val searchExtras by ideaRepository.observeSearchExtras()
        .collectAsStateWithLifecycle(initialValue = emptyMap())
    val inboxName = stringResource(R.string.inbox_title)
    val duplicateText = stringResource(R.string.project_exists)

    BackHandler(enabled = screen != Screen.Tabs) {
        screen = when (val current = screen) {
            is Screen.IdeaEdit -> current.fromProjectId?.let { Screen.ProjectDetail(it) } ?: Screen.Tabs
            else -> Screen.Tabs
        }
    }

    when (val current = screen) {
        Screen.Tabs -> {
            val tab = MainTab.entries[tabIndex]
            Scaffold(
                bottomBar = {
                    NavigationBar(containerColor = VaultColors.BgRoot) {
                        MainTab.entries.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = tabIndex == index,
                                onClick = { tabIndex = index },
                                icon = { Icon(imageVector = item.icon, contentDescription = null) },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VaultColors.TextPrimary,
                                    selectedTextColor = VaultColors.TextPrimary,
                                    unselectedIconColor = VaultColors.TextMuted,
                                    unselectedTextColor = VaultColors.TextMuted,
                                    indicatorColor = VaultColors.BgElevated,
                                ),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    when (tab) {
                        MainTab.FEED -> FeedScreen(
                            ideas = ideas,
                            searchExtras = searchExtras,
                            onIdeaClick = { idea ->
                                screen = Screen.IdeaEdit(
                                    ideaId = idea.id,
                                    projectId = idea.projectId,
                                    fromProjectId = null,
                                )
                            },
                            onAddIdea = {
                                screen = Screen.IdeaEdit(
                                    ideaId = null,
                                    projectId = SystemIds.INBOX_PROJECT_ID,
                                    fromProjectId = null,
                                )
                            },
                        )
                        MainTab.VIDEO -> VideoScreen(
                            ideaRepository = ideaRepository,
                            ideas = ideas,
                            projects = projects,
                        )
                        MainTab.PROJECTS -> ProjectsScreen(
                            projects = projects,
                            onProjectClick = { project ->
                                screen = Screen.ProjectDetail(project.id)
                            },
                            onTogglePin = { project ->
                                scope.launch {
                                    projectRepository.setProjectPinned(project.id, !project.isPinned)
                                }
                            },
                            onCreate = { name ->
                                scope.launch {
                                    try {
                                        val color = ProjectAccents.All[projects.size % ProjectAccents.All.size]
                                        projectRepository.create(name, color.toArgb())
                                    } catch (e: Exception) {
                                        Toast.makeText(context, duplicateText, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                        )
                        MainTab.SETTINGS -> SettingsScreen(
                            onOpenTrash = { screen = Screen.Trash },
                            backupService = backupService,
                        )
                    }
                }
            }
        }

        is Screen.ProjectDetail -> {
            val project = projects.firstOrNull { it.id == current.projectId }
            val projectName = project?.let { if (it.isSystem) inboxName else it.name } ?: ""
            ProjectDetailScreen(
                projectId = current.projectId,
                projectName = projectName,
                ideaRepository = ideaRepository,
                backupService = backupService,
                onBack = { screen = Screen.Tabs },
                onIdeaClick = { idea ->
                    screen = Screen.IdeaEdit(
                        ideaId = idea.id,
                        projectId = idea.projectId,
                        fromProjectId = current.projectId,
                    )
                },
                onAddIdea = {
                    screen = Screen.IdeaEdit(
                        ideaId = null,
                        projectId = current.projectId,
                        fromProjectId = current.projectId,
                    )
                },
            )
        }

        Screen.Trash -> TrashScreen(
            ideaRepository = ideaRepository,
            onBack = { screen = Screen.Tabs },
        )

        is Screen.IdeaEdit -> IdeaEditScreen(
            ideaId = current.ideaId,
            initialProjectId = current.projectId,
            ideaRepository = ideaRepository,
            projectRepository = projectRepository,
            onDone = {
                screen = current.fromProjectId?.let { Screen.ProjectDetail(it) } ?: Screen.Tabs
            },
        )
    }
}
