package com.vaultbox.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.vaultbox.data.db.entity.IdeaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IdeaDao {

    @Query(
        "SELECT * FROM ideas WHERE projectId = :projectId AND deletedAt IS NULL AND isArchived = 0 " +
            "ORDER BY isPinned DESC, updatedAt DESC"
    )
    fun observeByProject(projectId: Long): Flow<List<IdeaEntity>>

    @Query(
        "SELECT * FROM ideas WHERE deletedAt IS NULL AND isArchived = 0 " +
            "ORDER BY isPinned DESC, createdAt DESC LIMIT :limit"
    )
    fun observeRecent(limit: Int): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NULL")
    fun observeAllActive(): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<IdeaEntity>>

    @Query(
        "SELECT COUNT(*) FROM ideas WHERE projectId = :projectId AND deletedAt IS NULL AND isArchived = 0"
    )
    fun observeActiveCount(projectId: Long): Flow<Int>

    @Query("SELECT * FROM ideas")
    suspend fun listAll(): List<IdeaEntity>

    @Query("SELECT * FROM ideas WHERE projectId = :projectId AND deletedAt IS NULL ORDER BY createdAt ASC")
    suspend fun listByProject(projectId: Long): List<IdeaEntity>

    @Query("SELECT id FROM ideas WHERE uid = :uid LIMIT 1")
    suspend fun idByUid(uid: String): Long?

    @Query("SELECT * FROM ideas WHERE id = :id")
    suspend fun getById(id: Long): IdeaEntity?

    @Query("SELECT * FROM ideas WHERE normalizedUrl = :normalizedUrl AND deletedAt IS NULL")
    suspend fun findActiveByNormalizedUrl(normalizedUrl: String): List<IdeaEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(idea: IdeaEntity): Long

    @Update
    suspend fun update(idea: IdeaEntity)

    @Query("UPDATE ideas SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean): Int

    @Query("UPDATE ideas SET thumbnailPath = :path WHERE id = :id AND thumbnailPath IS NULL")
    suspend fun setThumbnailIfMissing(id: Long, path: String): Int

    @Query("UPDATE ideas SET deletedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restore(id: Long, now: Long): Int

    @Query("DELETE FROM ideas WHERE id = :id")
    suspend fun deleteForever(id: Long): Int

    @Query("DELETE FROM ideas")
    suspend fun deleteAll(): Int

    @Query("UPDATE ideas SET deletedAt = :now, updatedAt = :now WHERE id IN (:ids)")
    suspend fun softDelete(ids: List<Long>, now: Long): Int

    @Query("DELETE FROM ideas WHERE deletedAt IS NOT NULL AND deletedAt < :threshold")
    suspend fun purgeDeletedBefore(threshold: Long): Int
}
