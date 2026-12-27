package com.example.core.companion

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker that writes timestamped JSON backups of all user data
 * (ratings, favorites, tags, moods, notes, bookmarks, playlists, EQ, lyrics, play events)
 * into a user-picked SAF folder via [DocumentsContract], keeping the 5 newest backups.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settingsRepo = SettingsRepository(applicationContext)
        val settings = settingsRepo.settingsFlow.first()
        if (!settings.autoBackupEnabled || settings.backupFolderTreeUri.isBlank()) {
            return Result.success()
        }
        val db = SonoraDatabase.build(applicationContext)
        return try {
            val wrote = writeBackupToSafFolder(
                context = applicationContext,
                database = db,
                settingsRepo = settingsRepo,
                treeUriString = settings.backupFolderTreeUri
            )
            if (wrote != null) Result.success() else Result.retry()
        } finally {
            db.close()
        }
    }

    companion object {
        private const val WORK_NAME = "sonora_auto_backup"
        private const val FILE_PREFIX = "sonora-backup-"
        private const val FILE_SUFFIX = ".json"
        private const val MAX_KEPT_BACKUPS = 5

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        suspend fun writeBackupToSafFolder(
            context: Context,
            database: SonoraDatabase,
            settingsRepo: SettingsRepository,
            treeUriString: String
        ): String? = withContext(Dispatchers.IO) {
            if (treeUriString.isBlank()) return@withContext null
            val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return@withContext null
            val resolver = context.contentResolver
            val settings = settingsRepo.settingsFlow.first()
            val json = BackupManager.exportJson(database, settings.themeConfig)
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val fileName = "$FILE_PREFIX$stamp$FILE_SUFFIX"

            val parentDocId = runCatching {
                DocumentsContract.getTreeDocumentId(treeUri)
            }.getOrNull() ?: return@withContext null

            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = runCatching {
                DocumentsContract.createDocument(resolver, parentDocUri, "application/json", fileName)
            }.getOrNull() ?: return@withContext null

            val wrote = runCatching {
                resolver.openOutputStream(createdUri, "wt")?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("Cannot open backup output stream")
                true
            }.getOrDefault(false)

            if (!wrote) {
                runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
                return@withContext null
            }

            pruneOldBackups(resolver, treeUri, parentDocId)
            settingsRepo.setLastBackupMs(System.currentTimeMillis())
            fileName
        }

        private fun pruneOldBackups(
            resolver: android.content.ContentResolver,
            treeUri: Uri,
            parentDocId: String
        ) {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            val backups = mutableListOf<Triple<String, String, Long>>()
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    while (cursor.moveToNext()) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                        val mod = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                        if (!docId.isNullOrBlank() && name != null && name.startsWith(FILE_PREFIX) && name.endsWith(FILE_SUFFIX)) {
                            backups.add(Triple(docId, name, mod))
                        }
                    }
                }
            }
            if (backups.size > MAX_KEPT_BACKUPS) {
                backups
                    .sortedByDescending { it.third }
                    .drop(MAX_KEPT_BACKUPS)
                    .forEach { (docId, _, _) ->
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        runCatching { DocumentsContract.deleteDocument(resolver, docUri) }
                    }
            }
        }
    }
}
