package com.vaultbox.app.data.repository

import com.vaultbox.app.data.local.dao.ProjectDao
import com.vaultbox.app.data.local.dao.ProjectStats
import com.vaultbox.app.data.local.entity.FolderEntity
import com.vaultbox.app.data.local.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectRepository @Inject constructor(
    private val dao: ProjectDao
) {
    fun observeProjectStats(): Flow<List<ProjectStats>> = dao.observeProjectStats()
    fun observeActive(): Flow<List<ProjectEntity>> = dao.observeActive()
    fun observeById(id: Long): Flow<ProjectEntity?> = dao.observeById(id)
    fun observeFolders(projectId: Long): Flow<List<FolderEntity>> = dao.observeFolders(projectId)

    suspend fun getById(id: Long): ProjectEntity? = dao.getById(id)
    suspend fun getActiveProjectsOnce(): List<ProjectEntity> = dao.getActiveProjects()
    suspend fun getSystemProject(): ProjectEntity? = dao.getSystemProject()
    suspend fun findByName(name: String): ProjectEntity? = dao.findByName(name.trim())

    suspend fun create(name: String, colorArgb: Long, iconKey: String): Result<Long> = runCatching {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "empty_name" }
        if (dao.findByName(clean) != null) error("name_taken")
        val now = System.currentTimeMillis()
        dao.insert(
            ProjectEntity(
                name = clean,
                colorArgb = colorArgb,
                iconKey = iconKey,
                sortOrder = (dao.count() * 10),
                createdAt = now,
                updatedAt = now,
                syncUuid = UUID.randomUUID().toString()
            )
        )
    }

    suspend fun update(project: ProjectEntity, newName: String, colorArgb: Long, iconKey: String): Result<Unit> =
        runCatching {
            val clean = newName.trim()
            require(clean.isNotEmpty()) { "empty_name" }
            val existing = dao.findByName(clean)
            if (existing != null && existing.id != project.id) error("name_taken")
            if (project.isSystem && clean != project.name) error("system_project")
            dao.update(project.copy(name = clean, colorArgb = colorArgb, iconKey = iconKey, updatedAt = System.currentTimeMillis()))
        }

    suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned, System.currentTimeMillis())
    suspend fun setSortOrder(id: Long, order: Int) = dao.setSortOrder(id, order, System.currentTimeMillis())
    suspend fun archive(id: Long) = dao.archive(id, System.currentTimeMillis())

    suspend fun delete(id: Long, moveIdeasToInbox: Boolean) {
        val inboxId = dao.getSystemProject()?.id ?: 1L
        val now = System.currentTimeMillis()
        if (moveIdeasToInbox) dao.moveIdeasToProject(id, inboxId, now) else dao.trashIdeasOfProject(id, now)
        dao.delete(id)
    }

    suspend fun addFolder(projectId: Long, parentFolderId: Long?, name: String): Long =
        dao.insertFolder(FolderEntity(projectId = projectId, parentFolderId = parentFolderId, name = name.trim()))

    suspend fun deleteFolder(id: Long) = dao.deleteFolder(id)
    suspend fun getFolder(id: Long): FolderEntity? = dao.getFolder(id)
}
