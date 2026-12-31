package com.example.data.shift

import android.content.Context
import com.example.util.addWithVersion
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.data.local.PersonnelAuditLogEntity
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pencatat jejak audit untuk modul Manajemen Shift Petugas Pusdalops.
 * Menyimpan event secara lokal di `personnel_audit_logs` (Room) dan mengirim
 * salinan non-blocking ke koleksi Firestore `shift_audit_logs` saat di luar mode Demo/Sandbox.
 */
object ShiftAuditLogger {
    private const val TAG = "ShiftAuditLogger"
    const val COL_AUDIT_LOGS = "shift_audit_logs"

    const val ACTION_START = "SHIFT_START"
    const val ACTION_CHECKLIST_SAVE = "SHIFT_CHECKLIST_SAVE"
    const val ACTION_SERAH_TERIMA = "SHIFT_SERAH_TERIMA"
    const val ACTION_RESET = "SHIFT_RESET"

    suspend fun logStart(
        context: Context,
        nip: String,
        name: String,
        role: String,
        shiftId: String,
        shiftType: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "shiftId=$shiftId | shiftType=$shiftType | ts=$timestamp"
        record(
            context = context,
            action = ACTION_START,
            nip = nip,
            name = name,
            role = role,
            shiftLabel = shiftType,
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_START,
                "nip" to nip,
                "name" to name,
                "role" to role,
                "shiftId" to shiftId,
                "shiftType" to shiftType,
                "timestamp" to timestamp
            )
        )
    }

    suspend fun logChecklistSave(
        context: Context,
        nip: String,
        name: String,
        role: String,
        checklistId: String,
        shiftId: String,
        checklistType: String,
        allChecksPassed: Boolean,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "checklistId=$checklistId | shiftId=$shiftId | type=$checklistType | allChecksPassed=$allChecksPassed | ts=$timestamp"
        record(
            context = context,
            action = ACTION_CHECKLIST_SAVE,
            nip = nip,
            name = name,
            role = role,
            shiftLabel = "Checklist $checklistType",
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_CHECKLIST_SAVE,
                "nip" to nip,
                "name" to name,
                "role" to role,
                "checklistId" to checklistId,
                "shiftId" to shiftId,
                "checklistType" to checklistType,
                "allChecksPassed" to allChecksPassed,
                "timestamp" to timestamp
            )
        )
    }

    suspend fun logSerahTerima(
        context: Context,
        nip: String,
        name: String,
        role: String,
        shiftId: String,
        keNip: String,
        keName: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "shiftId=$shiftId | keNip=$keNip | keName=$keName | ts=$timestamp"
        record(
            context = context,
            action = ACTION_SERAH_TERIMA,
            nip = nip,
            name = name,
            role = role,
            shiftLabel = "Serah Terima Shift",
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_SERAH_TERIMA,
                "nip" to nip,
                "name" to name,
                "role" to role,
                "shiftId" to shiftId,
                "keNip" to keNip,
                "keName" to keName,
                "timestamp" to timestamp
            )
        )
    }

    suspend fun logReset(
        context: Context,
        nip: String,
        name: String,
        role: String,
        shiftId: String,
        alasan: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "shiftId=$shiftId | alasan=$alasan | ts=$timestamp"
        record(
            context = context,
            action = ACTION_RESET,
            nip = nip,
            name = name,
            role = role,
            shiftLabel = "Reset Shift",
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_RESET,
                "nip" to nip,
                "name" to name,
                "role" to role,
                "shiftId" to shiftId,
                "alasan" to alasan,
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
        shiftLabel: String,
        timestamp: Long,
        detail: String,
        cloudPayload: Map<String, Any>
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext ?: context
        // 1. Audit log lokal (Room)
        try {
            val auditDao = AppDatabase.getDatabase(appCtx).auditLogDao()
            auditDao.insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = nip.ifBlank { "UNKNOWN" },
                    name = name.ifBlank { "Petugas Pusdalops" },
                    role = role.ifBlank { "Operator" },
                    shift = shiftLabel,
                    action = action,
                    timestamp = timestamp,
                    deviceInfo = detail
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mencatat audit log lokal ($action): ${e.message}")
        }

        // 2. Audit log cloud (Firestore) - lewati di mode Demo/Sandbox
        if (SandboxTrainingManager.isSandboxModeActive() ||
            OfficerAuthManager.isDemoSessionActive(appCtx)
        ) {
            return@withContext
        }

        runCatching {
            com.example.data.local.SipagarFirestore.get()
                .collection(COL_AUDIT_LOGS)
                .addWithVersion(cloudPayload)
        }.onFailure { e ->
            Log.w(TAG, "Gagal mengirim audit log cloud ($action): ${e.message}")
        }
    }
}
