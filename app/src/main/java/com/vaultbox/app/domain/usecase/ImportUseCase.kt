package com.vaultbox.app.domain.usecase

import com.vaultbox.app.core.url.SourceType
import com.vaultbox.app.core.url.UrlParser
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.ProjectDao
import com.vaultbox.app.data.local.entity.IdeaEntity
import com.vaultbox.app.data.local.entity.IdeaStatus
import com.vaultbox.app.data.local.entity.ProjectEntity
import com.vaultbox.app.data.local.entity.TagEntity
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.domain.backup.BackupFile
import com.vaultbox.app.domain.backup.ImportReport
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Импорт резервной копии JSON. Поддерживает режимы «Объединить» и «Заменить».
 */
@Singleton
class ImportUseCase @Inject constructor(
    private val projectDao: ProjectDao,
    private val ideaDao: IdeaDao,
    private val ideaRepository: IdeaRepository
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(raw: String): Result<BackupFile> = runCatching {
        val file = json.decodeFromString(BackupFile.serializer(), raw)
        require(file.format == BackupFile.FORMAT_NAME) { "unknown_format" }
        require(file.version <= BackupFile.FORMAT_VERSION) { "unsupported_version" }
        file
    }

    suspend fun import(backup: BackupFile, replace: Boolean): ImportReport {
        var added = 0
        var skipped = 0
        var errors = 0

        if (replace) {
            ideaDao.getAll().forEach { ideaDao.hardDelete(it.id) }
        }

        val projectIdByUuid = mutableMapOf<String, Long>()
        val inbox = projectDao.getSystemProject() ?: return ImportReport(0, 0, 1)
        projectIdByUuid[SYSTEM_INBOX_UUID] = inbox.id

        val existingProjects = projectDao.getActiveProjects()
        existingProjects.forEach { p -> projectIdByUuid[p.syncUuid] = p.id }

        backup.projects.forEach { bp ->
            if (projectIdByUuid.containsKey(bp.syncUuid)) return@forEach
            val existing = projectDao.findByName(bp.name)
            if (existing != null) {
                projectIdByUuid[bp.syncUuid] = existing.id
                skipped++
            } else {
                val id = projectDao.insertIgnore(
                    ProjectEntity(
                        name = bp.name,
                        colorArgb = bp.colorArgb,
                        iconKey = bp.iconKey,
                        sortOrder = bp.sortOrder,
                        isPinned = bp.isPinned,
                        isArchived = bp.isArchived,
                        isSystem = false,
                        createdAt = bp.createdAt,
                        updatedAt = bp.updatedAt,
                        syncUuid = bp.syncUuid
                    )
                )
                if (id > 0) {
                    projectIdByUuid[bp.syncUuid] = id
                    added++
                } else {
                    skipped++
                }
            }
        }

        backup.ideas.forEach { bi ->
            try {
                val normalized = bi.normalizedUrl ?: bi.url?.let { UrlParser.normalize(it) }
                if (normalized != null && ideaDao.findByNormalizedUrl(normalized) != null) {
                    skipped++
                    return@forEach
                }
                val projectId = projectIdByUuid[bi.projectUuid] ?: inbox.id
                val sourceType = runCatching { SourceType.valueOf(bi.sourceType) }.getOrDefault(SourceType.OTHER)
                val status = runCatching { IdeaStatus.valueOf(bi.status) }.getOrDefault(IdeaStatus.NEW)
                val entity = IdeaEntity(
                    title = bi.title,
                    url = bi.url,
                    normalizedUrl = normalized,
                    sourceType = sourceType,
                    sourceTitle = bi.sourceTitle,
                    sourceAuthor = bi.sourceAuthor,
                    note = bi.note,
                    projectId = projectId,
                    status = status,
                    priority = bi.priority,
                    isPinned = bi.isPinned,
                    isArchived = bi.isArchived,
                    createdAt = bi.createdAt,
                    updatedAt = bi.updatedAt,
                    remindAt = bi.remindAt,
                    deletedAt = bi.deletedAt,
                    syncUuid = bi.syncUuid
                )
                val id = ideaDao.insert(entity)
                val tagIds = ideaRepository.resolveTagIds(bi.tags)
                ideaDao.setTagsForIdea(id, tagIds)
                ideaRepository.reindex(id)
                added++
            } catch (e: Exception) {
                errors++
            }
        }

        backup.tags.forEach { tag ->
            if (ideaDao.findTag(tag.name) == null) {
                ideaDao.insertTag(TagEntity(name = tag.name.lowercase(), colorArgb = tag.colorArgb))
            }
        }

        return ImportReport(added = added, skipped = skipped, errors = errors)
    }

    companion object {
        private const val SYSTEM_INBOX_UUID = "system-inbox"
    }
}
