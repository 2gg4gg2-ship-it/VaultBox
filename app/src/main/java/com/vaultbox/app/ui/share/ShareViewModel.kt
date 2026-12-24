package com.vaultbox.app.ui.share

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.core.storage.MediaStoreManager
import com.vaultbox.app.core.text.SearchText
import com.vaultbox.app.core.url.SourceType
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.network.PreviewFetcher
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.ProjectRepository
import com.vaultbox.app.data.repository.SettingsRepository
import com.vaultbox.app.data.worker.FetchPreviewWorker
import com.vaultbox.app.domain.model.SaveBehavior
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ShareUiState(
    val loading: Boolean = true,
    val projects: List<ProjectEntity> = emptyList(),
    val selectedProjectId: Long = 1L,
    val note: String = "",
    val title: String = "",
    val links: List<String> = emptyList(),
    val selectedLinkIndex: Int = 0,
    val sourceType: SourceType = SourceType.TEXT,
    val previewTitle: String? = null,
    val previewImage: String? = null,
    val previewLoading: Boolean = false,
    val duplicateProjectName: String? = null,
    val error: String? = null,
    val savedIdeaId: Long? = null,
    val closed: Boolean = false
)

@HiltViewModel
class ShareViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val ideaRepository: IdeaRepository,
    private val projectRepository: ProjectRepository,
    private val settingsRepository: SettingsRepository,
    private val previewFetcher: PreviewFetcher,
    private val mediaStoreManager: MediaStoreManager
) : ViewModel() {

    private val _state = MutableStateFlow(ShareUiState())
    val state: StateFlow<ShareUiState> = _state.asStateFlow()

    private val pendingUris = mutableListOf<Uri>()

    fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val type = intent.type.orEmpty()
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()

        if (action == Intent.ACTION_SEND_MULTIPLE) {
            val uris = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            pendingUris.addAll(uris)
        } else if (action == Intent.ACTION_SEND) {
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { pendingUris.add(it) }
        }

        val links = UrlParser.extractUrls(text)
        val isMedia = type.startsWith("image/") || type.startsWith("video/") || pendingUris.isNotEmpty()
        val sourceType = when {
            links.isNotEmpty() -> UrlParser.detectSource(links.first())
            type.startsWith("image/") -> SourceType.IMAGE
            else -> SourceType.TEXT
        }

        viewModelScope.launch {
            val projects = projectRepository.observeActive().first()
            val behavior = settingsRepository.saveBehavior.first()
            val lastProjectId = settingsRepository.lastProjectId.first()
            val defaultProject = when (behavior) {
                SaveBehavior.INBOX -> projects.firstOrNull { it.isSystem }?.id ?: 1L
                else -> projects.firstOrNull { it.id == lastProjectId }?.id
                    ?: projects.firstOrNull { it.isSystem }?.id ?: 1L
            }
            val initialTitle = when {
                !subject.isBlank() -> subject.trim()
                else -> UrlParser.stripUrls(text).takeIf { it.isNotBlank() }?.let { SearchText.titleFromText(it) } ?: ""
            }
            _state.value = ShareUiState(
                loading = false,
                projects = projects,
                selectedProjectId = defaultProject,
                note = if (subject.isBlank()) "" else text.substringAfter(subject, "").trim().take(4000),
                title = initialTitle,
                links = links,
                sourceType = sourceType
            )
            checkDuplicate()
            loadPreview()
            if (isMedia && pendingUris.isNotEmpty()) importMediaAsync()
        }
    }

    private fun importMediaAsync() {
        viewModelScope.launch {
            val imported = pendingUris.mapNotNull { uri -> mediaStoreManager.importUri(uri) }
            imported.firstOrNull()?.thumbPath?.let { thumb ->
                _state.value = _state.value.copy(previewImage = thumb, previewLoading = false)
            }
            pendingMedia.addAll(imported)
        }
    }

    private val pendingMedia = mutableListOf<MediaStoreManager.StoredMedia>()

    fun selectProject(id: Long) {
        _state.value = _state.value.copy(selectedProjectId = id)
        viewModelScope.launch {
            settingsRepository.setLastProjectId(id)
            checkDuplicate()
        }
    }

    fun setNote(value: String) {
        _state.value = _state.value.copy(note = value)
    }

    fun setTitle(value: String) {
        _state.value = _state.value.copy(title = value)
    }

    fun selectLink(index: Int) {
        val link = _state.value.links.getOrNull(index) ?: return
        _state.value = _state.value.copy(
            selectedLinkIndex = index,
            sourceType = UrlParser.detectSource(link),
            previewTitle = null,
            previewImage = null
        )
        viewModelScope.launch {
            checkDuplicate()
            loadPreview()
        }
    }

    private suspend fun checkDuplicate() {
        val link = _state.value.links.getOrNull(_state.value.selectedLinkIndex) ?: return
        val normalized = UrlParser.normalize(link)
        val existing = ideaRepository.findByUrl(normalized).firstOrNull() ?: return
        val project = projectRepository.observeActive().first().firstOrNull { it.id == existing.projectId }
        _state.value = _state.value.copy(duplicateProjectName = project?.name ?: "Входящие")
    }

    fun dismissDuplicate() {
        _state.value = _state.value.copy(duplicateProjectName = null)
    }

    private fun loadPreview() {
        val link = _state.value.links.getOrNull(_state.value.selectedLinkIndex)
        if (link == null) {
            if (_state.value.previewImage == null) {
                _state.value = _state.value.copy(previewLoading = false)
            }
            return
        }
        _state.value = _state.value.copy(previewLoading = true)
        viewModelScope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { previewFetcher.fetch(link) }.getOrNull()
            }
            if (result == null) {
                _state.value = _state.value.copy(previewLoading = false)
                return@launch
            }
            _state.value = _state.value.copy(
                previewTitle = result.title,
                previewImage = result.imageUrl,
                previewLoading = false
            )
        }
    }

    fun save(openAfter: Boolean) {
        viewModelScope.launch {
            runCatching {
                val current = _state.value
                val link = current.links.getOrNull(current.selectedLinkIndex)
                val normalized = link?.let { UrlParser.normalize(it) }
                val title = current.title.trim().ifEmpty {
                    current.previewTitle?.takeIf { it.isNotBlank() }
                        ?: current.note.takeIf { it.isNotBlank() }?.let { SearchText.titleFromText(it) }
                        ?: link?.let { UrlParser.hostOf(it) }
                        ?: ""
                }
                val idea = IdeaEntity(
                    title = title,
                    url = link,
                    normalizedUrl = normalized,
                    sourceType = current.sourceType.name,
                    sourceTitle = current.previewTitle,
                    note = current.note,
                    projectId = current.selectedProjectId,
                    previewStatus = if (link != null) "PENDING" else "OK",
                    thumbnailPath = current.previewImage?.takeIf { it.startsWith("/") }
                )
                val id = ideaRepository.saveIdea(idea, emptyList())
                pendingMedia.forEach { media ->
                    ideaRepository.addAttachment(
                        ideaId = id,
                        type = if (media.mime.startsWith("video/")) "VIDEO" else "IMAGE",
                        path = media.path,
                        mime = media.mime,
                        sizeBytes = media.sizeBytes
                    )
                }
                if (link != null && current.previewTitle == null) {
                    appContextHolder?.let { ctx -> FetchPreviewWorker.enqueue(ctx, id, link) }
                }
                settingsRepository.setLastProjectId(current.selectedProjectId)
                _state.value = _state.value.copy(savedIdeaId = id, closed = true)
                if (openAfter) openAfterSave(id)
            }.onFailure {
                _state.value = _state.value.copy(error = it.message ?: "Ошибка сохранения")
            }
        }
    }

    private var appContextHolder: android.content.Context? = null
    private var openAfterCallback: ((Long) -> Unit)? = null

    fun attachContext(context: android.content.Context) {
        appContextHolder = context.applicationContext
    }

    fun setOpenAfterCallback(callback: (Long) -> Unit) {
        openAfterCallback = callback
    }

    private fun openAfterSave(id: Long) {
        openAfterCallback?.invoke(id)
    }
}
