package com.vaultbox.data.repository

import android.content.Context
import com.vaultbox.data.db.dao.ProjectDao
import com.vaultbox.data.db.entity.ProjectEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class ProjectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projectDao: ProjectDao,
) {

    fun observeActive(): Flow<List<ProjectEntity>> = projectDao.observeActive()

    suspend fun getById(id: Long): ProjectEntity? = projectDao.getById(id)

    suspend fun setProjectPinned(id: Long, pinned: Boolean) {
        projectDao.setPinned(id, pinned)
    }

    /** Создаёт новую папку (проект). Имя должно быть уникальным, иначе бросает исключение. */
    suspend fun create(name: String, colorArgb: Int): Long {
        val now = System.currentTimeMillis()
        return projectDao.insert(
            ProjectEntity(
                uid = UUID.randomUUID().toString(),
                name = name.trim(),
                colorArgb = colorArgb,
                iconKey = "folder",
                sortOrder = 1000,
                isPinned = false,
                isArchived = false,
                isSystem = false,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    /** Создаёт шаблонные проекты один раз, при первом запуске. */
    suspend fun ensureDefaultProjects() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SEEDED, false)) return

        val now = System.currentTimeMillis()
        DEFAULT_PROJECTS.forEachIndexed { index, template ->
            projectDao.insert(
                ProjectEntity(
                    uid = UUID.randomUUID().toString(),
                    name = template.name,
                    colorArgb = template.colorArgb,
                    iconKey = template.iconKey,
                    sortOrder = index,
                    isPinned = false,
                    isArchived = false,
                    isSystem = false,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
        prefs.edit().putBoolean(KEY_SEEDED, true).apply()
    }

    private data class Template(val name: String, val colorArgb: Int, val iconKey: String)

    private companion object {
        const val PREFS_NAME = "vaultbox_prefs"
        const val KEY_SEEDED = "default_projects_seeded_v2"

        val DEFAULT_PROJECTS = listOf(
            Template("Kairema AI", 0xFF3B82F6.toInt(), "smartphone"),
            Template("Умные часы", 0xFF10B981.toInt(), "watch"),
            Template("Игра", 0xFFF59E0B.toInt(), "gamepad"),
            Template("Другое", 0xFF8B5CF6.toInt(), "folder"),
        )
    }
}
