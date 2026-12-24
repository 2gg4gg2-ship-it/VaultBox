package com.vaultbox.app.core.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Копирование вложений из чужих content:// URI в приватное хранилище + генерация миниатюр. */
@Singleton
class MediaStoreManager @Inject constructor(@ApplicationContext private val context: Context) {

    private val mediaDir: File get() = File(context.filesDir, "media").apply { mkdirs() }
    private val thumbDir: File get() = File(context.filesDir, "thumbs").apply { mkdirs() }

    data class StoredMedia(val path: String, val mime: String, val sizeBytes: Long, val thumbPath: String?)

    suspend fun importUri(uri: Uri): StoredMedia? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: guessMime(uri.toString())
            val ext = extensionFor(mime)
            val target = File(mediaDir, "${UUID.randomUUID()}.$ext")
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
            val thumb = if (mime.startsWith("image/")) createThumbnail(target) else null
            StoredMedia(target.absolutePath, mime, size, thumb?.absolutePath)
        }.getOrNull()
    }

    /** Скачивает обложку превью и сохраняет WebP до 640 px по длинной стороне. */
    suspend fun savePreviewImage(bytes: ByteArray, name: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = File(thumbDir, "raw_$name")
            raw.writeBytes(bytes)
            val bitmap = decodeScaled(raw, 640) ?: run { raw.delete(); return@runCatching null }
            val out = File(thumbDir, "$name.webp")
            FileOutputStream(out).use { stream ->
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, stream)
                } else {
                    @Suppress("DEPRECATION")
                    bitmap.compress(Bitmap.CompressFormat.WEBP, 82, stream)
                }
            }
            bitmap.recycle()
            raw.delete()
            out.absolutePath
        }.getOrNull()
    }

    private fun createThumbnail(source: File): File? {
        val bitmap = decodeScaled(source, 640) ?: return null
        val out = File(thumbDir, "${source.nameWithoutExtension}.webp")
        FileOutputStream(out).use { stream ->
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, stream)
            } else {
                @Suppress("DEPRECATION")
                bitmap.compress(Bitmap.CompressFormat.WEBP, 82, stream)
            }
        }
        bitmap.recycle()
        return out
    }

    private fun decodeScaled(file: File, maxSize: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        var longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > maxSize * 2) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, options)
    }.getOrNull()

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
