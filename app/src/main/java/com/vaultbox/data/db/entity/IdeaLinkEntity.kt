package com.vaultbox.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vaultbox.domain.model.SourceType

@Entity(
    tableName = "idea_links",
    foreignKeys = [
        ForeignKey(
            entity = IdeaEntity::class,
            parentColumns = ["id"],
            childColumns = ["ideaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["ideaId"])],
)
data class IdeaLinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ideaId: Long,
    val url: String,
    val normalizedUrl: String,
    val sourceType: SourceType,
    val createdAt: Long,
    val thumbnailPath: String? = null,
    @ColumnInfo(defaultValue = "0") val watched: Boolean = false,
)
