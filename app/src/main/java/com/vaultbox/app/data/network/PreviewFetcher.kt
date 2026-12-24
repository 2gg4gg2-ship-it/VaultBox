package com.vaultbox.app.data.network

import com.vaultbox.app.core.url.SourceType
import com.vaultbox.app.core.url.UrlParser
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class OEmbed(
    val title: String? = null,
    val author_name: String? = null,
    val thumbnail_url: String? = null
)

data class PreviewResult(
    val title: String?,
    val author: String?,
    val imageUrl: String?
)

@Singleton
class PreviewFetcher @Inject constructor(private val client: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val userAgent =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    fun fetch(url: String): PreviewResult? {
        val normalized = UrlParser.normalize(url)
        if (!isSafeUrl(normalized)) return null
        return when (UrlParser.detectSource(normalized)) {
            SourceType.YOUTUBE -> fetchYouTube(normalized)
            SourceType.TIKTOK -> fetchTikTok(normalized)
            else -> fetchOpenGraph(normalized)
        }
    }

    private fun fetchYouTube(url: String): PreviewResult? {
        val oembed = getJson("https://www.youtube.com/oembed?url=${encode(url)}&format=json")
        val id = UrlParser.youtubeId(url)
        val fallback = id?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
        if (oembed == null) return if (fallback != null) PreviewResult(null, null, fallback) else null
        return PreviewResult(oembed.title, oembed.author_name, oembed.thumbnail_url ?: fallback)
    }

    /**
     * Короткие ссылки vt./vm.tiktok.com сначала раскрываем в полный адрес видео:
     * oEmbed по короткой ссылке часто не отвечает. Если oEmbed не дал данных, берём OpenGraph.
     */
    private fun fetchTikTok(url: String): PreviewResult? {
        val resolved = resolveRedirects(url)?.takeIf { isSafeUrl(it) } ?: url
        val oembed = getJson("https://www.tiktok.com/oembed?url=${encode(resolved)}")
        if (oembed != null && (oembed.title != null || oembed.thumbnail_url != null)) {
            return PreviewResult(oembed.title, oembed.author_name, oembed.thumbnail_url)
        }
        return fetchOpenGraph(resolved)
    }

    /** Возвращает итоговый адрес после редиректов. Тело ответа не читается. */
    private fun resolveRedirects(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()
        client.newCall(request).execute().use { response -> response.request.url.toString() }
    }.getOrNull()

    private fun fetchOpenGraph(url: String): PreviewResult? {
        val html = getText(url, maxBytes = 512 * 1024) ?: return null
        val meta = OpenGraphParser.parse(html)
        if (meta.title == null && meta.image == null) return null
        return PreviewResult(meta.title ?: meta.siteName, meta.siteName, meta.image)
    }

    private fun getJson(url: String): OEmbed? {
        val text = getText(url, maxBytes = 128 * 1024) ?: return null
        return runCatching { json.decodeFromString<OEmbed>(text) }.getOrNull()
    }

    private fun getText(url: String, maxBytes: Int): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept-Language", "ru,en;q=0.8")
            .header("Accept", "text/html,application/json;q=0.9,*/*;q=0.8")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            val source = body.source()
            source.request(maxBytes.toLong())
            val buffer = source.buffer
            val bytes = buffer.clone().readByteArray().take(maxBytes).toByteArray()
            String(bytes, Charsets.UTF_8)
        }
    }.getOrNull()

    /** Защита от SSRF: только http/https и только публичные адреса. */
    fun isSafeUrl(url: String): Boolean = runCatching {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
        val addresses = InetAddress.getAllByName(host)
        addresses.none { it.isLoopbackAddress || it.isSiteLocalAddress || it.isLinkLocalAddress || it.isAnyLocalAddress }
    }.getOrDefault(false)

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8")

    /** Скачивает байты обложки с лимитом 2 МБ. */
    fun downloadBytes(url: String): ByteArray? {
        if (!isSafeUrl(url)) return null
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                val source = body.source()
                source.request(2 * 1024 * 1024L)
                source.buffer.clone().readByteArray().take(2 * 1024 * 1024).toByteArray()
            }
        }.getOrNull()
    }
}
