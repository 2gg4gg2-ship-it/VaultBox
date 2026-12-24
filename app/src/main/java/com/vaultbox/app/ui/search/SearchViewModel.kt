package com.vaultbox.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.core.text.SearchText
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.TagEntity
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val results: List<IdeaEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val searching: Boolean = false,
    val hasSearched: Boolean = false
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val ideaRepository: IdeaRepository,
    private val settings: SettingsRepository
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val results = MutableStateFlow<List<IdeaEntity>>(emptyList())
    private val hasSearched = MutableStateFlow(false)
    private val searching = MutableStateFlow(false)

    val state: StateFlow<SearchUiState> = combine(
        combine(query, results, hasSearched, searching) { q, res, searched, busy ->
            SearchUiState(query = q, results = res, searching = busy, hasSearched = searched)
        },
        ideaRepository.observePopularTags(),
        settings.recentSearches
    ) { base, tags, recent ->
        base.copy(tags = tags, recentSearches = recent)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun search() {
        val q = query.value.trim()
        if (q.isEmpty()) {
            results.value = emptyList()
            hasSearched.value = false
            return
        }
        viewModelScope.launch {
            searching.value = true
            val ftsQuery = SearchText.toFtsQuery(q)
            val ids = if (ftsQuery.isEmpty()) emptyList() else ideaRepository.searchByFts(ftsQuery)
            val found = ideaRepository.getByIds(ids).filter { it.deletedAt == null && !it.isArchived }
            results.value = found
            hasSearched.value = true
            searching.value = false
            settings.addRecentSearch(q)
        }
    }

    fun useRecent(recent: String) {
        query.value = recent
        search()
    }
}
