package com.vaultbox.data.repository

import androidx.room.withTransaction
import com.vaultbox.data.db.VaultDatabase
import com.vaultbox.data.db.dao.IdeaDao
import com.vaultbox.data.db.dao.IdeaLinkDao
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.db.entity.IdeaLinkEntity
import com.vaultbox.data.preview.PreviewScheduler
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.domain.model.PreviewStatus
import com.vaultbox.domain.model.SourceType
import com.vaultbox.domain.url.ParsedLink
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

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
    private val previewScheduler: PreviewScheduler,
) {

    fun observeRecent(limit: Int): Flow<List<IdeaEntity>> = ideaDao.observeRecent(limit)

    fun observeByProject(projectId: Long): Flow<List<IdeaEntity>> = ideaDao.observeByProject(projectId)

    fun observeLinks(ideaId: Long): Flow<List<IdeaLinkEntity>> = ideaLinkDao.observeForIdea(ideaId)

    suspend fun getById(id: Long): IdeaEntity? = ideaDao.getById(id)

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

    suspend fun deleteLink(linkId: Long) {
        ideaLinkDao.delete(linkId)
    }

    /** Догружает обложки для ссылок, которые были сохранены до появления превью. */
    suspend fun schedulePendingPreviews() {
        ideaLinkDao.idsWithoutThumbnail().forEach { previewScheduler.schedule(it) }
    }

    suspend fun linksFor(ideaId: Long): List<IdeaLinkEntity> = ideaLinkDao.listForIdea(ideaId)

    suspend fun delete(id: Long) {
        database.withTransaction {
            ideaDao.softDelete(listOf(id), System.currentTimeMillis())
        }
    }
}
