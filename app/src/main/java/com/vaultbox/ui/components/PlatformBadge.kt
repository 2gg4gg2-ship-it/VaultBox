package com.vaultbox.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vaultbox.R
import com.vaultbox.domain.model.SourceType
import com.vaultbox.ui.theme.PlatformColors
import com.vaultbox.ui.theme.VaultColors

@Composable
fun sourceLabel(type: SourceType): String = when (type) {
    SourceType.YOUTUBE -> "YouTube"
    SourceType.TIKTOK -> "TikTok"
    SourceType.INSTAGRAM -> "Instagram"
    SourceType.TELEGRAM -> "Telegram"
    SourceType.TWITTER_X -> "X"
    SourceType.REDDIT -> "Reddit"
    SourceType.WEB -> stringResource(R.string.source_web)
    SourceType.TEXT -> stringResource(R.string.source_text)
    SourceType.IMAGE, SourceType.OTHER -> stringResource(R.string.source_other)
}

fun platformColor(type: SourceType): Color = when (type) {
    SourceType.YOUTUBE -> PlatformColors.YouTube
    SourceType.TIKTOK -> PlatformColors.TikTokCyan
    SourceType.INSTAGRAM -> PlatformColors.Instagram
    SourceType.TELEGRAM -> PlatformColors.Telegram
    SourceType.TWITTER_X -> VaultColors.TextPrimary
    SourceType.REDDIT -> PlatformColors.Reddit
    else -> PlatformColors.Web
}

@Composable
fun PlatformBadge(type: SourceType, modifier: Modifier = Modifier) {
    val color = platformColor(type)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
    ) {
        Text(
            text = sourceLabel(type),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
