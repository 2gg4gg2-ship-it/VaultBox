package com.vaultbox.app.data.storage

import com.vaultbox.app.core.storage.MediaStoreManager
import javax.inject.Inject
import javax.inject.Singleton

/** Обёртка над файловым хранилищем: используется воркерами и репозиториями. */
@Singleton
class AttachmentStore @Inject constructor(private val media: MediaStoreManager) {

    suspend fun savePreviewImage(bytes: ByteArray, name: String): String? =
        media.savePreviewImage(bytes, name)

    fun cacheSizeBytes(): Long = media.cacheSizeBytes()
    fun clearPreviewCache() = media.clearPreviewCache()
}
