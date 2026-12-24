package com.vaultbox.app.ui.idea

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultbox.app.core.storage.MediaStoreManager
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.IdeaItemEntity
import com.vaultbox.app.data.local.entity.ItemKind
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.local.entity.TagEntity
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.repository.ProjectRepository
import com.vaultbox.app.data.worker.FetchPreviewWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class AddLinkResult { ADDED, DUPLICATE, INVALID }

@OptIn(FlowPreview::class)
@HiltViewModel
class IdeaDetailViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val ideaRepository: IdeaRepository,
    private val projectRepository: ProjectRepository,
    private val mediaStore: MediaStoreManager
) : ViewModel() {

    private val editing = MutableStateFlow<IdeaEntity?>(null)
    private val saving = MutableStateFlow(false)
    private val tags = MutableStateFlow<List<TagEntity>>(emptyList())
    private val items = MutableStateFlow<List<IdeaItemEntity>>(emptyList())
    private var observedIdeaId = -1L

    val state: StateFlow<IdeaDetailUiState> = combine(
        editing,
        saving,
        tags,
        projectRepository.observeActive(),
        items
    ) { idea, isSaving, tagList, projects, itemList ->
        IdeaDetailUiState(
            idea = idea,
            saving = isSaving,
            tags = tagList,
            projects = projects,
            items = itemList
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
            val idea = ideaRepository.getById(ideaId) ?: return@launch
            editing.value = idea
            observe(ideaId)
            // Старая или импортированная ссылка без записи в коллекции переносится и загружает превью.
            ideaRepository.ensureLinkItem(ideaId)?.let { (itemId, url) ->
                FetchPreviewWorker.enqueue(appContext, itemId, url)
            }
        }
    }

    /**
     * Подписки на связанные данные: теги, коллекция и поля, которые пишут фоновые задачи
     * (обложка, название и автор из превью). Эти поля синхронизируются в редактируемую копию,
     * иначе сохранение заголовка перезаписало бы обложку старым значением.
     */
    private fun observe(ideaId: Long) {
        if (observedIdeaId == ideaId) return
        observedIdeaId = ideaId
        viewModelScope.launch {
            ideaRepository.observeTagsForIdea(ideaId).collect { tags.value = it }
        }
        viewModelScope.launch {
            ideaRepository.observeItems(ideaId).collect { items.value = it }
        }
        viewModelScope.launch {
            ideaRepository.observeById(ideaId).collect { fresh ->
                val current = editing.value
                if (fresh != null && current != null && current.id == fresh.id) {
                    editing.value = current.copy(
                        url = fresh.url,
                        normalizedUrl = fresh.normalizedUrl,
                        sourceType = fresh.sourceType,
                        sourceTitle = fresh.sourceTitle,
                        sourceAuthor = fresh.sourceAuthor,
                        thumbnailPath = fresh.thumbnailPath,
                        previewStatus = fresh.previewStatus
                    )
                }
            }
        }
    }

    fun edit(transform: (IdeaEntity) -> IdeaEntity) {
        val current = editing.value ?: return
        val updated = transform(current)
        editing.value = updated
        if (updated.id > 0) {
            saving.value = true
            viewModelScope.launch { save(updated) }
        }
    }

    private suspend fun save(idea: IdeaEntity) {
        runCatching { ideaRepository.updateIdea(idea) }
        saving.value = false
    }

    /** Для новой идеи сохраняет черновик в БД, чтобы к нему можно было добавлять элементы. */
    private suspend fun ensureSaved(): IdeaEntity? {
        val current = editing.value ?: return null
        if (current.id > 0) return current
        val id = ideaRepository.saveIdea(current)
        val saved = ideaRepository.getById(id) ?: return null
        editing.value = saved
        observe(id)
        return saved
    }

    fun saveNew(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val saved = ensureSaved() ?: return@launch
            onCreated(saved.id)
        }
    }

    fun addLink(raw: String, onResult: (AddLinkResult) -> Unit) {
        val url = UrlParser.extractUrls(raw).firstOrNull()
        if (url == null) {
            onResult(AddLinkResult.INVALID)
            return
        }
        viewModelScope.launch {
            val idea = ensureSaved() ?: return@launch
            val itemId = ideaRepository.addLink(idea.id, url)
            if (itemId == null) {
                onResult(AddLinkResult.DUPLICATE)
            } else {
                FetchPreviewWorker.enqueue(appContext, itemId, url)
                onResult(AddLinkResult.ADDED)
            }
        }
    }

    fun addMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val idea = ensureSaved() ?: return@launch
            uris.forEach { uri ->
                val stored = mediaStore.importUri(uri) ?: return@forEach
                ideaRepository.addMediaItem(
                    ideaId = idea.id,
                    kind = if (stored.mime.startsWith("video/")) ItemKind.VIDEO else ItemKind.IMAGE,
                    path = stored.path,
                    mime = stored.mime,
                    sizeBytes = stored.sizeBytes,
                    durationMs = stored.durationMs,
                    thumbPath = stored.thumbPath,
                    title = stored.displayName
                )
            }
        }
    }

    fun deleteItem(itemId: Long) {
        viewModelScope.launch {
            val removed = ideaRepository.deleteItem(itemId) ?: return@launch
            withContext(Dispatchers.IO) {
                mediaStore.deleteFiles(listOf(removed.path, removed.thumbnailPath))
            }
        }
    }

    fun setCover(item: IdeaItemEntity) {
        val thumb = item.thumbnailPath ?: return
        val ideaId = editing.value?.id ?: return
        viewModelScope.launch { ideaRepository.setCover(ideaId, thumb) }
    }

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

    /** Дубликат получает копии всех элементов коллекции: ссылки и файлы. */
    fun duplicate(onCreated: (Long) -> Unit) {
        val idea = editing.value ?: return
        if (idea.id <= 0) return
        viewModelScope.launch {
            val newId = ideaRepository.duplicate(idea)
            val copiedThumbs = copyItems(idea.id, newId)
            if (idea.thumbnailPath != null) copiedThumbs.firstOrNull()?.let { ideaRepository.setCover(newId, it) }
            onCreated(newId)
        }
    }

    /** Копирует элементы коллекции в другую идею. Возвращает пути миниатюр копий. */
    private suspend fun copyItems(fromId: Long, toId: Long): List<String> {
        val thumbs = mutableListOf<String>()
        ideaRepository.getItems(fromId).forEach { item ->
            val (newPath, newThumb) = mediaStore.copyMedia(item.path, item.thumbnailPath)
            if (newThumb != null) thumbs.add(newThumb)
            if (item.kind == ItemKind.LINK) {
                val url = item.url ?: return@forEach
                val newItemId = ideaRepository.addLink(toId, url, item.title.takeIf { it.isNotBlank() }) ?: return@forEach
                ideaRepository.applyItemPreview(newItemId, newThumb, item.title, item.author)
            } else if (newPath != null) {
                ideaRepository.addMediaItem(
                    ideaId = toId,
                    kind = item.kind,
                    path = newPath,
                    mime = item.mime.orEmpty(),
                    sizeBytes = item.sizeBytes,
                    durationMs = item.durationMs,
                    thumbPath = newThumb,
                    title = item.title
                )
            }
        }
        return thumbs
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
    val projects: List<ProjectEntity> = emptyList(),
    val items: List<IdeaItemEntity> = emptyList()
)
