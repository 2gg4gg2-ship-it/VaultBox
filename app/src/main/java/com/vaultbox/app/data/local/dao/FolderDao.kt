package com.vaultbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.vaultbox.app.data.local.entity.FolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {

    @Query("SELECT * FROM folders WHERE projectId = :projectId ORDER BY sortOrder ASC, name ASC")
    fun observeByProject(projectId: Long): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE parentFolderId = :parentId ORDER BY sortOrder ASC, name ASC")
    suspend fun childrenOf(parentId: Long): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getById(id: Long): FolderEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM folders WHERE projectId = :projectId")
    suspend fun maxSortOrder(projectId: Long): Int

    @Query("SELECT * FROM folders")
    suspend fun all(): List<FolderEntity>

    @Insert
    suspend fun insert(folder: FolderEntity): Long

    @Update
    suspend fun update(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun delete(id: Long)
}
