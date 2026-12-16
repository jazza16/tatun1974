package com.example.data.repository

import com.example.data.local.TrcAssetCategory
import com.example.data.local.TrcAssetDao
import com.example.data.local.TrcAssetEntity
import com.example.data.local.TrcAssetLogEntity
import com.example.data.local.TrcAssetLogType
import com.example.data.local.TrcAssetStatus
import com.example.data.local.TrcAssetSyncStatus
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID

data class TrcAssetReadinessSummary(
    val totalAssets: Int = 0,
    val readyCount: Int = 0,
    val inUseCount: Int = 0,
    val maintenanceOrDamagedCount: Int = 0,
    val serviceDueWithin7DaysCount: Int = 0
)

/**
 * Lapisan logika operasional untuk modul Inventaris & Kesiapan Aset TRC.
 * Seluruh mutasi bersifat offline-first (Room) dengan penanda `PENDING_RELAY`
 * sebelum diteruskan ke Cloud Firestore.
 */
class TrcAssetManager(
    private val dao: TrcAssetDao,
    private val firestore: FirebaseFirestore
) {

    fun generateAssetId(category: String): String {
        val shortPrefix = when (category.trim().uppercase(Locale.US)) {
            TrcAssetCategory.PERAHU_KARET -> "PERAHU"
            TrcAssetCategory.GENSET -> "GENSET"
            TrcAssetCategory.POMPA_AIR -> "POMPA"
            TrcAssetCategory.CHAINSAW -> "CHAINSAW"
            TrcAssetCategory.KENDARAAN -> "KENDARAAN"
            TrcAssetCategory.KOMUNIKASI -> "KOMUNIKASI"
            else -> "LAINNYA"
        }
        val tsSuffix = (System.currentTimeMillis() % 1_000_000L).toString().padStart(6, '0')
        val randSuffix = UUID.randomUUID().toString().take(4).uppercase(Locale.US)
        return "AST-$shortPrefix-$tsSuffix-$randSuffix"
    }

    fun generateQrPayload(assetId: String): String {
        return "SIPAGAR-ASSET:${assetId.trim()}"
    }

    suspend fun upsertAsset(asset: TrcAssetEntity): TrcAssetEntity {
        val resolvedId = asset.assetId.trim().ifBlank { generateAssetId(asset.category) }
        val updated = asset.copy(
            assetId = resolvedId,
            updatedAt = System.currentTimeMillis(),
            syncStatus = TrcAssetSyncStatus.PENDING_RELAY
        )
        dao.upsertAsset(updated)
        return updated
    }

    suspend fun upsertAsset(
        assetId: String = "",
        name: String,
        category: String,
        brandType: String,
        serialOrPlate: String,
        yearAcquired: Int? = null,
        storageLocation: String,
        status: String = TrcAssetStatus.READY,
        lastServiceDate: Long? = null,
        nextServiceDate: Long? = null,
        engineHours: Double? = null,
        assignedIncidentId: String? = null,
        assignedToNip: String? = null,
        notes: String? = null
    ): TrcAssetEntity {
        val resolvedId = assetId.trim().ifBlank { generateAssetId(category) }
        val entity = TrcAssetEntity(
            assetId = resolvedId,
            name = name.trim(),
            category = category.trim().ifBlank { TrcAssetCategory.LAINNYA },
            brandType = brandType.trim(),
            serialOrPlate = serialOrPlate.trim(),
            yearAcquired = yearAcquired,
            storageLocation = storageLocation.trim(),
            status = status.trim().ifBlank { TrcAssetStatus.READY },
            lastServiceDate = lastServiceDate,
            nextServiceDate = nextServiceDate,
            engineHours = engineHours,
            assignedIncidentId = assignedIncidentId,
            assignedToNip = assignedToNip,
            notes = notes?.trim(),
            updatedAt = System.currentTimeMillis(),
            syncStatus = TrcAssetSyncStatus.PENDING_RELAY
        )
        dao.upsertAsset(entity)
        return entity
    }

    suspend fun checkoutAsset(
        assetId: String,
        incidentId: String,
        officerNip: String,
        officerName: String,
        conditionBefore: String? = null,
        photoUri: String? = null,
        lat: Double? = null,
        lon: Double? = null,
        notes: String? = null
    ): Result<TrcAssetEntity> {
        val existing = dao.getAssetById(assetId)
            ?: return Result.failure(NoSuchElementException("Aset $assetId tidak ditemukan di database lokal."))

        val now = System.currentTimeMillis()
        val updatedAsset = existing.copy(
            status = TrcAssetStatus.IN_USE,
            assignedIncidentId = incidentId.trim().ifBlank { null },
            assignedToNip = officerNip.trim().ifBlank { null },
            updatedAt = now,
            syncStatus = TrcAssetSyncStatus.PENDING_RELAY
        )
        val log = TrcAssetLogEntity(
            logId = "LOG-${UUID.randomUUID().toString().take(12).uppercase(Locale.US)}",
            assetId = existing.assetId,
            type = TrcAssetLogType.CHECKOUT,
            timestamp = now,
            officerNip = officerNip.trim(),
            officerName = officerName.trim(),
            conditionBefore = conditionBefore?.trim() ?: existing.status,
            conditionAfter = TrcAssetStatus.IN_USE,
            notes = notes?.trim(),
            photoUri = photoUri,
            latitude = lat,
            longitude = lon,
            syncStatus = TrcAssetSyncStatus.PENDING_RELAY
        )

        dao.upsertAsset(updatedAsset)
        dao.insertLog(log)
        return Result.success(updatedAsset)
    }

    suspend fun checkinAsset(
        assetId: String,
        officerNip: String,
        officerName: String,
        conditionAfter: String,
        notes: String? = null,
        photoUri: String? = null,
        lat: Double? = null,
        lon: Double? = null
    ): Result<TrcAssetEntity> {
        val existing = dao.getAssetById(assetId)
            ?: return Result.failure(NoSuchElementException("Aset $assetId tidak ditemukan di database lokal."))

        val normalizedCondition = conditionAfter.trim().uppercase(Locale.US)
        val newStatus = when {
            normalizedCondition.contains("RUSAK") || normalizedCondition.contains("DAMAGED") ->
                TrcAssetStatus.DAMAGED
            normalizedCondition.contains("SERVIS") || normalizedCondition.contains("MAINTENANCE") ->
                TrcAssetStatus.MAINTENANCE
            else -> TrcAssetStatus.READY
        }

        val now = System.currentTimeMillis()
        val updatedAsset = existing.copy(
            status = newStatus,
            assignedIncidentId = null,
            assignedToNip = null,
            updatedAt = now,
            syncStatus = TrcAssetSyncStatus.PENDING_RELAY
        )
        val log = TrcAssetLogEntity(
            logId = "LOG-${UUID.randomUUID().toString().take(12).uppercase(Locale.US)}",
            assetId = existing.assetId,
            type = TrcAssetLogType.CHECKIN,
            timestamp = now,
            officerNip = officerNip.trim(),
            officerName = officerName.trim(),
            conditionBefore = existing.status,
            conditionAfter = conditionAfter.trim(),
            notes = notes?.trim(),
            photoUri = photoUri,
            latitude = lat,
            longitude = lon,
            syncStatus = TrcAssetSyncStatus.PENDING_RELAY
        )

        dao.upsertAsset(updatedAsset)
        dao.insertLog(log)
        return Result.success(updatedAsset)
    }

    suspend fun scheduleService(
        assetId: String,
        nextServiceDate: Long,
        vendor: String? = null,
        cost: Long? = null,
        notes: String? = null,
        officerNip: String,
        officerName: String
    ): Result<TrcAssetEntity> {
        val existing = dao.getAssetById(assetId)
            ?: return Result.failure(NoSuchElementException("Aset $assetId tidak ditemukan di database lokal."))

        val now = System.currentTimeMillis()
        val updatedAsset = existing.copy(
            lastServiceDate = now,
            nextServiceDate = nextServiceDate,
            updatedAt = now,
            syncStatus = TrcAssetSyncStatus.PENDING_RELAY
        )
        val log = TrcAssetLogEntity(
            logId = "LOG-${UUID.randomUUID().toString().take(12).uppercase(Locale.US)}",
            assetId = existing.assetId,
            type = TrcAssetLogType.SERVICE,
            timestamp = now,
            officerNip = officerNip.trim(),
            officerName = officerName.trim(),
            conditionBefore = existing.status,
            conditionAfter = existing.status,
            cost = cost,
            vendor = vendor?.trim(),
            notes = notes?.trim(),
            syncStatus = TrcAssetSyncStatus.PENDING_RELAY
        )

        dao.upsertAsset(updatedAsset)
        dao.insertLog(log)
        return Result.success(updatedAsset)
    }

    fun getReadinessSummary(): Flow<TrcAssetReadinessSummary> {
        return dao.getAllAssetsFlow().map { assets ->
            val now = System.currentTimeMillis()
            val sevenDaysThreshold = now + SEVEN_DAYS_MILLIS
            TrcAssetReadinessSummary(
                totalAssets = assets.size,
                readyCount = assets.count { it.status == TrcAssetStatus.READY },
                inUseCount = assets.count { it.status == TrcAssetStatus.IN_USE },
                maintenanceOrDamagedCount = assets.count {
                    it.status == TrcAssetStatus.MAINTENANCE || it.status == TrcAssetStatus.DAMAGED
                },
                serviceDueWithin7DaysCount = assets.count { asset ->
                    val nextDate = asset.nextServiceDate
                    nextDate != null && nextDate <= sevenDaysThreshold
                }
            )
        }
    }

    fun firestoreInstance(): FirebaseFirestore = firestore

    companion object {
        private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
    }
}
