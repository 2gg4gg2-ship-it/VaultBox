package com.vaultbox.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class ThemeMode { SYSTEM, DARK, LIGHT, AMOLED }

/** Выбранная пользователем тема. Хранится в настройках приложения. */
object AppTheme {
    private const val PREFS = "vaultbox_prefs"
    private const val KEY_THEME = "theme_mode"

    var mode by mutableStateOf(ThemeMode.DARK)
        private set

    fun load(context: Context) {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME, ThemeMode.DARK.name)
        mode = runCatching { ThemeMode.valueOf(saved ?: ThemeMode.DARK.name) }
            .getOrDefault(ThemeMode.DARK)
    }

    fun select(context: Context, newMode: ThemeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, newMode.name)
            .apply()
        mode = newMode
    }
}

@Composable
fun VaultBoxTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val palette = when (AppTheme.mode) {
        ThemeMode.DARK -> Palettes.Dark
        ThemeMode.AMOLED -> Palettes.Amoled
        ThemeMode.LIGHT -> Palettes.Light
        ThemeMode.SYSTEM -> if (systemDark) Palettes.Dark else Palettes.Light
    }
    VaultColors.apply(palette)

    val isDark = isDarkColor(palette.bgRoot)
    MaterialTheme(
        colorScheme = schemeFor(palette, isDark),
        typography = VaultTypography,
        shapes = VaultShapes,
        content = content,
    )
}

private fun schemeFor(p: VaultPalette, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = p.accent,
        onPrimary = p.onAccent,
        secondary = p.textSecondary,
        onSecondary = p.bgRoot,
        background = p.bgRoot,
        onBackground = p.textPrimary,
        surface = p.bgCard,
        onSurface = p.textPrimary,
        surfaceVariant = p.bgElevated,
        onSurfaceVariant = p.textSecondary,
        outline = p.borderHover,
        outlineVariant = p.borderSubtle,
        error = p.danger,
        onError = Color.White,
    )
}

/** Яркость по формуле относительной яркости (ITU-R BT.709). */
private fun isDarkColor(c: Color): Boolean =
    0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue < 0.5f
