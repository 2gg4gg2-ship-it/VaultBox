package com.vaultbox.app.data.repository

import androidx.room.withTransaction
import androidx.paging.PagingSource
import com.vaultbox.app.core.text.SearchText
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.VaultBoxDatabase
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.SearchDao
import com.vaultbox.app.data.local.dao.TagDao
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.IdeaFtsEntity
import com.vaultbox.app.data.local.entity.IdeaTagEntity
import com.vaultbox.app.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IdeaRepository @Inject constructor(
    private val ideaDao: IdeaDao,
    private val tagDao: TagDao,
    private val searchDao: SearchDao,
    private val db: VaultBoxDatabase
) {

    fun observeById(id: Long): Flow<IdeaEntity?> = ideaDao.observeById(id)
    suspend fun getById(id: Long): IdeaEntity? = ideaDao.getById(id)
    fun observeRecent(limit: Int = 20): Flow<List<IdeaEntity>> = ideaDao.observeRecent(limit)
    fun observePinned(): Flow<List<IdeaEntity>> = ideaDao.observePinned()
    fun observeArchive(): Flow<List<IdeaEntity>> = ideaDao.observeArchive()
    fun observeTrash(): Flow<List<IdeaEntity>> = ideaDao.observeTrash()
    fun observeTagsForIdea(id: Long): Flow<List<TagEntity>> = tagDao.observeTagsForIdea(id)
    fun observePopularTags(): Flow<List<TagEntity>> = tagDao.observePopular()

    fun pagingByFolder(projectId: Long, folderId: Long?): PagingSource<Int, IdeaEntity> =
        ideaDao.pagingByFolder(projectId, folderId)

    suspend fun findByUrl(normalizedUrl: String): List<IdeaEntity> = ideaDao.findByNormalizedUrl(normalizedUrl)

    /** Атомарное сохранение идеи + обновление FTS-индекса. */
    suspend fun saveIdea(idea: IdeaEntity, tagNames: List<String> = emptyList()): Long =
        db.withTransaction {
            val now = System.currentTimeMillis()
            val normalized = idea.url?.let { UrlParser.normalize(it) }
            val toInsert = idea.copy(
                normalizedUrl = normalized,
                createdAt = if (idea.createdAt == 0L) now else idea.createdAt,
                updatedAt = now,
                title = idea.title.trim().ifEmpty { fallbackTitle(idea) }
            )
            val id = ideaDao.insert(toInsert)
            setTagsInternal(id, tagNames)
            reindex(id)
            id
        }

    suspend fun updateIdea(idea: IdeaEntity) {
        db.withTransaction {
            ideaDao.update(idea.copy(updatedAt = System.currentTimeMillis()))
            reindex(idea.id)
        }
    }

    suspend fun setTags(ideaId: Long, tagNames: List<String>) {
        db.withTransaction {
            setTagsInternal(ideaId, tagNames)
            reindex(ideaId)
        }
    }

    private suspend fun setTagsInternal(ideaId: Long, tagNames: List<String>) {
        tagDao.clearIdeaTags(ideaId)
        tagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { SearchText.normalize(it) }
            .forEach { name ->
                val lower = SearchText.normalize(name)
                val existing = tagDao.findByName(lower)
                val tagId = existing?.id ?: tagDao.insertIgnore(TagEntity(name = name, nameLower = lower))
                val resolved = if (tagId == -1L) tagDao.findByName(lower)?.id else tagId
                if (resolved != null) tagDao.insertIdeaTag(IdeaTagEntity(ideaId = ideaId, tagId = resolved))
            }
    }

    suspend fun reindex(ideaId: Long) {
        val idea = ideaDao.getById(ideaId)
        if (idea == null) {
            searchDao.delete(ideaId)
            return
        }
        val tags = tagDao.tagsText(ideaId).orEmpty()
        searchDao.delete(ideaId)
        searchDao.insert(
            IdeaFtsEntity(
                rowId = ideaId,
                title = SearchText.normalize(idea.title),
                note = SearchText.normalize(idea.note),
                sourceTitle = SearchText.normalize(idea.sourceTitle.orEmpty()),
                sourceAuthor = SearchText.normalize(idea.sourceAuthor.orEmpty()),
                tags = SearchText.normalize(tags)
            )
        )
    }

    suspend fun reindexAll() {
        searchDao.clear()
        searchDao.ideaIds().forEach { reindex(it) }
    }

    private fun fallbackTitle(idea: IdeaEntity): String = when {
        !idea.sourceTitle.isNullOrBlank() -> idea.sourceTitle
        idea.note.isNotBlank() -> SearchText.titleFromText(idea.note)
        !idea.url.isNullOrBlank() -> UrlParser.hostOf(idea.url).ifEmpty { idea.url }
        else -> ""
    }

    suspend fun archive(ids: List<Long>, archived: Boolean) =
        ideaDao.setArchived(ids, archived, System.currentTimeMillis())

    suspend fun delete(ids: List<Long>) = ideaDao.softDelete(ids, System.currentTimeMillis())
    suspend fun restore(ids: List<Long>) = ideaDao.restore(ids, System.currentTimeMillis())
    suspend fun deleteForever(ids: List<Long>) {
        db.withTransaction {
            ids.forEach { searchDao.delete(it) }
            ideaDao.deleteForever(ids)
        }
    }

    suspend fun emptyTrash() {
        val ids = ideaDao.observeTrashSnapshot()
        db.withTransaction {
            ids.forEach { searchDao.delete(it) }
            ideaDao.emptyTrash()
        }
    }

    suspend fun purgeOldTrash(days: Int = 30) =
        ideaDao.purgeTrashOlderThan(System.currentTimeMillis() - days * 24L * 60 * 60 * 1000)

    suspend fun move(ids: List<Long>, projectId: Long, folderId: Long?) =
        ideaDao.move(ids, projectId, folderId, System.currentTimeMillis())

    fun observeAttachments(ideaId: Long) = ideaDao.observeAttachments(ideaId)

    suspend fun searchByFts(ftsQuery: String): List<Long> = searchDao.searchIds(ftsQuery)

    suspend fun getByIds(ids: List<Long>): List<IdeaEntity> =
        if (ids.isEmpty()) emptyList() else ideaDao.getByIds(ids)

    suspend fun addAttachment(ideaId: Long, type: String, path: String, mime: String, sizeBytes: Long) {
        ideaDao.insertAttachment(
            com.vaultbox.app.data.local.entity.AttachmentEntity(
                ideaId = ideaId, type = type, path = path, mime = mime, sizeBytes = sizeBytes
            )
        )
    }

    suspend fun markPreviewFailed(ideaId: Long) =
        ideaDao.setPreviewStatus(ideaId, "FAILED", System.currentTimeMillis())

    suspend fun applyPreview(ideaId: Long, thumbPath: String?, title: String?, author: String?) =
        ideaDao.applyPreview(ideaId, thumbPath, title, author, System.currentTimeMillis())

    suspend fun setFallbackTitle(ideaId: Long, url: String) {
        val idea = ideaDao.getById(ideaId) ?: return
        if (idea.title.isNotBlank()) return
        val host = UrlParser.hostOf(url)
        ideaDao.update(idea.copy(title = host.ifEmpty { url }, updatedAt = System.currentTimeMillis()))
    }

    suspend fun setStatus(ids: List<Long>, status: String) =
        ideaDao.setStatus(ids, status, System.currentTimeMillis())

    suspend fun duplicate(idea: IdeaEntity): Long = saveIdea(
        idea.copy(
            id = 0,
            title = idea.title,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            deletedAt = null,
            isArchived = false,
            isPinned = false
        ),
        tagDao.getTagsForIdea(idea.id).map { it.name }
    )
}
