package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.DibiExportAuditDao
import com.example.data.local.DibiExportAuditEntity
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.model.CrossModuleOpsSnapshot
import com.example.model.DibiExportFormat
import com.example.model.DibiExportPayload
import com.example.model.DibiHazardCode
import com.example.model.DibiSatuDataMapper
import com.example.model.MukomukoKemendagriCodeCatalog
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class DibiGeneratedExportResult(
    val auditEntity: DibiExportAuditEntity,
    val content: String,
    val file: File
)

class DibiSatuDataExportManager(
    private val dao: DibiExportAuditDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    fun observeExports(): Flow<List<DibiExportAuditEntity>> = dao.observeExports()

    fun buildPayloadFromSnapshot(
        snapshot: CrossModuleOpsSnapshot,
        incidentId: String,
        districtName: String,
        hazard: DibiHazardCode,
        officerNip: String
    ): DibiExportPayload {
        val now = System.currentTimeMillis()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return DibiExportPayload(
            incidentId = incidentId.ifBlank { "ACTIVE_INCIDENT" },
            incidentName = snapshot.incidentName.ifBlank { "Operasi Kebencanaan Mukomuko" },
            disasterStatus = snapshot.disasterStatus.ifBlank { "Kondusif" },
            hazardCode = hazard.code,
            hazardLabel = hazard.label,
            districtCode = MukomukoKemendagriCodeCatalog.resolveDistrictCode(districtName),
            districtName = districtName.ifBlank { MukomukoKemendagriCodeCatalog.REGENCY_NAME },
            eventDateIso = sdf.format(Date(now)),
            activeShelters = snapshot.totalShelters,
            activeMissingPersons = snapshot.rflActiveMissingCount,
            reunitedPersons = snapshot.rflReunitedCount,
            sarFoundVictims = snapshot.sarTotalVictimFoundCount,
            vulnerableResidentsRegistered = snapshot.vulnerableEvacTotalCount,
            jitupasnaDamageItems = snapshot.jitupasnaDamageCount,
            jitupasnaLossItems = snapshot.jitupasnaLossCount,
            jitupasnaDamageRupiah = snapshot.jitupasnaDamageRupiah,
            jitupasnaLossRupiah = snapshot.jitupasnaLossRupiah,
            r3pProgramCount = snapshot.r3pProgramCount,
            huntapCompletedUnits = snapshot.huntapCompletedUnitCount,
            huntapTargetUnits = snapshot.huntapTargetUnitCount,
            destanaCount = snapshot.destanaCount,
            spabCount = snapshot.spabCount,
            ewsSensorCount = snapshot.ewsTotalSensors,
            activeRoadBlocksCount = snapshot.activeRoadBlocksCount,
            exportedByNip = officerNip.take(40),
            exportedAtMillis = now
        )
    }

    suspend fun generateAndAuditExport(
        context: Context,
        payload: DibiExportPayload,
        format: DibiExportFormat,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<DibiGeneratedExportResult> {
        DibiSatuDataMapper.validatePayload(payload, officerRole)
            .onFailure { return Result.failure(it) }

        val content = when (format) {
            DibiExportFormat.JSON_SATUDATA -> DibiSatuDataMapper.toJson(payload)
            DibiExportFormat.CSV_EXCEL_DIBI -> DibiSatuDataMapper.toCsv(payload)
            DibiExportFormat.XML_DIBI_BNPB -> DibiSatuDataMapper.toXml(payload)
        }
        val bytes = content.toByteArray(Charsets.UTF_8)
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

        val exportDir = File(context.cacheDir, "dibi_exports").apply { if (!exists()) mkdirs() }
        val exportId = "DIBI-${System.currentTimeMillis().toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val file = File(exportDir, "${exportId}_${payload.districtCode.replace(".", "")}.${format.extension}")
        file.writeBytes(bytes)

        val summary = "Shelter:${payload.activeShelters} • RFL:${payload.activeMissingPersons}/${payload.reunitedPersons} • Dmg:${payload.jitupasnaDamageItems} • Loss:${payload.jitupasnaLossItems} • R3P:${payload.r3pProgramCount}"
        val audit = DibiExportAuditEntity(
            exportId = exportId,
            incidentId = payload.incidentId,
            mapperVersion = payload.mapperVersion,
            formatCode = format.code,
            kemendagriCode = payload.districtCode,
            districtName = payload.districtName,
            hazardCode = payload.hazardCode,
            recordSummaryNonPii = summary,
            sha256Checksum = sha256,
            fileSizeBytes = bytes.size,
            exportedByName = officerName.ifBlank { "Petugas BPBD" },
            exportedByNip = officerNip.take(40),
            exportedByRole = officerRole,
            exportedAt = payload.exportedAtMillis,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.insertExportLog(audit)
        attemptRelay(context)
        return Result.success(DibiGeneratedExportResult(audit, content, file))
    }

    private suspend fun attemptRelay(context: Context?) {
        val isDemo = context != null &&
            (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive())
        if (!isDemo) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Relay audit DIBI tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (log in runCatching { dao.getPendingExports() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_DIBI_AUDIT).document(log.exportId)
                    .setMergeWithVersion(buildFirestoreMap(log)).await()
                dao.updateSyncStatus(log.exportId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sync audit DIBI ${log.exportId}: ${e.message}")
            }
        }
        return synced
    }

    companion object {
        private const val TAG = "DibiSatuDataExport"
        const val COL_DIBI_AUDIT = "dibi_export_audit_logs"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun buildFirestoreMap(e: DibiExportAuditEntity): Map<String, Any> = mapOf(
            "exportId" to e.exportId,
            "incidentId" to e.incidentId,
            "mapperVersion" to e.mapperVersion,
            "formatCode" to e.formatCode,
            "kemendagriCode" to e.kemendagriCode,
            "districtName" to e.districtName,
            "hazardCode" to e.hazardCode,
            "recordSummaryNonPii" to e.recordSummaryNonPii,
            "sha256Checksum" to e.sha256Checksum,
            "fileSizeBytes" to e.fileSizeBytes,
            "exportedByName" to e.exportedByName,
            "exportedByNip" to e.exportedByNip,
            "exportedByRole" to e.exportedByRole,
            "exportedAt" to e.exportedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun createDefault(context: Context): DibiSatuDataExportManager {
            val appCtx = context.applicationContext ?: context
            val db = AppDatabase.getInstance(appCtx)
            return DibiSatuDataExportManager(
                dao = db.dibiExportAuditDao(),
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
