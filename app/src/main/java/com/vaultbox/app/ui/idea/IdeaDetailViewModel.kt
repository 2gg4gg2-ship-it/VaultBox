package com.vaultbox.app.ui.idea

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.local.entity.AttachmentEntity
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.TagEntity
import com.vaultbox.app.data.repository.IdeaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class IdeaDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: IdeaRepository
) : ViewModel() {

    val ideaId: Long = savedStateHandle.get<Long>("ideaId") ?: 0L

    val idea: StateFlow<IdeaEntity?> = repository.observeById(ideaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val tags: StateFlow<List<TagEntity>> = repository.observeTagsOfIdea(ideaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val attachments: StateFlow<List<AttachmentEntity>> = repository.observeAttachments(ideaId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _savedIndicator = MutableStateFlow(true)
    val savedIndicator: StateFlow<Boolean> = _savedIndicator.asStateFlow()

    private var saveJob: Job? = null

    fun onTitleChanged(value: String) = scheduleSave { it.copy(title = value) }
    fun onNoteChanged(value: String) = scheduleSave { it.copy(note = value) }
    fun onUrlChanged(value: String) = scheduleSave { it.copy(url = value.ifBlank { null }) }

    private fun scheduleSave(transform: (IdeaEntity) -> IdeaEntity) {
        val current = idea.value ?: return
        _savedIndicator.value = false
        val updated = transform(current)
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(500)
            repository.update(updated)
            _savedIndicator.value = true
        }
    }

    fun archive() = viewModelScope.launch { repository.archive(ideaId) }
    fun unarchive() = viewModelScope.launch { repository.unarchive(ideaId) }
    fun delete() = viewModelScope.launch { repository.softDelete(ideaId) }
    fun duplicate(onDone: (Long) -> Unit) = viewModelScope.launch {
        repository.duplicate(ideaId)?.let(onDone)
    }
    fun markOpened() = viewModelScope.launch { repository.markOpened(ideaId) }
}
