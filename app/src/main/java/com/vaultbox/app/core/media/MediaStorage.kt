package com.vaultbox.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.vaultbox.app.data.local.entity.AttachmentEntity
import com.vaultbox.app.data.local.entity.AttachmentType
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Копирует входящие content:// URI в приватное хранилище приложения.
 * Нужно, потому что временный URI от приложения-источника может стать недоступен.
 */
@Singleton
class MediaStorage @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context
) {
    private val maxBytes = 200L * 1024 * 1024

    fun copyUriToPrivate(uri: Uri, mime: String): Result<AttachmentEntity> = runCatching {
        val resolver = context.contentResolver
        val type = when {
            mime.startsWith("image/") -> AttachmentType.IMAGE
            mime.startsWith("video/") -> AttachmentType.VIDEO
            mime.startsWith("audio/") -> AttachmentType.AUDIO_NOTE
            else -> AttachmentType.FILE
        }
        val dir = File(context.filesDir, "media").apply { mkdirs() }
        val ext = extensionFor(mime)
        val file = File(dir, "att_${UUID.randomUUID()}.$ext")
        var copied = 0L
        resolver.openInputStream(uri).use { input ->
            if (input == null) error("no_stream")
            FileOutputStream(file).use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    copied += read
                    if (copied > maxBytes) {
                        file.delete()
                        error("too_large")
                    }
                    out.write(buffer, 0, read)
                }
            }
        }
        val name = queryDisplayName(uri)
        AttachmentEntity(
            ideaId = 0,
            type = type,
            path = file.absolutePath,
            mime = mime.ifBlank { "application/octet-stream" },
            sizeBytes = copied,
            createdAt = System.currentTimeMillis()
        ).also { saveThumbnail(file, type, name) }
    }

    fun makeThumbnailFromImage(path: String): String? = runCatching {
        val bitmap = BitmapFactory.decodeFile(path) ?: return null
        val scaled = scale(bitmap, 640)
        val dir = File(context.filesDir, "thumbs").apply { mkdirs() }
        val out = File(dir, "thumb_${UUID.randomUUID()}.webp")
        FileOutputStream(out).use { scaled.compress(Bitmap.CompressFormat.WEBP, 82, it) }
        out.absolutePath
    }.getOrNull()

    private fun saveThumbnail(file: File, type: AttachmentType, name: String?) {
        if (type == AttachmentType.IMAGE) {
            makeThumbnailFromImage(file.absolutePath)
        }
    }

    private fun scale(bitmap: Bitmap, maxSide: Int): Bitmap {
        val longSide = maxOf(bitmap.width, bitmap.height)
        if (longSide <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / longSide
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun extensionFor(mime: String): String = when {
        mime.contains("jpeg") -> "jpg"
        mime.contains("png") -> "png"
        mime.contains("webp") -> "webp"
        mime.contains("gif") -> "gif"
        mime.startsWith("video/mp4") -> "mp4"
        mime.startsWith("video/") -> "vid"
        mime.startsWith("audio/") -> "m4a"
        else -> "bin"
    }

    fun clearThumbCache(): Int {
        val dir = File(context.filesDir, "thumbs")
        val files = dir.listFiles() ?: return 0
        files.forEach { it.delete() }
        return files.size
    }
}
