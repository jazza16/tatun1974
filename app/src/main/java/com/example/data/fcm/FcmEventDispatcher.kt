package com.example.data.fcm

import android.content.Context
import com.example.util.addWithVersion
import android.util.Log
import com.example.data.local.OfficerAuthManager
import com.example.data.shift.PUSShiftsEntity
import com.example.training.SandboxTrainingManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Dispatcher event FCM sisi klien (tanpa server key di aplikasi).
 * Mengantrekan dokumen permintaan push ke koleksi Firestore `fcm_notification_requests`
 * agar diproses oleh Cloud Function server-side yang membaca `fcm_tokens` target.
 */
object FcmEventDispatcher {
    private const val TAG = "FcmEventDispatcher"
    const val COL_REQUESTS = "fcm_notification_requests"

    suspend fun queueChecklistFailedAlert(
        context: Context,
        shift: PUSShiftsEntity,
        failedCount: Int,
        warnings: List<String>
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext ?: context
        if (failedCount <= 0) return@withContext
        if (SandboxTrainingManager.isSandboxModeActive() ||
            OfficerAuthManager.isDemoSessionActive(appCtx)
        ) {
            return@withContext
        }
        val isSignedIn = runCatching { FirebaseAuth.getInstance().currentUser != null }
            .getOrDefault(false)
        if (!isSignedIn) return@withContext

        val payload = mapOf(
            "type" to "CHECKLIST_FAILED",
            "channelId" to FcmNotificationChannels.CH_CHECKLIST_FAILED,
            "priority" to "NORMAL",
            "targetRoles" to listOf("Kalaksa", "Manajer"),
            "title" to "Checklist Kesiapan Gagal",
            "body" to "${shift.petugasName} — $failedCount item gagal. Segera tindak lanjut.",
            "deepLink" to "sipagar://checklist/${shift.shiftId}",
            "shiftId" to shift.shiftId,
            "petugasNip" to shift.petugasNip,
            "petugasName" to shift.petugasName,
            "failedCount" to failedCount,
            "warnings" to warnings,
            "status" to "PENDING",
            "createdAt" to System.currentTimeMillis()
        )

        try {
            val db = com.example.data.local.FirestoreHelper.getFirestoreOrThrow().getOrNull()
                ?: return@withContext
            db.collection(COL_REQUESTS)
                .addWithVersion(payload)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengantrekan alert FCM checklist gagal: ${e.message}")
        }
    }
}
