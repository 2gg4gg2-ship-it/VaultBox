package com.vaultbox.app.core.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val THUMB_PX = 640

/**
 * Копирование медиа из чужих content:// URI в приватное хранилище
 * и генерация миниатюр: для фото — уменьшенная копия, для видео — кадр на секунде 1 (или 0).
 */
@Singleton
class MediaStoreManager @Inject constructor(@ApplicationContext private val context: Context) {

    private val mediaDir: File get() = File(context.filesDir, "media").apply { mkdirs() }
    private val thumbDir: File get() = File(context.filesDir, "thumbs").apply { mkdirs() }

    data class StoredMedia(
        val path: String,
        val mime: String,
        val sizeBytes: Long,
        val thumbPath: String?,
        val durationMs: Long?,
        val displayName: String
    )

    suspend fun importUri(uri: Uri): StoredMedia? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: guessMime(uri.toString())
            val baseName = UUID.randomUUID().toString()
            val target = File(mediaDir, "$baseName.${extensionFor(mime)}")
            var size = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        size += read
                    }
                }
            } ?: return@runCatching null

            val isVideo = mime.startsWith("video/")
            val thumb = when {
                mime.startsWith("image/") -> createImageThumbnail(target, baseName)
                isVideo -> createVideoThumbnail(target, baseName)
                else -> null
            }
            StoredMedia(
                path = target.absolutePath,
                mime = mime,
                sizeBytes = size,
                thumbPath = thumb?.absolutePath,
                durationMs = if (isVideo) readDurationMs(target) else null,
                displayName = displayName(uri)
            )
        }.getOrNull()
    }

    /** Скачивает обложку превью и сохраняет WebP до 640 px по длинной стороне. */
    suspend fun savePreviewImage(bytes: ByteArray, name: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = File(thumbDir, "raw_$name")
            raw.writeBytes(bytes)
            val bitmap = decodeScaled(raw, THUMB_PX)
            raw.delete()
            bitmap?.let { writeWebp(it, name).absolutePath }
        }.getOrNull()
    }

    fun deleteFiles(paths: Collection<String?>) {
        paths.forEach { path ->
            if (!path.isNullOrBlank()) runCatching { File(path).delete() }
        }
    }

    private fun createImageThumbnail(source: File, name: String): File? =
        decodeScaled(source, THUMB_PX)?.let { writeWebp(it, name) }

    private fun createVideoThumbnail(source: File, name: String): File? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(source.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            frame?.let { writeWebp(scaleDown(it, THUMB_PX), name) }
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun readDurationMs(file: File): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun displayName(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull().orEmpty()

    private fun writeWebp(bitmap: Bitmap, name: String): File {
        val out = File(thumbDir, "$name.webp")
        FileOutputStream(out).use { stream ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, stream)
            } else {
                @Suppress("DEPRECATION")
                bitmap.compress(Bitmap.CompressFormat.WEBP, 82, stream)
            }
        }
        return out
    }

    private fun scaleDown(source: Bitmap, maxSize: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxSize) return source
        val ratio = maxSize.toFloat() / longest
        return Bitmap.createScaledBitmap(
            source,
            (source.width * ratio).toInt().coerceAtLeast(1),
            (source.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun decodeScaled(file: File, maxSize: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > maxSize * 2) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, options)
    }.getOrNull()

    /** Копирует файл и миниатюру в новые файлы, чтобы у дубликата не было общих путей с оригиналом. */
    suspend fun copyMedia(path: String?, thumb: String?): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            Pair(path?.let { copyInto(it, mediaDir) }, thumb?.let { copyInto(it, thumbDir) })
        } catch (e: Exception) {
            Pair<String?, String?>(null, null)
        }
    }

    private fun copyInto(source: String, dir: File): String? {
        val file = File(source)
        if (!file.exists()) return null
        val target = File(dir, "${UUID.randomUUID()}.${file.extension}")
        file.copyTo(target)
        return target.absolutePath
    }

    fun cacheSizeBytes(): Long {
        fun size(dir: File): Long = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
        return size(thumbDir)
    }

    fun clearPreviewCache() {
        thumbDir.listFiles()?.forEach { it.delete() }
    }

    private fun extensionFor(mime: String): String = when {
        mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
        mime.contains("png") -> "png"
        mime.contains("webp") -> "webp"
        mime.contains("gif") -> "gif"
        mime.contains("mp4") -> "mp4"
        mime.contains("webm") -> "webm"
        mime.contains("3gpp") -> "3gp"
        else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
    }

    private fun guessMime(name: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "")) ?: "application/octet-stream"
}
