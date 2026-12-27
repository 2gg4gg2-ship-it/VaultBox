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

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(link: IdeaLinkEntity): Long

    @Query("DELETE FROM idea_links WHERE id = :id")
    suspend fun delete(id: Long): Int
}
