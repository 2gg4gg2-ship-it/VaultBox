package com.vaultbox.app.ui.project

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.vaultbox.app.data.local.entity.FolderEntity
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProjectUiState(
    val project: ProjectEntity? = null,
    val folders: List<FolderEntity> = emptyList(),
    val selectedFolderId: Long? = null,
    val selectedIds: Set<Long> = emptySet()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProjectViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val projectRepository: ProjectRepository,
    private val ideaRepository: IdeaRepository
) : ViewModel() {

    private val projectId: Long = savedStateHandle.get<Long>("projectId") ?: 1L
    private val selectedFolder = MutableStateFlow<Long?>(null)
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())

    val uiState: StateFlow<ProjectUiState> = combine(
        projectRepository.observeById(projectId),
        projectRepository.observeFolders(projectId),
        selectedFolder,
        selectedIds
    ) { project, folders, folder, ids ->
        ProjectUiState(project, folders, folder, ids)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProjectUiState())

    val ideas: Flow<PagingData<IdeaEntity>> = selectedFolder
        .flatMapLatest { folderId -> Pager(
            config = PagingConfig(pageSize = 30, enablePlaceholders = false),
            pagingSourceFactory = { ideaRepository.pagingByFolder(projectId, folderId) }
        ).flow }
        .cachedIn(viewModelScope)

    private val _messages = MutableStateFlow<String?>(null)
    val messages: StateFlow<String?> = _messages.asStateFlow()

    fun selectFolder(folderId: Long?) { selectedFolder.value = folderId }

    fun createFolder(name: String) {
        viewModelScope.launch {
            projectRepository.createFolder(projectId, selectedFolder.value, name)
        }
    }

    fun toggleSelection(ideaId: Long) {
        val current = selectedIds.value
        selectedIds.value = if (ideaId in current) current - ideaId else current + ideaId
    }

    fun clearSelection() { selectedIds.value = emptySet() }

    fun archiveSelected(archived: Boolean = true) {
        viewModelScope.launch {
            ideaRepository.archive(selectedIds.value.toList(), archived)
            selectedIds.value = emptySet()
        }
    }

    fun deleteSelected() {
        viewModelScope.launch {
            ideaRepository.delete(selectedIds.value.toList())
            selectedIds.value = emptySet()
        }
    }

    fun statusSelected(status: String) {
        viewModelScope.launch {
            ideaRepository.setStatus(selectedIds.value.toList(), status)
            selectedIds.value = emptySet()
        }
    }

    fun moveSelected(targetProjectId: Long, folderId: Long? = null) {
        viewModelScope.launch {
            ideaRepository.move(selectedIds.value.toList(), targetProjectId, folderId)
            selectedIds.value = emptySet()
        }
    }

    fun consumeMessage() { _messages.value = null }
}
