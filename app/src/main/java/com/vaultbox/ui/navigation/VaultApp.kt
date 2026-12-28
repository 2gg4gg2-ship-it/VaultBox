package com.vaultbox.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.List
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.backup.BackupService
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.ProjectRepository
import com.vaultbox.ui.buildtz.BuildTzScreen
import com.vaultbox.ui.components.EmptyState
import com.vaultbox.ui.feed.FeedScreen
import com.vaultbox.ui.idea.IdeaEditScreen
import com.vaultbox.ui.projects.ProjectDetailScreen
import com.vaultbox.ui.projects.ProjectsScreen
import com.vaultbox.ui.settings.SettingsScreen
import com.vaultbox.ui.video.VideoScreen
import com.vaultbox.ui.video.WatchScreen
import com.vaultbox.ui.settings.TrashScreen
import com.vaultbox.ui.theme.VaultColors

enum class MainTab(@StringRes val labelRes: Int, val icon: ImageVector) {
    FEED(R.string.tab_feed, Icons.Default.Home),
    VIDEO(R.string.tab_video, Icons.Default.PlayArrow),
    PROJECTS(R.string.tab_projects, Icons.Default.List),
    BUILD(R.string.tab_build, Icons.Default.Build),
    SETTINGS(R.string.tab_settings, Icons.Default.Settings),
}

sealed interface Screen {
    data object Tabs : Screen
    data class ProjectDetail(val projectId: Long) : Screen
    data class IdeaEdit(val ideaId: Long?, val projectId: Long, val fromProjectId: Long?) : Screen
    data object Trash : Screen
    data class Watch(val url: String) : Screen
}

private const val RECENT_LIMIT = 200

@Composable
fun VaultApp(
    ideaRepository: IdeaRepository,
    projectRepository: ProjectRepository,
    backupService: BackupService,
) {
    var tabIndex by rememberSaveable { mutableStateOf(0) }
    var screen by remember { mutableStateOf<Screen>(Screen.Tabs) }

    val ideas by ideaRepository.observeRecent(RECENT_LIMIT)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val projects by projectRepository.observeActive()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val inboxName = stringResource(R.string.inbox_title)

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
                            onIdeaClick = { idea ->
                                screen = Screen.IdeaEdit(
                                    ideaId = idea.id,
                                    projectId = idea.projectId,
                                    fromProjectId = null,
                                )
                            },
                        )
                        MainTab.VIDEO -> VideoScreen(
                            ideaRepository = ideaRepository,
                            ideas = ideas,
                            onWatch = { url -> screen = Screen.Watch(url) },
                        )
                        MainTab.PROJECTS -> ProjectsScreen(
                            projects = projects,
                            onProjectClick = { project ->
                                screen = Screen.ProjectDetail(project.id)
                            },
                        )
                        MainTab.BUILD -> BuildTzScreen(
                            projects = projects,
                            ideaRepository = ideaRepository,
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

        is Screen.Watch -> WatchScreen(
            url = current.url,
            onBack = { screen = Screen.Tabs },
        )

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
