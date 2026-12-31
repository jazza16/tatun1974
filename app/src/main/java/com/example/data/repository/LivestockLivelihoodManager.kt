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
import com.example.data.local.LivelihoodAssetEntity
import com.example.data.local.LivestockFeedDistributionEntity
import com.example.data.local.LivestockLivelihoodDao
import com.example.data.local.LivestockShelterEntity
import com.example.data.local.OfficerAuthManager
import com.example.model.FeedSupportType
import com.example.model.InsuranceProgramType
import com.example.model.LivelihoodAssetCondition
import com.example.model.LivelihoodSector
import com.example.model.LivestockLivelihoodEvaluator
import com.example.model.LivestockSpecies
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
 * Pengelola offline-first Evakuasi Ternak, Aset Mata Pencaharian (Perahu/Sawah/Alat Kerja) & Distribusi Pakan/Veteriner.
 */
class LivestockLivelihoodManager(
    private val dao: LivestockLivelihoodDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observeShelters(): Flow<List<LivestockShelterEntity>> = dao.observeShelters()
    fun observeAssets(): Flow<List<LivelihoodAssetEntity>> = dao.observeAssets()
    fun observeFeedDistributions(): Flow<List<LivestockFeedDistributionEntity>> = dao.observeFeedDistributions()

    suspend fun saveShelter(
        incidentId: String,
        shelterName: String,
        district: String,
        species: LivestockSpecies,
        headCount: Int,
        sickCount: Int,
        deceasedCount: Int,
        hasCleanWater: Boolean,
        hasFeedSupply: Boolean,
        hasVetAccess: Boolean,
        hasHealthySickSegregation: Boolean,
        carcassSanitized: Boolean,
        notes: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<LivestockShelterEntity> {
        LivestockLivelihoodEvaluator.validateShelterInput(officerRole, shelterName, headCount, sickCount, deceasedCount)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val id = "TRK-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = LivestockShelterEntity(
            shelterId = id,
            incidentId = incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            shelterName = shelterName.trim(),
            district = district.trim().ifBlank { "Kota Mukomuko" },
            speciesCode = species.code,
            headCount = headCount,
            sickCount = sickCount,
            deceasedCount = deceasedCount,
            hasCleanWater = hasCleanWater,
            hasFeedSupply = hasFeedSupply,
            hasVetAccess = hasVetAccess,
            hasHealthySickSegregation = hasHealthySickSegregation,
            carcassSanitized = carcassSanitized,
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas Lapangan" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertShelter(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun markCarcassSanitized(
        shelterId: String,
        sanitized: Boolean,
        officerRole: String,
        context: Context? = null
    ): Result<Unit> {
        if (!LivestockLivelihoodEvaluator.canManageLivestockAndLivelihood(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin memperbarui status sanitasi bangkai."))
        }
        dao.updateCarcassSanitized(shelterId, sanitized, System.currentTimeMillis())
        attemptRelay(context)
        return Result.success(Unit)
    }

    suspend fun saveAsset(
        incidentId: String,
        district: String,
        sector: LivelihoodSector,
        ownerCode: String,
        assetName: String,
        quantity: Int,
        condition: LivelihoodAssetCondition,
        insurance: InsuranceProgramType,
        estimatedLossRupiah: Long,
        notes: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<LivelihoodAssetEntity> {
        LivestockLivelihoodEvaluator.validateAssetInput(officerRole, ownerCode, assetName, quantity, estimatedLossRupiah)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val id = "AST-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = LivelihoodAssetEntity(
            assetId = id,
            incidentId = incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            district = district.trim().ifBlank { "Kota Mukomuko" },
            sectorCode = sector.code,
            ownerCode = ownerCode.trim().take(32),
            assetName = assetName.trim(),
            quantity = quantity,
            conditionCode = condition.code,
            insuranceCode = insurance.code,
            estimatedLossRupiah = estimatedLossRupiah,
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas Lapangan" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertAsset(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun saveFeedDistribution(
        incidentId: String,
        shelterId: String,
        shelterName: String,
        supportType: FeedSupportType,
        quantity: Double,
        unitLabel: String,
        sourceAgency: String,
        notes: String,
        officerName: String,
        officerRole: String,
        context: Context? = null,
        officerNip: String = ""
    ): Result<LivestockFeedDistributionEntity> {
        LivestockLivelihoodEvaluator.validateFeedDistributionInput(officerRole, shelterName, quantity, sourceAgency)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val id = "PKN-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = LivestockFeedDistributionEntity(
            distId = id,
            incidentId = incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            shelterId = shelterId.trim(),
            shelterName = shelterName.trim(),
            supportTypeCode = supportType.code,
            quantity = quantity,
            unitLabel = unitLabel.trim().ifBlank { "kg" },
            sourceAgency = sourceAgency.trim(),
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas Lapangan" },
            recordedByNip = officerNip.trim().take(40),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertFeedDistribution(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    private suspend fun attemptRelay(context: Context?) {
        val isDemo = context != null && (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive())
        if (!isDemo) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Relay ternak/aset tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (s in runCatching { dao.getPendingShelters() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_SHELTERS).document(s.shelterId).setMergeWithVersion(s.toMap()).await()
                dao.updateShelterSync(s.shelterId, STATUS_SENT_CLOUD); synced++
            } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
        for (a in runCatching { dao.getPendingAssets() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_ASSETS).document(a.assetId).setMergeWithVersion(a.toMap()).await()
                dao.updateAssetSync(a.assetId, STATUS_SENT_CLOUD); synced++
            } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
        for (f in runCatching { dao.getPendingFeedDistributions() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_FEEDS).document(f.distId).setMergeWithVersion(f.toMap()).await()
                dao.updateFeedSync(f.distId, STATUS_SENT_CLOUD); synced++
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

    private fun LivestockShelterEntity.toMap(): Map<String, Any> = mapOf(
        "shelterId" to shelterId, "incidentId" to incidentId, "shelterName" to shelterName,
        "district" to district, "speciesCode" to speciesCode, "headCount" to headCount,
        "sickCount" to sickCount, "deceasedCount" to deceasedCount,
        "hasCleanWater" to hasCleanWater, "hasFeedSupply" to hasFeedSupply,
        "hasVetAccess" to hasVetAccess, "hasHealthySickSegregation" to hasHealthySickSegregation,
        "carcassSanitized" to carcassSanitized, "notes" to notes,
        "recordedByName" to recordedByName, "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt, "updatedAt" to updatedAt, "syncStatus" to STATUS_SENT_CLOUD
    )

    private fun LivelihoodAssetEntity.toMap(): Map<String, Any> = mapOf(
        "assetId" to assetId, "incidentId" to incidentId, "district" to district,
        "sectorCode" to sectorCode, "ownerCode" to ownerCode, "assetName" to assetName,
        "quantity" to quantity, "conditionCode" to conditionCode, "insuranceCode" to insuranceCode,
        "estimatedLossRupiah" to estimatedLossRupiah, "notes" to notes,
        "recordedByName" to recordedByName, "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt, "updatedAt" to updatedAt, "syncStatus" to STATUS_SENT_CLOUD
    )

    private fun LivestockFeedDistributionEntity.toMap(): Map<String, Any> = mapOf(
        "distId" to distId, "incidentId" to incidentId, "shelterId" to shelterId,
        "shelterName" to shelterName, "supportTypeCode" to supportTypeCode,
        "quantity" to quantity, "unitLabel" to unitLabel, "sourceAgency" to sourceAgency,
        "notes" to notes, "recordedByName" to recordedByName, "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt, "syncStatus" to STATUS_SENT_CLOUD
    )

    companion object {
        private const val TAG = "LivestockLivelihoodMgr"
        const val COL_SHELTERS = "livestock_shelters"
        const val COL_ASSETS = "livelihood_assets"
        const val COL_FEEDS = "livestock_feed_distributions"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun createDefault(context: Context): LivestockLivelihoodManager {
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getInstance(appCtx).livestockLivelihoodDao()
            return LivestockLivelihoodManager(
                dao = dao,
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
