package com.vaultbox.app.data.repository

import androidx.paging.PagingSource
import com.vaultbox.app.core.text.SearchText
import com.vaultbox.app.core.url.SourceType
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.entity.AttachmentEntity
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.IdeaFtsEntity
import com.vaultbox.app.data.local.entity.IdeaStatus
import com.vaultbox.app.data.local.entity.PreviewStatus
import com.vaultbox.app.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IdeaRepository @Inject constructor(
    private val dao: IdeaDao
) {
    fun observeById(id: Long): Flow<IdeaEntity?> = dao.observeById(id)
    fun observeRecent(limit: Int = 10): Flow<List<IdeaEntity>> = dao.observeRecent(limit)
    fun observeTrash(): Flow<List<IdeaEntity>> = dao.observeTrash()
    fun observeArchived(): Flow<List<IdeaEntity>> = dao.observeArchived()
    fun observeTags(): Flow<List<TagEntity>> = dao.observeTags()
    fun observeRecentTags(): Flow<List<TagEntity>> = dao.observeRecentTags()
    fun observeTagsOfIdea(ideaId: Long): Flow<List<TagEntity>> = dao.observeTagsOfIdea(ideaId)
    fun observeAttachments(ideaId: Long): Flow<List<AttachmentEntity>> = dao.observeAttachments(ideaId)
    fun observeTotalCount(): Flow<Int> = dao.observeTotalCount()
    fun observeProjectCount(projectId: Long): Flow<Int> = dao.observeProjectCount(projectId)

    suspend fun getById(id: Long): IdeaEntity? = dao.getById(id)
    suspend fun findDuplicate(normalizedUrl: String): IdeaEntity? = dao.findByNormalizedUrl(normalizedUrl)

    fun pagingByProject(projectId: Long, folderId: Long?, query: String?): PagingSource<Int, IdeaEntity> =
        dao.pagingByProject(projectId, folderId, query?.let { SearchText.toFtsQuery(it) })

    /**
     * Атомарное сохранение идеи: запись в ideas + FTS + теги.
     * Возвращает id созданной идеи.
     */
    suspend fun saveIdea(
        title: String,
        url: String?,
        sourceType: SourceType,
        note: String,
        projectId: Long,
        folderId: Long? = null,
        tagIds: List<Long> = emptyList(),
        sourceTitle: String? = null,
        sourceAuthor: String? = null,
        priority: Int = 0,
        remindAt: Long? = null,
        thumbnailPath: String? = null,
        attachments: List<AttachmentEntity> = emptyList()
    ): Long {
        val now = System.currentTimeMillis()
        val normalized = url?.takeIf { it.isNotBlank() }?.let { UrlParser.normalize(it) }
        val entity = IdeaEntity(
            title = title.trim().ifEmpty { deriveTitle(note, sourceTitle) },
            url = url,
            normalizedUrl = normalized,
            sourceType = sourceType,
            sourceTitle = sourceTitle,
            sourceAuthor = sourceAuthor,
            note = note,
            projectId = projectId,
            folderId = folderId,
            priority = priority,
            thumbnailPath = thumbnailPath,
            previewStatus = if (thumbnailPath != null || sourceTitle != null) PreviewStatus.OK else PreviewStatus.PENDING,
            createdAt = now,
            updatedAt = now,
            remindAt = remindAt,
            syncUuid = UUID.randomUUID().toString()
        )
        val id = dao.insert(entity)
        attachments.forEach { dao.insertAttachment(it.copy(ideaId = id)) }
        dao.setTagsForIdea(id, tagIds)
        reindex(id)
        return id
    }

    suspend fun update(idea: IdeaEntity) {
        dao.update(idea.copy(updatedAt = System.currentTimeMillis()))
        reindex(idea.id)
    }

    suspend fun updatePreview(id: Long, status: PreviewStatus, title: String?, author: String?, thumb: String?) {
        dao.updatePreview(id, status.name, title, author, thumb, System.currentTimeMillis())
    }

    /** Пересобирает FTS-строку идеи с нормализованным текстом. */
    suspend fun reindex(ideaId: Long) {
        val idea = dao.getById(ideaId) ?: return
        val tags = dao.getTagsOfIdea(ideaId).joinToString(" ") { it.name }
        dao.deleteFts(ideaId)
        dao.upsertFts(
            IdeaFtsEntity(
                rowId = ideaId,
                title = SearchText.normalize(idea.title),
                note = SearchText.normalize(idea.note),
                sourceTitle = SearchText.normalize(idea.sourceTitle),
                sourceAuthor = SearchText.normalize(idea.sourceAuthor),
                tags = SearchText.normalize(tags)
            )
        )
    }

    suspend fun searchIds(rawQuery: String): List<Long> {
        val fts = SearchText.toFtsQuery(rawQuery) ?: return emptyList()
        return dao.searchIds(fts)
    }

    suspend fun resolveTagIds(names: List<String>): List<Long> = names.map { name ->
        val clean = name.trim().lowercase()
        dao.findTag(clean)?.id ?: dao.insertTag(TagEntity(name = clean))
    }

    suspend fun setTags(ideaId: Long, tagIds: List<Long>) {
        dao.setTagsForIdea(ideaId, tagIds)
        reindex(ideaId)
    }

    suspend fun archive(id: Long) = dao.archive(id, System.currentTimeMillis())
    suspend fun unarchive(id: Long) = dao.unarchive(id, System.currentTimeMillis())
    suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned, System.currentTimeMillis())
    suspend fun softDelete(id: Long) = dao.softDelete(id, System.currentTimeMillis())
    suspend fun restore(id: Long) = dao.restore(id, System.currentTimeMillis())
    suspend fun hardDelete(id: Long) { dao.deleteFts(id); dao.hardDelete(id) }
    suspend fun purgeTrash() = dao.purgeTrash(System.currentTimeMillis() - TRASH_TTL_MS)
    suspend fun markOpened(id: Long) = dao.markOpened(id, System.currentTimeMillis())

    suspend fun duplicate(id: Long): Long? {
        val source = dao.getById(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = source.copy(
            id = 0,
            title = source.title + " (копия)",
            createdAt = now,
            updatedAt = now,
            syncUuid = UUID.randomUUID().toString()
        )
        val newId = dao.insert(copy)
        val tags = dao.getTagsOfIdea(id)
        dao.setTagsForIdea(newId, tags.map { it.id })
        reindex(newId)
        return newId
    }

    suspend fun addAttachment(attachment: AttachmentEntity): Long = dao.insertAttachment(attachment)
    suspend fun deleteAttachment(id: Long) = dao.deleteAttachment(id)

    private fun deriveTitle(note: String, sourceTitle: String?): String {
        if (!sourceTitle.isNullOrBlank()) return sourceTitle.take(120)
        val firstLine = note.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        return firstLine.take(80).ifEmpty { "Без названия" }
    }

    companion object {
        const val TRASH_TTL_MS = 30L * 24 * 60 * 60 * 1000
    }
}
