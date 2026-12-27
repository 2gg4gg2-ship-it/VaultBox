package com.vaultbox.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VaultDarkScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = VaultColors.BgRoot,
    secondary = VaultColors.TextSecondary,
    onSecondary = VaultColors.BgRoot,
    background = VaultColors.BgRoot,
    onBackground = VaultColors.TextPrimary,
    surface = VaultColors.BgCard,
    onSurface = VaultColors.TextPrimary,
    surfaceVariant = VaultColors.BgElevated,
    onSurfaceVariant = VaultColors.TextSecondary,
    outline = VaultColors.BorderHover,
    outlineVariant = VaultColors.BorderSubtle,
    error = VaultColors.Danger,
    onError = Color.White,
)

/** Этап 1: только тёмная OLED-тема. Светлая и системная — в настройках, этап 2. */
@Composable
fun VaultBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VaultDarkScheme,
        typography = VaultTypography,
        shapes = VaultShapes,
        content = content,
    )
}
