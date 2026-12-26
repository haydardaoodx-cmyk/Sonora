package com.example.core.library.scanner

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.SonoraApplication

/**
 * Background incremental library scanner managed by WorkManager.
 * Emits progress updates so Home and Scanner UI stay responsive while indexing.
 */
class LibraryScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? SonoraApplication)?.container
            ?: return Result.failure()

        return try {
            container.libraryRepository.runIncrementalScan { progress ->
                setProgressAsync(
                    workDataOf(
                        KEY_SCANNED to progress.scanned,
                        KEY_TOTAL to progress.total,
                        KEY_CURRENT_TITLE to progress.currentLabel
                    )
                )
            }
            Result.success()
        } catch (e: SecurityException) {
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Audio permission required")))
        } catch (e: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Scan failed")))
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "sonora_library_incremental_scan"
        const val KEY_SCANNED = "scanned"
        const val KEY_TOTAL = "total"
        const val KEY_CURRENT_TITLE = "current_title"
        const val KEY_ERROR = "error"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<LibraryScanWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
