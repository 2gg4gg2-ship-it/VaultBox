package com.vaultbox.app.ui.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.core.storage.MediaStoreManager
import com.vaultbox.app.core.text.SearchText
import com.vaultbox.app.core.url.SourceType
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.ItemKind
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.network.PreviewFetcher
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.ProjectRepository
import com.vaultbox.app.data.repository.SettingsRepository
import com.vaultbox.app.data.worker.FetchPreviewWorker
import com.vaultbox.app.domain.model.SaveBehavior
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ShareUiState(
    val loading: Boolean = true,
    val projects: List<ProjectEntity> = emptyList(),
    val selectedProjectId: Long = 1L,
    /** Последние идеи выбранного проекта: можно добавить материалы в одну из них. */
    val recentIdeas: List<IdeaEntity> = emptyList(),
    /** null — создать новую идею, иначе — добавить в существующую. */
    val targetIdeaId: Long? = null,
    val note: String = "",
    val title: String = "",
    val links: List<String> = emptyList(),
    val selectedLinkIndex: Int = 0,
    val sourceType: SourceType = SourceType.TEXT,
    val mediaCount: Int = 0,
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
    @ApplicationContext private val appContext: Context,
    private val ideaRepository: IdeaRepository,
    private val projectRepository: ProjectRepository,
    private val settingsRepository: SettingsRepository,
    private val previewFetcher: PreviewFetcher,
    private val mediaStoreManager: MediaStoreManager
) : ViewModel() {

    private val _state = MutableStateFlow(ShareUiState())
    val state: StateFlow<ShareUiState> = _state.asStateFlow()

    private val pendingUris = mutableListOf<Uri>()
    private val pendingMedia = mutableListOf<MediaStoreManager.StoredMedia>()
    private var openAfterCallback: ((Long) -> Unit)? = null

    fun setOpenAfterCallback(callback: (Long) -> Unit) {
        openAfterCallback = callback
    }

    /** Принимает одиночный и множественный «Поделиться»: текст со ссылками, фото и видео. */
    fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        val incoming: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND_MULTIPLE -> intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            Intent.ACTION_SEND -> listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
            else -> emptyList()
        }
        pendingUris.clear()
        pendingMedia.clear()
        pendingUris.addAll(incoming)

        val links = UrlParser.extractUrls(text)
        val sourceType = when {
            links.isNotEmpty() -> UrlParser.detectSource(links.first())
            incoming.isNotEmpty() -> SourceType.IMAGE
            else -> SourceType.TEXT
        }

        viewModelScope.launch {
            val imported = pendingUris.toList().mapNotNull { mediaStoreManager.importUri(it) }
            pendingUris.clear()
            pendingMedia.addAll(imported)

            val projects = projectRepository.observeActive().first()
            val behavior = settingsRepository.saveBehavior.first()
            val lastProjectId = settingsRepository.lastProjectId.first()
            val defaultProject = when (behavior) {
                SaveBehavior.INBOX -> projects.firstOrNull { it.isSystem }?.id ?: 1L
                else -> projects.firstOrNull { it.id == lastProjectId }?.id
                    ?: projects.firstOrNull { it.isSystem }?.id ?: 1L
            }
            val initialTitle = when {
                subject.isNotBlank() -> subject.trim()
                else -> UrlParser.stripUrls(text).takeIf { it.isNotBlank() }?.let { SearchText.titleFromText(it) } ?: ""
            }
            _state.value = ShareUiState(
                loading = false,
                projects = projects,
                selectedProjectId = defaultProject,
                note = if (subject.isBlank()) "" else text.substringAfter(subject, "").trim().take(4000),
                title = initialTitle,
                links = links,
                sourceType = sourceType,
                mediaCount = imported.size,
                previewImage = imported.firstNotNullOfOrNull { it.thumbPath }
            )
            loadRecent(defaultProject)
            checkDuplicate()
            loadPreview()
        }
    }

    fun selectProject(id: Long) {
        _state.value = _state.value.copy(selectedProjectId = id, targetIdeaId = null, duplicateProjectName = null)
        viewModelScope.launch {
            settingsRepository.setLastProjectId(id)
            loadRecent(id)
            checkDuplicate()
        }
    }

    /** null — новая идея; иначе — добавить материалы в существующую. */
    fun selectTarget(ideaId: Long?) {
        _state.value = _state.value.copy(targetIdeaId = ideaId)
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
            previewImage = _state.value.previewImage?.takeIf { it.startsWith("/") }
        )
        viewModelScope.launch {
            checkDuplicate()
            loadPreview()
        }
    }

    private suspend fun loadRecent(projectId: Long) {
        val recent = ideaRepository.recentInProject(projectId)
        _state.value = _state.value.copy(recentIdeas = recent)
    }

    private suspend fun checkDuplicate() {
        val link = _state.value.links.getOrNull(_state.value.selectedLinkIndex)
        val existing = link?.let { ideaRepository.findByUrl(UrlParser.normalize(it)).firstOrNull() }
        val projectName = existing?.let { idea ->
            projectRepository.observeActive().first().firstOrNull { it.id == idea.projectId }?.name ?: "Входящие"
        }
        _state.value = _state.value.copy(duplicateProjectName = projectName)
    }

    fun dismissDuplicate() {
        _state.value = _state.value.copy(duplicateProjectName = null)
    }

    private fun loadPreview() {
        val link = _state.value.links.getOrNull(_state.value.selectedLinkIndex)
        if (link == null) {
            _state.value = _state.value.copy(previewLoading = false)
            return
        }
        _state.value = _state.value.copy(previewLoading = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { previewFetcher.fetch(link) }.getOrNull()
            }
            _state.value = _state.value.copy(
                previewTitle = result?.title,
                previewImage = _state.value.previewImage ?: result?.imageUrl,
                previewLoading = false
            )
        }
    }

    fun save(openAfter: Boolean) {
        viewModelScope.launch {
            runCatching {
                val current = _state.value
                val link = current.links.getOrNull(current.selectedLinkIndex)
                val ideaId = current.targetIdeaId ?: createIdea(current, link)
                val linkItemId = link?.let { ideaRepository.addLink(ideaId, it, current.previewTitle) }
                pendingMedia.forEach { media ->
                    ideaRepository.addMediaItem(
                        ideaId = ideaId,
                        kind = if (media.mime.startsWith("video/")) ItemKind.VIDEO else ItemKind.IMAGE,
                        path = media.path,
                        mime = media.mime,
                        sizeBytes = media.sizeBytes,
                        durationMs = media.durationMs,
                        thumbPath = media.thumbPath,
                        title = media.displayName
                    )
                }
                pendingMedia.clear()
                if (linkItemId != null && link != null) {
                    FetchPreviewWorker.enqueue(appContext, linkItemId, link)
                }
                settingsRepository.setLastProjectId(current.selectedProjectId)
                _state.value = _state.value.copy(savedIdeaId = ideaId, closed = true)
                if (openAfter) openAfterCallback?.invoke(ideaId)
            }.onFailure {
                _state.value = _state.value.copy(error = it.message ?: "Ошибка сохранения")
            }
        }
    }

    private suspend fun createIdea(current: ShareUiState, link: String?): Long {
        val normalized = link?.let { UrlParser.normalize(it) }
        val title = current.title.trim().ifEmpty {
            current.previewTitle?.takeIf { it.isNotBlank() }
                ?: current.note.takeIf { it.isNotBlank() }?.let { SearchText.titleFromText(it) }
                ?: link?.let { UrlParser.hostOf(it) }
                ?: pendingMedia.firstOrNull()?.displayName
                ?: ""
        }
        return ideaRepository.saveIdea(
            IdeaEntity(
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
        )
    }
}
