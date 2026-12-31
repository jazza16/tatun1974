package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.CommunityDrillLogEntity
import com.example.data.local.DestanaAssessmentEntity
import com.example.data.local.DestanaKsbSpabDao
import com.example.data.local.FirestoreHelper
import com.example.data.local.KsbSpabUnitEntity
import com.example.data.local.OfficerAuthManager
import com.example.model.CommunityProgramType
import com.example.model.DestanaKsbSpabEvaluator
import com.example.model.DrillStatus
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
 * Pengelola offline-first Manajemen Operasional Destana (20 Indikator Perka BNPB 1/2012),
 * Kampung Siaga Bencana (KSB — Permensos 128/2011), & Satuan Pendidikan Aman Bencana (SPAB — Permendikbud 33/2019).
 */
class DestanaKsbSpabManager(
    private val dao: DestanaKsbSpabDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observeDestanaAssessments(): Flow<List<DestanaAssessmentEntity>> = dao.observeDestanaAssessments()
    fun observeKsbSpabUnits(): Flow<List<KsbSpabUnitEntity>> = dao.observeKsbSpabUnits()
    fun observeDrillLogs(): Flow<List<CommunityDrillLogEntity>> = dao.observeDrillLogs()

    suspend fun saveDestanaAssessment(
        villageName: String,
        district: String,
        skDestanaNumber: String,
        indicatorScores: List<Int>,
        volunteerCount: Int,
        femaleVolunteerCount: Int,
        assemblyPointCount: Int,
        signageCount: Int,
        notes: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<DestanaAssessmentEntity> {
        DestanaKsbSpabEvaluator.validateDestanaInput(
            officerRole = officerRole,
            villageName = villageName,
            volunteerCount = volunteerCount,
            femaleVolunteerCount = femaleVolunteerCount,
            assemblyPointCount = assemblyPointCount
        ).onFailure { return Result.failure(it) }

        val eval = DestanaKsbSpabEvaluator.evaluateDestana(indicatorScores)
        val now = System.currentTimeMillis()
        val id = "DST-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = DestanaAssessmentEntity(
            assessmentId = id,
            villageName = villageName.trim(),
            district = district.trim().ifBlank { "Kota Mukomuko" },
            skDestanaNumber = skDestanaNumber.trim(),
            indicatorScoresCsv = DestanaKsbSpabEvaluator.serializeScoresCsv(eval.scores),
            totalScore = eval.totalScore,
            tierCode = eval.tier.code,
            volunteerCount = volunteerCount,
            femaleVolunteerCount = femaleVolunteerCount,
            assemblyPointCount = assemblyPointCount,
            signageCount = signageCount.coerceAtLeast(0),
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas Lapangan" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertDestana(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun saveKsbSpabUnit(
        programType: CommunityProgramType,
        unitName: String,
        district: String,
        villageName: String,
        activeMembersCount: Int,
        femaleMembersCount: Int,
        hasEmergencyBarnOrKit: Boolean,
        pilar1SafeFacility: Boolean,
        pilar2DisasterMgmt: Boolean,
        pilar3RiskEducation: Boolean,
        assemblyPointDesc: String,
        notes: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<KsbSpabUnitEntity> {
        DestanaKsbSpabEvaluator.validateKsbSpabUnitInput(
            officerRole = officerRole,
            unitName = unitName,
            activeMembersCount = activeMembersCount,
            femaleMembersCount = femaleMembersCount
        ).onFailure { return Result.failure(it) }

        val effectiveType = if (programType == CommunityProgramType.SPAB) CommunityProgramType.SPAB else CommunityProgramType.KSB
        val prefix = if (effectiveType == CommunityProgramType.SPAB) "SPB" else "KSB"
        val now = System.currentTimeMillis()
        val id = "$prefix-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = KsbSpabUnitEntity(
            unitId = id,
            programTypeCode = effectiveType.code,
            unitName = unitName.trim(),
            district = district.trim().ifBlank { "Kota Mukomuko" },
            villageName = villageName.trim(),
            activeMembersCount = activeMembersCount,
            femaleMembersCount = femaleMembersCount,
            hasEmergencyBarnOrKit = hasEmergencyBarnOrKit,
            pilar1SafeFacility = pilar1SafeFacility,
            pilar2DisasterMgmt = pilar2DisasterMgmt,
            pilar3RiskEducation = pilar3RiskEducation,
            assemblyPointDesc = assemblyPointDesc.trim(),
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas Lapangan" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertUnit(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun saveDrillLog(
        programType: CommunityProgramType,
        locationName: String,
        district: String,
        hazardScenario: String,
        drillDateLabel: String,
        participantsCount: Int,
        evacuationMinutes: Int,
        status: DrillStatus,
        reportMinutesSummary: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<CommunityDrillLogEntity> {
        DestanaKsbSpabEvaluator.validateDrillInput(
            officerRole = officerRole,
            locationName = locationName,
            hazardScenario = hazardScenario,
            participantsCount = participantsCount,
            evacuationMinutes = evacuationMinutes
        ).onFailure { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val id = "GLD-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = CommunityDrillLogEntity(
            drillId = id,
            programTypeCode = programType.code,
            locationName = locationName.trim(),
            district = district.trim().ifBlank { "Kota Mukomuko" },
            hazardScenario = hazardScenario.trim(),
            drillDateLabel = drillDateLabel.trim().ifBlank { "-" },
            participantsCount = participantsCount,
            evacuationMinutes = evacuationMinutes,
            statusCode = status.code,
            reportMinutesSummary = reportMinutesSummary.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas Lapangan" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertDrill(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun updateDrillStatus(
        drillId: String,
        status: DrillStatus,
        officerRole: String,
        context: Context? = null
    ): Result<Unit> {
        if (!DestanaKsbSpabEvaluator.canManageCommunityResilience(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin memperbarui status gladi."))
        }
        dao.updateDrillStatus(drillId, status.code)
        attemptRelay(context)
        return Result.success(Unit)
    }

    private suspend fun attemptRelay(context: Context?) {
        val isDemo = context != null && (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive())
        if (!isDemo) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Relay Destana/KSB/SPAB tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (d in runCatching { dao.getPendingDestana() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_DESTANA).document(d.assessmentId).setMergeWithVersion(d.toMap()).await()
                dao.updateDestanaSync(d.assessmentId, STATUS_SENT_CLOUD); synced++
            } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
        for (u in runCatching { dao.getPendingUnits() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_KSB_SPAB).document(u.unitId).setMergeWithVersion(u.toMap()).await()
                dao.updateUnitSync(u.unitId, STATUS_SENT_CLOUD); synced++
            } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
        for (g in runCatching { dao.getPendingDrills() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_DRILLS).document(g.drillId).setMergeWithVersion(g.toMap()).await()
                dao.updateDrillSync(g.drillId, STATUS_SENT_CLOUD); synced++
            } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
        return synced
    }

    fun observeConnectivityAndSync(context: Context, scope: CoroutineScope) {
        if (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive()) return
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val net = cm.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        ) {
            scope.launch(Dispatchers.IO) { runCatching { syncPendingToFirestore() } }
        }
        if (!isCallbackRegistered.compareAndSet(false, true)) return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch(Dispatchers.IO) { runCatching { syncPendingToFirestore() } }
            }
        }
        networkCallback = cb
        runCatching {
            cm.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), cb)
        }.onFailure { networkCallback = null; isCallbackRegistered.set(false) }
    }

    fun unregisterConnectivityObserver(context: Context) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        networkCallback = null
        isCallbackRegistered.set(false)
    }

    private fun DestanaAssessmentEntity.toMap(): Map<String, Any> = mapOf(
        "assessmentId" to assessmentId, "villageName" to villageName, "district" to district,
        "skDestanaNumber" to skDestanaNumber, "indicatorScoresCsv" to indicatorScoresCsv,
        "totalScore" to totalScore, "tierCode" to tierCode,
        "volunteerCount" to volunteerCount, "femaleVolunteerCount" to femaleVolunteerCount,
        "assemblyPointCount" to assemblyPointCount, "signageCount" to signageCount,
        "notes" to notes, "recordedByName" to recordedByName, "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt, "updatedAt" to updatedAt, "syncStatus" to STATUS_SENT_CLOUD
    )

    private fun KsbSpabUnitEntity.toMap(): Map<String, Any> = mapOf(
        "unitId" to unitId, "programTypeCode" to programTypeCode, "unitName" to unitName,
        "district" to district, "villageName" to villageName,
        "activeMembersCount" to activeMembersCount, "femaleMembersCount" to femaleMembersCount,
        "hasEmergencyBarnOrKit" to hasEmergencyBarnOrKit,
        "pilar1SafeFacility" to pilar1SafeFacility, "pilar2DisasterMgmt" to pilar2DisasterMgmt,
        "pilar3RiskEducation" to pilar3RiskEducation,
        "assemblyPointDesc" to assemblyPointDesc, "notes" to notes,
        "recordedByName" to recordedByName, "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt, "updatedAt" to updatedAt, "syncStatus" to STATUS_SENT_CLOUD
    )

    private fun CommunityDrillLogEntity.toMap(): Map<String, Any> = mapOf(
        "drillId" to drillId, "programTypeCode" to programTypeCode, "locationName" to locationName,
        "district" to district, "hazardScenario" to hazardScenario, "drillDateLabel" to drillDateLabel,
        "participantsCount" to participantsCount, "evacuationMinutes" to evacuationMinutes,
        "statusCode" to statusCode, "reportMinutesSummary" to reportMinutesSummary,
        "recordedByName" to recordedByName, "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt, "syncStatus" to STATUS_SENT_CLOUD
    )

    companion object {
        private const val TAG = "DestanaKsbSpabMgr"
        const val COL_DESTANA = "destana_assessments"
        const val COL_KSB_SPAB = "ksb_spab_units"
        const val COL_DRILLS = "community_drill_logs"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun createDefault(context: Context): DestanaKsbSpabManager {
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getInstance(appCtx).destanaKsbSpabDao()
            return DestanaKsbSpabManager(
                dao = dao,
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
