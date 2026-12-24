package com.vaultbox.app.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.local.dao.ProjectCount
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProjectsUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val counts: Map<Long, ProjectCount> = emptyMap()
)

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val repository: ProjectRepository
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)
    val messages: StateFlow<String?> = message

    val uiState: StateFlow<ProjectsUiState> = combine(
        repository.observeActive(),
        repository.observeCounts()
    ) { projects, counts ->
        ProjectsUiState(projects = projects, counts = counts.associateBy { it.projectId })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProjectsUiState())

    init {
        viewModelScope.launch { repository.ensureInbox("Входящие") }
    }

    fun create(name: String, color: Long, icon: String) {
        viewModelScope.launch {
            runCatching { repository.create(name, color, icon) }
                .onFailure { message.value = "duplicate" }
        }
    }

    fun rename(id: Long, name: String) {
        viewModelScope.launch {
            if (!repository.rename(id, name)) message.value = "rename_failed"
        }
    }

    fun setPinned(id: Long, pinned: Boolean) = viewModelScope.launch { repository.setPinned(id, pinned) }
    fun setArchived(id: Long, archived: Boolean) = viewModelScope.launch { repository.setArchived(id, archived) }

    fun delete(id: Long, moveToInbox: Boolean) = viewModelScope.launch {
        repository.deleteProject(id, moveToInbox)
    }

    fun consumeMessage() { message.value = null }
}
