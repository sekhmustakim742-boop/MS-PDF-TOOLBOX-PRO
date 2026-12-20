package com.example.core.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.database.AppDatabase
import com.example.core.storage.PreferencesRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first

class BackupSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val user = Firebase.auth.currentUser ?: return Result.success()
        val prefsRepo = PreferencesRepository(applicationContext)
        val prefs = prefsRepo.prefsFlow.first()
        if (!prefs.autoBackupEnabled) return Result.success()

        val db = AppDatabase.getInstance(applicationContext)
        val repo = CloudBackupRepository(applicationContext)

        repo.syncUserProfile(
            displayName = user.displayName ?: "MS PDF User",
            autoBackupEnabled = true,
            defaultQuality = prefs.defaultQuality,
            defaultPageSize = prefs.defaultPageSize,
            preferredLanguage = prefs.languageCode
        )

        val docs = db.documentDao().observeActiveDocuments().first()
        var anyFailure = false
        docs.take(25).forEach { doc ->
            val res = repo.backupDocumentMetadata(doc, "Synced via WorkManager")
            if (res.isFailure) anyFailure = true
        }
        prefsRepo.setLastBackupTime(System.currentTimeMillis())
        return if (anyFailure) Result.retry() else Result.success()
    }

    companion object {
        private const val WORK_NAME = "ms_pdf_cloud_metadata_sync"

        fun enqueueIfConsented(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<BackupSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}
