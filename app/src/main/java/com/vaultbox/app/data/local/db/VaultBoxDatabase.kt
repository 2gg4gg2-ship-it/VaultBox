package com.vaultbox.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.ProjectDao
import com.vaultbox.app.data.local.entity.AttachmentEntity
import com.vaultbox.app.data.local.entity.FolderEntity
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.IdeaFtsEntity
import com.vaultbox.app.data.local.entity.IdeaLinkEntity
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
        IdeaLinkEntity::class,
        IdeaFtsEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class VaultBoxDatabase : RoomDatabase() {

    abstract fun projectDao(): ProjectDao
    abstract fun ideaDao(): IdeaDao

    companion object {
        const val NAME = "vaultbox.db"

        fun build(context: Context): VaultBoxDatabase =
            Room.databaseBuilder(context.applicationContext, VaultBoxDatabase::class.java, NAME)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Системный проект «Входящие» (id = 1) создаётся сразу,
                        // чтобы FK SET DEFAULT для ideas.projectId всегда был валиден.
                        val now = System.currentTimeMillis()
                        db.execSQL(
                            "INSERT INTO projects (id, name, colorArgb, iconKey, sortOrder, isPinned, isArchived, isSystem, createdAt, updatedAt, syncUuid) " +
                                "VALUES (1, 'Входящие', ${0xFF6C8CFFL}, 'inbox', 0, 1, 0, 1, $now, $now, 'system-inbox')"
                        )
                    }
                })
                .build()
    }
}
