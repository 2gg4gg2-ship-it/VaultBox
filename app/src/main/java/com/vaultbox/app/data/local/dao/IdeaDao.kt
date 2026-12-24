package com.vaultbox.app.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.vaultbox.app.data.local.entity.IdeaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IdeaDao {

    @Insert
    suspend fun insert(idea: IdeaEntity): Long

    @Update
    suspend fun update(idea: IdeaEntity)

    @Query("SELECT * FROM ideas WHERE id = :id")
    fun observeById(id: Long): Flow<IdeaEntity?>

    @Query("SELECT * FROM ideas WHERE id = :id")
    suspend fun getById(id: Long): IdeaEntity?

    @Query("SELECT * FROM ideas WHERE normalizedUrl = :url AND deletedAt IS NULL LIMIT 5")
    suspend fun findByNormalizedUrl(url: String): List<IdeaEntity>

    @Query(
        "SELECT * FROM ideas WHERE projectId = :projectId AND deletedAt IS NULL AND isArchived = 0 " +
            "AND ((:folderId IS NULL AND folderId IS NULL) OR folderId = :folderId) " +
            "ORDER BY isPinned DESC, createdAt DESC"
    )
    fun pagingByFolder(projectId: Long, folderId: Long?): PagingSource<Int, IdeaEntity>

    @Query(
        "SELECT * FROM ideas WHERE projectId = :projectId AND deletedAt IS NULL AND isArchived = 0 " +
            "ORDER BY isPinned DESC, createdAt DESC"
    )
    fun pagingByProject(projectId: Long): PagingSource<Int, IdeaEntity>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NULL AND isArchived = 0 ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE isArchived = 1 AND deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeArchive(): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE isPinned = 1 AND deletedAt IS NULL AND isArchived = 0 ORDER BY updatedAt DESC")
    fun observePinned(): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE id IN (:ids) AND deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeByIds(ids: List<Long>): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE id IN (:ids) AND deletedAt IS NULL ORDER BY createdAt DESC")
    suspend fun getByIds(ids: List<Long>): List<IdeaEntity>

    @Query("UPDATE ideas SET isArchived = :archived, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setArchived(ids: List<Long>, archived: Boolean, now: Long)

    @Query("UPDATE ideas SET deletedAt = :now, updatedAt = :now WHERE id IN (:ids)")
    suspend fun softDelete(ids: List<Long>, now: Long)

    @Query("UPDATE ideas SET deletedAt = NULL, updatedAt = :now WHERE id IN (:ids)")
    suspend fun restore(ids: List<Long>, now: Long)

    @Query("DELETE FROM ideas WHERE id IN (:ids)")
    suspend fun deleteForever(ids: List<Long>)

    @Query("DELETE FROM ideas WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeTrashOlderThan(before: Long)

    @Query("DELETE FROM ideas WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("UPDATE ideas SET projectId = :projectId, folderId = :folderId, updatedAt = :now WHERE id IN (:ids)")
    suspend fun move(ids: List<Long>, projectId: Long, folderId: Long?, now: Long)

    @Query("UPDATE ideas SET status = :status, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setStatus(ids: List<Long>, status: String, now: Long)

    @Query("UPDATE ideas SET previewStatus = :status, updatedAt = :now WHERE id = :id")
    suspend fun setPreviewStatus(id: Long, status: String, now: Long)

    @Query(
        "UPDATE ideas SET thumbnailPath = :thumb, previewStatus = 'OK', sourceTitle = COALESCE(:title, sourceTitle), " +
            "sourceAuthor = COALESCE(:author, sourceAuthor), " +
            "title = CASE WHEN title = '' THEN COALESCE(:title, '') ELSE title END, updatedAt = :now WHERE id = :id"
    )
    suspend fun applyPreview(id: Long, thumb: String?, title: String?, author: String?, now: Long)

    @Query("SELECT * FROM ideas WHERE previewStatus = 'PENDING' AND deletedAt IS NULL AND url IS NOT NULL")
    suspend fun pendingPreview(): List<IdeaEntity>

    @Query("SELECT COUNT(*) FROM ideas WHERE deletedAt IS NULL")
    suspend fun countActive(): Int

    @Query("SELECT id FROM ideas WHERE projectId = :projectId")
    suspend fun ideasOfProject(projectId: Long): List<Long>

    @Query("SELECT id FROM ideas WHERE deletedAt IS NOT NULL")
    suspend fun observeTrashSnapshot(): List<Long>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NULL ORDER BY createdAt DESC")
    suspend fun allActive(): List<IdeaEntity>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NULL AND projectId = :projectId ORDER BY createdAt DESC")
    suspend fun activeOfProject(projectId: Long): List<IdeaEntity>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NULL AND normalizedUrl = :url LIMIT 1")
    suspend fun findByUrlOnce(url: String): IdeaEntity?

    @Insert
    suspend fun insertAttachment(attachment: com.vaultbox.app.data.local.entity.AttachmentEntity): Long

    @Query("SELECT * FROM attachments WHERE ideaId = :ideaId ORDER BY createdAt ASC")
    fun observeAttachments(ideaId: Long): Flow<List<com.vaultbox.app.data.local.entity.AttachmentEntity>>

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteAttachment(id: Long)
    @Query("UPDATE ideas SET thumbnailPath = :thumb, updatedAt = :now WHERE id = :id")
    suspend fun setThumbnail(id: Long, thumb: String?, now: Long)

    @Query(
        "UPDATE ideas SET thumbnailPath = :thumb, updatedAt = :now " +
            "WHERE id = :id AND (thumbnailPath IS NULL OR thumbnailPath = '')"
    )
    suspend fun setThumbnailIfMissing(id: Long, thumb: String, now: Long)

    @Query("UPDATE ideas SET url = :url, normalizedUrl = :normalizedUrl, sourceType = :sourceType, updatedAt = :now WHERE id = :id")
    suspend fun setPrimaryLink(id: Long, url: String?, normalizedUrl: String?, sourceType: String, now: Long)

    @Query(
        "UPDATE ideas SET sourceTitle = COALESCE(:title, sourceTitle), sourceAuthor = COALESCE(:author, sourceAuthor), " +
            "title = CASE WHEN title = '' THEN COALESCE(:title, '') ELSE title END, previewStatus = 'OK', " +
            "updatedAt = :now WHERE id = :id"
    )
    suspend fun applyLinkMeta(id: Long, title: String?, author: String?, now: Long)

    @Query(
        "SELECT * FROM ideas WHERE deletedAt IS NULL AND isArchived = 0 AND projectId = :projectId " +
            "ORDER BY updatedAt DESC LIMIT :limit"
    )
    suspend fun recentInProject(projectId: Long, limit: Int): List<IdeaEntity>
}
