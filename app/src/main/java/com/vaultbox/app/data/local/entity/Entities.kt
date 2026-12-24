package com.vaultbox.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vaultbox.app.core.url.SourceType

enum class IdeaStatus { NEW, IN_PROGRESS, DONE, REJECTED }
enum class PreviewStatus { PENDING, OK, FAILED }
enum class AttachmentType { IMAGE, VIDEO, AUDIO_NOTE, FILE }

@Entity(
    tableName = "projects",
    indices = [Index(value = ["name"], unique = true), Index(value = ["syncUuid"], unique = true)]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isSystem: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val syncUuid: String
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
        Index("createdAt"), Index("updatedAt"), Index("status"), Index("deletedAt")
    ]
)
data class IdeaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String? = null,
    val normalizedUrl: String? = null,
    val sourceType: SourceType = SourceType.OTHER,
    val sourceTitle: String? = null,
    val sourceAuthor: String? = null,
    val note: String = "",
    @ColumnInfo(defaultValue = "1") val projectId: Long = 1,
    val folderId: Long? = null,
    val status: IdeaStatus = IdeaStatus.NEW,
    val priority: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val thumbnailPath: String? = null,
    val previewStatus: PreviewStatus = PreviewStatus.PENDING,
    val createdAt: Long,
    val updatedAt: Long,
    val remindAt: Long? = null,
    val deletedAt: Long? = null,
    val openedAt: Long? = null,
    val syncUuid: String
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long? = null
)

@Entity(
    tableName = "idea_tags",
    primaryKeys = ["ideaId", "tagId"],
    foreignKeys = [
        ForeignKey(entity = IdeaEntity::class, parentColumns = ["id"], childColumns = ["ideaId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TagEntity::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("tagId")]
)
data class IdeaTagEntity(
    val ideaId: Long,
    val tagId: Long
)

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(entity = IdeaEntity::class, parentColumns = ["id"], childColumns = ["ideaId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("ideaId")]
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ideaId: Long,
    val type: AttachmentType,
    val path: String,
    val mime: String,
    val sizeBytes: Long,
    val durationMs: Long? = null,
    val transcript: String? = null,
    val createdAt: Long
)

@Entity(
    tableName = "idea_links",
    primaryKeys = ["fromIdeaId", "toIdeaId"],
    indices = [Index("toIdeaId")]
)
data class IdeaLinkEntity(
    val fromIdeaId: Long,
    val toIdeaId: Long,
    val relation: String
)

@Fts4
@Entity(tableName = "ideas_fts")
data class IdeaFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long,
    val title: String,
    val note: String,
    val sourceTitle: String,
    val sourceAuthor: String,
    val tags: String
)
