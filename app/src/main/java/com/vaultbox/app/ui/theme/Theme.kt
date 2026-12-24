package com.vaultbox.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vaultbox.app.data.repository.ThemeMode

private val DarkBackground = Color(0xFF0E1014)
private val DarkSurface = Color(0xFF151922)
private val DarkSurfaceVariant = Color(0xFF1E2430)
private val AmoledBackground = Color(0xFF000000)
private val AmoledSurface = Color(0xFF0B0B0D)
private val LightBackground = Color(0xFFF6F7FB)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFE9ECF4)

val VaultSuccess = Color(0xFF4CC38A)
val VaultWarning = Color(0xFFF5A524)
val VaultError = Color(0xFFF2545B)

private fun darkScheme(accent: Color, amoled: Boolean) = darkColorScheme(
    primary = accent,
    onPrimary = Color(0xFF0A0C10),
    primaryContainer = accent.copy(alpha = 0.22f),
    onPrimaryContainer = Color(0xFFE6EBFF),
    secondary = accent.copy(alpha = 0.85f),
    background = if (amoled) AmoledBackground else DarkBackground,
    onBackground = Color(0xFFE9ECF4),
    surface = if (amoled) AmoledSurface else DarkSurface,
    onSurface = Color(0xFFE9ECF4),
    surfaceVariant = if (amoled) Color(0xFF151518) else DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA7B0C2),
    outline = Color(0xFF3A4355),
    error = VaultError,
    onError = Color(0xFF2A0508)
)

private fun lightScheme(accent: Color) = lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.16f),
    onPrimaryContainer = Color(0xFF10131A),
    background = LightBackground,
    onBackground = Color(0xFF14171E),
    surface = LightSurface,
    onSurface = Color(0xFF14171E),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF5B6474),
    outline = Color(0xFFC4CBDA),
    error = VaultError,
    onError = Color.White
)

val VaultTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun VaultBoxTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentColor: Long = 0xFF6C8CFF,
    content: @Composable () -> Unit
) {
    val accent = Color(accentColor)
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
    }
    val scheme = if (isDark) darkScheme(accent, themeMode == ThemeMode.AMOLED) else lightScheme(accent)
    MaterialTheme(colorScheme = scheme, typography = VaultTypography, content = content)
}
