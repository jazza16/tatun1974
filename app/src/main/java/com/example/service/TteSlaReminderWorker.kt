package com.example.service

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.TteApprovalRepository
import com.example.model.SignatureRequestRecord
import com.example.model.SignatureRequestStatus
import com.example.security.UserRole
import com.example.util.EOfficeNotificationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Worker latar belakang periodik untuk memantau batas SLA 24 jam pada pengajuan TTE (`signature_requests`).
 * Jika Pejabat/ASN yang sedang login memiliki dokumen berstatus PENDING melebihi 24 jam,
 * worker otomatis mengirim notifikasi pengingat (maks. 1x/hari per dokumen agar tidak spam).
 */
class TteSlaReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val auth = OfficerAuthManager(applicationContext)
            if (!auth.isOfficerLoggedIn()) return Result.success()
            if (auth.isAdminTteNotificationExcludedSession()) return Result.success()

            val officerRole = auth.getOfficerRole()
            if (!UserRole.canSignTte(officerRole)) return Result.success()

            val activeNip = SignatureRequestRecord.normalizeNip(auth.getOfficerBadgeId())
            if (activeNip.isBlank()) return Result.success()

            val now = System.currentTimeMillis()
            val pendingForMe = fetchPendingRequestsForSignatory(activeNip, officerRole)
            val overdue = pendingForMe.filter { it.isSlaOverdue(now) }
            if (overdue.isNotEmpty()) {
                EOfficeNotificationHelper.sendTteSlaOverdueReminderNotification(
                    context = applicationContext,
                    overdueRequests = overdue,
                    signatoryNip = activeNip,
                    nowMillis = now
                )
            }
            Result.success()
        } catch (t: Throwable) {
            Log.w(TAG, "TteSlaReminderWorker dilewati: ${t.message}")
            Result.success()
        }
    }

    private suspend fun fetchPendingRequestsForSignatory(
        activeNip: String,
        activeRole: String
    ): List<SignatureRequestRecord> {
        val signedIn = runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)
        if (signedIn) {
            val cloudResult = runCatching {
                val db = FirestoreHelper.getFirestoreOrThrow(applicationContext).getOrThrow()
                val snap = db.collection(SignatureRequestRecord.COLLECTION_SIGNATURE_REQUESTS)
                    .whereEqualTo("status", SignatureRequestStatus.PENDING)
                    .get()
                    .await()
                snap.documents.mapNotNull { doc ->
                    doc.data?.let { SignatureRequestRecord.fromMap(doc.id, it) }
                }.filter {
                    it.isPending &&
                        it.isIntendedForSignatorySession(
                            activeNip = activeNip,
                            activeRole = activeRole
                        )
                }
            }
            if (cloudResult.isSuccess) {
                return cloudResult.getOrDefault(emptyList())
            }
        }
        // Fallback ke cache lokal TteApprovalRepository saat offline
        return TteApprovalRepository.getInstance(applicationContext)
            .allRequests.value
            .filter {
                it.isPending &&
                    it.isIntendedForSignatorySession(
                        activeNip = activeNip,
                        activeRole = activeRole
                    )
            }
    }

    companion object {
        private const val TAG = "TteSlaReminderWorker"
        private const val UNIQUE_WORK_NAME = "bpbd_tte_sla_24h_reminder_worker"

        fun schedulePeriodic(context: Context) {
            try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .build()
                val request = PeriodicWorkRequestBuilder<TteSlaReminderWorker>(6, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menjadwalkan TteSlaReminderWorker: ${e.message}")
            }
        }
    }
}
