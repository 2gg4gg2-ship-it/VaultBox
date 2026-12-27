package com.vaultbox.domain.prompt

data class PromptItem(
    val title: String,
    val statusLabel: String,
    val note: String,
    val links: List<String>,
    val tags: List<String>,
)

/** Собирает Markdown-ТЗ из выбранных идей для вставки в нейросеть. */
object PromptBuilder {

    fun build(projectName: String, items: List<PromptItem>): String = buildString {
        appendLine("Контекст проекта: $projectName")
        appendLine()
        appendLine("Новые идеи и референсы для внедрения:")
        items.forEachIndexed { index, item ->
            appendLine()
            appendLine("${index + 1}. ${item.title} (Статус: ${item.statusLabel})")
            if (item.links.isEmpty()) {
                appendLine("   • Источник: не указан")
            } else {
                item.links.forEach { link -> appendLine("   • Источник: $link") }
            }
            if (item.tags.isNotEmpty()) {
                appendLine("   • Теги: ${item.tags.joinToString(" ") { "#$it" }}")
            }
            appendLine("   • Суть и реализация: ${item.note.ifBlank { "не заполнено" }}")
        }
    }.trimEnd()
}
