package com.vaultbox.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.vaultbox.data.db.VaultDatabase
import com.vaultbox.data.db.dao.IdeaDao
import com.vaultbox.data.db.dao.IdeaLinkDao
import com.vaultbox.data.db.dao.ProjectDao
import com.vaultbox.data.db.dao.TagDao
import com.vaultbox.data.db.entity.IdeaEntity
import com.vaultbox.data.db.entity.IdeaLinkEntity
import com.vaultbox.data.db.entity.IdeaTagCrossRef
import com.vaultbox.data.db.entity.ProjectEntity
import com.vaultbox.data.db.entity.TagEntity
import com.vaultbox.domain.model.IdeaStatus
import com.vaultbox.domain.model.PreviewStatus
import com.vaultbox.domain.model.SourceType
import com.vaultbox.domain.model.SystemIds
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class ImportMode { MERGE, REPLACE }

data class ExportReport(val ideas: Int, val covers: Int)

data class ImportReport(val ideasAdded: Int, val ideasSkipped: Int)

/**
 * Резервная копия: ZIP с файлом data.json и папкой covers/.
 * Импорт в режиме MERGE пропускает идеи, которые уже есть (по uid).
 */
@Singleton
class BackupService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: VaultDatabase,
    private val projectDao: ProjectDao,
    private val ideaDao: IdeaDao,
    private val ideaLinkDao: IdeaLinkDao,
    private val tagDao: TagDao,
) {

    suspend fun export(uri: Uri): ExportReport = withContext(Dispatchers.IO) {
        val projects = projectDao.listAll()
        val ideas = ideaDao.listAll()
        val links = ideaLinkDao.listAll()
        val tags = tagDao.listAllTags()
        val refs = tagDao.listAllRefs()

        val projectUid = projects.associate { it.id to it.uid }
        val ideaUid = ideas.associate { it.id to it.uid }
        val tagNames = tags.associate { it.id to it.name }
        val covers = linkedMapOf<String, File>()

        fun coverEntry(path: String?): String? {
            if (path == null) return null
            val file = File(path)
            if (!file.exists()) return null
            val entry = "covers/${file.name}"
            covers[entry] = file
            return entry
        }

        val projectArr = JSONArray()
        projects.forEach { p ->
            projectArr.put(
                JSONObject()
                    .put("uid", p.uid)
                    .put("name", p.name)
                    .put("colorArgb", p.colorArgb)
                    .put("iconKey", p.iconKey)
                    .put("sortOrder", p.sortOrder)
                    .put("isPinned", p.isPinned)
                    .put("isArchived", p.isArchived)
                    .put("isSystem", p.isSystem)
                    .put("createdAt", p.createdAt)
                    .put("updatedAt", p.updatedAt),
            )
        }

        val ideaArr = JSONArray()
        ideas.forEach { i ->
            ideaArr.put(
                JSONObject()
                    .put("uid", i.uid)
                    .put("projectUid", projectUid[i.projectId] ?: "inbox")
                    .put("title", i.title)
                    .putOpt("url", i.url)
                    .putOpt("normalizedUrl", i.normalizedUrl)
                    .put("sourceType", i.sourceType.name)
                    .putOpt("sourceTitle", i.sourceTitle)
                    .putOpt("sourceAuthor", i.sourceAuthor)
                    .put("note", i.note)
                    .put("status", i.status.name)
                    .put("priority", i.priority)
                    .put("isPinned", i.isPinned)
                    .put("isArchived", i.isArchived)
                    .putOpt("thumbnail", coverEntry(i.thumbnailPath))
                    .put("createdAt", i.createdAt)
                    .put("updatedAt", i.updatedAt)
                    .putOpt("remindAt", i.remindAt)
                    .putOpt("deletedAt", i.deletedAt),
            )
        }

        val linkArr = JSONArray()
        links.forEach { l ->
            val uid = ideaUid[l.ideaId] ?: return@forEach
            linkArr.put(
                JSONObject()
                    .put("ideaUid", uid)
                    .put("url", l.url)
                    .put("normalizedUrl", l.normalizedUrl)
                    .put("sourceType", l.sourceType.name)
                    .put("createdAt", l.createdAt)
                    .putOpt("thumbnail", coverEntry(l.thumbnailPath)),
            )
        }

        val tagArr = JSONArray()
        tags.forEach { tagArr.put(it.name) }

        val refArr = JSONArray()
        refs.forEach { r ->
            val uid = ideaUid[r.ideaId]
            val name = tagNames[r.tagId]
            if (uid != null && name != null) {
                refArr.put(JSONObject().put("ideaUid", uid).put("tag", name))
            }
        }

        val json = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("projects", projectArr)
            .put("ideas", ideaArr)
            .put("links", linkArr)
            .put("tags", tagArr)
            .put("ideaTags", refArr)

        val out = context.contentResolver.openOutputStream(uri)
            ?: throw IOException("Не удалось открыть файл для записи")
        out.use { stream ->
            ZipOutputStream(stream).use { zip ->
                zip.putNextEntry(ZipEntry(DATA_ENTRY))
                zip.write(json.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                covers.forEach { (entry, file) ->
                    zip.putNextEntry(ZipEntry(entry))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }

        ExportReport(ideas = ideas.size, covers = covers.size)
    }

    suspend fun import(uri: Uri, mode: ImportMode): ImportReport = withContext(Dispatchers.IO) {
        val entries = readEntries(uri)
        val dataBytes = entries[DATA_ENTRY] ?: throw IOException("В архиве нет data.json")
        val json = JSONObject(String(dataBytes, Charsets.UTF_8))
        if (json.optString("format") != FORMAT) {
            throw IOException("Это не резервная копия VaultBox")
        }

        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
        val coverPaths = mutableMapOf<String, String>()
        entries.filterKeys { it.startsWith("covers/") }.forEach { (entry, bytes) ->
            val target = File(coversDir, "imported_${UUID.randomUUID()}.webp")
            target.writeBytes(bytes)
            coverPaths[entry] = target.absolutePath
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            if (mode == ImportMode.REPLACE) {
                ideaDao.deleteAll()
                projectDao.deleteUserProjects()
                tagDao.deleteAllTags()
            }

            val projectIds = mutableMapOf<String, Long>()
            val projectsJson = json.optJSONArray("projects") ?: JSONArray()
            for (i in 0 until projectsJson.length()) {
                val p = projectsJson.getJSONObject(i)
                val uid = p.getString("uid")
                val byUid = projectDao.findByUid(uid)
                if (byUid != null) {
                    projectIds[uid] = byUid.id
                    continue
                }
                val name = p.getString("name")
                val byName = projectDao.findByName(name)
                if (byName != null) {
                    projectIds[uid] = byName.id
                    continue
                }
                projectIds[uid] = projectDao.insert(
                    ProjectEntity(
                        uid = uid,
                        name = name,
                        colorArgb = p.optInt("colorArgb", 0xFF3B82F6.toInt()),
                        iconKey = p.optString("iconKey", "folder"),
                        sortOrder = p.optInt("sortOrder", 0),
                        isPinned = p.optBoolean("isPinned", false),
                        isArchived = p.optBoolean("isArchived", false),
                        isSystem = p.optBoolean("isSystem", false),
                        createdAt = p.optLong("createdAt", now),
                        updatedAt = p.optLong("updatedAt", now),
                    ),
                )
            }

            val ideaIds = mutableMapOf<String, Long>()
            var added = 0
            var skipped = 0
            val ideasJson = json.optJSONArray("ideas") ?: JSONArray()
            for (i in 0 until ideasJson.length()) {
                val o = ideasJson.getJSONObject(i)
                val uid = o.getString("uid")
                if (ideaDao.idByUid(uid) != null) {
                    skipped++
                    continue
                }
                val projectId = projectIds[o.optString("projectUid", "inbox")]
                    ?: SystemIds.INBOX_PROJECT_ID
                val id = ideaDao.insert(
                    IdeaEntity(
                        uid = uid,
                        title = o.optString("title", ""),
                        url = o.str("url"),
                        normalizedUrl = o.str("normalizedUrl"),
                        sourceType = parseSource(o.optString("sourceType", "OTHER")),
                        sourceTitle = o.str("sourceTitle"),
                        sourceAuthor = o.str("sourceAuthor"),
                        note = o.optString("note", ""),
                        projectId = projectId,
                        folderId = null,
                        status = parseStatus(o.optString("status", "NEW")),
                        priority = o.optInt("priority", 0),
                        isPinned = o.optBoolean("isPinned", false),
                        isArchived = o.optBoolean("isArchived", false),
                        thumbnailPath = o.str("thumbnail")?.let { coverPaths[it] },
                        previewStatus = PreviewStatus.PENDING,
                        createdAt = o.optLong("createdAt", now),
                        updatedAt = o.optLong("updatedAt", now),
                        remindAt = o.long("remindAt"),
                        deletedAt = o.long("deletedAt"),
                    ),
                )
                ideaIds[uid] = id
                added++
            }

            val linksJson = json.optJSONArray("links") ?: JSONArray()
            for (i in 0 until linksJson.length()) {
                val o = linksJson.getJSONObject(i)
                val ideaId = ideaIds[o.getString("ideaUid")] ?: continue
                val url = o.getString("url")
                ideaLinkDao.insert(
                    IdeaLinkEntity(
                        ideaId = ideaId,
                        url = url,
                        normalizedUrl = o.optString("normalizedUrl", url),
                        sourceType = parseSource(o.optString("sourceType", "OTHER")),
                        createdAt = o.optLong("createdAt", now),
                        thumbnailPath = o.str("thumbnail")?.let { coverPaths[it] },
                    ),
                )
            }

            val tagsJson = json.optJSONArray("tags") ?: JSONArray()
            for (i in 0 until tagsJson.length()) {
                tagDao.insertIgnore(TagEntity(name = tagsJson.getString(i), colorArgb = null))
            }

            val refsJson = json.optJSONArray("ideaTags") ?: JSONArray()
            val refs = mutableListOf<IdeaTagCrossRef>()
            for (i in 0 until refsJson.length()) {
                val o = refsJson.getJSONObject(i)
                val ideaId = ideaIds[o.getString("ideaUid")] ?: continue
                val tag = tagDao.findByName(o.getString("tag")) ?: continue
                refs += IdeaTagCrossRef(ideaId = ideaId, tagId = tag.id)
            }
            tagDao.linkIdeaTags(refs)

            ImportReport(ideasAdded = added, ideasSkipped = skipped)
        }
    }

    /** Экспорт одной папки в Markdown: название, теги, ссылки и заметка каждой идеи. */
    suspend fun exportProjectMarkdown(projectId: Long, projectName: String, uri: Uri): Int =
        withContext(Dispatchers.IO) {
            val ideas = ideaDao.listByProject(projectId)
            val text = buildString {
                appendLine("# $projectName")
                appendLine()
                ideas.forEach { idea ->
                    appendLine("## ${idea.title.ifBlank { "Без названия" }}")
                    val tags = tagDao.tagsForIdea(idea.id).map { "#${it.name}" }
                    if (tags.isNotEmpty()) {
                        appendLine("Теги: ${tags.joinToString(" ")}")
                    }
                    ideaLinkDao.listForIdea(idea.id).forEach { link ->
                        appendLine("- ${link.url}")
                    }
                    if (idea.note.isNotBlank()) {
                        appendLine()
                        appendLine(idea.note)
                    }
                    appendLine()
                }
            }
            val out = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Не удалось открыть файл для записи")
            out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            ideas.size
        }

    private fun readEntries(uri: Uri): Map<String, ByteArray> {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Не удалось открыть файл")
        val result = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name.startsWith("/") || name.contains("..")) {
                    throw IOException("Небезопасный путь в архиве")
                }
                if (!entry.isDirectory) {
                    result[name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return result
    }

    private companion object {
        const val FORMAT = "vaultbox-backup"
        const val VERSION = 1
        const val DATA_ENTRY = "data.json"
    }
}

private fun JSONObject.str(key: String): String? =
    if (has(key) && !isNull(key)) getString(key) else null

private fun JSONObject.long(key: String): Long? =
    if (has(key) && !isNull(key)) getLong(key) else null

private fun parseSource(name: String): SourceType =
    runCatching { SourceType.valueOf(name) }.getOrDefault(SourceType.OTHER)

private fun parseStatus(name: String): IdeaStatus =
    runCatching { IdeaStatus.valueOf(name) }.getOrDefault(IdeaStatus.NEW)
