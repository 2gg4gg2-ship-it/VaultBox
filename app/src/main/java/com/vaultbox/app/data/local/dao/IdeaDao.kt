package com.vaultbox.app.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.vaultbox.app.data.local.entity.AttachmentEntity
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.IdeaFtsEntity
import com.vaultbox.app.data.local.entity.IdeaTagEntity
import com.vaultbox.app.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IdeaDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(idea: IdeaEntity): Long

    @Update
    suspend fun update(idea: IdeaEntity)

    @Query("SELECT * FROM ideas WHERE id = :id")
    fun observeById(id: Long): Flow<IdeaEntity?>

    @Query("SELECT * FROM ideas WHERE id = :id")
    suspend fun getById(id: Long): IdeaEntity?

    @Query("SELECT * FROM ideas WHERE normalizedUrl = :url AND deletedAt IS NULL LIMIT 1")
    suspend fun findByNormalizedUrl(url: String): IdeaEntity?

    @Query("SELECT * FROM ideas WHERE normalizedUrl = :url AND deletedAt IS NULL LIMIT 1")
    fun observeByNormalizedUrl(url: String): Flow<IdeaEntity?>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NULL AND isArchived = 0 ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 10): Flow<List<IdeaEntity>>

    @Query("SELECT COUNT(*) FROM ideas WHERE deletedAt IS NULL")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM ideas WHERE projectId = :projectId AND deletedAt IS NULL AND isArchived = 0")
    fun observeProjectCount(projectId: Long): Flow<Int>

    @Query(
        """
        SELECT i.* FROM ideas i
        WHERE i.deletedAt IS NULL AND i.isArchived = 0
          AND i.projectId = :projectId
          AND ((:folderId IS NULL AND i.folderId IS NULL) OR i.folderId = :folderId)
          AND (:search IS NULL OR i.id IN (SELECT rowid FROM ideas_fts WHERE ideas_fts MATCH :search))
        ORDER BY i.isPinned DESC, i.createdAt DESC
        """
    )
    fun pagingByProject(projectId: Long, folderId: Long?, search: String?): PagingSource<Int, IdeaEntity>

    @RawQuery(observedEntities = [IdeaEntity::class])
    fun pagingRaw(query: SupportSQLiteQuery): PagingSource<Int, IdeaEntity>

    @Query("UPDATE ideas SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)

    @Query("UPDATE ideas SET deletedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restore(id: Long, now: Long)

    @Query("DELETE FROM ideas WHERE id = :id")
    suspend fun hardDelete(id: Long)

    @Query("DELETE FROM ideas WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeTrash(before: Long)

    @Query("SELECT * FROM ideas WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NULL AND isArchived = 1 ORDER BY updatedAt DESC")
    fun observeArchived(): Flow<List<IdeaEntity>>

    @Query("UPDATE ideas SET isArchived = 1, updatedAt = :now WHERE id = :id")
    suspend fun archive(id: Long, now: Long)

    @Query("UPDATE ideas SET isArchived = 0, updatedAt = :now WHERE id = :id")
    suspend fun unarchive(id: Long, now: Long)

    @Query("UPDATE ideas SET isPinned = :pinned, updatedAt = :now WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, now: Long)

    @Query("UPDATE ideas SET previewStatus = :status, sourceTitle = COALESCE(:title, sourceTitle), sourceAuthor = COALESCE(:author, sourceAuthor), thumbnailPath = COALESCE(:thumb, thumbnailPath), updatedAt = :now WHERE id = :id")
    suspend fun updatePreview(id: Long, status: String, title: String?, author: String?, thumb: String?, now: Long)

    @Query("UPDATE ideas SET openedAt = :now WHERE id = :id")
    suspend fun markOpened(id: Long, now: Long)

    @Query("SELECT * FROM ideas WHERE deletedAt IS NULL AND isArchived = 0 ORDER BY createdAt DESC")
    suspend fun getAllActive(): List<IdeaEntity>

    @Query("SELECT * FROM ideas")
    suspend fun getAll(): List<IdeaEntity>

    @Query("SELECT * FROM ideas WHERE projectId = :projectId AND deletedAt IS NULL AND isArchived = 0 ORDER BY createdAt DESC")
    suspend fun getByProject(projectId: Long): List<IdeaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(ideas: List<IdeaEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findTag(name: String): TagEntity?

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT t.* FROM tags t INNER JOIN idea_tags it ON it.tagId = t.id WHERE it.ideaId = :ideaId ORDER BY t.name ASC")
    fun observeTagsOfIdea(ideaId: Long): Flow<List<TagEntity>>

    @Query("SELECT t.* FROM tags t INNER JOIN idea_tags it ON it.tagId = t.id WHERE it.ideaId = :ideaId")
    suspend fun getTagsOfIdea(ideaId: Long): List<TagEntity>

    @Query(
        """
        SELECT t.* FROM tags t
        INNER JOIN idea_tags it ON it.tagId = t.id
        INNER JOIN ideas i ON i.id = it.ideaId
        WHERE i.deletedAt IS NULL
        GROUP BY t.id ORDER BY COUNT(it.ideaId) DESC LIMIT :limit
        """
    )
    fun observeRecentTags(limit: Int = 12): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun linkTag(link: IdeaTagEntity)

    @Query("DELETE FROM idea_tags WHERE ideaId = :ideaId")
    suspend fun clearTags(ideaId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFts(fts: IdeaFtsEntity)

    @Query("DELETE FROM ideas_fts WHERE rowid = :ideaId")
    suspend fun deleteFts(ideaId: Long)

    @Query("SELECT rowid FROM ideas_fts WHERE ideas_fts MATCH :query LIMIT 200")
    suspend fun searchIds(query: String): List<Long>

    @Query("SELECT * FROM attachments WHERE ideaId = :ideaId ORDER BY createdAt ASC")
    fun observeAttachments(ideaId: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE ideaId = :ideaId ORDER BY createdAt ASC")
    suspend fun getAttachments(ideaId: Long): List<AttachmentEntity>

    @Insert
    suspend fun insertAttachment(attachment: AttachmentEntity): Long

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteAttachment(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<com.vaultbox.app.data.local.entity.IdeaLinkEntity>)

    @Transaction
    suspend fun setTagsForIdea(ideaId: Long, tagIds: List<Long>) {
        clearTags(ideaId)
        tagIds.forEach { linkTag(IdeaTagEntity(ideaId, it)) }
    }
}
