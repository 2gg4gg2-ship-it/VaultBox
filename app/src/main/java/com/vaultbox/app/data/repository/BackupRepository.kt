package com.vaultbox.app.data.repository

import androidx.room.withTransaction
import com.vaultbox.app.BuildConfig
import com.vaultbox.app.core.text.SearchText
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.backup.BackupFile
import com.vaultbox.app.data.backup.BackupItem
import com.vaultbox.app.data.backup.BackupFolder
import com.vaultbox.app.data.backup.BackupIdea
import com.vaultbox.app.data.backup.BackupProject
import com.vaultbox.app.data.backup.BackupTag
import com.vaultbox.app.data.backup.ImportReport
import com.vaultbox.app.data.local.VaultBoxDatabase
import com.vaultbox.app.data.local.dao.FolderDao
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.ProjectDao
import com.vaultbox.app.data.local.dao.TagDao
import com.vaultbox.app.data.local.entity.FolderEntity
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.local.entity.TagEntity
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    private val db: VaultBoxDatabase,
    private val projectDao: ProjectDao,
    private val folderDao: FolderDao,
    private val ideaDao: IdeaDao,
    private val tagDao: TagDao,
    private val ideaRepository: IdeaRepository
) {

    private val json = Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = true }

    suspend fun exportJson(projectId: Long? = null): String =
        json.encodeToString(BackupFile.serializer(), buildBackup(projectId))

    suspend fun exportMarkdown(projectId: Long? = null): Map<String, String> {
        val backup = buildBackup(projectId)
        val byProject = backup.ideas.groupBy { it.projectName }
        return byProject.mapValues { (projectName, ideas) -> renderMarkdown(projectName, ideas) }
    }

    private suspend fun buildBackup(projectId: Long?): BackupFile {
        val projects = if (projectId == null) projectDao.observeAllOnce() else listOfNotNull(projectDao.getById(projectId))
        val projectIds = projects.map { it.id }.toSet()
        val folders = folderDao.all().filter { it.projectId in projectIds }
        val ideas = if (projectId == null) ideaDao.allActive() else ideaDao.activeOfProject(projectId)
        val tags = tagDao.all()

        val folderPaths = buildFolderPaths(folders)
        val projectNames = projects.associate { it.id to it.name }

        return BackupFile(
            appVersion = BuildConfig.VERSION_NAME,
            exportedAt = System.currentTimeMillis(),
            projects = projects.map {
                BackupProject(
                    name = it.name, colorArgb = it.colorArgb, iconKey = it.iconKey,
                    sortOrder = it.sortOrder, isPinned = it.isPinned, isArchived = it.isArchived,
                    isSystem = it.isSystem, createdAt = it.createdAt, updatedAt = it.updatedAt
                )
            },
            folders = folders.mapNotNull { folder ->
                val projectName = projectNames[folder.projectId] ?: return@mapNotNull null
                val path = folderPaths[folder.id] ?: return@mapNotNull null
                val parentPath = folder.parentFolderId?.let { folderPaths[it] }
                BackupFolder(projectName = projectName, parentPath = parentPath, path = path, name = folder.name, sortOrder = folder.sortOrder)
            },
            ideas = ideas.map { idea ->
                BackupIdea(
                    title = idea.title,
                    url = idea.url,
                    sourceType = idea.sourceType,
                    sourceTitle = idea.sourceTitle,
                    sourceAuthor = idea.sourceAuthor,
                    note = idea.note,
                    projectName = projectNames[idea.projectId] ?: "Входящие",
                    folderPath = idea.folderId?.let { folderPaths[it] },
                    status = idea.status,
                    priority = idea.priority,
                    isPinned = idea.isPinned,
                    isArchived = idea.isArchived,
                    createdAt = idea.createdAt,
                    updatedAt = idea.updatedAt,
                    remindAt = idea.remindAt,
                    tags = tagDao.getTagsForIdea(idea.id).map { it.name },
                    items = ideaRepository.getItems(idea.id).map { item ->
                        BackupItem(
                            kind = item.kind, url = item.url, title = item.title, sourceType = item.sourceType,
                            mime = item.mime, sizeBytes = item.sizeBytes, durationMs = item.durationMs,
                            position = item.position, createdAt = item.createdAt
                        )
                    }
                )
            },
            tags = tags.map { BackupTag(it.name, it.colorArgb) }
        )
    }

    private fun buildFolderPaths(folders: List<FolderEntity>): Map<Long, String> {
        val byId = folders.associateBy { it.id }
        val cache = HashMap<Long, String>()
        fun pathOf(id: Long, guard: Int = 0): String? {
            cache[id]?.let { return it }
            val folder = byId[id] ?: return null
            if (guard > 5) return folder.name
            val parent = folder.parentFolderId?.let { pathOf(it, guard + 1) }
            val result = if (parent == null) folder.name else "$parent/${folder.name}"
            cache[id] = result
            return result
        }
        folders.forEach { pathOf(it.id) }
        return cache
    }

    private fun renderMarkdown(projectName: String, ideas: List<BackupIdea>): String = buildString {
        appendLine("# $projectName")
        appendLine()
        ideas.forEach { idea ->
            appendLine("## ${idea.title.ifBlank { "Без названия" }}")
            idea.url?.let { appendLine("<$it>") }
            idea.items.forEach { item ->
                if (item.kind == "LINK") {
                    item.url?.let { url -> appendLine("- [${item.title.ifBlank { url }}]($url)") }
                } else {
                    appendLine("- ${if (item.kind == "VIDEO") "Видео" else "Фото"}: ${item.title}")
                }
            }
            if (idea.note.isNotBlank()) {
                appendLine()
                appendLine(idea.note)
            }
            if (idea.tags.isNotEmpty()) {
                appendLine()
                appendLine(idea.tags.joinToString(" ") { "#$it" })
            }
            appendLine()
            appendLine("*Статус: ${idea.status} · Приоритет: ${idea.priority}*")
            appendLine()
            appendLine("---")
            appendLine()
        }
    }

    suspend fun importJson(payload: String, replace: Boolean): ImportReport {
        val backup = runCatching { json.decodeFromString(BackupFile.serializer(), payload) }.getOrNull()
            ?: return ImportReport(errors = 1)
        if (backup.formatVersion > CURRENT_FORMAT_VERSION) return ImportReport(errors = 1)

        var added = 0
        var skipped = 0
        var errors = 0

        db.withTransaction {
            if (replace) {
                ideaDao.emptyTrash()
                ideaDao.allActive().forEach { ideaDao.deleteForever(listOf(it.id)) }
            }
            val projectIds = HashMap<String, Long>()
            projectDao.observeAllOnce().forEach { existing ->
                projectIds[existing.name.lowercase()] = existing.id
            }
            val inbox = projectDao.getSystemProject() ?: ProjectEntity(
                id = VaultBoxDatabase.INBOX_ID, name = "Входящие", isSystem = true, isPinned = true
            ).also { projectDao.insert(it) }
            projectIds["входящие"] = inbox.id

            backup.projects.forEach { project ->
                val key = project.name.lowercase()
                if (projectIds.containsKey(key)) return@forEach
                runCatching {
                    val id = projectDao.insert(
                        ProjectEntity(
                            name = project.name, colorArgb = project.colorArgb, iconKey = project.iconKey,
                            sortOrder = project.sortOrder, isPinned = project.isPinned,
                            isArchived = project.isArchived, isSystem = false,
                            createdAt = project.createdAt, updatedAt = project.updatedAt
                        )
                    )
                    projectIds[key] = id
                }.onFailure { errors++ }
            }

            val folderIds = HashMap<String, Long>()
            backup.folders.forEach { folder ->
                val projectId = projectIds[folder.projectName.lowercase()] ?: return@forEach
                val key = "${folder.projectName.lowercase()}|${folder.path}"
                val parentId = folder.parentPath?.let { folderIds["${folder.projectName.lowercase()}|$it"] }
                runCatching {
                    val id = folderDao.insert(
                        FolderEntity(projectId = projectId, parentFolderId = parentId, name = folder.name, sortOrder = folder.sortOrder)
                    )
                    folderIds[key] = id
                }.onFailure { errors++ }
            }

            backup.ideas.forEach { idea ->
                runCatching {
                    val normalized = idea.url?.let { UrlParser.normalize(it) }
                    if (!replace && normalized != null && ideaDao.findByUrlOnce(normalized) != null) {
                        skipped++
                        return@forEach
                    }
                    val projectId = projectIds[idea.projectName.lowercase()] ?: inbox.id
                    val folderId = idea.folderPath?.let { folderIds["${idea.projectName.lowercase()}|$it"] }
                    val id = ideaDao.insert(
                        IdeaEntity(
                            title = idea.title,
                            url = idea.url,
                            normalizedUrl = normalized,
                            sourceType = idea.sourceType,
                            sourceTitle = idea.sourceTitle,
                            sourceAuthor = idea.sourceAuthor,
                            note = idea.note,
                            projectId = projectId,
                            folderId = folderId,
                            status = idea.status,
                            priority = idea.priority,
                            isPinned = idea.isPinned,
                            isArchived = idea.isArchived,
                            previewStatus = if (normalized != null) "PENDING" else "OK",
                            createdAt = idea.createdAt,
                            updatedAt = idea.updatedAt,
                            remindAt = idea.remindAt
                        )
                    )
                    if (idea.tags.isNotEmpty()) ideaRepository.setTags(id, idea.tags)
                    idea.items.filter { it.kind == "LINK" }.forEach { item ->
                        item.url?.let { url -> ideaRepository.addLink(id, url, item.title.takeIf { t -> t.isNotBlank() }) }
                    }
                    ideaRepository.reindex(id)
                    added++
                }.onFailure { errors++ }
            }
        }
        return ImportReport(added = added, skipped = skipped, errors = errors)
    }

    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}
