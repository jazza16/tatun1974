package com.example.data.fcm

import android.content.Context
import com.example.util.addWithVersion
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.PersonnelAuditLogEntity
import com.example.training.SandboxTrainingManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pencatat jejak audit untuk modul FCM (`FCM_TOKEN_REGISTER`, `FCM_TOKEN_DEACTIVATE`, `FCM_MESSAGE_RECEIVED`).
 */
object FcmAuditLogger {
    private const val TAG = "FcmAuditLogger"
    const val COL_AUDIT_LOGS = "fcm_audit_logs"

    const val ACTION_TOKEN_REGISTER = "FCM_TOKEN_REGISTER"
    const val ACTION_TOKEN_DEACTIVATE = "FCM_TOKEN_DEACTIVATE"
    const val ACTION_MESSAGE_RECEIVED = "FCM_MESSAGE_RECEIVED"

    suspend fun logTokenRegister(
        context: Context,
        nip: String,
        name: String,
        role: String,
        deviceId: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "deviceId=$deviceId | ts=$timestamp"
        record(
            context = context,
            action = ACTION_TOKEN_REGISTER,
            nip = nip,
            name = name,
            role = role,
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_TOKEN_REGISTER,
                "nip" to nip,
                "deviceId" to deviceId,
                "timestamp" to timestamp
            )
        )
    }

    suspend fun logTokenDeactivate(
        context: Context,
        nip: String,
        name: String,
        role: String,
        deviceId: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "deviceId=$deviceId | ts=$timestamp"
        record(
            context = context,
            action = ACTION_TOKEN_DEACTIVATE,
            nip = nip,
            name = name,
            role = role,
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_TOKEN_DEACTIVATE,
                "nip" to nip,
                "deviceId" to deviceId,
                "timestamp" to timestamp
            )
        )
    }

    suspend fun logMessageReceived(
        context: Context,
        nip: String,
        type: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "type=$type | ts=$timestamp"
        record(
            context = context,
            action = ACTION_MESSAGE_RECEIVED,
            nip = nip,
            name = "Perangkat Petugas",
            role = "FCM",
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_MESSAGE_RECEIVED,
                "nip" to nip,
                "type" to type,
                "timestamp" to timestamp
            )
        )
    }

    private suspend fun record(
        context: Context,
        action: String,
        nip: String,
        name: String,
        role: String,
        timestamp: Long,
        detail: String,
        cloudPayload: Map<String, Any>
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext ?: context
        try {
            AppDatabase.getDatabase(appCtx).auditLogDao().insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = nip.ifBlank { "UNKNOWN" },
                    name = name.ifBlank { "Petugas Pusdalops" },
                    role = role.ifBlank { "Operator" },
                    shift = "FCM Push",
                    action = action,
                    timestamp = timestamp,
                    deviceInfo = detail
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mencatat audit log FCM lokal ($action): ${e.message}")
        }

        if (SandboxTrainingManager.isSandboxModeActive() ||
            OfficerAuthManager.isDemoSessionActive(appCtx)
        ) {
            return@withContext
        }

        // Selalu jaga audit log lokal Room; write cloud hanya dijalankan jika FirebaseAuth aktif
        // dan backend tidak sedang berada pada mode Datastore / offline circuit breaker.
        val isFirebaseSignedIn = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null
        }.getOrDefault(false)
        if (!isFirebaseSignedIn) {
            Log.w(
                TAG,
                "Audit log FCM ($action) disimpan lokal saja: FirebaseAuth belum login sehingga write ke '$COL_AUDIT_LOGS' dilewati."
            )
            return@withContext
        }
        if (FirestoreHelper.isBackendDatastoreModeDetected) {
            Log.w(
                TAG,
                "Audit log FCM ($action) disimpan lokal saja: backend Firestore dalam mode Datastore (FAILED_PRECONDITION)."
            )
            return@withContext
        }

        try {
            val db = FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() ?: return@withContext
            db.collection(COL_AUDIT_LOGS)
                .addWithVersion(cloudPayload)
                .addOnFailureListener { e ->
                    FirestoreHelper.logFirestoreDiagnosticError("fcm_audit_logs.add($action)", e)
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreHelper.logFirestoreDiagnosticError("fcm_audit_logs.add($action)", e)
        }
    }
}
