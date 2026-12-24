package com.vaultbox.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "projects",
    indices = [Index(value = ["name"], unique = true), Index("isArchived"), Index("sortOrder")]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long = 0xFF3B6FF6,
    val iconKey: String = "folder",
    val sortOrder: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isSystem: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "folders",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId"), Index("parentFolderId")]
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val parentFolderId: Long? = null,
    val name: String,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "ideas",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.SET_DEFAULT
        ),
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("projectId"), Index("folderId"), Index("normalizedUrl"),
        Index("createdAt"), Index("deletedAt"), Index("isArchived")
    ]
)
data class IdeaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val url: String? = null,
    val normalizedUrl: String? = null,
    val sourceType: String = "WEB",
    val sourceTitle: String? = null,
    val sourceAuthor: String? = null,
    val note: String = "",
    @ColumnInfo(defaultValue = "1") val projectId: Long = 1,
    val folderId: Long? = null,
    val status: String = "NEW",
    val priority: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val thumbnailPath: String? = null,
    val previewStatus: String = "PENDING",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val remindAt: Long? = null,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["nameLower"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameLower: String,
    val colorArgb: Long? = null
)

@Entity(
    tableName = "idea_tags",
    primaryKeys = ["ideaId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = IdeaEntity::class,
            parentColumns = ["id"],
            childColumns = ["ideaId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("ideaId"), Index("tagId")]
)
data class IdeaTagEntity(
    val ideaId: Long,
    val tagId: Long
)

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = IdeaEntity::class,
            parentColumns = ["id"],
            childColumns = ["ideaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("ideaId")]
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ideaId: Long,
    val type: String,
    val path: String,
    val mime: String,
    val sizeBytes: Long,
    val durationMs: Long? = null,
    val transcript: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Полнотекстовый индекс. Хранит преднормализованный (lowercase, ё→е) текст. */
@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "idea_fts")
data class IdeaFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long,
    val title: String,
    val note: String,
    val sourceTitle: String,
    val sourceAuthor: String,
    val tags: String
)

/** Типы элементов коллекции идеи. */
object ItemKind {
    const val LINK = "LINK"
    const val VIDEO = "VIDEO"
    const val IMAGE = "IMAGE"
}

/**
 * Элемент коллекции («Избранное») внутри идеи: ссылка (LINK) или локальный файл (VIDEO / IMAGE).
 * Файлы лежат в filesDir/media, миниатюры — в filesDir/thumbs.
 */
@Entity(
    tableName = "idea_items",
    foreignKeys = [
        ForeignKey(
            entity = IdeaEntity::class,
            parentColumns = ["id"],
            childColumns = ["ideaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("ideaId"), Index("normalizedUrl")]
)
data class IdeaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ideaId: Long,
    val kind: String,
    val url: String? = null,
    val normalizedUrl: String? = null,
    val sourceType: String = "WEB",
    val path: String? = null,
    val mime: String? = null,
    val sizeBytes: Long = 0,
    val durationMs: Long? = null,
    val title: String = "",
    val author: String? = null,
    val thumbnailPath: String? = null,
    val previewStatus: String = "PENDING",
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
