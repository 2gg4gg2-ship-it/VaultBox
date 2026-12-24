package com.vaultbox.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.vaultbox.app.data.local.dao.FolderDao
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.ItemDao
import com.vaultbox.app.data.local.dao.ProjectDao
import com.vaultbox.app.data.local.dao.SearchDao
import com.vaultbox.app.data.local.dao.TagDao
import com.vaultbox.app.data.local.entity.AttachmentEntity
import com.vaultbox.app.data.local.entity.FolderEntity
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.IdeaFtsEntity
import com.vaultbox.app.data.local.entity.IdeaItemEntity
import com.vaultbox.app.data.local.entity.IdeaTagEntity
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.local.entity.TagEntity

@Database(
    entities = [
        ProjectEntity::class,
        FolderEntity::class,
        IdeaEntity::class,
        TagEntity::class,
        IdeaTagEntity::class,
        AttachmentEntity::class,
        IdeaFtsEntity::class,
        IdeaItemEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class VaultBoxDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun folderDao(): FolderDao
    abstract fun ideaDao(): IdeaDao
    abstract fun tagDao(): TagDao
    abstract fun searchDao(): SearchDao
    abstract fun itemDao(): ItemDao

    companion object {
        const val NAME = "vaultbox.db"
        const val INBOX_ID = 1L
    }
}
