package com.vaultbox.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vaultbox.data.db.dao.AttachmentDao
import com.vaultbox.data.db.dao.FolderDao
import com.vaultbox.data.db.dao.IdeaDao
import com.vaultbox.data.db.dao.IdeaLinkDao
import com.vaultbox.data.db.dao.ProjectDao
import com.vaultbox.data.db.dao.TagDao
import com.vaultbox.data.db.entity.AttachmentEntity
import com.vaultbox.data.db.entity.FolderEntity
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.db.entity.IdeaLinkEntity
import com.vaultbox.data.db.entity.IdeaTagCrossRef
import com.vaultbox.data.db.entity.ProjectEntity
import com.vaultbox.data.db.entity.TagEntity
import com.vaultbox.domain.model.SystemIds

@Database(
    entities = [
        ProjectEntity::class,
        FolderEntity::class,
        IdeaEntity::class,
        IdeaLinkEntity::class,
        TagEntity::class,
        IdeaTagCrossRef::class,
        AttachmentEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class VaultDatabase : RoomDatabase() {

    abstract fun projectDao(): ProjectDao
    abstract fun folderDao(): FolderDao
    abstract fun ideaDao(): IdeaDao
    abstract fun ideaLinkDao(): IdeaLinkDao
    abstract fun tagDao(): TagDao
    abstract fun attachmentDao(): AttachmentDao

    companion object {
        const val NAME = "vaultbox.db"

        /** Создаёт системный проект «Входящие» с фиксированным id при первом создании БД. */
        val INBOX_SEED_CALLBACK = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT INTO projects " +
                        "(id, uid, name, colorArgb, iconKey, sortOrder, isPinned, isArchived, isSystem, createdAt, updatedAt) " +
                        "VALUES (${SystemIds.INBOX_PROJECT_ID}, '${SystemIds.INBOX_UID}', '${SystemIds.INBOX_NAME}', " +
                        "-1, 'inbox', 0, 0, 0, 1, $now, $now)"
                )
            }
        }
    }
}
