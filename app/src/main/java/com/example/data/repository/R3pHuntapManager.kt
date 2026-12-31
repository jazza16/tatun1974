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
import com.example.data.local.HuntapProgressEntity
import com.example.data.local.JitupasnaDao
import com.example.data.local.OfficerAuthManager
import com.example.data.local.R3pHuntapDao
import com.example.data.local.R3pProgramEntity
import com.example.model.HuntapStage
import com.example.model.JitupasnaSector
import com.example.model.JitupasnaVerificationStatus
import com.example.model.R3pFundingSource
import com.example.model.R3pHuntapEvaluator
import com.example.model.R3pProgramStatus
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Pengelola offline-first **Dokumen R3P Multi-Pendanaan (Perban BNPB 5/2017) & Pemantauan Huntap / Relokasi KRB**
 * dengan sinkronisasi item JITUPASNA terverifikasi, mesin status validasi berjenjang, guard Demo/Sandbox,
 * serta relay otomatis Room -> Firestore.
 */
class R3pHuntapManager(
    private val dao: R3pHuntapDao,
    private val jitupasnaDao: JitupasnaDao? = null,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observePrograms(): Flow<List<R3pProgramEntity>> = dao.observePrograms()

    fun observeHuntaps(): Flow<List<HuntapProgressEntity>> = dao.observeHuntaps()

    suspend fun recordProgram(
        incidentId: String,
        sector: JitupasnaSector,
        activityTitle: String,
        fundingSource: R3pFundingSource,
        fiscalYear: Int,
        targetDistrict: String,
        budgetPaguRupiah: Long,
        realizationRupiah: Long = 0L,
        physicalProgressPercent: Int = 0,
        picAgency: String,
        notes: String = "",
        officerName: String,
        officerRole: String,
        officerNip: String = "",
        sourceJitupasnaId: String = "",
        context: Context? = null
    ): Result<R3pProgramEntity> {
        R3pHuntapEvaluator.validateProgramInput(
            officerRole = officerRole,
            activityTitle = activityTitle,
            fiscalYear = fiscalYear,
            targetDistrict = targetDistrict,
            picAgency = picAgency,
            budgetPaguRupiah = budgetPaguRupiah,
            realizationRupiah = realizationRupiah,
            physicalProgressPercent = physicalProgressPercent
        ).onFailure { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val id = "R3P-PRG-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = R3pProgramEntity(
            programId = id,
            incidentId = incidentId.trim().ifBlank { DEFAULT_INCIDENT_ID },
            sourceJitupasnaId = sourceJitupasnaId.trim(),
            sectorCode = sector.code,
            activityTitle = activityTitle.trim().take(180),
            fundingSourceCode = fundingSource.code,
            fiscalYear = fiscalYear,
            targetDistrict = targetDistrict.trim().ifBlank { "Kota Mukomuko" },
            budgetPaguRupiah = budgetPaguRupiah,
            realizationRupiah = realizationRupiah.coerceAtLeast(0L),
            physicalProgressPercent = physicalProgressPercent.coerceIn(0, 100),
            statusCode = R3pProgramStatus.USULAN_R3P.code,
            picAgency = picAgency.trim().take(100),
            notes = notes.trim().take(400),
            recordedByName = officerName.trim().ifBlank { "Petugas R3P" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            approvedByName = "",
            approvedByNip = "",
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertProgram(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun advanceProgramStatus(
        programId: String,
        targetStatus: R3pProgramStatus,
        realizationRupiah: Long? = null,
        physicalProgressPercent: Int? = null,
        approverName: String,
        approverRole: String,
        approverNip: String = "",
        context: Context? = null
    ): Result<Unit> {
        if (!R3pHuntapEvaluator.canValidateOrApproveR3p(approverRole)) {
            return Result.failure(
                SecurityException("RBAC: Pengesahan & pembaruan tahap R3P khusus Kalaksa, Sekretaris, Kabid, Bappeda, atau Manajer Pusdalops.")
            )
        }
        val existing = dao.getProgramById(programId)
            ?: return Result.failure(IllegalArgumentException("Program R3P tidak ditemukan."))
        val current = R3pProgramStatus.fromCode(existing.statusCode)
        if (!R3pHuntapEvaluator.canTransitionProgramStatus(current, targetStatus)) {
            return Result.failure(
                IllegalStateException("Transisi R3P tidak valid dari ${current.shortLabel} ke ${targetStatus.shortLabel}.")
            )
        }
        val nextReal = (realizationRupiah ?: existing.realizationRupiah).coerceAtLeast(0L)
        val nextPhys = (physicalProgressPercent ?: if (targetStatus == R3pProgramStatus.SELESAI) 100 else existing.physicalProgressPercent)
            .coerceIn(0, 100)
        dao.updateProgramProgress(
            programId = programId,
            statusCode = targetStatus.code,
            realizationRupiah = nextReal,
            physicalProgressPercent = nextPhys,
            approvedByName = approverName.trim().ifBlank { "Pejabat R3P" },
            approvedByNip = approverNip.trim().take(40),
            updatedAt = System.currentTimeMillis()
        )
        attemptRelay(context)
        return Result.success(Unit)
    }

    suspend fun updateProgramExecution(
        programId: String,
        realizationRupiah: Long,
        physicalProgressPercent: Int,
        officerRole: String,
        context: Context? = null
    ): Result<Unit> {
        if (!R3pHuntapEvaluator.canManageR3pHuntap(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin memperbarui realisasi R3P."))
        }
        val existing = dao.getProgramById(programId)
            ?: return Result.failure(IllegalArgumentException("Program R3P tidak ditemukan."))
        if (realizationRupiah < 0L || realizationRupiah > existing.budgetPaguRupiah * 2) {
            return Result.failure(IllegalArgumentException("Realisasi tidak valid terhadap pagu."))
        }
        val clampedPct = physicalProgressPercent.coerceIn(0, 100)
        dao.updateProgramProgress(
            programId = programId,
            statusCode = existing.statusCode,
            realizationRupiah = realizationRupiah,
            physicalProgressPercent = clampedPct,
            approvedByName = "",
            approvedByNip = "",
            updatedAt = System.currentTimeMillis()
        )
        attemptRelay(context)
        return Result.success(Unit)
    }

    /**
     * Mengimpor item Damage & Loss JITUPASNA berstatus TERVERIFIKASI_DALA / MASUK_R3P ke matriks R3P secara idempoten.
     */
    suspend fun importQualifiedJitupasnaItems(
        incidentId: String,
        fiscalYear: Int,
        officerName: String,
        officerRole: String,
        officerNip: String = "",
        context: Context? = null
    ): Result<Int> {
        if (!R3pHuntapEvaluator.canManageR3pHuntap(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas R3P/DALA yang dapat menarik item JITUPASNA."))
        }
        val jtpDao = jitupasnaDao
            ?: return Result.failure(IllegalStateException("Repositori JITUPASNA belum terhubung."))
        val damages = jtpDao.observeDamages().first()
            .filter {
                val st = JitupasnaVerificationStatus.fromCode(it.statusCode)
                st == JitupasnaVerificationStatus.MASUK_R3P || st == JitupasnaVerificationStatus.TERVERIFIKASI_DALA
            }
        val losses = jtpDao.observeLosses().first()
            .filter {
                val st = JitupasnaVerificationStatus.fromCode(it.statusCode)
                st == JitupasnaVerificationStatus.MASUK_R3P || st == JitupasnaVerificationStatus.TERVERIFIKASI_DALA
            }
        if (damages.isEmpty() && losses.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Belum ada item JITUPASNA berstatus 'Terverif DALA' atau 'Masuk R3P' untuk diimpor.")
            )
        }

        val now = System.currentTimeMillis()
        val year = fiscalYear.coerceIn(2024, 2040)
        var imported = 0

        for (dmg in damages) {
            val existing = dao.getProgramBySourceJitupasnaId(dmg.damageId)
            if (existing != null) continue
            val sector = JitupasnaSector.fromCode(dmg.sectorCode)
            val entity = R3pProgramEntity(
                programId = "R3P-JTP-${dmg.damageId.takeLast(8)}-${UUID.randomUUID().toString().take(3).uppercase()}",
                incidentId = incidentId.trim().ifBlank { dmg.incidentId },
                sourceJitupasnaId = dmg.damageId,
                sectorCode = sector.code,
                activityTitle = "Pemulihan ${dmg.subSector} (${dmg.volume.toInt().coerceAtLeast(1)} ${dmg.unitLabel})",
                fundingSourceCode = defaultFundingForSector(sector).code,
                fiscalYear = year,
                targetDistrict = dmg.district,
                budgetPaguRupiah = dmg.recoveryNeedRupiah.coerceAtLeast(dmg.damageValueRupiah),
                realizationRupiah = 0L,
                physicalProgressPercent = 0,
                statusCode = R3pProgramStatus.USULAN_R3P.code,
                picAgency = defaultPicForSector(sector),
                notes = "Tarik otomatis dari JITUPASNA (${dmg.damageId}) • Status asal: ${dmg.statusCode}.",
                recordedByName = officerName.trim().ifBlank { "Petugas R3P" },
                recordedByNip = officerNip.trim().take(40),
                recordedByRole = officerRole.trim().ifBlank { "Operator" },
                approvedByName = "",
                approvedByNip = "",
                createdAt = now,
                updatedAt = now,
                syncStatus = STATUS_PENDING_RELAY
            )
            dao.upsertProgram(entity)
            imported++
        }

        for (loss in losses) {
            val existing = dao.getProgramBySourceJitupasnaId(loss.lossId)
            if (existing != null) continue
            val sector = JitupasnaSector.fromCode(loss.sectorCode)
            val entity = R3pProgramEntity(
                programId = "R3P-JTP-${loss.lossId.takeLast(8)}-${UUID.randomUUID().toString().take(3).uppercase()}",
                incidentId = incidentId.trim().ifBlank { loss.incidentId },
                sourceJitupasnaId = loss.lossId,
                sectorCode = sector.code,
                activityTitle = "Pemulihan Dampak Ekonomi: ${loss.lossType}",
                fundingSourceCode = R3pFundingSource.APBD_KAB.code,
                fiscalYear = year,
                targetDistrict = loss.district,
                budgetPaguRupiah = loss.lossValueRupiah.coerceAtLeast(1_000_000L),
                realizationRupiah = 0L,
                physicalProgressPercent = 0,
                statusCode = R3pProgramStatus.USULAN_R3P.code,
                picAgency = defaultPicForSector(sector),
                notes = "Tarik otomatis dari Loss JITUPASNA (${loss.lossId}).",
                recordedByName = officerName.trim().ifBlank { "Petugas R3P" },
                recordedByNip = officerNip.trim().take(40),
                recordedByRole = officerRole.trim().ifBlank { "Operator" },
                approvedByName = "",
                approvedByNip = "",
                createdAt = now,
                updatedAt = now,
                syncStatus = STATUS_PENDING_RELAY
            )
            dao.upsertProgram(entity)
            imported++
        }

        if (imported == 0) {
            return Result.failure(IllegalArgumentException("Seluruh item JITUPASNA terverifikasi sudah masuk matriks R3P."))
        }
        attemptRelay(context)
        return Result.success(imported)
    }

    suspend fun recordHuntapSite(
        incidentId: String,
        siteName: String,
        district: String,
        originHazardZone: String,
        isRelocationSafeKrb: Boolean,
        targetUnits: Int,
        completedUnits: Int,
        stage: HuntapStage,
        progressPercent: Int = stage.defaultProgressPercent,
        hasCleanWaterPsu: Boolean,
        hasElectricityAccess: Boolean,
        hasDisabilityRamp: Boolean,
        photoUri: String = "",
        notes: String = "",
        officerName: String,
        officerRole: String,
        officerNip: String = "",
        context: Context? = null
    ): Result<HuntapProgressEntity> {
        R3pHuntapEvaluator.validateHuntapInput(
            officerRole = officerRole,
            siteName = siteName,
            district = district,
            targetUnits = targetUnits,
            completedUnits = completedUnits,
            progressPercent = progressPercent
        ).onFailure { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val id = "HNT-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = HuntapProgressEntity(
            huntapId = id,
            incidentId = incidentId.trim().ifBlank { DEFAULT_INCIDENT_ID },
            siteName = siteName.trim().take(160),
            district = district.trim().ifBlank { "Kota Mukomuko" },
            originHazardZone = originHazardZone.trim().ifBlank { "KRB Zona Merah" }.take(80),
            isRelocationSafeKrb = isRelocationSafeKrb,
            targetUnits = targetUnits,
            completedUnits = completedUnits,
            stageCode = stage.code,
            progressPercent = progressPercent.coerceIn(0, 100),
            hasCleanWaterPsu = hasCleanWaterPsu,
            hasElectricityAccess = hasElectricityAccess,
            hasDisabilityRamp = hasDisabilityRamp,
            photoUri = photoUri.trim().take(500),
            notes = notes.trim().take(400),
            recordedByName = officerName.trim().ifBlank { "Petugas Huntap" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertHuntap(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun advanceHuntapStage(
        huntapId: String,
        nextStage: HuntapStage,
        completedUnits: Int? = null,
        hasCleanWaterPsu: Boolean? = null,
        hasElectricityAccess: Boolean? = null,
        hasDisabilityRamp: Boolean? = null,
        photoUri: String = "",
        officerRole: String,
        context: Context? = null
    ): Result<Unit> {
        if (!R3pHuntapEvaluator.canManageR3pHuntap(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin memperbarui progres Huntap."))
        }
        val existing = dao.getHuntapById(huntapId)
            ?: return Result.failure(IllegalArgumentException("Lokasi Huntap tidak ditemukan."))
        val finalCompleted = (completedUnits ?: if (nextStage == HuntapStage.SERAH_TERIMA) existing.targetUnits else existing.completedUnits)
            .coerceIn(0, existing.targetUnits)
        val unitRatioPct = if (existing.targetUnits > 0) ((finalCompleted.toDouble() / existing.targetUnits.toDouble()) * 100.0).roundToInt() else 0
        val finalProgress = maxOf(nextStage.defaultProgressPercent, unitRatioPct).coerceIn(0, 100)

        dao.updateHuntapProgress(
            huntapId = huntapId,
            stageCode = nextStage.code,
            completedUnits = finalCompleted,
            progressPercent = finalProgress,
            hasCleanWaterPsu = hasCleanWaterPsu ?: existing.hasCleanWaterPsu,
            hasElectricityAccess = hasElectricityAccess ?: existing.hasElectricityAccess,
            hasDisabilityRamp = hasDisabilityRamp ?: existing.hasDisabilityRamp,
            photoUri = photoUri.trim(),
            updatedAt = System.currentTimeMillis()
        )
        attemptRelay(context)
        return Result.success(Unit)
    }

    private fun defaultFundingForSector(sector: JitupasnaSector): R3pFundingSource = when (sector) {
        JitupasnaSector.PERMUKIMAN -> R3pFundingSource.APBN_HIBAH_RR
        JitupasnaSector.INFRASTRUKTUR -> R3pFundingSource.KEMENTERIAN_LEMBAGA
        JitupasnaSector.EKONOMI_PRODUKTIF -> R3pFundingSource.APBD_KAB
        JitupasnaSector.SOSIAL -> R3pFundingSource.APBN_HIBAH_RR
        JitupasnaSector.LINTAS_SEKTOR -> R3pFundingSource.APBD_KAB
    }

    private fun defaultPicForSector(sector: JitupasnaSector): String = when (sector) {
        JitupasnaSector.PERMUKIMAN -> "Dinas Perkim & BPBD"
        JitupasnaSector.INFRASTRUKTUR -> "Dinas PUPR"
        JitupasnaSector.EKONOMI_PRODUKTIF -> "Dinas Pertanian & Perikanan"
        JitupasnaSector.SOSIAL -> "Dinsos, Dinkes & Disdikbud"
        JitupasnaSector.LINTAS_SEKTOR -> "Bappeda & BPBD"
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
                Log.w(TAG, "Relay R3P/Huntap tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (item in runCatching { dao.getPendingPrograms() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_R3P_PROGRAMS)
                    .document(item.programId)
                    .setMergeWithVersion(buildProgramFirestoreMap(item))
                    .await()
                dao.updateProgramSyncStatus(item.programId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sinkron program R3P ${item.programId}: ${e.message}")
            }
        }
        for (item in runCatching { dao.getPendingHuntaps() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_HUNTAP_RELOCATION)
                    .document(item.huntapId)
                    .setMergeWithVersion(buildHuntapFirestoreMap(item))
                    .await()
                dao.updateHuntapSyncStatus(item.huntapId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sinkron Huntap ${item.huntapId}: ${e.message}")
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
        private const val TAG = "R3pHuntapManager"
        const val DEFAULT_INCIDENT_ID = "INC-MM-ACTIVE"
        const val COL_R3P_PROGRAMS = "r3p_program_items"
        const val COL_HUNTAP_RELOCATION = "huntap_relocation_units"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun buildProgramFirestoreMap(entity: R3pProgramEntity): Map<String, Any> = mapOf(
            "programId" to entity.programId,
            "incidentId" to entity.incidentId,
            "sourceJitupasnaId" to entity.sourceJitupasnaId,
            "sectorCode" to entity.sectorCode,
            "activityTitle" to entity.activityTitle,
            "fundingSourceCode" to entity.fundingSourceCode,
            "fiscalYear" to entity.fiscalYear,
            "targetDistrict" to entity.targetDistrict,
            "budgetPaguRupiah" to entity.budgetPaguRupiah,
            "realizationRupiah" to entity.realizationRupiah,
            "physicalProgressPercent" to entity.physicalProgressPercent,
            "statusCode" to entity.statusCode,
            "picAgency" to entity.picAgency,
            "notes" to entity.notes,
            "recordedByName" to entity.recordedByName,
            "recordedByNip" to entity.recordedByNip,
            "recordedByRole" to entity.recordedByRole,
            "approvedByName" to entity.approvedByName,
            "approvedByNip" to entity.approvedByNip,
            "createdAt" to entity.createdAt,
            "updatedAt" to entity.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun buildHuntapFirestoreMap(entity: HuntapProgressEntity): Map<String, Any> = mapOf(
            "huntapId" to entity.huntapId,
            "incidentId" to entity.incidentId,
            "siteName" to entity.siteName,
            "district" to entity.district,
            "originHazardZone" to entity.originHazardZone,
            "isRelocationSafeKrb" to entity.isRelocationSafeKrb,
            "targetUnits" to entity.targetUnits,
            "completedUnits" to entity.completedUnits,
            "stageCode" to entity.stageCode,
            "progressPercent" to entity.progressPercent,
            "hasCleanWaterPsu" to entity.hasCleanWaterPsu,
            "hasElectricityAccess" to entity.hasElectricityAccess,
            "hasDisabilityRamp" to entity.hasDisabilityRamp,
            "photoUri" to entity.photoUri,
            "notes" to entity.notes,
            "recordedByName" to entity.recordedByName,
            "recordedByNip" to entity.recordedByNip,
            "recordedByRole" to entity.recordedByRole,
            "createdAt" to entity.createdAt,
            "updatedAt" to entity.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun createDefault(context: Context): R3pHuntapManager {
            val appCtx = context.applicationContext ?: context
            val db = AppDatabase.getInstance(appCtx)
            return R3pHuntapManager(
                dao = db.r3pHuntapDao(),
                jitupasnaDao = db.jitupasnaDao(),
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
