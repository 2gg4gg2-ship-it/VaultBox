package com.vaultbox.app.core.text

import java.util.Locale

/**
 * Нормализация текста для поиска: нижний регистр, ё → е, схлопывание пробелов.
 * Используется и при записи в FTS-таблицу, и при формировании запроса.
 */
object SearchText {

    fun normalize(input: String?): String {
        if (input.isNullOrBlank()) return ""
        return input.lowercase(Locale.ROOT)
            .replace('ё', 'е')
            .replace('Ё', 'е')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /** Превращает пользовательский запрос в безопасное выражение MATCH для FTS4. */
    fun toFtsQuery(raw: String): String? {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return null
        val tokens = normalized.split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { token ->
            val safe = token.replace("\"", "")
            "\"$safe\"*"
        }
    }
}
