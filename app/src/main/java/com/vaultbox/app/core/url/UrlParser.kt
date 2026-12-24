package com.vaultbox.app.core.url

import java.net.URI

enum class SourceType { YOUTUBE, TIKTOK, INSTAGRAM, TELEGRAM, TWITTER_X, REDDIT, WEB, IMAGE, TEXT, OTHER }

/**
 * Чистый парсер шаринга: извлечение ссылок, нормализация, определение источника.
 * Не зависит от Android, покрывается модульными тестами.
 */
object UrlParser {

    private val urlRegex = Regex("""(?i)https?://[^\s<>"'«»()\[\]{}]+""")
    private val trailing = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '>', '»', '"', '\'')

    private val trackingParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
        "si", "feature", "fbclid", "igshid", "gclid", "gbraid", "wbraid", "mc_cid", "mc_eid",
        "ref", "ref_src", "ref_url", "share_id", "is_from_webapp", "sender_device",
        "web_id", "pp", "app", "hl", "ab_channel", "_r", "_t", "share_app_id"
    )

    private val youtubeHosts = setOf("youtube.com", "youtu.be", "youtube-nocookie.com")
    private val tiktokHosts = setOf("tiktok.com", "vm.tiktok.com", "vt.tiktok.com")
    private val instagramHosts = setOf("instagram.com", "instagr.am")
    private val telegramHosts = setOf("t.me", "telegram.me")
    private val twitterHosts = setOf("x.com", "twitter.com", "t.co")
    private val redditHosts = setOf("reddit.com", "redd.it")

    /** Вырезает все ссылки из текста шаринга, в порядке появления, без дублей. */
    fun extractUrls(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return urlRegex.findAll(text)
            .map { trimTrailing(it.value) }
            .filter { it.length > 8 }
            .distinct()
            .toList()
    }

    /** Текст шаринга без ссылок — идёт в заголовок/заметку. */
    fun stripUrls(text: String): String =
        text.replace(urlRegex, " ").replace(Regex("""\s+"""), " ").trim()

    fun trimTrailing(url: String): String {
        var end = url.length
        while (end > 0 && url[end - 1] in trailing) end--
        return url.substring(0, end)
    }

    fun hostOf(url: String): String {
        val uri = parse(url) ?: return ""
        return (uri.host ?: "").lowercase().removePrefix("www.")
    }

    fun detectSource(url: String): SourceType {
        val host = hostOf(url)
        if (host.isEmpty()) return SourceType.WEB
        val bare = host.removePrefix("m.").removePrefix("music.")
        return when {
            youtubeHosts.any { bare == it || bare.endsWith(".$it") } -> SourceType.YOUTUBE
            tiktokHosts.any { host == it || host.endsWith(".$it") } -> SourceType.TIKTOK
            instagramHosts.any { bare == it || bare.endsWith(".$it") } -> SourceType.INSTAGRAM
            telegramHosts.any { bare == it } -> SourceType.TELEGRAM
            twitterHosts.any { bare == it } -> SourceType.TWITTER_X
            redditHosts.any { bare == it || bare.endsWith(".$it") } -> SourceType.REDDIT
            else -> SourceType.WEB
        }
    }

    /**
     * Приводит ссылку к каноническому виду:
     * нижний регистр домена, без www/m, без трекинговых параметров,
     * YouTube — к https://www.youtube.com/watch?v=ID (&t=Ns), без хвостового слэша.
     */
    fun normalize(raw: String): String {
        val cleaned = trimTrailing(raw.trim())
        val uri = parse(cleaned) ?: return cleaned.lowercase()
        val scheme = (uri.scheme ?: "https").lowercase()
        val host = (uri.host ?: "").lowercase()
            .removePrefix("www.")
            .removePrefix("m.")
            .removePrefix("music.")
        if (host.isEmpty()) return cleaned.lowercase()

        val params = parseQuery(uri.query)

        if (youtubeHosts.any { host == it || host.endsWith(".$it") }) {
            val id = youtubeId(host, uri.path ?: "", params)
            if (id != null) {
                val t = params["t"] ?: params["start"]
                val suffix = if (t.isNullOrBlank()) "" else "&t=${t.filter { it.isDigit() }}s"
                return "https://www.youtube.com/watch?v=$id$suffix"
            }
        }

        val kept = params.entries
            .filter { (key, value) -> value.isNotBlank() && key.lowercase() !in trackingParams && !key.lowercase().startsWith("utm_") }
            .joinToString("&") { (key, value) -> "$key=$value" }

        val path = (uri.path ?: "").trimEnd('/')
        val query = if (kept.isEmpty()) "" else "?$kept"
        return "$scheme://$host$path$query"
    }

    fun youtubeId(url: String): String? {
        val uri = parse(url) ?: return null
        val host = (uri.host ?: "").lowercase().removePrefix("www.")
        return youtubeId(host, uri.path ?: "", parseQuery(uri.query))
    }

    private fun youtubeId(host: String, path: String, params: Map<String, String>): String? {
        if (host == "youtu.be") return path.trim('/').substringBefore('/').takeIf { it.isNotEmpty() }
        params["v"]?.takeIf { it.isNotEmpty() }?.let { return it }
        val segments = path.trim('/').split('/').filter { it.isNotEmpty() }
        val marker = segments.indexOfFirst { it == "shorts" || it == "embed" || it == "live" || it == "v" }
        return if (marker >= 0 && segments.size > marker + 1) segments[marker + 1] else null
    }

    private fun parse(url: String): URI? = try {
        URI(url.replace(" ", "%20"))
    } catch (e: Exception) {
        null
    }

    private fun parseQuery(query: String?): Map<String, String> {
        if (query.isNullOrBlank()) return emptyMap()
        return query.split("&")
            .mapNotNull { part ->
                if (part.isBlank()) return@mapNotNull null
                val idx = part.indexOf('=')
                if (idx < 0) part to "" else part.substring(0, idx) to part.substring(idx + 1)
            }
            .toMap()
    }
}
