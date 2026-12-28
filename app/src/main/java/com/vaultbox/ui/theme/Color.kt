package com.vaultbox.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Набор цветов одной темы. Значения взяты из прототипа kairema-2.html. */
data class VaultPalette(
    val bgRoot: Color,
    val bgCard: Color,
    val bgElevated: Color,
    val borderSubtle: Color,
    val borderHover: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
)

object Palettes {
    val Dark = VaultPalette(
        bgRoot = Color(0xFF0B0B0C),
        bgCard = Color(0xFF131315),
        bgElevated = Color(0xFF1C1C1F),
        borderSubtle = Color(0xFF2B2B2F),
        borderHover = Color(0xFF3A3A40),
        textPrimary = Color(0xFFEDEDEF),
        textSecondary = Color(0xFF9A9AA2),
        textMuted = Color(0xFF6E6E76),
        accent = Color(0xFFF2F2F4),
        onAccent = Color(0xFF0B0B0C),
        danger = Color(0xFFE5736B),
    )

    val Amoled = Dark.copy(
        bgRoot = Color(0xFF000000),
        bgCard = Color(0xFF0C0C0E),
        bgElevated = Color(0xFF161618),
        borderSubtle = Color(0xFF222226),
    )

    val Light = VaultPalette(
        bgRoot = Color(0xFFFAFAFA),
        bgCard = Color(0xFFFFFFFF),
        bgElevated = Color(0xFFF0F0F2),
        borderSubtle = Color(0xFFE0E0E4),
        borderHover = Color(0xFFC8C8CE),
        textPrimary = Color(0xFF0E0E10),
        textSecondary = Color(0xFF62626A),
        textMuted = Color(0xFF8A8A92),
        accent = Color(0xFF0E0E10),
        onAccent = Color(0xFFFFFFFF),
        danger = Color(0xFFC4453D),
    )
}

/**
 * Текущие цвета интерфейса. Значения меняются при смене темы,
 * и экраны, которые их читают, перерисовываются автоматически.
 */
object VaultColors {
    var BgRoot by mutableStateOf(Palettes.Dark.bgRoot)
        private set
    var BgCard by mutableStateOf(Palettes.Dark.bgCard)
        private set
    var BgElevated by mutableStateOf(Palettes.Dark.bgElevated)
        private set
    var BorderSubtle by mutableStateOf(Palettes.Dark.borderSubtle)
        private set
    var BorderHover by mutableStateOf(Palettes.Dark.borderHover)
        private set
    var TextPrimary by mutableStateOf(Palettes.Dark.textPrimary)
        private set
    var TextSecondary by mutableStateOf(Palettes.Dark.textSecondary)
        private set
    var TextMuted by mutableStateOf(Palettes.Dark.textMuted)
        private set
    var Danger by mutableStateOf(Palettes.Dark.danger)
        private set

    fun apply(p: VaultPalette) {
        BgRoot = p.bgRoot
        BgCard = p.bgCard
        BgElevated = p.bgElevated
        BorderSubtle = p.borderSubtle
        BorderHover = p.borderHover
        TextPrimary = p.textPrimary
        TextSecondary = p.textSecondary
        TextMuted = p.textMuted
        Danger = p.danger
    }
}

object PlatformColors {
    val YouTube = Color(0xFFFF0000)
    val TikTokCyan = Color(0xFF25F4EE)
    val TikTokPink = Color(0xFFFE2C55)
    val GitHub = Color(0xFFFFFFFF)
    val Reddit = Color(0xFFFF4500)
    val Telegram = Color(0xFF26A5E4)
    val Instagram = Color(0xFFE1306C)
    val Web = Color(0xFF9CA3AF)
}

/** Акценты проектов из согласованной палитры. */
object ProjectAccents {
    val All: List<Color> = listOf(
        Color(0xFFFFFFFF),
        Color(0xFF3B82F6),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFFEF4444),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
    )
}
