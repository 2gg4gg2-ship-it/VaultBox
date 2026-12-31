package com.vaultbox.worker

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vaultbox.data.backup.AutoBackup
import com.vaultbox.data.backup.BackupService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val backupService: BackupService,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val saved = AutoBackup.folder(applicationContext) ?: return Result.success()
        val tree = Uri.parse(saved)
        return try {
            val resolver = applicationContext.contentResolver
            val parent = DocumentsContract.buildDocumentUriUsingTree(
                tree,
                DocumentsContract.getTreeDocumentId(tree),
            )
            val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
            val doc = DocumentsContract.createDocument(
                resolver,
                parent,
                "application/zip",
                "${AutoBackup.FILE_PREFIX}$stamp.zip",
            ) ?: return Result.retry()

            backupService.export(doc)
            pruneOldCopies(tree)
            Result.success()
        } catch (e: IOException) {
            Result.retry()
        } catch (e: SecurityException) {
            Result.failure()
        }
    }

    private fun pruneOldCopies(tree: Uri) {
        val resolver = applicationContext.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree),
        )
        val copies = mutableListOf<Pair<String, Long>>()
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                if (name.startsWith(AutoBackup.FILE_PREFIX)) {
                    copies.add(docId to cursor.getLong(2))
                }
            }
        }
        copies
            .sortedByDescending { it.second }
            .drop(AutoBackup.KEEP_COPIES)
            .forEach { (docId, _) ->
                DocumentsContract.deleteDocument(
                    resolver,
                    DocumentsContract.buildDocumentUriUsingTree(tree, docId),
                )
            }
    }
}
