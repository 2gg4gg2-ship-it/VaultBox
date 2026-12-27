package com.vaultbox.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Миграции схемы. Каждая новая версия добавляет Migration(n, n+1) сюда,
 * чтобы данные пользователя не терялись при обновлении.
 */
object Migrations {

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE idea_links ADD COLUMN thumbnailPath TEXT")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_2_3)
}
