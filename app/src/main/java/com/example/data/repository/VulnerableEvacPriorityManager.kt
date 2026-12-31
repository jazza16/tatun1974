package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.VulnerableEvacPriorityDao
import com.example.data.local.VulnerableEvacPriorityEntity
import com.example.model.EvacDataSource
import com.example.model.EvacHazardZone
import com.example.model.EvacReadinessStatus
import com.example.model.RoadAccessLevel
import com.example.model.VulnerableEvacPriorityEvaluator
import com.example.model.EvacVulnerableCategory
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
 * Pengelola offline-first **Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana (By-Name By-Address)**
 * dengan penegakan RBAC, persetujuan UU PDP 27/2022, guard mode Demo/Sandbox, & auto-relay Firestore resmi.
 */
class VulnerableEvacPriorityManager(
    private val dao: VulnerableEvacPriorityDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observeAll(): Flow<List<VulnerableEvacPriorityEntity>> = dao.observeAll()

    suspend fun saveRecord(
        fullName: String,
        ageYears: Int,
        category: EvacVulnerableCategory,
        district: String,
        villageName: String,
        addressDetail: String,
        latitude: Double?,
        longitude: Double?,
        hazardZone: EvacHazardZone,
        roadAccess: RoadAccessLevel,
        needsMedicalDevice: Boolean,
        needsAmbulanceOrStretcher: Boolean,
        needsWheelchair: Boolean,
        needsSpecialEscort: Boolean,
        needsRubberBoat: Boolean,
        livesAloneNoCaregiver: Boolean,
        medicalNotes: String,
        caregiverName: String,
        caregiverPhone: String,
        dataSource: EvacDataSource,
        pdpConsentConfirmed: Boolean,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<VulnerableEvacPriorityEntity> {
        VulnerableEvacPriorityEvaluator.validateInput(
            officerRole = officerRole,
            fullName = fullName,
            villageName = villageName,
            addressDetail = addressDetail,
            ageYears = ageYears,
            pdpConsentConfirmed = pdpConsentConfirmed,
            latitude = latitude,
            longitude = longitude
        ).onFailure { return Result.failure(it) }

        val effectiveAmbulance = needsAmbulanceOrStretcher || category == EvacVulnerableCategory.BEDRIDDEN_LUMPUH
        val effectiveMedDevice = needsMedicalDevice || category == EvacVulnerableCategory.ALAT_MEDIS_KRITIS
        val effectiveBoat = needsRubberBoat || roadAccess == RoadAccessLevel.TERISOLASI_PERAHU

        val eval = VulnerableEvacPriorityEvaluator.evaluatePriority(
            category = category,
            hazardZone = hazardZone,
            roadAccess = roadAccess,
            needsMedicalDevice = effectiveMedDevice,
            needsAmbulanceOrStretcher = effectiveAmbulance,
            livesAloneNoCaregiver = livesAloneNoCaregiver
        )

        val now = System.currentTimeMillis()
        val id = "VRN-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val cleanName = fullName.trim()
        val entity = VulnerableEvacPriorityEntity(
            recordId = id,
            fullName = cleanName,
            maskedName = VulnerableEvacPriorityEvaluator.maskFullName(cleanName),
            ageYears = ageYears,
            categoryCode = category.code,
            district = district.trim().ifBlank { "Kota Mukomuko" },
            villageName = villageName.trim(),
            addressDetail = addressDetail.trim(),
            latitude = latitude,
            longitude = longitude,
            hazardZoneCode = hazardZone.code,
            roadAccessCode = roadAccess.code,
            needsMedicalDevice = effectiveMedDevice,
            needsAmbulanceOrStretcher = effectiveAmbulance,
            needsWheelchair = needsWheelchair,
            needsSpecialEscort = needsSpecialEscort,
            needsRubberBoat = effectiveBoat,
            livesAloneNoCaregiver = livesAloneNoCaregiver,
            medicalNotes = medicalNotes.trim().take(300),
            caregiverName = caregiverName.trim().take(100),
            caregiverPhone = caregiverPhone.trim().take(24),
            dataSourceCode = dataSource.code,
            priorityScore = eval.score,
            priorityTierCode = eval.tier.code,
            evacStatusCode = EvacReadinessStatus.SIAGA_PRA_BENCANA.code,
            pdpConsentConfirmed = true,
            lastVerifiedAt = now,
            recordedByName = officerName.trim().ifBlank { "Petugas Lapangan" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsert(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun updateEvacStatus(
        recordId: String,
        newStatus: EvacReadinessStatus,
        officerRole: String,
        context: Context? = null
    ): Result<Unit> {
        if (!VulnerableEvacPriorityEvaluator.canAccessBnba(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin memperbarui status evakuasi warga rentan."))
        }
        dao.updateEvacStatus(recordId, newStatus.code, System.currentTimeMillis())
        attemptRelay(context)
        return Result.success(Unit)
    }

    suspend fun markVerifiedNow(
        recordId: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<Unit> {
        if (!VulnerableEvacPriorityEvaluator.canAccessBnba(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin memverifikasi ulang data warga rentan."))
        }
        dao.markVerified(
            recordId = recordId,
            verifiedAt = System.currentTimeMillis(),
            officerName = officerName.trim().ifBlank { "Petugas Lapangan" },
            officerNip = officerNip.trim().take(40),
            officerRole = officerRole.trim().ifBlank { "Operator" }
        )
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
                Log.w(TAG, "Relay prioritas evakuasi rentan tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (item in runCatching { dao.getPendingSync() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_VULNERABLE_EVAC)
                    .document(item.recordId)
                    .setMergeWithVersion(buildFirestoreMap(item))
                    .await()
                dao.updateSyncStatus(item.recordId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sinkron ${item.recordId}: ${e.message}")
            }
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
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),
                cb
            )
        }.onFailure {
            networkCallback = null
            isCallbackRegistered.set(false)
        }
    }

    fun unregisterConnectivityObserver(context: Context) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        networkCallback = null
        isCallbackRegistered.set(false)
    }

    companion object {
        private const val TAG = "VulnerableEvacMgr"
        const val COL_VULNERABLE_EVAC = "vulnerable_evac_priorities"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun buildFirestoreMap(entity: VulnerableEvacPriorityEntity): Map<String, Any> {
            val map = mutableMapOf<String, Any>(
                "recordId" to entity.recordId,
                "fullName" to entity.fullName,
                "maskedName" to entity.maskedName,
                "ageYears" to entity.ageYears,
                "categoryCode" to entity.categoryCode,
                "district" to entity.district,
                "villageName" to entity.villageName,
                "addressDetail" to entity.addressDetail,
                "hazardZoneCode" to entity.hazardZoneCode,
                "roadAccessCode" to entity.roadAccessCode,
                "needsMedicalDevice" to entity.needsMedicalDevice,
                "needsAmbulanceOrStretcher" to entity.needsAmbulanceOrStretcher,
                "needsWheelchair" to entity.needsWheelchair,
                "needsSpecialEscort" to entity.needsSpecialEscort,
                "needsRubberBoat" to entity.needsRubberBoat,
                "livesAloneNoCaregiver" to entity.livesAloneNoCaregiver,
                "medicalNotes" to entity.medicalNotes,
                "caregiverName" to entity.caregiverName,
                "caregiverPhone" to entity.caregiverPhone,
                "dataSourceCode" to entity.dataSourceCode,
                "priorityScore" to entity.priorityScore,
                "priorityTierCode" to entity.priorityTierCode,
                "evacStatusCode" to entity.evacStatusCode,
                "pdpConsentConfirmed" to entity.pdpConsentConfirmed,
                "lastVerifiedAt" to entity.lastVerifiedAt,
                "recordedByName" to entity.recordedByName,
                "recordedByNip" to entity.recordedByNip,
                "recordedByRole" to entity.recordedByRole,
                "createdAt" to entity.createdAt,
                "updatedAt" to entity.updatedAt,
                "syncStatus" to STATUS_SENT_CLOUD
            )
            entity.latitude?.let { map["latitude"] = it }
            entity.longitude?.let { map["longitude"] = it }
            return map
        }

        fun createDefault(context: Context): VulnerableEvacPriorityManager {
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getInstance(appCtx).vulnerableEvacPriorityDao()
            return VulnerableEvacPriorityManager(
                dao = dao,
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
