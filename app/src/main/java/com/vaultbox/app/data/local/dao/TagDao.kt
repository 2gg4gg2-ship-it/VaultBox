package com.vaultbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vaultbox.app.data.local.entity.IdeaTagEntity
import com.vaultbox.app.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags WHERE nameLower = :nameLower LIMIT 1")
    suspend fun findByName(nameLower: String): TagEntity?

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags")
    suspend fun all(): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIdeaTag(cross: IdeaTagEntity)

    @Query("DELETE FROM idea_tags WHERE ideaId = :ideaId")
    suspend fun clearIdeaTags(ideaId: Long)

    @Query(
        "SELECT t.* FROM tags t INNER JOIN idea_tags it ON t.id = it.tagId " +
            "WHERE it.ideaId = :ideaId ORDER BY t.name ASC"
    )
    fun observeTagsForIdea(ideaId: Long): Flow<List<TagEntity>>

    @Query(
        "SELECT t.* FROM tags t INNER JOIN idea_tags it ON t.id = it.tagId " +
            "WHERE it.ideaId = :ideaId ORDER BY t.name ASC"
    )
    suspend fun getTagsForIdea(ideaId: Long): List<TagEntity>

    @Query(
        "SELECT t.* FROM tags t INNER JOIN idea_tags it ON t.id = it.tagId " +
            "INNER JOIN ideas i ON i.id = it.ideaId " +
            "WHERE i.deletedAt IS NULL GROUP BY t.id ORDER BY COUNT(*) DESC LIMIT :limit"
    )
    fun observePopular(limit: Int = 12): Flow<List<TagEntity>>

    @Query(
        "SELECT GROUP_CONCAT(name, ' ') FROM (SELECT t.name AS name FROM tags t " +
            "INNER JOIN idea_tags it ON t.id = it.tagId WHERE it.ideaId = :ideaId)"
    )
    suspend fun tagsText(ideaId: Long): String?
}
