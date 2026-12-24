package com.vaultbox.app.core.text

/** Нормализация текста для поиска: нижний регистр и ё → е (FTS4 в SQLite не делает этого для кириллицы). */
object SearchText {

    fun normalize(input: String): String = input
        .lowercase()
        .replace('ё', 'е')
        .replace('\u00A0', ' ')

    /** Запрос для FTS4 MATCH: каждое слово как префикс, через AND. */
    fun toFtsQuery(query: String): String {
        val tokens = normalize(query)
            .split(Regex("""[^\p{L}\p{N}_]+"""))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" AND ") { "\"${it.replace("\"", "")}\"*" }
    }

    /** Первые слова заметки — для заголовка, если он пустой. */
    fun titleFromText(text: String, maxChars: Int = 60): String {
        val flat = text.replace(Regex("""\s+"""), " ").trim()
        if (flat.length <= maxChars) return flat
        return flat.substring(0, maxChars).trimEnd() + "…"
    }
}
