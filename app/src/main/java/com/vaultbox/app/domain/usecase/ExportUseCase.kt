package com.vaultbox.app.domain.usecase

import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.ProjectDao
import com.vaultbox.app.domain.backup.BackupFile
import com.vaultbox.app.domain.backup.BackupFolder
import com.vaultbox.app.domain.backup.BackupIdea
import com.vaultbox.app.domain.backup.BackupProject
import com.vaultbox.app.domain.backup.BackupTag
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Экспорт данных в JSON и Markdown. ZIP-упаковка вложений добавляется на уровне UI/SAF.
 */
@Singleton
class ExportUseCase @Inject constructor(
    private val projectDao: ProjectDao,
    private val ideaDao: IdeaDao
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    suspend fun buildBackup(projectId: Long? = null): BackupFile {
        val projects = if (projectId == null) {
            projectDao.getActiveProjects()
        } else {
            listOfNotNull(projectDao.getById(projectId))
        }
        val projectIds = projects.map { it.id }.toSet()
        val ideas = if (projectId == null) ideaDao.getAll() else ideaDao.getByProject(projectId)
        val folders = projects.flatMap { p ->
            projectDao.getFolders(p.id)
        }
        val tagMap = LinkedHashMap<String, BackupTag>()
        ideas.forEach { idea ->
            ideaDao.getTagsOfIdea(idea.id).forEach { tag ->
                tagMap.putIfAbsent(tag.name, BackupTag(tag.name, tag.colorArgb))
            }
        }
        return BackupFile(
            exportedAt = System.currentTimeMillis(),
            projects = projects.map {
                BackupProject(
                    syncUuid = it.syncUuid,
                    name = it.name,
                    colorArgb = it.colorArgb,
                    iconKey = it.iconKey,
                    sortOrder = it.sortOrder,
                    isPinned = it.isPinned,
                    isArchived = it.isArchived,
                    isSystem = it.isSystem,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt
                )
            },
            folders = folders.map { f ->
                BackupFolder(
                    syncUuid = "folder-${f.id}",
                    projectUuid = projects.first { it.id == f.projectId }.syncUuid,
                    parentFolderUuid = f.parentFolderId?.let { "folder-$it" },
                    name = f.name,
                    sortOrder = f.sortOrder
                )
            },
            ideas = ideas.filter { it.projectId in projectIds }.map { idea ->
                BackupIdea(
                    syncUuid = idea.syncUuid,
                    title = idea.title,
                    url = idea.url,
                    normalizedUrl = idea.normalizedUrl,
                    sourceType = idea.sourceType.name,
                    sourceTitle = idea.sourceTitle,
                    sourceAuthor = idea.sourceAuthor,
                    note = idea.note,
                    projectUuid = projects.firstOrNull { it.id == idea.projectId }?.syncUuid ?: projects.first().syncUuid,
                    folderUuid = idea.folderId?.let { "folder-$it" },
                    status = idea.status.name,
                    priority = idea.priority,
                    isPinned = idea.isPinned,
                    isArchived = idea.isArchived,
                    createdAt = idea.createdAt,
                    updatedAt = idea.updatedAt,
                    remindAt = idea.remindAt,
                    deletedAt = idea.deletedAt,
                    tags = ideaDao.getTagsOfIdea(idea.id).map { it.name }
                )
            },
            tags = tagMap.values.toList()
        )
    }

    suspend fun exportJson(projectId: Long? = null): String = json.encodeToString(buildBackup(projectId))

    suspend fun exportMarkdown(projectId: Long? = null): String {
        val backup = buildBackup(projectId)
        val sb = StringBuilder()
        val projectNames = backup.projects.associate { it.syncUuid to it.name }
        val grouped = backup.ideas.groupBy { it.projectUuid }
        backup.projects.forEach { project ->
            sb.appendLine("# ${project.name}")
            sb.appendLine()
            grouped[project.syncUuid].orEmpty().forEach { idea ->
                sb.appendLine("## ${idea.title}")
                sb.appendLine()
                if (!idea.url.isNullOrBlank()) {
                    sb.appendLine("- **Ссылка:** ${idea.url}")
                }
                sb.appendLine("- **Источник:** ${idea.sourceType}")
                sb.appendLine("- **Статус:** ${idea.status}")
                if (idea.tags.isNotEmpty()) {
                    sb.appendLine("- **Теги:** ${idea.tags.joinToString(", ") { "#$it" }}")
                }
                sb.appendLine()
                if (idea.note.isNotBlank()) {
                    sb.appendLine(idea.note)
                    sb.appendLine()
                }
                sb.appendLine("---")
                sb.appendLine()
            }
        }
        return sb.toString()
    }
}
