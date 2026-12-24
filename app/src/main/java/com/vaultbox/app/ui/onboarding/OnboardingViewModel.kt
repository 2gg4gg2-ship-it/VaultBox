package com.vaultbox.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.R
import com.vaultbox.app.data.repository.ProjectRepository
import com.vaultbox.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    data class Template(val index: Int, val nameRes: Int, val color: Long, val iconKey: String)

    private val _selectedTemplates = MutableStateFlow(TEMPLATES.toList())
    val selectedTemplates = _selectedTemplates.asStateFlow()

    fun toggleTemplate(index: Int) {
        val current = _selectedTemplates.value.toMutableList()
        val existing = current.firstOrNull { it.index == index }
        if (existing != null) current.remove(existing) else current.add(TEMPLATES[index])
        _selectedTemplates.value = current
    }

    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            _selectedTemplates.value.forEach { template ->
                projectRepository.create(
                    name = templateName(template.index),
                    colorArgb = template.color,
                    iconKey = template.iconKey
                )
            }
            settingsRepository.setOnboardingDone(true)
            onDone()
        }
    }

    private fun templateName(index: Int): String = when (index) {
        0 -> "Kairema"
        1 -> "Часы"
        2 -> "Игра"
        else -> "Другое"
    }

    companion object {
        val TEMPLATES = listOf(
            Template(0, R.string.tpl_kairema, 0xFF6C8CFF, "idea"),
            Template(1, R.string.tpl_watch, 0xFF22D3EE, "watch"),
            Template(2, R.string.tpl_game, 0xFFF5A524, "game"),
            Template(3, R.string.tpl_other, 0xFF4CC38A, "folder")
        )
    }
}
