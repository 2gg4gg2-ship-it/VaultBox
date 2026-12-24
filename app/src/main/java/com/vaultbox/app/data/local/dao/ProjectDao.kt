package com.vaultbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.vaultbox.app.data.local.entity.FolderEntity
import com.vaultbox.app.data.local.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow

data class ProjectStats(
    val id: Long,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val isSystem: Boolean,
    val sortOrder: Int,
    val totalCount: Int,
    val newCount: Int
)

@Dao
interface ProjectDao {

    @Query(
        """
        SELECT p.id, p.name, p.colorArgb, p.iconKey, p.isPinned, p.isArchived, p.isSystem, p.sortOrder,
               (SELECT COUNT(*) FROM ideas i WHERE i.projectId = p.id AND i.deletedAt IS NULL AND i.isArchived = 0) AS totalCount,
               (SELECT COUNT(*) FROM ideas i WHERE i.projectId = p.id AND i.deletedAt IS NULL AND i.isArchived = 0 AND i.status = 'NEW') AS newCount
        FROM projects p
        WHERE p.isArchived = 0
        ORDER BY p.isPinned DESC, p.sortOrder ASC, p.name ASC
        """
    )
    fun observeProjectStats(): Flow<List<ProjectStats>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeById(id: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getById(id: Long): ProjectEntity?

    @Query("SELECT * FROM projects WHERE isArchived = 0 ORDER BY isPinned DESC, sortOrder ASC, name ASC")
    fun observeActive(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE isSystem = 1 LIMIT 1")
    suspend fun getSystemProject(): ProjectEntity?

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(project: ProjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("UPDATE projects SET isArchived = 1, updatedAt = :now WHERE id = :id AND isSystem = 0")
    suspend fun archive(id: Long, now: Long)

    @Query("UPDATE projects SET isPinned = :pinned, updatedAt = :now WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, now: Long)

    @Query("UPDATE projects SET sortOrder = :order, updatedAt = :now WHERE id = :id")
    suspend fun setSortOrder(id: Long, order: Int, now: Long)

    @Query("DELETE FROM projects WHERE id = :id AND isSystem = 0")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM folders WHERE projectId = :projectId ORDER BY sortOrder ASC, name ASC")
    fun observeFolders(projectId: Long): Flow<List<FolderEntity>>

    @Query("SELECT * FROM projects WHERE isArchived = 0 ORDER BY isPinned DESC, sortOrder ASC, name ASC")
    suspend fun getActiveProjects(): List<ProjectEntity>

    @Query("SELECT * FROM folders WHERE projectId = :projectId ORDER BY sortOrder ASC, name ASC")
    suspend fun getFolders(projectId: Long): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getFolder(id: Long): FolderEntity?

    @Insert
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: Long)

    @Query("UPDATE ideas SET projectId = :targetProjectId, folderId = NULL, updatedAt = :now WHERE projectId = :sourceProjectId")
    suspend fun moveIdeasToProject(sourceProjectId: Long, targetProjectId: Long, now: Long)

    @Query("UPDATE ideas SET deletedAt = :now, updatedAt = :now WHERE projectId = :projectId")
    suspend fun trashIdeasOfProject(projectId: Long, now: Long)
}
