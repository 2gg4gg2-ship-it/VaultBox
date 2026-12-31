package com.vaultbox.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.vaultbox.worker.AutoBackupWorker
import java.util.concurrent.TimeUnit

/**
 * Автокопия: раз в неделю ZIP-копия сохраняется в папку, которую выбрал пользователь.
 * Хранятся последние KEEP_COPIES копий, более старые удаляются.
 */
object AutoBackup {
    private const val PREFS = "vaultbox_prefs"
    private const val KEY_FOLDER = "auto_backup_folder"
    private const val WORK_NAME = "auto_backup"
    const val KEEP_COPIES = 4
    const val FILE_PREFIX = "vaultbox-auto-"

    fun folder(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_FOLDER, null)

    fun enable(context: Context, treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(treeUri, flags)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FOLDER, treeUri.toString())
            .apply()

        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun disable(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        val saved = folder(context)
        if (saved != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                context.contentResolver.releasePersistableUriPermission(Uri.parse(saved), flags)
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_FOLDER)
            .apply()
    }
}
