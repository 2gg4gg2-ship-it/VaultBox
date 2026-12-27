package com.vaultbox.data.repository

import androidx.room.withTransaction
import com.vaultbox.data.db.VaultDatabase
import com.vaultbox.data.db.dao.IdeaDao
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.domain.model.PreviewStatus
import com.vaultbox.domain.model.SourceType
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
) {

    fun observeRecent(limit: Int): Flow<List<IdeaEntity>> = ideaDao.observeRecent(limit)

    fun observeByProject(projectId: Long): Flow<List<IdeaEntity>> = ideaDao.observeByProject(projectId)

    suspend fun getById(id: Long): IdeaEntity? = ideaDao.getById(id)

    suspend fun findDuplicates(normalizedUrl: String): List<IdeaEntity> =
        ideaDao.findActiveByNormalizedUrl(normalizedUrl)

    suspend fun save(newIdea: NewIdea): Long = create(
        IdeaEntity(
            uid = UUID.randomUUID().toString(),
            title = newIdea.title,
            url = newIdea.url,
            normalizedUrl = newIdea.normalizedUrl,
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
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            remindAt = null,
            deletedAt = null,
        ),
    )

    suspend fun create(entity: IdeaEntity): Long = database.withTransaction {
        ideaDao.insert(entity)
    }

    suspend fun update(entity: IdeaEntity) {
        database.withTransaction {
            ideaDao.update(entity.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun delete(id: Long) {
        database.withTransaction {
            ideaDao.softDelete(listOf(id), System.currentTimeMillis())
        }
    }
}
