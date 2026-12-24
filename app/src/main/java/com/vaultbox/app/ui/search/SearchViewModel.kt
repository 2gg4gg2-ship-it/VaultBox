package com.vaultbox.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val ideaRepository: IdeaRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<List<IdeaEntity>>(emptyList())
    val results: StateFlow<List<IdeaEntity>> = _results.asStateFlow()

    val recentQueries: StateFlow<List<String>> = settingsRepository.recentQueries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            _query.debounce(250).collect { q ->
                if (q.isBlank()) {
                    _results.value = emptyList()
                } else {
                    val ids = ideaRepository.searchIds(q)
                    _results.value = ids.mapNotNull { ideaRepository.getById(it) }
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun saveQuery() {
        val q = _query.value.trim()
        if (q.isNotEmpty()) viewModelScope.launch { settingsRepository.addRecentQuery(q) }
    }
}
