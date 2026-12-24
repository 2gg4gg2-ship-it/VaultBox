package com.vaultbox.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.local.dao.ProjectStats
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val projects: List<ProjectStats> = emptyList(),
    val recent: List<IdeaEntity> = emptyList(),
    val totalCount: Int = 0
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    projectRepository: ProjectRepository,
    ideaRepository: IdeaRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        projectRepository.observeProjectStats(),
        ideaRepository.observeRecent(10),
        ideaRepository.observeTotalCount()
    ) { projects, recent, total ->
        HomeUiState(isLoading = false, projects = projects, recent = recent, totalCount = total)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
