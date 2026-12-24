package com.vaultbox.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vaultbox.app.data.local.entity.IdeaFtsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(fts: IdeaFtsEntity)

    @Query("DELETE FROM idea_fts WHERE rowid = :ideaId")
    suspend fun delete(ideaId: Long)

    @Query("DELETE FROM idea_fts")
    suspend fun clear()

    @Query("SELECT rowid FROM idea_fts WHERE idea_fts MATCH :query LIMIT 500")
    suspend fun searchIds(query: String): List<Long>

    @Query("SELECT rowid FROM idea_fts")
    suspend fun allIds(): List<Long>

    @Query("SELECT * FROM ideas WHERE id = :id")
    suspend fun getIdea(id: Long): com.vaultbox.app.data.local.entity.IdeaEntity?

    @Query("SELECT id FROM ideas")
    suspend fun ideaIds(): List<Long>
}
