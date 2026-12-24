package com.vaultbox.app.ui.share

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.core.media.MediaStorage
import com.vaultbox.app.core.url.SourceType
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.entity.AttachmentEntity
import com.vaultbox.app.data.local.entity.AttachmentType
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.ProjectRepository
import com.vaultbox.app.data.repository.SettingsRepository
import com.vaultbox.app.data.worker.FetchPreviewWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ShareProjectChip(val id: Long, val name: String, val colorArgb: Long, val iconKey: String)

data class ShareUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val projects: List<ShareProjectChip> = emptyList(),
    val selectedProjectId: Long = 1L,
    val links: List<String> = emptyList(),
    val selectedLinkIndex: Int = 0,
    val text: String = "",
    val note: String = "",
    val suggestedTitle: String = "",
    val sourceType: SourceType = SourceType.OTHER,
    val attachmentCount: Int = 0,
    val duplicateProjectName: String? = null,
    val savedIdeaId: Long? = null,
    val error: Int? = null
)

@HiltViewModel
class ShareViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projectRepository: ProjectRepository,
    private val ideaRepository: IdeaRepository,
    private val settingsRepository: SettingsRepository,
    private val mediaStorage: MediaStorage
) : ViewModel() {

    private val _state = MutableStateFlow(ShareUiState())
    val state: StateFlow<ShareUiState> = _state.asStateFlow()

    private val pendingAttachments = mutableListOf<AttachmentEntity>()
    private var incomingText: String = ""
    private var initializedKey: String? = null

    fun init(text: String?, uris: List<Uri>, mimes: List<String>) {
        val key = text.orEmpty() + "|" + uris.joinToString()
        if (initializedKey == key) return
        initializedKey = key
        incomingText = text.orEmpty()
        viewModelScope.launch {
            val active = withContext(Dispatchers.IO) { projectRepository.getActiveProjectsOnce() }
            val chips = active.map { ShareProjectChip(it.id, it.name, it.colorArgb, it.iconKey) }
            val lastProjectId = settingsRepository.lastProjectIdOnce()
            val selected = if (chips.any { it.id == lastProjectId }) lastProjectId else 1L

            val links = UrlParser.extractUrls(incomingText)
            val first = links.firstOrNull()
            val cleanedText = incomingText.trim()

            withContext(Dispatchers.IO) {
                pendingAttachments.clear()
                uris.forEachIndexed { index, uri ->
                    val mime = mimes.getOrNull(index) ?: context.contentResolver.getType(uri) ?: "application/octet-stream"
                    mediaStorage.copyUriToPrivate(uri, mime).onSuccess { pendingAttachments.add(it) }
                }
            }

            val sourceType = when {
                first != null -> UrlParser.detectSource(first)
                pendingAttachments.any { it.type == AttachmentType.IMAGE } -> SourceType.IMAGE
                pendingAttachments.any { it.type == AttachmentType.VIDEO } -> SourceType.OTHER
                else -> SourceType.TEXT
            }
            val duplicate = first?.let { ideaRepository.findDuplicate(UrlParser.normalize(it)) }
            val duplicateName = duplicate?.let { idea -> projectRepository.getById(idea.projectId)?.name }

            _state.value = _state.value.copy(
                loading = false,
                projects = chips,
                selectedProjectId = selected,
                links = links,
                text = cleanedText,
                note = if (links.isEmpty()) cleanedText.take(4000) else "",
                suggestedTitle = if (links.isEmpty()) cleanedText.lineSequence().firstOrNull().orEmpty().take(80) else "",
                sourceType = sourceType,
                attachmentCount = pendingAttachments.size,
                duplicateProjectName = duplicateName
            )
        }
    }

    fun selectProject(id: Long) {
        _state.value = _state.value.copy(selectedProjectId = id)
        viewModelScope.launch { settingsRepository.setLastProject(id) }
    }

    fun selectLink(index: Int) {
        _state.value = _state.value.copy(selectedLinkIndex = index)
    }

    fun updateNote(value: String) {
        _state.value = _state.value.copy(note = value)
    }

    /** Мгновенное сохранение: пишем в БД, превью догрузится в фоне. */
    fun save(openAfter: Boolean, onDone: (ideaId: Long) -> Unit) {
        val current = _state.value
        if (current.saving) return
        _state.value = current.copy(saving = true)
        viewModelScope.launch {
            try {
                val url = current.links.getOrNull(current.selectedLinkIndex)
                val normalized = url?.let { UrlParser.normalize(it) }
                val ideaId = ideaRepository.saveIdea(
                    title = current.suggestedTitle.ifBlank { url?.let { UrlParser.hostOf(it) ?: "" } ?: "Без названия" },
                    url = url,
                    sourceType = current.sourceType,
                    note = current.note,
                    projectId = current.selectedProjectId,
                    sourceTitle = null,
                    sourceAuthor = null,
                    thumbnailPath = pendingAttachments.firstOrNull { it.type == AttachmentType.IMAGE }?.path,
                    attachments = pendingAttachments.toList()
                )
                if (url != null) {
                    FetchPreviewWorker.enqueue(context, ideaId)
                }
                _state.value = _state.value.copy(saving = false, savedIdeaId = ideaId)
                onDone(ideaId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(saving = false, error = 1)
            }
        }
    }

    fun savedProjectName(): String =
        _state.value.projects.firstOrNull { it.id == _state.value.selectedProjectId }?.name
            ?: _state.value.projects.firstOrNull()?.name.orEmpty()
}
