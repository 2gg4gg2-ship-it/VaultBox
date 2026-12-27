package com.vaultbox.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.domain.model.PreviewStatus
import com.vaultbox.domain.model.SourceType
import com.vaultbox.domain.model.SystemIds

@Entity(
    tableName = "ideas",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.SET_DEFAULT,
        ),
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["uid"], unique = true),
        Index(value = ["projectId", "updatedAt"]),
        Index(value = ["folderId"]),
        Index(value = ["normalizedUrl"]),
        Index(value = ["deletedAt"]),
    ],
)
data class IdeaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uid: String,
    val title: String,
    val url: String?,
    val normalizedUrl: String?,
    val sourceType: SourceType,
    val sourceTitle: String?,
    val sourceAuthor: String?,
    val note: String,
    @ColumnInfo(defaultValue = "1") val projectId: Long = SystemIds.INBOX_PROJECT_ID,
    val folderId: Long?,
    val status: IdeaStatus,
    val priority: Int,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val thumbnailPath: String?,
    val previewStatus: PreviewStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val remindAt: Long?,
    val deletedAt: Long?,
)
