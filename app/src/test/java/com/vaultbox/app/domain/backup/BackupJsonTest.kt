package com.vaultbox.app.domain.backup

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun `backup round trip keeps all fields`() {
        val backup = BackupFile(
            exportedAt = 1_700_000_000_000,
            projects = listOf(
                BackupProject(
                    syncUuid = "p1",
                    name = "Kairema",
                    colorArgb = 0xFF6C8CFF,
                    iconKey = "idea",
                    createdAt = 1,
                    updatedAt = 2
                )
            ),
            ideas = listOf(
                BackupIdea(
                    syncUuid = "i1",
                    title = "Идея для часов",
                    url = "https://youtu.be/dQw4w9WgXcQ",
                    normalizedUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                    sourceType = "YOUTUBE",
                    note = "Заметка про ёжика",
                    projectUuid = "p1",
                    createdAt = 10,
                    updatedAt = 20,
                    tags = listOf("часы", "идея")
                )
            ),
            tags = listOf(BackupTag("часы"), BackupTag("идея"))
        )
        val raw = json.encodeToString(backup)
        val decoded = json.decodeFromString(BackupFile.serializer(), raw)
        assertEquals(backup, decoded)
        assertEquals(BackupFile.FORMAT_NAME, decoded.format)
        assertEquals(BackupFile.FORMAT_VERSION, decoded.version)
        assertTrue(raw.contains("\"format\": \"vaultbox-backup\""))
    }

    @Test
    fun `unknown fields and missing optional fields are tolerated`() {
        val raw = """
            {"format":"vaultbox-backup","version":1,"exportedAt":5,"futureField":"x","ideas":[]}
        """.trimIndent()
        val decoded = json.decodeFromString(BackupFile.serializer(), raw)
        assertEquals(5L, decoded.exportedAt)
        assertTrue(decoded.ideas.isEmpty())
    }
}
