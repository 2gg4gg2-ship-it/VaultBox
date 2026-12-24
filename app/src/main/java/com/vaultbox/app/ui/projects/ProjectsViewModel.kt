package com.vaultbox.app.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.local.dao.ProjectStats
import com.vaultbox.app.data.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProjectsUiState(
    val projects: List<ProjectStats> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val repository: ProjectRepository
) : ViewModel() {

    val uiState: StateFlow<ProjectsUiState> = repository.observeProjectStats()
        .map { ProjectsUiState(projects = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProjectsUiState())

    fun createProject(name: String, color: Long, iconKey: String) {
        viewModelScope.launch {
            repository.create(name, color, iconKey)
        }
    }
}
