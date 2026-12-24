package com.vaultbox.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vaultbox.app.ui.home.HomeScreen
import com.vaultbox.app.ui.idea.IdeaDetailScreen
import com.vaultbox.app.ui.onboarding.OnboardingScreen
import com.vaultbox.app.ui.onboarding.OnboardingViewModel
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
    const val TRASH = "trash"
    const val NEW_IDEA = "new_idea"
    const val PROJECT = "project/{projectId}"
    const val IDEA = "idea/{ideaId}"

    fun project(id: Long) = "project/$id"
    fun idea(id: Long) = "idea/$id"
}

@Composable
fun VaultBoxNavHost(startRoute: String? = null) {
    val navController = rememberNavController()
    val onboardingVm: OnboardingViewModel = hiltViewModel()
    val onboardingDone by onboardingVm.onboardingDone.collectAsState(initial = true)
    val destination = if (onboardingDone) Routes.HOME else Routes.ONBOARDING

    LaunchedEffect(onboardingDone) {
        if (!onboardingDone) {
            navController.navigate(Routes.ONBOARDING) {
                popUpTo(Routes.HOME) { inclusive = true }
            }
        }
    }

    LaunchedEffect(startRoute) {
        if (!startRoute.isNullOrBlank() && startRoute != Routes.HOME) {
            navController.navigate(startRoute)
        }
    }

    NavHost(navController = navController, startDestination = destination) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onFinish = {
                navController.navigate(Routes.HOME) {
                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                }
            })
        }
        composable(Routes.HOME) {
            HomeScreen(
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenProjects = { navController.navigate(Routes.PROJECTS) },
                onOpenProject = { navController.navigate(Routes.project(it)) },
                onOpenIdea = { navController.navigate(Routes.idea(it)) },
                onOpenTrash = { navController.navigate(Routes.TRASH) },
                onNewIdea = { navController.navigate(Routes.NEW_IDEA) }
            )
        }
        composable(Routes.PROJECTS) {
            ProjectsScreen(onOpenProject = { navController.navigate(Routes.project(it)) })
        }
        composable(
            route = Routes.PROJECT,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { entry ->
            ProjectScreen(
                projectId = entry.arguments?.getLong("projectId") ?: 1L,
                onOpenIdea = { navController.navigate(Routes.idea(it)) },
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.IDEA,
            arguments = listOf(navArgument("ideaId") { type = NavType.LongType })
        ) { entry ->
            val ideaId = entry.arguments?.getLong("ideaId") ?: -1L
            IdeaDetailScreen(ideaId = ideaId, isNew = false, onBack = { navController.popBackStack() })
        }
        composable(Routes.NEW_IDEA) {
            IdeaDetailScreen(ideaId = 0L, isNew = true, onBack = { navController.popBackStack() })
        }
        composable(Routes.SEARCH) {
            SearchScreen(onOpenIdea = { navController.navigate(Routes.idea(it)) })
        }
        composable(Routes.TRASH) {
            TrashScreen(onOpenIdea = { navController.navigate(Routes.idea(it)) })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen()
        }
    }
}
