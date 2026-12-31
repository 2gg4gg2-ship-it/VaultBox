package com.vaultbox.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.vaultbox.data.db.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query(
        "SELECT * FROM projects WHERE isArchived = 0 " +
            "ORDER BY isPinned DESC, sortOrder ASC, name COLLATE NOCASE ASC"
    )
    fun observeActive(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects")
    suspend fun listAll(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getById(id: Long): ProjectEntity?

    @Query("SELECT * FROM projects WHERE uid = :uid LIMIT 1")
    suspend fun findByUid(uid: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): ProjectEntity?

    @Query("UPDATE projects SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    /** Системный проект «Входящие» удалить нельзя. */
    @Query("DELETE FROM projects WHERE id = :id AND isSystem = 0")
    suspend fun deleteUserProject(id: Long): Int

    @Query("DELETE FROM projects WHERE isSystem = 0")
    suspend fun deleteUserProjects(): Int
}
