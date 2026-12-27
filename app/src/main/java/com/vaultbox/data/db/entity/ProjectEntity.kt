package com.vaultbox.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "projects",
    indices = [
        Index(value = ["uid"], unique = true),
        Index(value = ["name"], unique = true),
    ],
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uid: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val colorArgb: Int,
    val iconKey: String,
    val sortOrder: Int,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val isSystem: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)
