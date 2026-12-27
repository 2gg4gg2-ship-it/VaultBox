package com.vaultbox.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vaultbox.domain.model.AttachmentType

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = IdeaEntity::class,
            parentColumns = ["id"],
            childColumns = ["ideaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["uid"], unique = true),
        Index(value = ["ideaId"]),
    ],
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uid: String,
    val ideaId: Long,
    val type: AttachmentType,
    val path: String,
    val mime: String,
    val sizeBytes: Long,
    val durationMs: Long?,
    val transcript: String?,
    val createdAt: Long,
)
