package com.example.data.fcm

import android.content.Context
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

        runCatching {
            FirestoreHelper.getFirestoreOrThrow().getOrNull()
                ?.collection(COL_AUDIT_LOGS)
                ?.add(cloudPayload)
        }.onFailure { e ->
            Log.w(TAG, "Gagal mencatat audit log FCM cloud ($action): ${e.message}")
        }
    }
}
