package com.example.data.fielddoc

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.SipagarFirestore
import com.example.training.SandboxTrainingManager
import com.google.firebase.storage.FirebaseStorage
import java.util.concurrent.TimeUnit

/**
 * Worker latar belakang (WorkManager) untuk menyinkronkan antrean Dokumentasi Lapangan
 * berstatus `PENDING_RELAY` ke Firebase Storage dan Cloud Firestore, sehingga sinkronisasi
 * tetap berjalan otomatis meskipun panel Dokumentasi Lapangan sudah ditutup.
 */
class FieldDocSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (SandboxTrainingManager.isSandboxModeActive() ||
            OfficerAuthManager.isDemoSessionActive(applicationContext)
        ) {
            Log.d(TAG, "Mode Demo/Sandbox aktif; WorkManager Dokumentasi Lapangan dilewati.")
            return Result.success()
        }

        return try {
            val db = AppDatabase.getDatabase(applicationContext)
            val dao = db.fieldDocDao()
            val pendingBefore = dao.getPendingRelay()
            if (pendingBefore.isEmpty()) {
                Log.d(TAG, "Tidak ada antrean field_documentations PENDING_RELAY.")
                return Result.success()
            }

            Log.i(TAG, "Memulai WorkManager sync untuk ${pendingBefore.size} dokumentasi lapangan...")
            val firestore = FirestoreHelper.getFirestoreOrThrow(applicationContext)
                .getOrElse { SipagarFirestore.get() }
            val storage = FirebaseStorage.getInstance()
            val syncManager = FieldDocSyncManager(
                dao = dao,
                firestore = firestore,
                storage = storage,
                context = applicationContext
            )

            val docResult = syncManager.syncPendingWithResult()
            syncManager.syncLinksToFirestore()

            if (docResult.allSucceeded) {
                Log.i(TAG, "WorkManager selesai menyinkronkan ${docResult.syncedCount} dokumentasi lapangan.")
                Result.success()
            } else {
                Log.w(
                    TAG,
                    "WorkManager belum tuntas (berhasil=${docResult.syncedCount}, gagal=${docResult.failedCount}, attempt=$runAttemptCount): ${docResult.lastErrorSummary}"
                )
                if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
            }
        } catch (e: Exception) {
            Log.e(TAG, "WorkManager gagal menyinkronkan dokumentasi lapangan: ${e.message}", e)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "FieldDocSyncWorker"
        const val UNIQUE_WORK_NAME = "field_doc_background_sync"
        const val WORK_TAG = "bpbd_field_doc_offline_sync"
        private const val MAX_RETRY_ATTEMPTS = 8

        fun enqueueWhenConnected(context: Context?): Boolean {
            val appCtx = context?.applicationContext ?: return false
            if (SandboxTrainingManager.isSandboxModeActive() ||
                OfficerAuthManager.isDemoSessionActive(appCtx)
            ) {
                return false
            }
            return try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val request = OneTimeWorkRequestBuilder<FieldDocSyncWorker>()
                    .setConstraints(constraints)
                    .addTag(WORK_TAG)
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        15L,
                        TimeUnit.SECONDS
                    )
                    .build()

                WorkManager.getInstance(appCtx).enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.KEEP,
                    request
                )
                Log.i(TAG, "WorkManager [$UNIQUE_WORK_NAME] dijadwalkan (menunggu NetworkType.CONNECTED).")
                true
            } catch (e: Exception) {
                Log.w(TAG, "WorkManager belum diinisialisasi di environment ini: ${e.message}")
                false
            }
        }
    }
}
