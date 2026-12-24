package com.vaultbox.app.core.url

import java.util.Locale

/**
 * Чистый парсер и нормализатор ссылок. Без Android-зависимостей, покрыт модульными тестами.
 */
object UrlParser {

    private val URL_REGEX = Regex(
        """(?i)\b(?:https?://|www\.)[^\s<>"'«»()\[\]{}]+"""
    )

    private val TRACKING_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
        "si", "feature", "fbclid", "igshid", "gclid", "yclid", "mc_cid", "mc_eid",
        "ref", "ref_src", "ref_url", "_r", "share", "share_id", "pp", "app",
        "is_from_webapp", "sender_device", "sender_web_id", "web_id"
    )

    private val YOUTUBE_HOSTS = setOf(
        "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be"
    )
    private val TIKTOK_HOSTS = setOf("tiktok.com", "www.tiktok.com", "vm.tiktok.com", "vt.tiktok.com", "m.tiktok.com")
    private val INSTAGRAM_HOSTS = setOf("instagram.com", "www.instagram.com", "instagr.am")
    private val TELEGRAM_HOSTS = setOf("t.me", "telegram.me", "www.t.me")
    private val TWITTER_HOSTS = setOf("x.com", "www.x.com", "twitter.com", "www.twitter.com", "mobile.twitter.com")
    private val REDDIT_HOSTS = setOf("reddit.com", "www.reddit.com", "old.reddit.com", "redd.it", "v.redd.it")

    /** Находит все ссылки в произвольном тексте. Возвращает уникальные в порядке появления. */
    fun extractUrls(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        val result = LinkedHashSet<String>()
        URL_REGEX.findAll(text).forEach { match ->
            val raw = match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '»', '"', '\'')
            if (raw.length > 8) result.add(raw)
        }
        return result.toList()
    }

    /** Определяет источник по домену. */
    fun detectSource(url: String): SourceType {
        val host = hostOf(url) ?: return SourceType.WEB
        val bare = host.removePrefix("www.")
        return when {
            host in YOUTUBE_HOSTS || bare.endsWith("youtube.com") -> SourceType.YOUTUBE
            host in TIKTOK_HOSTS || bare.endsWith("tiktok.com") -> SourceType.TIKTOK
            host in INSTAGRAM_HOSTS || bare.endsWith("instagram.com") -> SourceType.INSTAGRAM
            host in TELEGRAM_HOSTS || bare == "t.me" -> SourceType.TELEGRAM
            host in TWITTER_HOSTS || bare == "x.com" || bare == "twitter.com" -> SourceType.TWITTER_X
            host in REDDIT_HOSTS || bare.endsWith("reddit.com") || bare == "redd.it" -> SourceType.REDDIT
            else -> SourceType.WEB
        }
    }

    /**
     * Нормализует ссылку: нижний регистр домена, https, удаление трекинговых параметров,
     * канонический вид для YouTube, сохранение t, удаление завершающего слэша.
     */
    fun normalize(url: String): String {
        val cleaned = url.trim()
        val withScheme = if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) {
            cleaned
        } else {
            "https://$cleaned"
        }
        val parsed = try {
            java.net.URI(withScheme)
        } catch (e: Exception) {
            return withScheme.lowercase(Locale.ROOT)
        }
        val host = parsed.host?.lowercase(Locale.ROOT) ?: return withScheme
        val source = detectSource(withScheme)

        if (source == SourceType.YOUTUBE) {
            normalizeYouTube(parsed, host)?.let { return it }
        }

        val query = parsed.rawQuery
        val keptQuery = filterQuery(query)
        val path = (parsed.rawPath ?: "").trimEnd('/')
        val port = if (parsed.port != -1 && parsed.port != 443 && parsed.port != 80) ":${parsed.port}" else ""
        return buildString {
            append("https://").append(host).append(port).append(path)
            if (keptQuery.isNotEmpty()) append('?').append(keptQuery)
        }
    }

    private fun normalizeYouTube(uri: java.net.URI, host: String): String? {
        val path = uri.rawPath ?: ""
        val query = parseQuery(uri.rawQuery)
        val videoId = when {
            host == "youtu.be" -> path.trim('/').substringBefore('/')
            path.startsWith("/watch") -> query["v"]
            path.startsWith("/shorts/") -> path.removePrefix("/shorts/").substringBefore('/')
            path.startsWith("/live/") -> path.removePrefix("/live/").substringBefore('/')
            path.startsWith("/embed/") -> path.removePrefix("/embed/").substringBefore('/')
            else -> null
        }
        if (videoId.isNullOrBlank()) return null
        val t = query["t"] ?: query["start"]
        return buildString {
            append("https://www.youtube.com/watch?v=").append(videoId)
            if (!t.isNullOrBlank()) append("&t=").append(t.filter { it.isDigit() || it == 's' })
        }
    }

    private fun filterQuery(query: String?): String {
        if (query.isNullOrBlank()) return ""
        val pairs = query.split('&').filter { it.isNotBlank() }
        val kept = pairs.filter { pair ->
            val key = pair.substringBefore('=').lowercase(Locale.ROOT)
            key !in TRACKING_PARAMS && !key.startsWith("utm_")
        }
        return kept.joinToString("&")
    }

    private fun parseQuery(query: String?): Map<String, String> {
        if (query.isNullOrBlank()) return emptyMap()
        return query.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null else pair.substring(0, idx).lowercase(Locale.ROOT) to pair.substring(idx + 1)
        }.toMap()
    }

    fun hostOf(url: String): String? {
        return try {
            val withScheme = if (url.startsWith("http://", true) || url.startsWith("https://", true)) url else "https://$url"
            java.net.URI(withScheme).host?.lowercase(Locale.ROOT)
        } catch (e: Exception) {
            null
        }
    }

    /** Извлекает YouTube video id из нормализованной или исходной ссылки. */
    fun youtubeId(url: String): String? {
        val normalized = normalize(url)
        return Regex("""[?&]v=([A-Za-z0-9_-]{6,})""").find(normalized)?.groupValues?.getOrNull(1)
    }

    /** Проверяет, что ссылка не ведёт на локальные и приватные адреса (защита от SSRF). */
    fun isSafeRemoteUrl(url: String): Boolean {
        val host = hostOf(url) ?: return false
        val lower = host.lowercase(Locale.ROOT)
        if (lower == "localhost" || lower.endsWith(".local") || lower.endsWith(".internal")) return false
        if (lower == "127.0.0.1" || lower == "0.0.0.0" || lower == "::1") return false
        if (lower.startsWith("10.") || lower.startsWith("192.168.") || lower.startsWith("169.254.")) return false
        val second = lower.split('.').getOrNull(1)?.toIntOrNull()
        if (lower.startsWith("172.") && second != null && second in 16..31) return false
        return lower.contains('.')
    }
}
