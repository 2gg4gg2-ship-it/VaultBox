package com.vaultbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.vaultbox.app.data.local.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow

data class ProjectCount(val projectId: Long, val total: Int, val newCount: Int)

@Dao
interface ProjectDao {

    @Query("SELECT * FROM projects WHERE isArchived = 0 ORDER BY isPinned DESC, sortOrder ASC, name ASC")
    fun observeActive(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY isPinned DESC, sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY isPinned DESC, sortOrder ASC, name ASC")
    suspend fun observeAllOnce(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeById(id: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getById(id: Long): ProjectEntity?

    @Query("SELECT * FROM projects WHERE name = :name AND isArchived = 0 LIMIT 1")
    suspend fun findActiveByName(name: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE isSystem = 1 LIMIT 1")
    suspend fun getSystemProject(): ProjectEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM projects")
    suspend fun maxSortOrder(): Int

    @Query(
        "SELECT projectId, COUNT(*) AS total, " +
            "SUM(CASE WHEN status = 'NEW' THEN 1 ELSE 0 END) AS newCount " +
            "FROM ideas WHERE deletedAt IS NULL AND isArchived = 0 GROUP BY projectId"
    )
    fun observeCounts(): Flow<List<ProjectCount>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("UPDATE projects SET isPinned = :pinned, updatedAt = :now WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, now: Long)

    @Query("UPDATE projects SET isArchived = :archived, updatedAt = :now WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, now: Long)

    @Query("DELETE FROM projects WHERE id = :id AND isSystem = 0")
    suspend fun delete(id: Long)

    @Query("UPDATE ideas SET projectId = :targetId, folderId = NULL, updatedAt = :now WHERE projectId = :fromId")
    suspend fun moveIdeasTo(fromId: Long, targetId: Long, now: Long)
}
