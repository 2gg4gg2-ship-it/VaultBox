package com.vaultbox.app.domain.backup

import kotlinx.serialization.Serializable

@Serializable
data class BackupFile(
    val format: String = FORMAT_NAME,
    val version: Int = FORMAT_VERSION,
    val exportedAt: Long,
    val projects: List<BackupProject> = emptyList(),
    val folders: List<BackupFolder> = emptyList(),
    val ideas: List<BackupIdea> = emptyList(),
    val tags: List<BackupTag> = emptyList()
) {
    companion object {
        const val FORMAT_NAME = "vaultbox-backup"
        const val FORMAT_VERSION = 1
    }
}

@Serializable
data class BackupProject(
    val syncUuid: String,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val sortOrder: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isSystem: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class BackupFolder(
    val syncUuid: String,
    val projectUuid: String,
    val parentFolderUuid: String? = null,
    val name: String,
    val sortOrder: Int = 0
)

@Serializable
data class BackupIdea(
    val syncUuid: String,
    val title: String,
    val url: String? = null,
    val normalizedUrl: String? = null,
    val sourceType: String = "OTHER",
    val sourceTitle: String? = null,
    val sourceAuthor: String? = null,
    val note: String = "",
    val projectUuid: String,
    val folderUuid: String? = null,
    val status: String = "NEW",
    val priority: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val remindAt: Long? = null,
    val deletedAt: Long? = null,
    val tags: List<String> = emptyList(),
    val attachments: List<BackupAttachment> = emptyList()
)

@Serializable
data class BackupAttachment(
    val type: String,
    val pathInArchive: String,
    val mime: String,
    val sizeBytes: Long,
    val durationMs: Long? = null,
    val transcript: String? = null
)

@Serializable
data class BackupTag(
    val name: String,
    val colorArgb: Long? = null
)

data class ImportReport(
    val added: Int,
    val skipped: Int,
    val errors: Int
)
