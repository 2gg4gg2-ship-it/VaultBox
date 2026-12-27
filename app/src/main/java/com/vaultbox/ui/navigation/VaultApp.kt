package com.vaultbox.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultbox.R
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.ProjectRepository
import com.vaultbox.ui.components.EmptyState
import com.vaultbox.ui.feed.FeedScreen
import com.vaultbox.ui.projects.ProjectsScreen
import com.vaultbox.ui.theme.VaultColors

enum class MainTab(@StringRes val labelRes: Int, val icon: ImageVector) {
    FEED(R.string.tab_feed, Icons.Default.Home),
    PROJECTS(R.string.tab_projects, Icons.Default.List),
    BUILD(R.string.tab_build, Icons.Default.Build),
    SETTINGS(R.string.tab_settings, Icons.Default.Settings),
}

private const val RECENT_LIMIT = 200

@Composable
fun VaultApp(
    ideaRepository: IdeaRepository,
    projectRepository: ProjectRepository,
) {
    var tabIndex by rememberSaveable { mutableStateOf(0) }
    val tab = MainTab.entries[tabIndex]

    val ideas by ideaRepository.observeRecent(RECENT_LIMIT)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val projects by projectRepository.observeActive()
        .collectAsStateWithLifecycle(initialValue = emptyList())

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
                MainTab.FEED -> FeedScreen(ideas = ideas)
                MainTab.PROJECTS -> ProjectsScreen(projects = projects)
                MainTab.BUILD, MainTab.SETTINGS -> EmptyState(
                    title = stringResource(R.string.soon_title),
                    subtitle = stringResource(R.string.soon_subtitle),
                )
            }
        }
    }
}
