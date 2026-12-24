package com.vaultbox.app.ui.idea

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.TagEntity
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.ProjectRepository
import com.vaultbox.app.data.worker.FetchPreviewWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class IdeaDetailViewModel @Inject constructor(
    private val ideaRepository: IdeaRepository,
    private val projectRepository: ProjectRepository
) : ViewModel() {

    private val editing = MutableStateFlow<IdeaEntity?>(null)
    private val saving = MutableStateFlow(false)
    private val tags = MutableStateFlow<List<TagEntity>>(emptyList())

    val state: StateFlow<IdeaDetailUiState> = combine(
        editing,
        saving,
        tags,
        projectRepository.observeActive()
    ) { idea, isSaving, tagList, projects ->
        IdeaDetailUiState(
            idea = idea,
            saving = isSaving,
            tags = tagList,
            projects = projects
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IdeaDetailUiState())

    init {
        viewModelScope.launch {
            editing.debounce(500).collect { idea ->
                if (idea != null && idea.id > 0) save(idea)
            }
        }
    }

    fun load(ideaId: Long) {
        if (ideaId <= 0) {
            editing.value = IdeaEntity(projectId = 1L)
            return
        }
        viewModelScope.launch {
            val idea = ideaRepository.getById(ideaId)
            if (idea != null) {
                editing.value = idea
                ideaRepository.observeTagsForIdea(ideaId).collect { tags.value = it }
            }
        }
    }

    fun edit(transform: (IdeaEntity) -> IdeaEntity) {
        val current = editing.value ?: return
        val updated = transform(current)
        editing.value = updated
        saving.value = true
        if (updated.id > 0) {
            viewModelScope.launch { save(updated) }
        }
    }

    private suspend fun save(idea: IdeaEntity) {
        runCatching { ideaRepository.updateIdea(idea) }
        saving.value = false
    }

    fun saveNew(onCreated: (Long) -> Unit) {
        val idea = editing.value ?: return
        viewModelScope.launch {
            val id = ideaRepository.saveIdea(idea)
            if (idea.url != null) FetchPreviewWorker.enqueue(contextRef, id, idea.url)
            onCreated(id)
        }
    }

    private lateinit var contextRef: android.content.Context

    fun attach(context: android.content.Context) { contextRef = context.applicationContext }

    fun delete() {
        val idea = editing.value ?: return
        if (idea.id <= 0) return
        viewModelScope.launch { ideaRepository.delete(listOf(idea.id)) }
    }

    fun archive() {
        val idea = editing.value ?: return
        if (idea.id <= 0) return
        viewModelScope.launch { ideaRepository.archive(listOf(idea.id), true) }
    }

    fun duplicate(onCreated: (Long) -> Unit) {
        val idea = editing.value ?: return
        if (idea.id <= 0) return
        viewModelScope.launch { onCreated(ideaRepository.duplicate(idea)) }
    }

    fun addTag(name: String) {
        val idea = editing.value ?: return
        if (name.isBlank()) return
        val current = tags.value.map { it.name }
        viewModelScope.launch {
            if (idea.id > 0) ideaRepository.setTags(idea.id, current + name)
        }
    }
}

data class IdeaDetailUiState(
    val idea: IdeaEntity? = null,
    val saving: Boolean = false,
    val tags: List<TagEntity> = emptyList(),
    val projects: List<com.vaultbox.app.data.local.entity.ProjectEntity> = emptyList()
)
