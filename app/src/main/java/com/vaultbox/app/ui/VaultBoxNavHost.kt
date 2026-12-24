package com.vaultbox.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vaultbox.app.R
import com.vaultbox.app.data.repository.AppSettings
import com.vaultbox.app.ui.home.HomeScreen
import com.vaultbox.app.ui.idea.IdeaDetailScreen
import com.vaultbox.app.ui.onboarding.OnboardingScreen
import com.vaultbox.app.ui.project.ProjectScreen
import com.vaultbox.app.ui.projects.ProjectsScreen
import com.vaultbox.app.ui.search.SearchScreen
import com.vaultbox.app.ui.settings.SettingsScreen
import com.vaultbox.app.ui.trash.TrashScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val PROJECTS = "projects"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PROJECT = "project/{projectId}?folderId={folderId}"
    const val IDEA = "idea/{ideaId}"
    const val TRASH = "trash"

    fun project(id: Long, folderId: Long? = null) = "project/$id?folderId=${folderId ?: -1}"
    fun idea(id: Long) = "idea/$id"
}

@Composable
fun VaultBoxNavHost(settings: AppSettings, settingsViewModel: SettingsViewModel, openIdeaId: Long? = null) {
    val navController = rememberNavController()
    val start = if (settings.onboardingDone) Routes.HOME else Routes.ONBOARDING
    androidx.compose.runtime.LaunchedEffect(openIdeaId) {
        if (openIdeaId != null && openIdeaId > 0) navController.navigate(Routes.idea(openIdeaId))
    }
    NavHost(navController = navController, startDestination = start) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onDone = {
                settingsViewModel.setOnboardingDone()
                navController.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            })
        }
        composable(Routes.HOME) { MainScaffold(navController, Routes.HOME) { HomeScreen(navController) } }
        composable(Routes.PROJECTS) { MainScaffold(navController, Routes.PROJECTS) { ProjectsScreen(navController) } }
        composable(Routes.SEARCH) { MainScaffold(navController, Routes.SEARCH) { SearchScreen(navController) } }
        composable(Routes.SETTINGS) { MainScaffold(navController, Routes.SETTINGS) { SettingsScreen(settings, settingsViewModel) } }
        composable(
            route = Routes.PROJECT,
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
                navArgument("folderId") { type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 1L
            val folderId = entry.arguments?.getLong("folderId")?.takeIf { it > 0 }
            ProjectScreen(navController, projectId, folderId)
        }
        composable(
            route = Routes.IDEA,
            arguments = listOf(navArgument("ideaId") { type = NavType.LongType })
        ) { entry ->
            val ideaId = entry.arguments?.getLong("ideaId") ?: 0L
            IdeaDetailScreen(navController, ideaId)
        }
        composable(Routes.TRASH) { TrashScreen(navController) }
    }
}

@Composable
private fun MainScaffold(navController: NavHostController, route: String, content: @Composable () -> Unit) {
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: route
    Scaffold(
        bottomBar = {
            NavigationBar {
                data class Item(val route: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: Int)
                val items = listOf(
                    Item(Routes.HOME, Icons.Outlined.Home, R.string.nav_home),
                    Item(Routes.PROJECTS, Icons.Outlined.Workspaces, R.string.nav_projects),
                    Item(Routes.SEARCH, Icons.Outlined.Search, R.string.nav_search),
                    Item(Routes.SETTINGS, Icons.Outlined.Settings, R.string.nav_settings)
                )
                items.forEach { item ->
                    NavigationBarItem(
                        selected = current == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(stringResource(item.label)) }
                    )
                }
            }
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(Modifier.padding(padding)) { content() }
    }
}
