package com.vaultbox.app.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.vaultbox.app.data.local.entity.PreviewStatus
import com.vaultbox.app.data.network.PreviewFetcher
import com.vaultbox.app.data.repository.IdeaRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class FetchPreviewWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val ideaRepository: IdeaRepository,
    private val previewFetcher: PreviewFetcher
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ideaId = inputData.getLong(KEY_IDEA_ID, -1L)
        if (ideaId <= 0) return Result.failure()
        val idea = ideaRepository.getById(ideaId) ?: return Result.success()
        val url = idea.url ?: return Result.success()

        return try {
            val preview = previewFetcher.fetch(url, idea.sourceType)
            val hasAnything = preview.title != null || preview.author != null || preview.thumbnailPath != null
            ideaRepository.updatePreview(
                id = ideaId,
                status = if (hasAnything) PreviewStatus.OK else PreviewStatus.FAILED,
                title = preview.title,
                author = preview.author,
                thumb = preview.thumbnailPath
            )
            if (hasAnything) Result.success() else if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        } catch (e: Exception) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_IDEA_ID = "idea_id"
        private const val MAX_ATTEMPTS = 5
        private const val UNIQUE_PREFIX = "fetch_preview_"

        fun enqueue(context: Context, ideaId: Long) {
            val request = OneTimeWorkRequestBuilder<FetchPreviewWorker>()
                .setInputData(workDataOf(KEY_IDEA_ID to ideaId))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_PREFIX + ideaId, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
