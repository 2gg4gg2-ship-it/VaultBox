package com.vaultbox.data.preview

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.vaultbox.worker.PreviewWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreviewScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun schedule(linkId: Long) {
        val request = OneTimeWorkRequestBuilder<PreviewWorker>()
            .setInputData(workDataOf(PreviewWorker.KEY_LINK_ID to linkId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("preview_$linkId", ExistingWorkPolicy.KEEP, request)
    }
}
