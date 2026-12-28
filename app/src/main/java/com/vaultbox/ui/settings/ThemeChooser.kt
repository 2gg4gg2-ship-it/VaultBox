package com.vaultbox.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vaultbox.R
import com.vaultbox.ui.theme.AppTheme
import com.vaultbox.ui.theme.ThemeMode
import com.vaultbox.ui.theme.VaultColors

@Composable
fun ThemeChooser(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Text(
        text = stringResource(R.string.settings_theme),
        style = MaterialTheme.typography.labelLarge,
        color = VaultColors.TextSecondary,
        modifier = modifier,
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ThemeMode.entries.forEach { item ->
            FilterChip(
                selected = AppTheme.mode == item,
                onClick = { AppTheme.select(context, item) },
                label = { Text(themeLabel(item)) },
            )
        }
    }
}

@Composable
private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.AMOLED -> stringResource(R.string.theme_amoled)
}
