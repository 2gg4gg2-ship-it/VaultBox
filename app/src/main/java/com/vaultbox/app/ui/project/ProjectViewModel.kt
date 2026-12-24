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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProjectViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val projectRepository: ProjectRepository,
    private val ideaRepository: IdeaRepository,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context
) : ViewModel() {

    val projectId: Long = savedStateHandle.get<Long>("projectId") ?: 1L
    private val initialFolderId: Long? = savedStateHandle.get<Long>("folderId")?.takeIf { it > 0 }

    private val _folderId = MutableStateFlow(initialFolderId)
    val folderId: StateFlow<Long?> = _folderId.asStateFlow()

    private val _query = MutableStateFlow<String?>(null)
    private val _search = MutableStateFlow<String?>(null)

    val project: StateFlow<ProjectEntity?> = projectRepository.observeById(projectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val folders: StateFlow<List<FolderEntity>> = projectRepository.observeFolders(projectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ideas: Flow<PagingData<IdeaEntity>> = _folderId
        .flatMapLatest { folder ->
            Pager(
                config = PagingConfig(pageSize = 30, prefetchDistance = 10, enablePlaceholders = false),
                pagingSourceFactory = { ideaRepository.pagingByProject(projectId, folder, _search.value) }
            ).flow
        }
        .cachedIn(viewModelScope)

    fun openFolder(id: Long?) {
        _folderId.value = id
    }

    fun addFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            projectRepository.addFolder(projectId, _folderId.value, name)
        }
    }

    fun archiveIdea(id: Long) = viewModelScope.launch { ideaRepository.archive(id) }
    fun pinIdea(id: Long, pinned: Boolean) = viewModelScope.launch { ideaRepository.setPinned(id, pinned) }
    fun deleteIdea(id: Long) = viewModelScope.launch { ideaRepository.softDelete(id) }
    fun retryPreview(id: Long) = viewModelScope.launch {
        val idea = ideaRepository.getById(id) ?: return@launch
        if (idea.url != null) com.vaultbox.app.data.worker.FetchPreviewWorker.enqueue(context, id)
    }
}
