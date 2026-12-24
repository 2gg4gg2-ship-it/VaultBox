package com.vaultbox.app.data.repository

import androidx.room.withTransaction
import com.vaultbox.app.core.text.SearchText
import com.vaultbox.app.data.local.VaultBoxDatabase
import com.vaultbox.app.data.local.dao.FolderDao
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.ProjectDao
import com.vaultbox.app.data.local.entity.FolderEntity
import com.vaultbox.app.data.local.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectRepository @Inject constructor(
    private val projectDao: ProjectDao,
    private val folderDao: FolderDao,
    private val ideaDao: IdeaDao,
    private val db: VaultBoxDatabase
) {

    fun observeActive(): Flow<List<ProjectEntity>> = projectDao.observeActive()
    fun observeAll(): Flow<List<ProjectEntity>> = projectDao.observeAll()
    fun observeById(id: Long): Flow<ProjectEntity?> = projectDao.observeById(id)
    fun observeCounts() = projectDao.observeCounts()

    suspend fun ensureInbox(name: String) {
        if (projectDao.getSystemProject() == null) {
            projectDao.insert(
                ProjectEntity(
                    id = VaultBoxDatabase.INBOX_ID,
                    name = name,
                    colorArgb = 0xFF7C8798,
                    iconKey = "inbox",
                    sortOrder = 0,
                    isPinned = true,
                    isSystem = true
                )
            )
        }
    }

    suspend fun create(name: String, colorArgb: Long, iconKey: String): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "empty name" }
        if (projectDao.findActiveByName(trimmed) != null) throw IllegalArgumentException("duplicate")
        val order = projectDao.maxSortOrder() + 1
        return projectDao.insert(
            ProjectEntity(name = trimmed, colorArgb = colorArgb, iconKey = iconKey, sortOrder = order)
        )
    }

    suspend fun update(project: ProjectEntity) {
        if (project.isSystem) {
            projectDao.update(project.copy(name = project.name, isArchived = false))
        } else {
            projectDao.update(project.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun rename(id: Long, name: String): Boolean {
        val current = projectDao.getById(id) ?: return false
        if (current.isSystem) return false
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val same = projectDao.findActiveByName(trimmed)
        if (same != null && same.id != id) return false
        projectDao.update(current.copy(name = trimmed, updatedAt = System.currentTimeMillis()))
        return true
    }

    suspend fun setPinned(id: Long, pinned: Boolean) = projectDao.setPinned(id, pinned, System.currentTimeMillis())
    suspend fun setArchived(id: Long, archived: Boolean) = projectDao.setArchived(id, archived, System.currentTimeMillis())

    suspend fun deleteProject(id: Long, moveIdeasToInbox: Boolean) {
        val project = projectDao.getById(id) ?: return
        if (project.isSystem) return
        db.withTransaction {
            val now = System.currentTimeMillis()
            if (moveIdeasToInbox) {
                projectDao.moveIdeasTo(id, VaultBoxDatabase.INBOX_ID, now)
            } else {
                val ids = ideaDao.ideasOfProject(id)
                if (ids.isNotEmpty()) ideaDao.softDelete(ids, now)
            }
            projectDao.delete(id)
        }
    }

    fun observeFolders(projectId: Long): Flow<List<FolderEntity>> = folderDao.observeByProject(projectId)
    suspend fun getFolder(id: Long): FolderEntity? = folderDao.getById(id)

    suspend fun createFolder(projectId: Long, parentFolderId: Long?, name: String): Long {
        val order = folderDao.maxSortOrder(projectId) + 1
        return folderDao.insert(
            FolderEntity(projectId = projectId, parentFolderId = parentFolderId, name = name.trim(), sortOrder = order)
        )
    }

    suspend fun folderDepth(folder: FolderEntity?): Int {
        var depth = 0
        var current = folder
        while (current?.parentFolderId != null && depth < 5) {
            current = folderDao.getById(current.parentFolderId)
            depth++
        }
        return depth
    }
}
