package com.vaultbox.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vaultbox.data.db.dao.IdeaDao
import com.vaultbox.data.db.dao.IdeaLinkDao
import com.vaultbox.data.preview.PreviewFetcher
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.IOException

@HiltWorker
class PreviewWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val ideaLinkDao: IdeaLinkDao,
    private val ideaDao: IdeaDao,
    private val previewFetcher: PreviewFetcher,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val linkId = inputData.getLong(KEY_LINK_ID, -1L)
        if (linkId < 0) return Result.failure()

        val link = ideaLinkDao.getById(linkId) ?: return Result.failure()
        if (link.thumbnailPath != null) return Result.success()

        val path = try {
            previewFetcher.fetchCover(link.id, link.url, link.sourceType)
        } catch (e: IOException) {
            return if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }

        if (path != null) {
            ideaLinkDao.setThumbnail(link.id, path)
            ideaDao.setThumbnailIfMissing(link.ideaId, path)
        }
        return Result.success()
    }

    companion object {
        const val KEY_LINK_ID = "link_id"
        private const val MAX_ATTEMPTS = 5
    }
}
