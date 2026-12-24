package com.vaultbox.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.repository.AppSettings
import com.vaultbox.app.data.repository.SettingsRepository
import com.vaultbox.app.ui.theme.VaultBoxTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setTheme(mode: com.vaultbox.app.data.repository.ThemeMode) = viewModelScope.launch { repository.setTheme(mode) }
    fun setAccent(color: Long) = viewModelScope.launch { repository.setAccent(color) }
    fun setDefaultProjectMode(mode: com.vaultbox.app.data.repository.DefaultProjectMode) =
        viewModelScope.launch { repository.setDefaultProjectMode(mode) }
    fun setBiometric(enabled: Boolean) = viewModelScope.launch { repository.setBiometricLock(enabled) }
    fun setNotifications(enabled: Boolean) = viewModelScope.launch { repository.setNotifications(enabled) }
    fun setOnboardingDone() = viewModelScope.launch { repository.setOnboardingDone(true) }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var openIdeaId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openIdeaId = intent?.getLongExtra(EXTRA_OPEN_IDEA, -1L)?.takeIf { it > 0 }
        setContent {
            val vm: SettingsViewModel = hiltViewModel()
            val settings by vm.settings.collectAsState()
            VaultBoxTheme(themeMode = settings.theme, accentColor = settings.accentColor) {
                VaultBoxNavHost(settings = settings, settingsViewModel = vm, openIdeaId = openIdeaId)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openIdeaId = intent.getLongExtra(EXTRA_OPEN_IDEA, -1L).takeIf { it > 0 }
    }

    companion object {
        const val EXTRA_OPEN_IDEA = "extra_open_idea"
    }
}
