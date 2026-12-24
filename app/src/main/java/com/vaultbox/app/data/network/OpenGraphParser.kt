package com.vaultbox.app.data.network

/** Разбор OpenGraph / Twitter Cards / <title> из HTML. Чистая функция, тестируется без сети. */
object OpenGraphParser {

    data class Meta(
        val title: String? = null,
        val description: String? = null,
        val image: String? = null,
        val siteName: String? = null
    )

    private val metaRegex = Regex(
        """<meta[^>]+?(?:property|name)\s*=\s*["']([^"']+)["'][^>]+?content\s*=\s*["']([^"']*)["']""",
        RegexOption.IGNORE_CASE
    )
    private val metaReversed = Regex(
        """<meta[^>]+?content\s*=\s*["']([^"']*)["'][^>]+?(?:property|name)\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val titleRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    fun parse(html: String): Meta {
        val props = HashMap<String, String>()
        metaRegex.findAll(html).forEach { m -> props.putIfAbsent(m.groupValues[1].lowercase(), m.groupValues[2]) }
        metaReversed.findAll(html).forEach { m -> props.putIfAbsent(m.groupValues[2].lowercase(), m.groupValues[1]) }

        val title = props["og:title"]
            ?: props["twitter:title"]
            ?: titleRegex.find(html)?.groupValues?.get(1)?.let { clean(it) }
        val image = props["og:image"]
            ?: props["og:image:secure_url"]
            ?: props["twitter:image"]
            ?: props["twitter:image:src"]

        return Meta(
            title = title?.let { clean(it) }?.takeIf { it.isNotEmpty() },
            description = (props["og:description"] ?: props["twitter:description"] ?: props["description"])
                ?.let { clean(it) }?.takeIf { it.isNotEmpty() },
            image = image?.let { decodeEntities(it.trim()) }?.takeIf { it.startsWith("http") },
            siteName = props["og:site_name"]?.let { clean(it) }
        )
    }

    private fun clean(value: String): String = decodeEntities(value)
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun decodeEntities(value: String): String = value
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace(Regex("""&#(\d+);""")) { m -> m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value }
        .replace(Regex("""&#x([0-9a-fA-F]+);""")) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
        }
}
