package com.vaultbox.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 -> v2: коллекция элементов идеи.
 * Одиночная ссылка из ideas.url и локальные вложения из attachments переезжают в idea_items,
 * чтобы существующие данные не пропали. Таблицы ideas и attachments не меняются.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `idea_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `ideaId` INTEGER NOT NULL,
                `kind` TEXT NOT NULL,
                `url` TEXT,
                `normalizedUrl` TEXT,
                `sourceType` TEXT NOT NULL,
                `path` TEXT,
                `mime` TEXT,
                `sizeBytes` INTEGER NOT NULL,
                `durationMs` INTEGER,
                `title` TEXT NOT NULL,
                `author` TEXT,
                `thumbnailPath` TEXT,
                `previewStatus` TEXT NOT NULL,
                `position` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                FOREIGN KEY(`ideaId`) REFERENCES `ideas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_idea_items_ideaId` ON `idea_items` (`ideaId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_idea_items_normalizedUrl` ON `idea_items` (`normalizedUrl`)")

        // Одиночная ссылка идеи становится первым элементом коллекции.
        db.execSQL(
            """
            INSERT INTO idea_items (ideaId, kind, url, normalizedUrl, sourceType, path, mime, sizeBytes, durationMs,
                title, author, thumbnailPath, previewStatus, position, createdAt)
            SELECT id, 'LINK', url, normalizedUrl, sourceType, NULL, NULL, 0, NULL,
                title, sourceAuthor, thumbnailPath, previewStatus, 0, createdAt
            FROM ideas
            WHERE url IS NOT NULL AND url != ''
            """.trimIndent()
        )

        // Локальные вложения (видео и фото), которые раньше писались, но нигде не показывались.
        db.execSQL(
            """
            INSERT INTO idea_items (ideaId, kind, url, normalizedUrl, sourceType, path, mime, sizeBytes, durationMs,
                title, author, thumbnailPath, previewStatus, position, createdAt)
            SELECT ideaId,
                CASE WHEN type = 'VIDEO' THEN 'VIDEO' ELSE 'IMAGE' END,
                NULL, NULL, 'FILE', path, mime, sizeBytes, durationMs,
                '', NULL, CASE WHEN type = 'VIDEO' THEN NULL ELSE path END, 'OK', id, createdAt
            FROM attachments
            WHERE type IN ('VIDEO', 'IMAGE')
            """.trimIndent()
        )
    }
}
