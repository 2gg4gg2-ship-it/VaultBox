package com.vaultbox.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vaultbox.data.db.dao.IdeaSearchRow
import com.vaultbox.data.db.entity.IdeaTagCrossRef
import com.vaultbox.data.db.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT it.ideaId AS ideaId, t.name AS text FROM idea_tags it INNER JOIN tags t ON t.id = it.tagId")
    fun observeTagText(): Flow<List<IdeaSearchRow>>

    @Query("SELECT * FROM tags")
    suspend fun listAllTags(): List<TagEntity>

    @Query("SELECT * FROM idea_tags")
    suspend fun listAllRefs(): List<IdeaTagCrossRef>

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(tag: TagEntity): Long

    @Query(
        "SELECT t.* FROM tags t INNER JOIN idea_tags it ON it.tagId = t.id " +
            "WHERE it.ideaId = :ideaId ORDER BY t.name COLLATE NOCASE ASC"
    )
    fun observeTagsForIdea(ideaId: Long): Flow<List<TagEntity>>

    @Query(
        "SELECT t.* FROM tags t INNER JOIN idea_tags it ON it.tagId = t.id " +
            "WHERE it.ideaId = :ideaId ORDER BY t.name COLLATE NOCASE ASC"
    )
    suspend fun tagsForIdea(ideaId: Long): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun linkIdeaTags(refs: List<IdeaTagCrossRef>)

    @Query("DELETE FROM idea_tags WHERE ideaId = :ideaId")
    suspend fun clearIdeaTags(ideaId: Long)

    @Query("DELETE FROM tags")
    suspend fun deleteAllTags(): Int
}
