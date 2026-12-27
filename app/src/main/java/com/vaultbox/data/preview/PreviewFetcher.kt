package com.vaultbox.data.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import com.vaultbox.domain.model.SourceType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Загружает обложку ссылки и сохраняет её в приложение как WebP.
 * Возвращает путь к файлу или null, если обложки нет.
 * Сетевые ошибки бросаются как IOException, чтобы WorkManager повторил попытку.
 */
@Singleton
class PreviewFetcher @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    suspend fun fetchCover(linkId: Long, url: String, sourceType: SourceType): String? =
        withContext(Dispatchers.IO) {
            val imageUrl = when (sourceType) {
                SourceType.YOUTUBE -> youtubeThumbnail(url)
                SourceType.TIKTOK -> oembedThumbnail("https://www.tiktok.com/oembed?url=", url)
                else -> ogImage(url)
            } ?: return@withContext null

            val bytes = download(imageUrl) ?: return@withContext null
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            save(linkId, bitmap)
        }

    private fun youtubeThumbnail(url: String): String? {
        val id = YOUTUBE_ID.find(url)?.groupValues?.get(1) ?: return null
        return "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    }

    private fun oembedThumbnail(endpoint: String, url: String): String? {
        val body = readText(endpoint + URLEncoder.encode(url, "UTF-8")) ?: return null
        return JSONObject(body).optString("thumbnail_url").takeIf { it.isNotEmpty() }
    }

    private fun ogImage(pageUrl: String): String? {
        val html = readText(pageUrl, MAX_HTML_BYTES) ?: return null
        val found = OG_IMAGE.find(html)?.groupValues?.get(1)
            ?: OG_IMAGE_REVERSED.find(html)?.groupValues?.get(1)
            ?: return null
        return URL(URL(pageUrl), found).toString()
    }

    private fun readText(url: String, maxBytes: Int = MAX_JSON_BYTES): String? {
        val bytes = readLimited(url, maxBytes) ?: return null
        return String(bytes, Charsets.UTF_8)
    }

    private fun download(url: String): ByteArray? = readLimited(url, MAX_IMAGE_BYTES)

    private fun readLimited(url: String, maxBytes: Int): ByteArray? {
        val connection = open(url)
        try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (out.size() < maxBytes) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, minOf(read, maxBytes - out.size()))
                }
                return out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        val parsed = URL(url)
        if (parsed.protocol != "http" && parsed.protocol != "https") {
            throw IOException("Unsupported protocol")
        }
        if (isPrivateHost(parsed.host)) {
            throw IOException("Private host is blocked")
        }
        val connection = parsed.openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", USER_AGENT)
        return connection
    }

    private fun isPrivateHost(host: String): Boolean {
        val h = host.lowercase()
        return h == "localhost" ||
            h.startsWith("127.") ||
            h.startsWith("10.") ||
            h.startsWith("192.168.") ||
            h.startsWith("169.254.") ||
            h.startsWith("0.") ||
            PRIVATE_172.matches(h)
    }

    private fun save(linkId: Long, source: Bitmap): String {
        val scaled = scaleDown(source, MAX_SIDE_PX)
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val file = File(dir, "link_$linkId.webp")
        file.outputStream().use { out ->
            scaled.compress(webpFormat(), WEBP_QUALITY, out)
        }
        if (scaled !== source) scaled.recycle()
        source.recycle()
        return file.absolutePath
    }

    private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / largest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    @Suppress("DEPRECATION")
    private fun webpFormat(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }

    private companion object {
        const val TIMEOUT_MS = 8_000
        const val MAX_HTML_BYTES = 512 * 1024
        const val MAX_JSON_BYTES = 64 * 1024
        const val MAX_IMAGE_BYTES = 4 * 1024 * 1024
        const val MAX_SIDE_PX = 640
        const val WEBP_QUALITY = 85
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

        val YOUTUBE_ID = Regex("""(?:v=|youtu\.be/|shorts/)([A-Za-z0-9_-]{6,})""")
        val PRIVATE_172 = Regex("""172\.(1[6-9]|2\d|3[01])\..*""")
        val OG_IMAGE = Regex(
            """<meta[^>]+(?:property|name)=["'](?:og|twitter):image(?::src)?["'][^>]*content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE,
        )
        val OG_IMAGE_REVERSED = Regex(
            """<meta[^>]+content=["']([^"']+)["'][^>]*(?:property|name)=["'](?:og|twitter):image(?::src)?["']""",
            RegexOption.IGNORE_CASE,
        )
    }
}
