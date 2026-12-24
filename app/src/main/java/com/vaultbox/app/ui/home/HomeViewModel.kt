package com.vaultbox.app.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.core.text.SearchText
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.dao.ProjectCount
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.ItemKind
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.ProjectRepository
import com.vaultbox.app.data.worker.FetchPreviewWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val counts: Map<Long, ProjectCount> = emptyMap(),
    val recent: List<IdeaEntity> = emptyList(),
    val pinned: List<IdeaEntity> = emptyList(),
    val inboxCount: Int = 0,
    val inboxNewCount: Int = 0
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projectRepository: ProjectRepository,
    private val ideaRepository: IdeaRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        projectRepository.observeActive(),
        projectRepository.observeCounts(),
        ideaRepository.observeRecent(20),
        ideaRepository.observePinned()
    ) { projects, counts, recent, pinned ->
        val map = counts.associateBy { it.projectId }
        val inbox = map[1L]
        HomeUiState(
            projects = projects,
            counts = map,
            recent = recent,
            pinned = pinned,
            inboxCount = inbox?.total ?: 0,
            inboxNewCount = inbox?.newCount ?: 0
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        viewModelScope.launch { projectRepository.ensureInbox("Входящие") }
    }

    fun saveFromClipboard(text: String?, onSaved: (String) -> Unit, onEmpty: () -> Unit) {
        val content = text?.trim().orEmpty()
        if (content.isEmpty()) {
            onEmpty()
            return
        }
        viewModelScope.launch {
            val link = UrlParser.extractUrls(content).firstOrNull()
            val title = if (link != null) UrlParser.hostOf(link) else SearchText.titleFromText(content)
            val idea = IdeaEntity(
                title = title,
                url = link,
                note = if (link != null) UrlParser.stripUrls(content) else content,
                sourceType = link?.let { UrlParser.detectSource(it).name } ?: "TEXT",
                projectId = 1L,
                previewStatus = if (link != null) "PENDING" else "OK"
            )
            val id = ideaRepository.saveIdea(idea)
            if (link != null) {
                ideaRepository.addLink(id, link)?.let { itemId ->
                    FetchPreviewWorker.enqueue(context, itemId, link)
                }
            }
            onSaved(title)
        }
    }

    /** Повторно загружает превью основной ссылки идеи. */
    fun retryPreview(idea: IdeaEntity) {
        viewModelScope.launch {
            val link = ideaRepository.getItems(idea.id)
                .firstOrNull { it.kind == ItemKind.LINK && it.url != null } ?: return@launch
            FetchPreviewWorker.enqueue(context, link.id, link.url.orEmpty())
        }
    }
}
