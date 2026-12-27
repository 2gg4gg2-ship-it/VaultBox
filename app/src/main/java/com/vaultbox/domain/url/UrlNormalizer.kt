package com.vaultbox.domain.url

import com.vaultbox.domain.model.SourceType
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

data class ParsedLink(
    val originalUrl: String,
    val normalizedUrl: String,
    val sourceType: SourceType,
)

object UrlNormalizer {

    private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{6,}")
    private val TRACKING_KEYS = setOf("si", "feature", "fbclid", "igshid", "gclid", "ref", "ref_src", "t_src")

    fun extractUrls(text: String): List<String> =
        URL_REGEX.findAll(text)
            .map { it.value.trimEnd('.', ',', ')', '!', '?', ';') }
            .toList()

    fun normalize(raw: String): ParsedLink? {
        val trimmed = raw.trim()
        val uri = try {
            URI(trimmed)
        } catch (e: URISyntaxException) {
            return null
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return null

        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return null
        val path = uri.rawPath.orEmpty().trimEnd('/')
        val params = parseQuery(uri.rawQuery)
        val source = detectSource(host)

        val normalized = if (source == SourceType.YOUTUBE) {
            youtubeCanonical(host, path, params) ?: genericCanonical(host, path, params)
        } else {
            genericCanonical(host, path, params)
        }

        return ParsedLink(
            originalUrl = trimmed,
            normalizedUrl = normalized,
            sourceType = source,
        )
    }

    fun detectSource(host: String): SourceType = when (host) {
        "youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be" -> SourceType.YOUTUBE
        "tiktok.com", "vm.tiktok.com", "vt.tiktok.com" -> SourceType.TIKTOK
        "instagram.com" -> SourceType.INSTAGRAM
        "t.me" -> SourceType.TELEGRAM
        "x.com", "twitter.com" -> SourceType.TWITTER_X
        "reddit.com", "redd.it" -> SourceType.REDDIT
        else -> SourceType.WEB
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrEmpty()) return emptyMap()
        return rawQuery.split('&')
            .filter { it.isNotEmpty() }
            .associate { part ->
                part.substringBefore('=') to part.substringAfter('=', "")
            }
    }

    private fun youtubeCanonical(host: String, path: String, params: Map<String, String>): String? {
        val id = when {
            host == "youtu.be" -> path.trimStart('/').substringBefore('/')
            path.startsWith("/shorts/") -> path.removePrefix("/shorts/").substringBefore('/')
            path == "/watch" -> params["v"]
            else -> null
        } ?: return null

        if (!YOUTUBE_ID.matches(id)) return null

        val start = params["t"] ?: params["start"]
        return buildString {
            append("https://www.youtube.com/watch?v=").append(id)
            if (!start.isNullOrEmpty()) append("&t=").append(start)
        }
    }

    private fun genericCanonical(host: String, path: String, params: Map<String, String>): String {
        val kept = params
            .filterKeys { it !in TRACKING_KEYS && !it.startsWith("utm_") }
            .toSortedMap()
        val query = kept.entries.joinToString("&") { "${it.key}=${it.value}" }
        return buildString {
            append("https://").append(host).append(path)
            if (query.isNotEmpty()) append('?').append(query)
        }
    }
}
