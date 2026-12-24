package com.vaultbox.app.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Camera
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.Wrench
import androidx.compose.ui.graphics.vector.ImageVector

object ProjectPalette {
    val colors: List<Long> = listOf(
        0xFF6C8CFF, 0xFF4CC38A, 0xFFF5A524, 0xFFF2545B, 0xFFA78BFA,
        0xFF22D3EE, 0xFFEC4899, 0xFF84CC16, 0xFFFB923C, 0xFF14B8A6,
        0xFF8B5CF6, 0xFFEF4444
    )

    data class ProjectIcon(val key: String, val icon: ImageVector)

    val icons: List<ProjectIcon> = listOf(
        ProjectIcon("inbox", Icons.Outlined.Inbox),
        ProjectIcon("idea", Icons.Outlined.Lightbulb),
        ProjectIcon("watch", Icons.Outlined.Watch),
        ProjectIcon("game", Icons.Outlined.SportsEsports),
        ProjectIcon("rocket", Icons.Outlined.RocketLaunch),
        ProjectIcon("code", Icons.Outlined.Code),
        ProjectIcon("bolt", Icons.Outlined.Bolt),
        ProjectIcon("star", Icons.Outlined.Star),
        ProjectIcon("movie", Icons.Outlined.Movie),
        ProjectIcon("music", Icons.Outlined.MusicNote),
        ProjectIcon("camera", Icons.Outlined.Camera),
        ProjectIcon("palette", Icons.Outlined.Palette),
        ProjectIcon("folder", Icons.Outlined.Folder),
        ProjectIcon("work", Icons.Outlined.Work),
        ProjectIcon("science", Icons.Outlined.Science),
        ProjectIcon("school", Icons.Outlined.School),
        ProjectIcon("fitness", Icons.Outlined.FitnessCenter),
        ProjectIcon("explore", Icons.Outlined.Explore),
        ProjectIcon("shop", Icons.Outlined.ShoppingBag),
        ProjectIcon("savings", Icons.Outlined.Savings),
        ProjectIcon("wrench", Icons.Outlined.Wrench),
        ProjectIcon("pets", Icons.Outlined.Pets)
    )

    fun iconFor(key: String): ImageVector =
        icons.firstOrNull { it.key == key }?.icon ?: Icons.Outlined.Lightbulb
}
