package com.vaultbox.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vaultbox.data.db.entity.IdeaLinkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IdeaLinkDao {

    @Query("SELECT * FROM idea_links WHERE ideaId = :ideaId ORDER BY createdAt ASC")
    fun observeForIdea(ideaId: Long): Flow<List<IdeaLinkEntity>>

    @Query(
        "SELECT l.* FROM idea_links l INNER JOIN ideas i ON i.id = l.ideaId " +
            "WHERE i.deletedAt IS NULL AND l.sourceType IN (:types) ORDER BY l.createdAt DESC"
    )
    fun observeByTypes(types: List<String>): Flow<List<IdeaLinkEntity>>

    @Query("SELECT * FROM idea_links WHERE ideaId = :ideaId ORDER BY createdAt ASC")
    suspend fun listForIdea(ideaId: Long): List<IdeaLinkEntity>

    @Query("SELECT ideaId AS ideaId, url AS text FROM idea_links")
    fun observeLinkText(): Flow<List<IdeaSearchRow>>

    @Query("SELECT * FROM idea_links")
    suspend fun listAll(): List<IdeaLinkEntity>

    @Query("SELECT * FROM idea_links WHERE id = :id")
    suspend fun getById(id: Long): IdeaLinkEntity?

    @Query("SELECT id FROM idea_links WHERE thumbnailPath IS NULL")
    suspend fun idsWithoutThumbnail(): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(link: IdeaLinkEntity): Long

    @Query("UPDATE idea_links SET thumbnailPath = :path WHERE id = :id")
    suspend fun setThumbnail(id: Long, path: String): Int

    @Query("UPDATE idea_links SET thumbnailPath = NULL WHERE id = :id")
    suspend fun clearThumbnail(id: Long): Int

    @Query("UPDATE idea_links SET watched = :watched WHERE id = :id")
    suspend fun setWatched(id: Long, watched: Boolean): Int

    @Query("DELETE FROM idea_links WHERE id = :id")
    suspend fun delete(id: Long): Int
}

/** Строка для поиска: идея и текст (ссылка или тег). */
data class IdeaSearchRow(val ideaId: Long, val text: String?)
