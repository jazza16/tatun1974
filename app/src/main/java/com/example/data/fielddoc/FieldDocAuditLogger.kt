package com.example.data.fielddoc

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
 * Pencatat jejak audit untuk modul Dokumentasi Lapangan Real-Time.
 * Menyimpan event secara lokal di `personnel_audit_logs` (Room) dan mengirim
 * salinan non-blocking ke koleksi Firestore `field_doc_audit_logs` saat di luar mode Demo/Sandbox.
 */
object FieldDocAuditLogger {
    private const val TAG = "FieldDocAuditLogger"
    const val COL_AUDIT_LOGS = "field_doc_audit_logs"

    const val ACTION_CREATE = "FIELD_DOC_CREATE"
    const val ACTION_LINK_REPORT = "FIELD_DOC_LINK_REPORT"
    const val ACTION_DELETE = "FIELD_DOC_DELETE"

    suspend fun logCreate(
        context: Context,
        nip: String,
        name: String,
        role: String,
        docId: String,
        incidentId: String,
        kegiatan: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "docId=$docId | incidentId=$incidentId | kegiatan=$kegiatan | ts=$timestamp"
        record(
            context = context,
            action = ACTION_CREATE,
            nip = nip,
            name = name,
            role = role,
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_CREATE,
                "nip" to nip,
                "name" to name,
                "role" to role,
                "docId" to docId,
                "incidentId" to incidentId,
                "kegiatan" to kegiatan,
                "timestamp" to timestamp
            )
        )
    }

    suspend fun logLinkReport(
        context: Context,
        nip: String,
        name: String,
        role: String,
        docId: String,
        reportId: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "docId=$docId | reportId=$reportId | ts=$timestamp"
        record(
            context = context,
            action = ACTION_LINK_REPORT,
            nip = nip,
            name = name,
            role = role,
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_LINK_REPORT,
                "nip" to nip,
                "name" to name,
                "role" to role,
                "docId" to docId,
                "reportId" to reportId,
                "timestamp" to timestamp
            )
        )
    }

    suspend fun logDelete(
        context: Context,
        nip: String,
        name: String,
        role: String,
        docId: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val detail = "docId=$docId | ts=$timestamp"
        record(
            context = context,
            action = ACTION_DELETE,
            nip = nip,
            name = name,
            role = role,
            timestamp = timestamp,
            detail = detail,
            cloudPayload = mapOf(
                "action" to ACTION_DELETE,
                "nip" to nip,
                "name" to name,
                "role" to role,
                "docId" to docId,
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
        // 1. Audit log lokal (Room)
        try {
            val auditDao = AppDatabase.getDatabase(appCtx).auditLogDao()
            auditDao.insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = nip.ifBlank { "UNKNOWN" },
                    name = name.ifBlank { "Petugas BPBD" },
                    role = role.ifBlank { "Petugas" },
                    shift = "Dokumentasi Lapangan",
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

        val authUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (authUser == null) {
            Log.d(TAG, "Audit log cloud ($action) ditunda: sesi Firebase Auth belum aktif.")
            return@withContext
        }

        com.example.security.AppCheckHelper.warmUpTokenAsync(TAG)

        try {
            com.example.data.local.SipagarFirestore.get()
                .collection(COL_AUDIT_LOGS)
                .addWithVersion(cloudPayload)
                .let { task ->
                    com.google.android.gms.tasks.Tasks.await(task)
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengirim audit log cloud ($action): ${e.message}")
        }
    }
}
