package com.vaultbox.app.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.repository.IdeaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrashUiState(
    val trash: List<IdeaEntity> = emptyList(),
    val archive: List<IdeaEntity> = emptyList()
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val repository: IdeaRepository
) : ViewModel() {

    val state: StateFlow<TrashUiState> = combine(
        repository.observeTrash(),
        repository.observeArchive()
    ) { trash, archive -> TrashUiState(trash, archive) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrashUiState())

    fun restore(id: Long) = viewModelScope.launch { repository.restore(listOf(id)) }
    fun deleteForever(id: Long) = viewModelScope.launch { repository.deleteForever(listOf(id)) }
    fun unarchive(id: Long) = viewModelScope.launch { repository.archive(listOf(id), false) }
    fun clearTrash() = viewModelScope.launch { repository.emptyTrash() }
}
