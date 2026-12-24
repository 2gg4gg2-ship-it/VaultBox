package com.vaultbox.app.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.vaultbox.app.data.network.PreviewFetcher
import com.vaultbox.app.data.repository.IdeaRepository
import com.vaultbox.app.data.storage.AttachmentStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Загружает обложку, заголовок и автора для ссылки из коллекции (элемента идеи). */
@HiltWorker
class FetchPreviewWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: IdeaRepository,
    private val fetcher: PreviewFetcher,
    private val attachmentStore: AttachmentStore
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val itemId = inputData.getLong(KEY_ITEM_ID, -1L)
        val url = inputData.getString(KEY_URL)
        if (itemId <= 0 || url.isNullOrBlank()) return Result.failure()
        val item = repository.getItem(itemId) ?: return Result.failure()

        val preview = withContext(Dispatchers.IO) { fetcher.fetch(url) }
        if (preview == null) {
            return if (runAttemptCount < MAX_ATTEMPTS - 1) {
                Result.retry()
            } else {
                repository.markItemFailed(itemId)
                Result.failure()
            }
        }

        val thumbPath = preview.imageUrl?.let { imageUrl ->
            withContext(Dispatchers.IO) { fetcher.downloadBytes(imageUrl) }
                ?.let { attachmentStore.savePreviewImage(it, "item_$itemId") }
        }
        repository.applyItemPreview(itemId, thumbPath, preview.title, preview.author)
        if (item.title.isBlank() && preview.title.isNullOrBlank()) {
            repository.setFallbackTitle(item.ideaId, url)
        }
        return Result.success()
    }

    companion object {
        const val KEY_ITEM_ID = "item_id"
        const val KEY_URL = "url"
        const val UNIQUE_PREFIX = "preview_"
        private const val MAX_ATTEMPTS = 5

        fun enqueue(context: Context, itemId: Long, url: String) {
            val request = OneTimeWorkRequestBuilder<FetchPreviewWorker>()
                .setInputData(workDataOf(KEY_ITEM_ID to itemId, KEY_URL to url))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_PREFIX + "item_" + itemId, ExistingWorkPolicy.REPLACE, request)
        }
    }
}

@HiltWorker
class TrashCleanupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: IdeaRepository
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = runCatching {
        repository.purgeOldTrash(30)
        Result.success()
    }.getOrDefault(Result.retry())

    companion object {
        const val UNIQUE_NAME = "trash_cleanup"
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<TrashCleanupWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
