package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.EmergencyStatusCycleDao
import com.example.data.local.EmergencyStatusCycleLogEntity
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.model.EmergencyCycleActionType
import com.example.model.EmergencyCycleDecisionRequest
import com.example.model.EmergencyLifecyclePhase
import com.example.model.EmergencyStatusCycleEvaluator
import com.example.model.EmergencyStatusLegalBasisCatalog
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pengelola terpadu Siklus Waktu Resmi Status Keadaan Darurat Bencana:
 * 1. Memvalidasi aturan hukum & RBAC (UU 24/2007, PP 21/2008, Perka BNPB 3/2016, Perban BNPB 4/2020, Permendagri 77/2020).
 * 2. Menyelaraskan status, nomor SK, tanggal mulai, & masa berlaku pada `IncidentCommandRepository` (single source of truth SKPDB).
 * 3. Mencatat riwayat keputusan (Penetapan / Perpanjangan ke-N / Transisi / Penutupan) ke Room v25 secara offline-first.
 * 4. Melakukan auto-relay ke koleksi Cloud Firestore `emergency_status_cycle_logs` saat perangkat online.
 */
class EmergencyStatusCycleManager(
    private val dao: EmergencyStatusCycleDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observeCycleLogs(incidentId: String = IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID): Flow<List<EmergencyStatusCycleLogEntity>> {
        return dao.observeLogsByIncident(incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID })
    }

    suspend fun recordDecisionAndApply(
        request: EmergencyCycleDecisionRequest,
        icsRepo: IncidentCommandRepository,
        context: Context? = null
    ): Result<EmergencyStatusCycleLogEntity> {
        // 1. Validasi hukum & RBAC
        EmergencyStatusCycleEvaluator.validateDecision(request).onFailure { return Result.failure(it) }

        val currentCmd = icsRepo.incidentCommand.value
        val targetStatus = request.targetPhase.commandStatusValue
        val cleanSk = request.skNumber.trim()
        val cleanStart = if (request.targetPhase == EmergencyLifecyclePhase.NORMAL) {
            EmergencyStatusCycleEvaluator.todayIsoWib()
        } else {
            request.startDateIso.trim()
        }
        val cleanDuration = if (request.targetPhase == EmergencyLifecyclePhase.NORMAL) {
            1
        } else {
            request.durationDays.coerceIn(1, 365)
        }
        val cleanEnd = if (request.targetPhase == EmergencyLifecyclePhase.NORMAL) {
            cleanStart
        } else {
            EmergencyStatusCycleEvaluator.addDaysToIso(cleanStart, cleanDuration - 1)
        }

        // 2. Terapkan pembaruan ke IncidentCommandRepository (menegakkan aturan mutlak SKPDB bila Tanggap Darurat)
        val updatedCmd = currentCmd.copy(
            status = targetStatus,
            skSkpdbNumber = if (request.targetPhase == EmergencyLifecyclePhase.NORMAL) {
                currentCmd.skSkpdbNumber
            } else {
                cleanSk
            },
            skpdbActivatedAt = cleanStart,
            skSkpdbActiveDurationDays = cleanDuration,
            skDate = request.skDateIso.trim(),
            updatedAt = System.currentTimeMillis()
        )
        icsRepo.saveFullIncidentCommand(
            draft = updatedCmd,
            officerName = request.officerName,
            officerNip = request.officerNip,
            officerRole = request.officerRole
        ).onFailure { return Result.failure(it) }

        // 3. Simpan log hukum permanen ke Room
        val cycleId = "CYC-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6).uppercase()}"
        val extensionNo = when (request.actionType) {
            EmergencyCycleActionType.PERPANJANGAN -> request.extensionNumber.coerceAtLeast(1)
            else -> 0
        }
        val entity = EmergencyStatusCycleLogEntity(
            cycleId = cycleId,
            incidentId = currentCmd.id.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            actionType = request.actionType.code,
            phaseCode = request.targetPhase.code,
            phaseLabel = request.targetPhase.displayLabel,
            skNumber = cleanSk,
            skDateIso = request.skDateIso.trim(),
            startDateIso = cleanStart,
            endDateIso = cleanEnd,
            durationDays = if (request.targetPhase == EmergencyLifecyclePhase.NORMAL) 0 else cleanDuration,
            extensionNumber = extensionNo,
            legalBasisSummary = EmergencyStatusLegalBasisCatalog.compactLegalCitationForPhase(request.targetPhase),
            rationale = request.rationale.trim(),
            sarEvaluated = request.sarEvaluated,
            decidedByName = request.officerName.trim().ifBlank { "Petugas BPBD" },
            decidedByNip = request.officerNip.trim(),
            decidedByRole = request.officerRole.trim().ifBlank { "Manajer Pusdalops-PB" },
            createdAt = System.currentTimeMillis(),
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.insertLog(entity)

        // 4. Upaya relay segera bila online & bukan sandbox/demo
        val isSandboxOrDemo = context != null && (
            OfficerAuthManager.isDemoSessionActive(context) ||
                SandboxTrainingManager.isSandboxModeActive()
            )
        if (!isSandboxOrDemo) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Relay tertunda (tersimpan offline di Room): ${e.message}")
            }
        }

        return Result.success(entity)
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        val pending = runCatching { dao.getPendingRelayLogs() }.getOrElse {
            Log.w(TAG, "Gagal membaca antrean emergency_status_cycle_logs: ${it.message}")
            return 0
        }
        var syncedCount = 0
        for (item in pending) {
            try {
                db.collection(COLLECTION_CYCLE_LOGS)
                    .document(item.cycleId)
                    .setMergeWithVersion(item.toFirestoreMap())
                    .await()
                dao.updateSyncStatus(item.cycleId, STATUS_SENT_CLOUD)
                syncedCount++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal relay log siklus darurat ${item.cycleId}: ${e.message}")
            }
        }
        return syncedCount
    }

    fun observeConnectivityAndSync(context: Context, scope: CoroutineScope) {
        if (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive()) return
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        if (isNetworkOnline(cm)) {
            triggerSync(scope)
        }
        if (!isCallbackRegistered.compareAndSet(false, true)) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                triggerSync(scope)
            }
        }
        networkCallback = callback
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, callback)
        }.onFailure {
            networkCallback = null
            isCallbackRegistered.set(false)
        }
    }

    fun unregisterConnectivityObserver(context: Context) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        val cb = networkCallback ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
        networkCallback = null
        isCallbackRegistered.set(false)
    }

    private fun triggerSync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auto-sync siklus status darurat gagal: ${e.message}")
            }
        }
    }

    private fun isNetworkOnline(cm: ConnectivityManager): Boolean {
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun EmergencyStatusCycleLogEntity.toFirestoreMap(): Map<String, Any> = mapOf(
        "cycleId" to cycleId,
        "incidentId" to incidentId,
        "actionType" to actionType,
        "phaseCode" to phaseCode,
        "phaseLabel" to phaseLabel,
        "skNumber" to skNumber,
        "skDateIso" to skDateIso,
        "startDateIso" to startDateIso,
        "endDateIso" to endDateIso,
        "durationDays" to durationDays,
        "extensionNumber" to extensionNumber,
        "legalBasisSummary" to legalBasisSummary,
        "rationale" to rationale,
        "sarEvaluated" to sarEvaluated,
        "decidedByName" to decidedByName,
        "decidedByNip" to decidedByNip,
        "decidedByRole" to decidedByRole,
        "createdAt" to createdAt,
        "syncStatus" to STATUS_SENT_CLOUD
    )

    companion object {
        private const val TAG = "EmergencyCycleMgr"
        const val COLLECTION_CYCLE_LOGS = "emergency_status_cycle_logs"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun createDefault(context: Context): EmergencyStatusCycleManager {
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getInstance(appCtx).emergencyStatusCycleDao()
            return EmergencyStatusCycleManager(
                dao = dao,
                firestoreProvider = {
                    runCatching {
                        FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull()
                            ?: com.example.data.local.SipagarFirestore.get()
                    }.getOrNull()
                }
            )
        }
    }
}
