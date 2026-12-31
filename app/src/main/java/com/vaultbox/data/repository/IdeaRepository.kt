package com.vaultbox.data.repository

import androidx.room.withTransaction
import com.vaultbox.data.db.VaultDatabase
import com.vaultbox.data.db.dao.IdeaDao
import com.vaultbox.data.db.dao.IdeaLinkDao
import com.vaultbox.data.db.dao.IdeaSearchRow
import com.vaultbox.data.db.dao.TagDao
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.db.entity.IdeaLinkEntity
import com.vaultbox.data.db.entity.IdeaTagCrossRef
import com.vaultbox.data.db.entity.TagEntity
import com.vaultbox.data.preview.PreviewScheduler
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.domain.model.PreviewStatus
import com.vaultbox.domain.model.SourceType
import com.vaultbox.domain.url.ParsedLink
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

private val VIDEO_TYPES = listOf(SourceType.YOUTUBE, SourceType.TIKTOK, SourceType.INSTAGRAM).map { it.name }

data class NewIdea(
    val title: String,
    val note: String,
    val url: String?,
    val normalizedUrl: String?,
    val sourceType: SourceType,
    val projectId: Long,
)

@Singleton
class IdeaRepository @Inject constructor(
    private val database: VaultDatabase,
    private val ideaDao: IdeaDao,
    private val ideaLinkDao: IdeaLinkDao,
    private val tagDao: TagDao,
    private val previewScheduler: PreviewScheduler,
) {

    fun observeRecent(limit: Int): Flow<List<IdeaEntity>> = ideaDao.observeRecent(limit)

    fun observeByProject(projectId: Long): Flow<List<IdeaEntity>> = ideaDao.observeByProject(projectId)

    /** Все неудалённые идеи без ограничения по количеству. */
    fun observeActive(): Flow<List<IdeaEntity>> = ideaDao.observeAllActive()

    fun observeDeleted(): Flow<List<IdeaEntity>> = ideaDao.observeDeleted()

    fun observeLinks(ideaId: Long): Flow<List<IdeaLinkEntity>> = ideaLinkDao.observeForIdea(ideaId)

    fun observeTags(ideaId: Long): Flow<List<TagEntity>> = tagDao.observeTagsForIdea(ideaId)

    /** Все ссылки на видео из неудалённых идей, новые сверху. */
    fun observeVideoLinks(): Flow<List<IdeaLinkEntity>> = ideaLinkDao.observeByTypes(VIDEO_TYPES)

    suspend fun getById(id: Long): IdeaEntity? = ideaDao.getById(id)

    suspend fun linksFor(ideaId: Long): List<IdeaLinkEntity> = ideaLinkDao.listForIdea(ideaId)

    suspend fun tagsFor(ideaId: Long): List<TagEntity> = tagDao.tagsForIdea(ideaId)

    suspend fun findDuplicates(normalizedUrl: String): List<IdeaEntity> =
        ideaDao.findActiveByNormalizedUrl(normalizedUrl)

    /** Сохранение из «Поделиться»: идея и её первая ссылка в одной транзакции. */
    suspend fun save(newIdea: NewIdea): Long {
        val url = newIdea.url
        val normalized = newIdea.normalizedUrl
        val (ideaId, linkIds) = database.withTransaction {
            val now = System.currentTimeMillis()
            val id = ideaDao.insert(
                IdeaEntity(
                    uid = UUID.randomUUID().toString(),
                    title = newIdea.title,
                    url = url,
                    normalizedUrl = normalized,
                    sourceType = newIdea.sourceType,
                    sourceTitle = null,
                    sourceAuthor = null,
                    note = newIdea.note,
                    projectId = newIdea.projectId,
                    folderId = null,
                    status = IdeaStatus.NEW,
                    priority = 0,
                    isPinned = false,
                    isArchived = false,
                    thumbnailPath = null,
                    previewStatus = PreviewStatus.PENDING,
                    createdAt = now,
                    updatedAt = now,
                    remindAt = null,
                    deletedAt = null,
                ),
            )
            val ids = mutableListOf<Long>()
            if (url != null && normalized != null) {
                ids += ideaLinkDao.insert(
                    IdeaLinkEntity(
                        ideaId = id,
                        url = url,
                        normalizedUrl = normalized,
                        sourceType = newIdea.sourceType,
                        createdAt = now,
                    ),
                )
            }
            Pair(id, ids.toList())
        }
        linkIds.forEach { previewScheduler.schedule(it) }
        return ideaId
    }

    /** Создание идеи вместе со всеми ссылками из формы. */
    suspend fun create(entity: IdeaEntity, links: List<ParsedLink>): Long {
        val (ideaId, linkIds) = database.withTransaction {
            val id = ideaDao.insert(entity)
            val now = System.currentTimeMillis()
            val ids = links.map { link ->
                ideaLinkDao.insert(
                    IdeaLinkEntity(
                        ideaId = id,
                        url = link.originalUrl,
                        normalizedUrl = link.normalizedUrl,
                        sourceType = link.sourceType,
                        createdAt = now,
                    ),
                )
            }
            Pair(id, ids)
        }
        linkIds.forEach { previewScheduler.schedule(it) }
        return ideaId
    }

    suspend fun update(entity: IdeaEntity) {
        database.withTransaction {
            ideaDao.update(entity.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    /** Полностью заменяет теги идеи. Пустые и повторяющиеся имена игнорируются. */
    suspend fun setTags(ideaId: Long, names: List<String>) {
        database.withTransaction {
            tagDao.clearIdeaTags(ideaId)
            val refs = names.mapNotNull { name ->
                val clean = name.trim()
                if (clean.isEmpty()) return@mapNotNull null
                tagDao.insertIgnore(TagEntity(name = clean, colorArgb = null))
                val tag = tagDao.findByName(clean) ?: return@mapNotNull null
                IdeaTagCrossRef(ideaId = ideaId, tagId = tag.id)
            }.distinctBy { it.tagId }
            tagDao.linkIdeaTags(refs)
        }
    }

    suspend fun addLink(ideaId: Long, link: ParsedLink) {
        val linkId = ideaLinkDao.insert(
            IdeaLinkEntity(
                ideaId = ideaId,
                url = link.originalUrl,
                normalizedUrl = link.normalizedUrl,
                sourceType = link.sourceType,
                createdAt = System.currentTimeMillis(),
            ),
        )
        previewScheduler.schedule(linkId)
    }

    suspend fun setWatched(linkId: Long, watched: Boolean) {
        ideaLinkDao.setWatched(linkId, watched)
    }

    /** Сбрасывает обложку ролика и ищет её заново. */
    suspend fun refreshCover(linkId: Long) {
        ideaLinkDao.clearThumbnail(linkId)
        previewScheduler.reschedule(linkId)
    }

    suspend fun setIdeaPinned(id: Long, pinned: Boolean) {
        ideaDao.setPinned(id, pinned)
    }

    /** Текст для поиска по ссылкам и тегам: ideaId -> строка. */
    fun observeSearchExtras(): Flow<Map<Long, String>> =
        combine(ideaLinkDao.observeLinkText(), tagDao.observeTagText()) { links, tags ->
            (links + tags)
                .groupBy { it.ideaId }
                .mapValues { (_, rows) -> rows.mapNotNull { it.text }.joinToString(" ") }
        }

    suspend fun deleteLink(linkId: Long) {
        ideaLinkDao.delete(linkId)
    }

    /** Догружает обложки для ссылок, которые были сохранены до появления превью. */
    suspend fun schedulePendingPreviews() {
        ideaLinkDao.idsWithoutThumbnail().forEach { previewScheduler.schedule(it) }
    }

    /** Мягкое удаление: идея уходит в корзину и хранится там до очистки. */
    suspend fun delete(id: Long) {
        database.withTransaction {
            ideaDao.softDelete(listOf(id), System.currentTimeMillis())
        }
    }

    suspend fun restore(id: Long) {
        ideaDao.restore(id, System.currentTimeMillis())
    }

    suspend fun deleteForever(id: Long) {
        ideaDao.deleteForever(id)
    }
}
