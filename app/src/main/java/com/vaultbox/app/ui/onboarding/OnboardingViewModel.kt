package com.vaultbox.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.repository.ProjectRepository
import com.vaultbox.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val projects: ProjectRepository
) : ViewModel() {

    val onboardingDone: StateFlow<Boolean> = settings.onboardingDone
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch { projects.ensureInbox("Входящие") }
    }

    fun complete(selectedTemplates: List<TemplateProject>) {
        viewModelScope.launch {
            selectedTemplates.forEach { template ->
                runCatching { projects.create(template.name, template.color, template.icon) }
            }
            settings.setOnboardingDone(true)
        }
    }

    data class TemplateProject(val name: String, val color: Long, val icon: String)

    companion object {
        val templates = listOf(
            TemplateProject("Kairema", 0xFF3B6FF6, "watch"),
            TemplateProject("Часы", 0xFF00A88F, "timer"),
            TemplateProject("Игра", 0xFFE0A100, "sports_esports"),
            TemplateProject("Другое", 0xFF8E5BF0, "lightbulb")
        )
    }
}
