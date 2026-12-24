package com.vaultbox.app.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.vaultbox.app.core.url.SourceType
import com.vaultbox.app.core.url.UrlParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class PreviewResult(
    val title: String?,
    val author: String?,
    val thumbnailPath: String?
)

/**
 * Загрузка превью ссылки: oEmbed для YouTube/TikTok, OpenGraph/Twitter Cards для остальных.
 * Работает только в фоне, все запросы с таймаутами, лимитом размера и защитой от SSRF.
 */
@Singleton
class PreviewFetcher @Inject constructor(
    private val client: OkHttpClient,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context
) {
    private val browserUa =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

    suspend fun fetch(url: String, sourceType: SourceType): PreviewResult = withContext(Dispatchers.IO) {
        if (!UrlParser.isSafeRemoteUrl(url)) return@withContext PreviewResult(null, null, null)
        when (sourceType) {
            SourceType.YOUTUBE -> fetchYouTube(url)
            SourceType.TIKTOK -> fetchTikTok(url)
            else -> fetchOpenGraph(url)
        }
    }

    private fun fetchYouTube(url: String): PreviewResult {
        val endpoint = "https://www.youtube.com/oembed?url=${java.net.URLEncoder.encode(url, "UTF-8")}&format=json"
        val json = getJson(endpoint)
        val title = json?.optString("title")?.takeIf { it.isNotBlank() }
        val author = json?.optString("author_name")?.takeIf { it.isNotBlank() }
        val thumbUrl = json?.optString("thumbnail_url")?.takeIf { it.isNotBlank() }
            ?: UrlParser.youtubeId(url)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
        val path = thumbUrl?.let { downloadImage(it) }
        return PreviewResult(title, author, path)
    }

    private fun fetchTikTok(url: String): PreviewResult {
        val endpoint = "https://www.tiktok.com/oembed?url=${java.net.URLEncoder.encode(url, "UTF-8")}"
        val json = getJson(endpoint)
        val title = json?.optString("title")?.takeIf { it.isNotBlank() }
        val author = json?.optString("author_name")?.takeIf { it.isNotBlank() }
        val thumbUrl = json?.optString("thumbnail_url")?.takeIf { it.isNotBlank() }
        val path = thumbUrl?.let { downloadImage(it) }
        return PreviewResult(title, author, path)
    }

    private fun fetchOpenGraph(url: String): PreviewResult {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", browserUa)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        val body = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return PreviewResult(null, null, null)
                val finalUrl = response.request.url.toString()
                if (!UrlParser.isSafeRemoteUrl(finalUrl)) return PreviewResult(null, null, null)
                val source = response.body?.source() ?: return PreviewResult(null, null, null)
                source.request(MAX_HTML_BYTES)
                val buffer = source.buffer
                val bytes = buffer.readByteArray(minOf(buffer.size, MAX_HTML_BYTES))
                String(bytes, Charsets.UTF_8)
            }
        } catch (e: Exception) {
            return PreviewResult(null, null, null)
        }
        val title = extractMeta(body, "og:title")
            ?: extractMeta(body, "twitter:title")
            ?: extractTitleTag(body)
        val author = extractMeta(body, "og:site_name") ?: extractMeta(body, "article:author")
        val image = extractMeta(body, "og:image") ?: extractMeta(body, "twitter:image")
        val path = image?.let { downloadImage(it) }
        return PreviewResult(title, author, path)
    }

    private fun getJson(url: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", browserUa)
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                if (body.length > MAX_JSON_CHARS) return null
                JSONObject(body)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun downloadImage(url: String): String? {
        if (!UrlParser.isSafeRemoteUrl(url)) return null
        return try {
            val request = Request.Builder().url(url).header("User-Agent", browserUa).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                if (bytes.size > MAX_IMAGE_BYTES) return null
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                val scaled = scaleDown(bitmap, MAX_THUMB_SIDE)
                val dir = File(context.filesDir, "thumbs").apply { mkdirs() }
                val file = File(dir, "thumb_${UUID.randomUUID()}.webp")
                FileOutputStream(file).use { out ->
                    scaled.compress(Bitmap.CompressFormat.WEBP, 82, out)
                }
                file.absolutePath
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
        val longSide = maxOf(bitmap.width, bitmap.height)
        if (longSide <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / longSide
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun extractMeta(html: String, property: String): String? {
        val pattern = Regex(
            """<meta[^>]+(?:property|name)\s*=\s*["']${Regex.escape(property)}["'][^>]*content\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val reverse = Regex(
            """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]*(?:property|name)\s*=\s*["']${Regex.escape(property)}["']""",
            RegexOption.IGNORE_CASE
        )
        return (pattern.find(html) ?: reverse.find(html))?.groupValues?.getOrNull(1)?.decodeHtml()?.take(200)
    }

    private fun extractTitleTag(html: String): String? =
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)?.decodeHtml()?.trim()?.take(200)

    private fun String.decodeHtml(): String = this
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")

    companion object {
        private const val MAX_HTML_BYTES = 512L * 1024
        private const val MAX_JSON_CHARS = 128 * 1024
        private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
        private const val MAX_THUMB_SIDE = 640
    }
}
