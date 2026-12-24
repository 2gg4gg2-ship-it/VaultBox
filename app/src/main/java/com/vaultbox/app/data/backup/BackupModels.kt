package com.vaultbox.app.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class BackupFile(
    val formatVersion: Int = 1,
    val exportedAt: Long = 0L,
    val appVersion: String = "0.3.0",
    val projects: List<BackupProject> = emptyList(),
    val folders: List<BackupFolder> = emptyList(),
    val ideas: List<BackupIdea> = emptyList(),
    val tags: List<BackupTag> = emptyList()
)

@Serializable
data class BackupProject(
    val name: String,
    val colorArgb: Long = 0xFF3B6FF6,
    val iconKey: String = "folder",
    val sortOrder: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isSystem: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Serializable
data class BackupFolder(
    val projectName: String,
    val parentPath: String? = null,
    val path: String,
    val name: String,
    val sortOrder: Int = 0
)

@Serializable
data class BackupIdea(
    val title: String = "",
    val url: String? = null,
    val sourceType: String = "WEB",
    val sourceTitle: String? = null,
    val sourceAuthor: String? = null,
    val note: String = "",
    val projectName: String = "Входящие",
    val folderPath: String? = null,
    val status: String = "NEW",
    val priority: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val remindAt: Long? = null,
    val tags: List<String> = emptyList(),
    val attachmentPaths: List<String> = emptyList(),
    /** Элементы коллекции: ссылки переносятся полностью, медиа — только метаданные (файлы нужен ZIP-бэкап). */
    val items: List<BackupItem> = emptyList()
)

@Serializable
data class BackupItem(
    val kind: String,
    val url: String? = null,
    val title: String = "",
    val sourceType: String = "WEB",
    val mime: String? = null,
    val sizeBytes: Long = 0,
    val durationMs: Long? = null,
    val position: Int = 0,
    val createdAt: Long = 0L
)

@Serializable
data class BackupTag(
    val name: String,
    val colorArgb: Long? = null
)

data class ImportReport(
    val added: Int = 0,
    val skipped: Int = 0,
    val errors: Int = 0
)
