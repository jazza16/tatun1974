package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.DisabilityAidNeedEntity
import com.example.data.local.FirestoreHelper
import com.example.data.local.GbvProtectionReportEntity
import com.example.data.local.HuntaraGedsiDao
import com.example.data.local.HuntaraUnitEntity
import com.example.data.local.OfficerAuthManager
import com.example.model.AidFulfillmentStatus
import com.example.model.DisabilityAidType
import com.example.model.GbvCaseStatus
import com.example.model.GbvIncidentCategory
import com.example.model.GbvReferralAgency
import com.example.model.HuntaraGedsiEvaluator
import com.example.model.HuntaraUnitStatus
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
 * Pengelola offline-first Manajemen Huntara, Alat Bantu Disabilitas/CFS & Kanal Aman GBV/TPKS.
 */
class HuntaraGedsiManager(
    private val dao: HuntaraGedsiDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observeUnits(): Flow<List<HuntaraUnitEntity>> = dao.observeUnits()
    fun observeAids(): Flow<List<DisabilityAidNeedEntity>> = dao.observeAids()
    fun observeGbvReports(): Flow<List<GbvProtectionReportEntity>> = dao.observeGbvReports()

    suspend fun saveUnit(
        incidentId: String,
        siteName: String,
        district: String,
        blockCode: String,
        familyKkCount: Int,
        occupantCount: Int,
        floorAreaSqm: Double,
        hasPrivacyPartition: Boolean,
        hasVentilationLight: Boolean,
        hasDisabilityRamp: Boolean,
        hasChildFriendlyAccess: Boolean,
        status: HuntaraUnitStatus,
        notes: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<HuntaraUnitEntity> {
        HuntaraGedsiEvaluator.validateUnitInput(officerRole, siteName, blockCode, floorAreaSqm, occupantCount)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val id = "HNT-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = HuntaraUnitEntity(
            unitId = id,
            incidentId = incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            siteName = siteName.trim(),
            district = district.trim().ifBlank { "Kota Mukomuko" },
            blockCode = blockCode.trim().uppercase(),
            familyKkCount = familyKkCount.coerceIn(0, 50),
            occupantCount = occupantCount.coerceIn(0, 200),
            floorAreaSqm = floorAreaSqm,
            hasPrivacyPartition = hasPrivacyPartition,
            hasVentilationLight = hasVentilationLight,
            hasDisabilityRamp = hasDisabilityRamp,
            hasChildFriendlyAccess = hasChildFriendlyAccess,
            status = status.code,
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas Posko" },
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

    suspend fun saveAidNeed(
        incidentId: String,
        huntaraUnitId: String,
        beneficiaryCode: String,
        ageGroup: String,
        gender: String,
        aidType: DisabilityAidType,
        quantity: Int,
        notes: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<DisabilityAidNeedEntity> {
        HuntaraGedsiEvaluator.validateAidInput(officerRole, beneficiaryCode, quantity)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val id = "ULD-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = DisabilityAidNeedEntity(
            aidId = id,
            incidentId = incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            huntaraUnitId = huntaraUnitId.trim(),
            beneficiaryCode = beneficiaryCode.trim().take(32),
            ageGroup = ageGroup.trim().ifBlank { "Dewasa" },
            gender = gender.trim().ifBlank { "U" },
            aidType = aidType.code,
            quantity = quantity.coerceIn(1, 500),
            fulfillmentStatus = AidFulfillmentStatus.DIBUTUHKAN.code,
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas ULD-PB" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertAid(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun updateAidStatus(
        aidId: String,
        status: AidFulfillmentStatus,
        officerRole: String,
        context: Context? = null
    ): Result<Unit> {
        if (!HuntaraGedsiEvaluator.canManageHuntaraAndAids(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin memperbarui status alat bantu."))
        }
        dao.updateAidStatus(aidId, status.code, System.currentTimeMillis())
        attemptRelay(context)
        return Result.success(Unit)
    }

    suspend fun submitGbvReport(
        incidentId: String,
        huntaraOrPosko: String,
        district: String,
        category: GbvIncidentCategory,
        victimAliasInput: String,
        isMinorUnder18: Boolean,
        incidentSummary: String,
        immediateSafetyAction: String,
        referralAgency: GbvReferralAgency,
        confidentialityConsent: Boolean,
        reporterRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<GbvProtectionReportEntity> {
        HuntaraGedsiEvaluator.validateGbvReport(huntaraOrPosko, incidentSummary, confidentialityConsent)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val suffix = UUID.randomUUID().toString().take(4).uppercase()
        val id = "GBV-${now.toString().takeLast(6)}-$suffix"
        val entity = GbvProtectionReportEntity(
            reportId = id,
            incidentId = incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            huntaraOrPosko = huntaraOrPosko.trim(),
            district = district.trim().ifBlank { "Kota Mukomuko" },
            category = category.code,
            victimAliasCode = HuntaraGedsiEvaluator.safeAliasCode(victimAliasInput, suffix),
            isMinorUnder18 = isMinorUnder18,
            incidentSummary = incidentSummary.trim(),
            immediateSafetyAction = immediateSafetyAction.trim(),
            referralAgency = referralAgency.code,
            caseStatus = GbvCaseStatus.DITERIMA_RAHASIA.code,
            confidentialityConsent = confidentialityConsent,
            reportedByRole = reporterRole.trim().ifBlank { "Petugas" },
            recordedByNip = officerNip.trim().take(40),
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertGbvReport(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun updateGbvProgress(
        reportId: String,
        newStatus: GbvCaseStatus,
        referralAgency: GbvReferralAgency,
        officerRole: String,
        context: Context? = null
    ): Result<Unit> {
        if (!HuntaraGedsiEvaluator.canReadFullGbvCase(officerRole)) {
            return Result.failure(SecurityException("RBAC (UU TPKS Ps. 68): Hanya pimpinan / petugas perlindungan PPA/kesehatan yang dapat memproses status rujukan GBV."))
        }
        dao.updateGbvStatus(reportId, newStatus.code, referralAgency.code, System.currentTimeMillis())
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
                Log.w(TAG, "Relay Huntara/GEDSI tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (u in runCatching { dao.getPendingUnits() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_UNITS).document(u.unitId).setMergeWithVersion(u.toMap()).await()
                dao.updateUnitSync(u.unitId, STATUS_SENT_CLOUD); synced++
            } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
        for (a in runCatching { dao.getPendingAids() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_AIDS).document(a.aidId).setMergeWithVersion(a.toMap()).await()
                dao.updateAidSync(a.aidId, STATUS_SENT_CLOUD); synced++
            } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
        for (g in runCatching { dao.getPendingGbvReports() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_GBV).document(g.reportId).setMergeWithVersion(g.toMap()).await()
                dao.updateGbvSync(g.reportId, STATUS_SENT_CLOUD); synced++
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

    private fun HuntaraUnitEntity.toMap(): Map<String, Any> = mapOf(
        "unitId" to unitId, "incidentId" to incidentId, "siteName" to siteName,
        "district" to district, "blockCode" to blockCode, "familyKkCount" to familyKkCount,
        "occupantCount" to occupantCount, "floorAreaSqm" to floorAreaSqm,
        "hasPrivacyPartition" to hasPrivacyPartition, "hasVentilationLight" to hasVentilationLight,
        "hasDisabilityRamp" to hasDisabilityRamp, "hasChildFriendlyAccess" to hasChildFriendlyAccess,
        "status" to status, "notes" to notes, "recordedByName" to recordedByName,
        "recordedByNip" to recordedByNip, "recordedByRole" to recordedByRole,
        "createdAt" to createdAt, "updatedAt" to updatedAt,
        "syncStatus" to STATUS_SENT_CLOUD
    )

    private fun DisabilityAidNeedEntity.toMap(): Map<String, Any> = mapOf(
        "aidId" to aidId, "incidentId" to incidentId, "huntaraUnitId" to huntaraUnitId,
        "beneficiaryCode" to beneficiaryCode, "ageGroup" to ageGroup, "gender" to gender,
        "aidType" to aidType, "quantity" to quantity, "fulfillmentStatus" to fulfillmentStatus,
        "notes" to notes, "recordedByName" to recordedByName, "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt, "updatedAt" to updatedAt, "syncStatus" to STATUS_SENT_CLOUD
    )

    private fun GbvProtectionReportEntity.toMap(): Map<String, Any> = mapOf(
        "reportId" to reportId, "incidentId" to incidentId, "huntaraOrPosko" to huntaraOrPosko,
        "district" to district, "category" to category, "victimAliasCode" to victimAliasCode,
        "isMinorUnder18" to isMinorUnder18, "incidentSummary" to incidentSummary,
        "immediateSafetyAction" to immediateSafetyAction, "referralAgency" to referralAgency,
        "caseStatus" to caseStatus, "confidentialityConsent" to confidentialityConsent,
        "reportedByRole" to reportedByRole, "recordedByNip" to recordedByNip,
        "createdAt" to createdAt, "updatedAt" to updatedAt,
        "syncStatus" to STATUS_SENT_CLOUD
    )

    companion object {
        private const val TAG = "HuntaraGedsiMgr"
        const val COL_UNITS = "huntara_units"
        const val COL_AIDS = "disability_aid_needs"
        const val COL_GBV = "gbv_protection_reports"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun createDefault(context: Context): HuntaraGedsiManager {
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getInstance(appCtx).huntaraGedsiDao()
            return HuntaraGedsiManager(
                dao = dao,
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
