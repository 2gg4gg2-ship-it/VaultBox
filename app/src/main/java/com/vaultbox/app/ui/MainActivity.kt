package com.vaultbox.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.vaultbox.app.data.repository.SettingsRepository
import com.vaultbox.app.domain.model.ThemeMode
import com.vaultbox.app.ui.theme.VaultBoxTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startRoute = when {
            intent?.data?.host == "search" -> Routes.SEARCH
            intent?.data?.host == "new" -> Routes.NEW_IDEA
            intent?.hasExtra(EXTRA_OPEN_IDEA) == true -> Routes.idea(intent!!.getLongExtra(EXTRA_OPEN_IDEA, -1L))
            else -> null
        }
        setContent {
            val theme by settings.theme.collectAsState(initial = ThemeMode.DARK)
            VaultBoxTheme(mode = theme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    VaultBoxNavHost(startRoute = startRoute)
                }
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_IDEA = "open_idea"
    }
}
