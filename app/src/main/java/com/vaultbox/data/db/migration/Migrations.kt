package com.vaultbox.data.db.migration

import androidx.room.migration.Migration

/**
 * Схема v1 — стартовая, миграций пока нет.
 * Каждая новая версия схемы добавляет Migration(n, n+1) сюда.
 * Тест миграций появится вместе с первой миграцией: нужны экспортированные схемы v1 и v2.
 */
object Migrations {
    val ALL: Array<Migration> = arrayOf()
}
