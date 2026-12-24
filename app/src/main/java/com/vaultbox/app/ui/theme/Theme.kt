package com.vaultbox.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.vaultbox.app.domain.model.ThemeMode

// Монохромная палитра в стиле Kairema: тихо, точно, быстро.
// Акцент — белый, текст на нём — чёрный. Цветные статусы используются точечно.
val AmoledBlack = Color(0xFF000000)     // bg/base
val Surface1 = Color(0xFF14161B)        // карточки
val Surface2 = Color(0xFF1D2027)        // поднятые элементы, инпуты, чипы, модальные окна
val Surface3 = Color(0xFF262A34)        // нажатие, выбранные чипы
val Outline = Color(0xFF262A34)         // контуры
val TextPrimary = Color(0xFFF2F4F8)
val TextSecondary = Color(0xFF9AA3B2)
val TextTertiary = Color(0xFF6B7385)
val StatusNew = Color(0xFFFFFFFF)
val StatusInProgress = Color(0xFFFFC857)
val StatusDone = Color(0xFF3DD68C)
val StatusRejected = Color(0xFF6B7385)
val StatusError = Color(0xFFFF5A5F)

private val DarkScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = AmoledBlack,
    primaryContainer = Surface3,
    onPrimaryContainer = TextPrimary,
    secondary = TextSecondary,
    onSecondary = AmoledBlack,
    secondaryContainer = Surface3,
    onSecondaryContainer = TextPrimary,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = AmoledBlack,
    onSurface = TextPrimary,
    surfaceVariant = Surface1,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = Surface1,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Surface3,
    outline = Outline,
    outlineVariant = Outline,
    error = StatusError
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF111111),
    onPrimary = Color.White,
    background = Color(0xFFF7F7F8),
    onBackground = Color(0xFF14151A),
    surface = Color.White,
    onSurface = Color(0xFF14151A),
    surfaceVariant = Color(0xFFEDEEF3),
    onSurfaceVariant = Color(0xFF474A54),
    outline = Color(0xFFC9CBD4)
)

val VaultTypography = Typography(
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun VaultBoxTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    // Тёмная и AMOLED-тема совпадают: фон уже чистый чёрный
    val scheme = if (dark) DarkScheme else LightScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        }
    }
    MaterialTheme(colorScheme = scheme, typography = VaultTypography, content = content)
}
