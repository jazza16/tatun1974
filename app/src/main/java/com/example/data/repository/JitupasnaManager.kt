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
import com.example.data.local.JitupasnaDao
import com.example.data.local.JitupasnaDamageEntity
import com.example.data.local.JitupasnaLossEntity
import com.example.data.local.OfficerAuthManager
import com.example.model.JitupasnaDamageLevel
import com.example.model.JitupasnaEvaluator
import com.example.model.JitupasnaSector
import com.example.model.JitupasnaVerificationStatus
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
import kotlin.math.roundToLong

/**
 * Pengelola offline-first **JITUPASNA 5 Sektor Penuh (Perka BNPB No. 15 Tahun 2011)**
 * dengan pemisahan ketat Kerusakan Fisik (Damage) vs Kerugian Ekonomi (Loss),
 * jembatan baseline SSOT DALA, mesin status verifikasi (TERDATA -> TERVERIFIKASI_DALA -> MASUK_R3P),
 * serta sinkronisasi berjenjang Room -> Firestore.
 */
class JitupasnaManager(
    private val dao: JitupasnaDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observeDamages(): Flow<List<JitupasnaDamageEntity>> = dao.observeDamages()

    fun observeLosses(): Flow<List<JitupasnaLossEntity>> = dao.observeLosses()

    suspend fun recordDamage(
        incidentId: String,
        sector: JitupasnaSector,
        subSector: String,
        damageLevel: JitupasnaDamageLevel,
        district: String,
        locationDetail: String,
        volume: Double,
        unitLabel: String,
        unitCostRupiah: Long,
        recoveryNeedRupiah: Long,
        photoUri: String = "",
        notes: String = "",
        officerName: String,
        officerRole: String,
        officerNip: String = "",
        context: Context? = null
    ): Result<JitupasnaDamageEntity> {
        JitupasnaEvaluator.validateDamageInput(
            officerRole = officerRole,
            subSector = subSector,
            district = district,
            locationDetail = locationDetail,
            volume = volume,
            unitLabel = unitLabel,
            unitCostRupiah = unitCostRupiah,
            recoveryNeedRupiah = recoveryNeedRupiah
        ).onFailure { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val computedDamage = (volume * unitCostRupiah).roundToLong()
        val effectiveRecoveryNeed = if (recoveryNeedRupiah > 0L) recoveryNeedRupiah else computedDamage
        val entity = JitupasnaDamageEntity(
            damageId = "JTP-DMG-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}",
            incidentId = incidentId.trim().ifBlank { DEFAULT_INCIDENT_ID },
            sectorCode = sector.code,
            subSector = subSector.trim().take(120),
            damageLevelCode = damageLevel.code,
            district = district.trim().ifBlank { "Kota Mukomuko" },
            locationDetail = locationDetail.trim().take(180),
            volume = volume,
            unitLabel = unitLabel.trim().take(30),
            unitCostRupiah = unitCostRupiah,
            damageValueRupiah = computedDamage,
            recoveryNeedRupiah = effectiveRecoveryNeed,
            photoUri = photoUri.trim().take(500),
            statusCode = JitupasnaVerificationStatus.TERDATA.code,
            notes = notes.trim().take(400),
            recordedByName = officerName.trim().ifBlank { "Petugas DALA" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            verifiedByName = "",
            verifiedByNip = "",
            assessmentDateIso = JitupasnaEvaluator.todayIsoWib(),
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertDamage(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun recordLoss(
        incidentId: String,
        sector: JitupasnaSector,
        lossType: String,
        district: String,
        affectedUnitsOrHouseholds: Int,
        durationDays: Int,
        dailyLossRupiah: Long,
        overrideTotalLossRupiah: Long? = null,
        notes: String = "",
        officerName: String,
        officerRole: String,
        officerNip: String = "",
        context: Context? = null
    ): Result<JitupasnaLossEntity> {
        val computedTotal = overrideTotalLossRupiah?.takeIf { it > 0L }
            ?: (affectedUnitsOrHouseholds.toLong() * durationDays.toLong() * dailyLossRupiah.coerceAtLeast(0L))
        JitupasnaEvaluator.validateLossInput(
            officerRole = officerRole,
            lossType = lossType,
            district = district,
            affectedUnitsOrHouseholds = affectedUnitsOrHouseholds,
            durationDays = durationDays,
            lossValueRupiah = computedTotal
        ).onFailure { return Result.failure(it) }

        val effectiveDaily = if (dailyLossRupiah > 0L) {
            dailyLossRupiah
        } else {
            (computedTotal / (affectedUnitsOrHouseholds.toLong() * durationDays.toLong()).coerceAtLeast(1L)).coerceAtLeast(1L)
        }
        val now = System.currentTimeMillis()
        val entity = JitupasnaLossEntity(
            lossId = "JTP-LSS-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}",
            incidentId = incidentId.trim().ifBlank { DEFAULT_INCIDENT_ID },
            sectorCode = sector.code,
            lossType = lossType.trim().take(140),
            district = district.trim().ifBlank { "Kota Mukomuko" },
            affectedUnitsOrHouseholds = affectedUnitsOrHouseholds,
            durationDays = durationDays,
            dailyLossRupiah = effectiveDaily,
            lossValueRupiah = computedTotal,
            statusCode = JitupasnaVerificationStatus.TERDATA.code,
            notes = notes.trim().take(400),
            recordedByName = officerName.trim().ifBlank { "Petugas DALA" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            verifiedByName = "",
            verifiedByNip = "",
            assessmentDateIso = JitupasnaEvaluator.todayIsoWib(),
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertLoss(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun advanceDamageStatus(
        damageId: String,
        targetStatus: JitupasnaVerificationStatus,
        verifierName: String,
        verifierRole: String,
        verifierNip: String = "",
        context: Context? = null
    ): Result<Unit> {
        if (!JitupasnaEvaluator.canVerifyDalaOrApproveR3p(verifierRole)) {
            return Result.failure(
                SecurityException("RBAC: Verifikasi DALA / persetujuan R3P khusus Kalaksa, Sekretaris, Kabid, atau Supervisor Pusdalops.")
            )
        }
        val existing = dao.getDamageById(damageId)
            ?: return Result.failure(IllegalArgumentException("Data kerusakan tidak ditemukan."))
        val current = JitupasnaVerificationStatus.fromCode(existing.statusCode)
        if (!JitupasnaEvaluator.canTransitionStatus(current, targetStatus)) {
            return Result.failure(
                IllegalStateException("Transisi status tidak valid dari ${current.shortLabel} ke ${targetStatus.shortLabel}.")
            )
        }
        if (current == targetStatus) return Result.success(Unit)
        dao.updateDamageStatus(
            damageId = damageId,
            statusCode = targetStatus.code,
            verifiedByName = verifierName.trim().ifBlank { "Verifikator DALA" },
            verifiedByNip = verifierNip.trim().take(40),
            updatedAt = System.currentTimeMillis()
        )
        attemptRelay(context)
        return Result.success(Unit)
    }

    suspend fun advanceLossStatus(
        lossId: String,
        targetStatus: JitupasnaVerificationStatus,
        verifierName: String,
        verifierRole: String,
        verifierNip: String = "",
        context: Context? = null
    ): Result<Unit> {
        if (!JitupasnaEvaluator.canVerifyDalaOrApproveR3p(verifierRole)) {
            return Result.failure(
                SecurityException("RBAC: Verifikasi DALA / persetujuan R3P khusus Kalaksa, Sekretaris, Kabid, atau Supervisor Pusdalops.")
            )
        }
        val existing = dao.getLossById(lossId)
            ?: return Result.failure(IllegalArgumentException("Data kerugian ekonomi tidak ditemukan."))
        val current = JitupasnaVerificationStatus.fromCode(existing.statusCode)
        if (!JitupasnaEvaluator.canTransitionStatus(current, targetStatus)) {
            return Result.failure(
                IllegalStateException("Transisi status tidak valid dari ${current.shortLabel} ke ${targetStatus.shortLabel}.")
            )
        }
        if (current == targetStatus) return Result.success(Unit)
        dao.updateLossStatus(
            lossId = lossId,
            statusCode = targetStatus.code,
            verifiedByName = verifierName.trim().ifBlank { "Verifikator DALA" },
            verifiedByNip = verifierNip.trim().take(40),
            updatedAt = System.currentTimeMillis()
        )
        attemptRelay(context)
        return Result.success(Unit)
    }

    /**
     * Menjembatani data SSOT DALA rumah rusak (RB/RS/RR) ke Sektor Permukiman JITUPASNA secara idempoten.
     */
    suspend fun seedPermukimanFromSsotDala(
        incidentId: String,
        district: String,
        houseHeavyDamaged: Int,
        houseModerateDamaged: Int,
        houseLightDamaged: Int,
        officerName: String,
        officerRole: String,
        officerNip: String = "",
        context: Context? = null
    ): Result<Int> {
        if (!JitupasnaEvaluator.canManageJitupasna(officerRole)) {
            return Result.failure(
                SecurityException("RBAC: Sinkron baseline SSOT DALA hanya untuk petugas resmi BPBD/DALA.")
            )
        }
        val tiers = listOf(
            Triple("JTP-DMG-SSOT-RB", "Rumah Rusak Berat (SSOT DALA)" to JitupasnaDamageLevel.RUSAK_BERAT, houseHeavyDamaged to 50_000_000L),
            Triple("JTP-DMG-SSOT-RS", "Rumah Rusak Sedang (SSOT DALA)" to JitupasnaDamageLevel.RUSAK_SEDANG, houseModerateDamaged to 25_000_000L),
            Triple("JTP-DMG-SSOT-RR", "Rumah Rusak Ringan (SSOT DALA)" to JitupasnaDamageLevel.RUSAK_RINGAN, houseLightDamaged to 10_000_000L)
        ).filter { it.third.first > 0 }

        if (tiers.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tidak ada unit rumah rusak pada SSOT DALA untuk disinkronkan."))
        }

        val now = System.currentTimeMillis()
        val cleanDistrict = district.trim().ifBlank { "Kota Mukomuko" }
        val cleanIncident = incidentId.trim().ifBlank { DEFAULT_INCIDENT_ID }
        val dateIso = JitupasnaEvaluator.todayIsoWib()

        var seeded = 0
        for ((docId, subPair, countAndUnitCost) in tiers) {
            val (subSectorLabel, level) = subPair
            val (count, unitCost) = countAndUnitCost
            val existing = dao.getDamageById(docId)
            val dmgValue = count.toLong() * unitCost
            val recoveryNeed = (dmgValue * 110L) / 100L
            val entity = JitupasnaDamageEntity(
                damageId = docId,
                incidentId = cleanIncident,
                sectorCode = JitupasnaSector.PERMUKIMAN.code,
                subSector = subSectorLabel,
                damageLevelCode = level.code,
                district = cleanDistrict,
                locationDetail = "Agregat SSOT DALA Kab. Mukomuko ($cleanDistrict)",
                volume = count.toDouble(),
                unitLabel = "Unit Rumah",
                unitCostRupiah = unitCost,
                damageValueRupiah = dmgValue,
                recoveryNeedRupiah = recoveryNeed,
                photoUri = existing?.photoUri.orEmpty(),
                statusCode = existing?.statusCode ?: JitupasnaVerificationStatus.TERDATA.code,
                notes = "Sinkron otomatis baseline SSOT DALA (Standar stimulan Perban 6/2017 + 10% Build Back Better).",
                recordedByName = existing?.recordedByName ?: officerName.trim().ifBlank { "Petugas DALA" },
                recordedByNip = existing?.recordedByNip ?: officerNip.trim().take(40),
                recordedByRole = existing?.recordedByRole ?: officerRole.trim().ifBlank { "Operator" },
                verifiedByName = existing?.verifiedByName.orEmpty(),
                verifiedByNip = existing?.verifiedByNip.orEmpty(),
                assessmentDateIso = dateIso,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                syncStatus = STATUS_PENDING_RELAY
            )
            dao.upsertDamage(entity)
            seeded++
        }
        attemptRelay(context)
        return Result.success(seeded)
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
                Log.w(TAG, "Relay JITUPASNA tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (item in runCatching { dao.getPendingDamages() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_JITUPASNA_DAMAGES)
                    .document(item.damageId)
                    .setMergeWithVersion(buildDamageFirestoreMap(item))
                    .await()
                dao.updateDamageSyncStatus(item.damageId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sinkron damage ${item.damageId}: ${e.message}")
            }
        }
        for (item in runCatching { dao.getPendingLosses() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_JITUPASNA_LOSSES)
                    .document(item.lossId)
                    .setMergeWithVersion(buildLossFirestoreMap(item))
                    .await()
                dao.updateLossSyncStatus(item.lossId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sinkron loss ${item.lossId}: ${e.message}")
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
        private const val TAG = "JitupasnaManager"
        const val DEFAULT_INCIDENT_ID = "INC-MM-ACTIVE"
        const val COL_JITUPASNA_DAMAGES = "jitupasna_damage_records"
        const val COL_JITUPASNA_LOSSES = "jitupasna_loss_records"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun buildDamageFirestoreMap(entity: JitupasnaDamageEntity): Map<String, Any> = mapOf(
            "damageId" to entity.damageId,
            "incidentId" to entity.incidentId,
            "sectorCode" to entity.sectorCode,
            "subSector" to entity.subSector,
            "damageLevelCode" to entity.damageLevelCode,
            "district" to entity.district,
            "locationDetail" to entity.locationDetail,
            "volume" to entity.volume,
            "unitLabel" to entity.unitLabel,
            "unitCostRupiah" to entity.unitCostRupiah,
            "damageValueRupiah" to entity.damageValueRupiah,
            "recoveryNeedRupiah" to entity.recoveryNeedRupiah,
            "photoUri" to entity.photoUri,
            "statusCode" to entity.statusCode,
            "notes" to entity.notes,
            "recordedByName" to entity.recordedByName,
            "recordedByNip" to entity.recordedByNip,
            "recordedByRole" to entity.recordedByRole,
            "verifiedByName" to entity.verifiedByName,
            "verifiedByNip" to entity.verifiedByNip,
            "assessmentDateIso" to entity.assessmentDateIso,
            "createdAt" to entity.createdAt,
            "updatedAt" to entity.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun buildLossFirestoreMap(entity: JitupasnaLossEntity): Map<String, Any> = mapOf(
            "lossId" to entity.lossId,
            "incidentId" to entity.incidentId,
            "sectorCode" to entity.sectorCode,
            "lossType" to entity.lossType,
            "district" to entity.district,
            "affectedUnitsOrHouseholds" to entity.affectedUnitsOrHouseholds,
            "durationDays" to entity.durationDays,
            "dailyLossRupiah" to entity.dailyLossRupiah,
            "lossValueRupiah" to entity.lossValueRupiah,
            "statusCode" to entity.statusCode,
            "notes" to entity.notes,
            "recordedByName" to entity.recordedByName,
            "recordedByNip" to entity.recordedByNip,
            "recordedByRole" to entity.recordedByRole,
            "verifiedByName" to entity.verifiedByName,
            "verifiedByNip" to entity.verifiedByNip,
            "assessmentDateIso" to entity.assessmentDateIso,
            "createdAt" to entity.createdAt,
            "updatedAt" to entity.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun createDefault(context: Context): JitupasnaManager {
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getInstance(appCtx).jitupasnaDao()
            return JitupasnaManager(
                dao = dao,
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
