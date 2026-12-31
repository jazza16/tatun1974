package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.ClusteredOpdDao
import com.example.data.local.ExternalBkoLogEntity
import com.example.data.local.ExternalClusterAccountEntity
import com.example.data.local.ExternalClusterPortalDao
import com.example.data.local.ExternalClusterTaskEntity
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.model.BkoDeploymentStatus
import com.example.model.ExternalAccountApprovalStatus
import com.example.model.ExternalClusterEvaluator
import com.example.model.ExternalClusterRole
import com.example.model.ExternalTaskStatus
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class ExternalClusterPortalManager(
    private val dao: ExternalClusterPortalDao,
    private val opdDao: ClusteredOpdDao? = null,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    fun observeAccounts(): Flow<List<ExternalClusterAccountEntity>> = dao.observeAccounts()
    fun observeTasks(): Flow<List<ExternalClusterTaskEntity>> = dao.observeTasks()
    fun observeBkoLogs(): Flow<List<ExternalBkoLogEntity>> = dao.observeBkoLogs()

    suspend fun ensureSeededDefaults() {
        val now = System.currentTimeMillis()
        if (dao.countAccounts() == 0) {
            dao.insertAccountsIfAbsent(
                listOf(
                    ExternalClusterAccountEntity(
                        accountId = "EXT-ACC-BASARNAS-01",
                        agencyName = "Basarnas Pos SAR Bengkulu / Mukomuko",
                        externalRoleCode = ExternalClusterRole.EKSTERNAL_BASARNAS.code,
                        clusterScope = "SAR_BASARNAS",
                        liaisonName = "Tim Penghubung SAR (Simulasi)",
                        liaisonBadgeMasked = "****1024",
                        phoneMasked = "****8821",
                        skApprovalRef = "SIMULASI-SKPDB/001",
                        approvalStatus = ExternalAccountApprovalStatus.APPROVED.code,
                        approvedByNip = "SISTEM",
                        approvedByName = "Seed Simulasi",
                        isSimulation = true,
                        createdAt = now,
                        updatedAt = now,
                        syncStatus = STATUS_SENT_CLOUD
                    ),
                    ExternalClusterAccountEntity(
                        accountId = "EXT-ACC-PMI-02",
                        agencyName = "PMI Kabupaten Mukomuko",
                        externalRoleCode = ExternalClusterRole.EKSTERNAL_PMI.code,
                        clusterScope = "KEMANUSIAAN_PMI",
                        liaisonName = "Relawan RFL & Medis PMI (Simulasi)",
                        liaisonBadgeMasked = "****2209",
                        phoneMasked = "****4410",
                        skApprovalRef = "SIMULASI-SKPDB/002",
                        approvalStatus = ExternalAccountApprovalStatus.PENDING.code,
                        approvedByNip = "",
                        approvedByName = "",
                        isSimulation = true,
                        createdAt = now,
                        updatedAt = now,
                        syncStatus = STATUS_SENT_CLOUD
                    )
                )
            )
        }
        if (dao.countTasks() == 0) {
            dao.insertTasksIfAbsent(
                listOf(
                    ExternalClusterTaskEntity(
                        taskId = "EXT-TSK-01",
                        incidentId = "ACTIVE_INCIDENT",
                        sourceCoordinationId = "",
                        title = "Penyisiran Grid SAR A-1 DAS Air Manjunto",
                        description = "Konfirmasi tim perahu karet & update status temuan grid secara terbatas (non-PII).",
                        clusterScope = "SAR_BASARNAS",
                        assignedAgency = "Basarnas",
                        priority = "DARURAT",
                        statusCode = ExternalTaskStatus.IN_PROGRESS.code,
                        progressNote = "Simulasi baseline: 1 tim perahu LCR siaga di titik kumpul.",
                        bkoPersonnelCount = 6,
                        spmtNumber = "SIM-SPMT-SAR-01",
                        isSimulation = true,
                        updatedByName = "Seed Simulasi",
                        updatedByNip = "",
                        updatedByRole = "Operator Pusdalops",
                        createdAt = now,
                        updatedAt = now,
                        syncStatus = STATUS_SENT_CLOUD
                    )
                )
            )
        }
        if (dao.countBkoLogs() == 0) {
            val todayIso = todayIsoWib(now)
            dao.insertBkoLogsIfAbsent(
                listOf(
                    ExternalBkoLogEntity(
                        bkoId = "EXT-BKO-01",
                        incidentId = "ACTIVE_INCIDENT",
                        agencyName = "Kodim 0428/Mukomuko (TNI)",
                        externalRoleCode = ExternalClusterRole.EKSTERNAL_TNI_POLRI.code,
                        spmtNumber = "SIM-BKO/0428/2026",
                        personnelCount = 12,
                        commanderNameMasked = "D*** P***",
                        deploymentSector = "Posko Utama & Dapur Umum",
                        statusCode = BkoDeploymentStatus.ACTIVE_BKO.code,
                        startDateIso = todayIso,
                        endDateIso = "",
                        isSimulation = true,
                        recordedByName = "Seed Simulasi",
                        recordedByNip = "",
                        recordedByRole = "Operator Pusdalops",
                        createdAt = now,
                        updatedAt = now,
                        syncStatus = STATUS_SENT_CLOUD
                    )
                )
            )
        }
    }

    suspend fun pullFromOpdCoordinations(
        incidentId: String,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<Int> {
        if (!ExternalClusterEvaluator.canManageExternalClusterTask(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin impor tugas OPD."))
        }
        val opds = opdDao?.observeAllCoordinations()?.first().orEmpty()
        if (opds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Belum ada koordinasi OPD pada Tab 9 untuk ditarik."))
        }
        val existingIds = dao.observeTasks().first().map { it.sourceCoordinationId }.toSet()
        var imported = 0
        val now = System.currentTimeMillis()
        opds.forEach { coord ->
            if (coord.coordinationId in existingIds) return@forEach
            val task = ExternalClusterTaskEntity(
                taskId = "EXT-IMP-${coord.coordinationId.takeLast(8)}-${UUID.randomUUID().toString().take(4).uppercase()}",
                incidentId = incidentId.ifBlank { "ACTIVE_INCIDENT" },
                sourceCoordinationId = coord.coordinationId,
                title = coord.taskTitle.take(120),
                description = coord.description.take(400),
                clusterScope = coord.clusterName.ifBlank { "OPD_TEKNIS" },
                assignedAgency = coord.assignedAgency.ifBlank { "OPD Terkait" },
                priority = coord.priority.ifBlank { "TINGGI" },
                statusCode = if (coord.status.equals("SELESAI", true)) {
                    ExternalTaskStatus.COMPLETED.code
                } else {
                    ExternalTaskStatus.ASSIGNED.code
                },
                progressNote = "Diimpor dari Koordinasi OPD (Tab 9).",
                bkoPersonnelCount = 0,
                spmtNumber = "",
                isSimulation = false,
                updatedByName = officerName.ifBlank { "Petugas BPBD" },
                updatedByNip = officerNip.take(40),
                updatedByRole = officerRole,
                createdAt = now,
                updatedAt = now,
                syncStatus = STATUS_PENDING_RELAY
            )
            dao.upsertTask(task)
            imported++
        }
        if (imported > 0) attemptRelay(context)
        return Result.success(imported)
    }

    suspend fun registerExternalAccount(
        agencyName: String,
        role: ExternalClusterRole,
        liaisonName: String,
        liaisonBadgeRaw: String,
        phoneRaw: String,
        isSimulation: Boolean,
        officerRole: String,
        context: Context? = null
    ): Result<ExternalClusterAccountEntity> {
        ExternalClusterEvaluator.validateAccountInput(agencyName, liaisonName, officerRole)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val entity = ExternalClusterAccountEntity(
            accountId = "EXT-ACC-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(3).uppercase()}",
            agencyName = agencyName.trim().take(120),
            externalRoleCode = role.code,
            clusterScope = role.defaultClusterScope,
            liaisonName = liaisonName.trim().take(100),
            liaisonBadgeMasked = ExternalClusterEvaluator.maskBadgeOrPhone(liaisonBadgeRaw),
            phoneMasked = ExternalClusterEvaluator.maskBadgeOrPhone(phoneRaw),
            skApprovalRef = "",
            approvalStatus = ExternalAccountApprovalStatus.PENDING.code,
            approvedByNip = "",
            approvedByName = "",
            isSimulation = isSimulation,
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertAccount(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun updateAccountApproval(
        accountId: String,
        targetStatus: ExternalAccountApprovalStatus,
        skApprovalRef: String,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<ExternalClusterAccountEntity> {
        if (!ExternalClusterEvaluator.canApproveExternalAccount(officerRole)) {
            return Result.failure(SecurityException("RBAC: Persetujuan/pencabutan akun eksternal khusus Manajer/Kalaksa/Admin."))
        }
        val current = dao.getAccountById(accountId)
            ?: return Result.failure(IllegalArgumentException("Akun eksternal tidak ditemukan."))
        val updated = current.copy(
            approvalStatus = targetStatus.code,
            skApprovalRef = skApprovalRef.trim().ifBlank { current.skApprovalRef }.take(80),
            approvedByNip = officerNip.take(40),
            approvedByName = officerName.ifBlank { "Pejabat BPBD" }.take(100),
            updatedAt = System.currentTimeMillis(),
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertAccount(updated)
        attemptRelay(context)
        return Result.success(updated)
    }

    suspend fun createTask(
        incidentId: String,
        title: String,
        description: String,
        clusterScope: String,
        assignedAgency: String,
        priority: String,
        bkoPersonnelCount: Int,
        spmtNumber: String,
        isSimulation: Boolean,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<ExternalClusterTaskEntity> {
        ExternalClusterEvaluator.validateTaskInput(title, assignedAgency, bkoPersonnelCount, officerRole)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val entity = ExternalClusterTaskEntity(
            taskId = "EXT-TSK-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(3).uppercase()}",
            incidentId = incidentId.ifBlank { "ACTIVE_INCIDENT" },
            sourceCoordinationId = "",
            title = title.trim().take(120),
            description = description.trim().take(400),
            clusterScope = clusterScope.trim().ifBlank { "OPD_TEKNIS" },
            assignedAgency = assignedAgency.trim().take(120),
            priority = priority.trim().ifBlank { "TINGGI" },
            statusCode = ExternalTaskStatus.ASSIGNED.code,
            progressNote = "",
            bkoPersonnelCount = bkoPersonnelCount.coerceIn(0, 5000),
            spmtNumber = spmtNumber.trim().take(80),
            isSimulation = isSimulation,
            updatedByName = officerName.ifBlank { "Petugas BPBD" },
            updatedByNip = officerNip.take(40),
            updatedByRole = officerRole,
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertTask(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun updateTaskStatus(
        taskId: String,
        targetStatus: ExternalTaskStatus,
        progressNote: String,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<ExternalClusterTaskEntity> {
        if (!ExternalClusterEvaluator.canManageExternalClusterTask(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin update disposisi eksternal."))
        }
        val current = dao.getTaskById(taskId)
            ?: return Result.failure(IllegalArgumentException("Tugas eksternal tidak ditemukan."))
        val from = ExternalTaskStatus.fromCode(current.statusCode)
        if (!ExternalClusterEvaluator.canTransitionTaskStatus(from, targetStatus)) {
            return Result.failure(IllegalStateException("Transisi status ${from.label} → ${targetStatus.label} tidak diizinkan."))
        }
        val updated = current.copy(
            statusCode = targetStatus.code,
            progressNote = progressNote.trim().ifBlank { current.progressNote }.take(400),
            updatedByName = officerName.ifBlank { "Petugas" },
            updatedByNip = officerNip.take(40),
            updatedByRole = officerRole,
            updatedAt = System.currentTimeMillis(),
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertTask(updated)
        attemptRelay(context)
        return Result.success(updated)
    }

    suspend fun recordBkoLog(
        incidentId: String,
        agencyName: String,
        role: ExternalClusterRole,
        spmtNumber: String,
        personnelCount: Int,
        commanderRawName: String,
        deploymentSector: String,
        isSimulation: Boolean,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<ExternalBkoLogEntity> {
        ExternalClusterEvaluator.validateBkoLogInput(agencyName, spmtNumber, personnelCount, officerRole)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val maskedCommander = commanderRawName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { if (it.length <= 1) "*" else "${it.first().uppercaseChar()}***" }
            .ifBlank { "-" }
        val entity = ExternalBkoLogEntity(
            bkoId = "EXT-BKO-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(3).uppercase()}",
            incidentId = incidentId.ifBlank { "ACTIVE_INCIDENT" },
            agencyName = agencyName.trim().take(120),
            externalRoleCode = role.code,
            spmtNumber = spmtNumber.trim().take(80),
            personnelCount = personnelCount.coerceIn(1, 5000),
            commanderNameMasked = maskedCommander,
            deploymentSector = deploymentSector.trim().ifBlank { "Posko Utama" }.take(120),
            statusCode = BkoDeploymentStatus.ACTIVE_BKO.code,
            startDateIso = todayIsoWib(now),
            endDateIso = "",
            isSimulation = isSimulation,
            recordedByName = officerName.ifBlank { "Petugas BPBD" },
            recordedByNip = officerNip.take(40),
            recordedByRole = officerRole,
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertBkoLog(entity)
        attemptRelay(context)
        return Result.success(entity)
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
                Log.w(TAG, "Relay klaster eksternal tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (acc in runCatching { dao.getPendingAccounts() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_ACCOUNTS).document(acc.accountId)
                    .setMergeWithVersion(buildAccountMap(acc)).await()
                dao.updateAccountSyncStatus(acc.accountId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sync akun eksternal: ${e.message}")
            }
        }
        for (task in runCatching { dao.getPendingTasks() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_TASKS).document(task.taskId)
                    .setMergeWithVersion(buildTaskMap(task)).await()
                dao.updateTaskSyncStatus(task.taskId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sync tugas eksternal: ${e.message}")
            }
        }
        for (bko in runCatching { dao.getPendingBkoLogs() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_BKO_LOGS).document(bko.bkoId)
                    .setMergeWithVersion(buildBkoMap(bko)).await()
                dao.updateBkoSyncStatus(bko.bkoId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sync BKO eksternal: ${e.message}")
            }
        }
        return synced
    }

    companion object {
        private const val TAG = "ExternalClusterPortal"
        const val COL_ACCOUNTS = "external_cluster_accounts"
        const val COL_TASKS = "external_cluster_tasks"
        const val COL_BKO_LOGS = "external_bko_logs"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        private fun todayIsoWib(millis: Long): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            return sdf.format(Date(millis))
        }

        fun buildAccountMap(e: ExternalClusterAccountEntity): Map<String, Any> = mapOf(
            "accountId" to e.accountId,
            "agencyName" to e.agencyName,
            "externalRoleCode" to e.externalRoleCode,
            "clusterScope" to e.clusterScope,
            "liaisonName" to e.liaisonName,
            "liaisonBadgeMasked" to e.liaisonBadgeMasked,
            "phoneMasked" to e.phoneMasked,
            "skApprovalRef" to e.skApprovalRef,
            "approvalStatus" to e.approvalStatus,
            "approvedByNip" to e.approvedByNip,
            "approvedByName" to e.approvedByName,
            "isSimulation" to e.isSimulation,
            "createdAt" to e.createdAt,
            "updatedAt" to e.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun buildTaskMap(e: ExternalClusterTaskEntity): Map<String, Any> = mapOf(
            "taskId" to e.taskId,
            "incidentId" to e.incidentId,
            "sourceCoordinationId" to e.sourceCoordinationId,
            "title" to e.title,
            "description" to e.description,
            "clusterScope" to e.clusterScope,
            "assignedAgency" to e.assignedAgency,
            "priority" to e.priority,
            "statusCode" to e.statusCode,
            "progressNote" to e.progressNote,
            "bkoPersonnelCount" to e.bkoPersonnelCount,
            "spmtNumber" to e.spmtNumber,
            "isSimulation" to e.isSimulation,
            "updatedByName" to e.updatedByName,
            "updatedByNip" to e.updatedByNip,
            "updatedByRole" to e.updatedByRole,
            "createdAt" to e.createdAt,
            "updatedAt" to e.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun buildBkoMap(e: ExternalBkoLogEntity): Map<String, Any> = mapOf(
            "bkoId" to e.bkoId,
            "incidentId" to e.incidentId,
            "agencyName" to e.agencyName,
            "externalRoleCode" to e.externalRoleCode,
            "spmtNumber" to e.spmtNumber,
            "personnelCount" to e.personnelCount,
            "commanderNameMasked" to e.commanderNameMasked,
            "deploymentSector" to e.deploymentSector,
            "statusCode" to e.statusCode,
            "startDateIso" to e.startDateIso,
            "endDateIso" to e.endDateIso,
            "isSimulation" to e.isSimulation,
            "recordedByName" to e.recordedByName,
            "recordedByNip" to e.recordedByNip,
            "recordedByRole" to e.recordedByRole,
            "createdAt" to e.createdAt,
            "updatedAt" to e.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun createDefault(context: Context): ExternalClusterPortalManager {
            val appCtx = context.applicationContext ?: context
            val db = AppDatabase.getInstance(appCtx)
            return ExternalClusterPortalManager(
                dao = db.externalClusterPortalDao(),
                opdDao = db.clusteredOpdDao(),
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
