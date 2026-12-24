package com.vaultbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.vaultbox.app.data.local.entity.IdeaItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {

    @Insert
    suspend fun insert(item: IdeaItemEntity): Long

    @Update
    suspend fun update(item: IdeaItemEntity)

    @Query("SELECT * FROM idea_items WHERE id = :id")
    suspend fun getById(id: Long): IdeaItemEntity?

    @Query("SELECT * FROM idea_items WHERE ideaId = :ideaId ORDER BY position ASC, createdAt ASC, id ASC")
    fun observeByIdea(ideaId: Long): Flow<List<IdeaItemEntity>>

    @Query("SELECT * FROM idea_items WHERE ideaId = :ideaId ORDER BY position ASC, createdAt ASC, id ASC")
    suspend fun byIdea(ideaId: Long): List<IdeaItemEntity>

    @Query("SELECT * FROM idea_items WHERE ideaId = :ideaId AND normalizedUrl = :normalizedUrl LIMIT 1")
    suspend fun findLink(ideaId: Long, normalizedUrl: String): IdeaItemEntity?

    @Query("SELECT DISTINCT ideaId FROM idea_items WHERE normalizedUrl = :normalizedUrl")
    suspend fun ideaIdsByLink(normalizedUrl: String): List<Long>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM idea_items WHERE ideaId = :ideaId")
    suspend fun nextPosition(ideaId: Long): Int

    @Query("DELETE FROM idea_items WHERE id = :id")
    suspend fun delete(id: Long)
}
