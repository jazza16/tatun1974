package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "livestock_shelters")
data class LivestockShelterEntity(
    @PrimaryKey val shelterId: String,
    val incidentId: String,
    val shelterName: String,
    val district: String,
    val speciesCode: String,
    val headCount: Int,
    val sickCount: Int,
    val deceasedCount: Int,
    val hasCleanWater: Boolean,
    val hasFeedSupply: Boolean,
    val hasVetAccess: Boolean,
    val hasHealthySickSegregation: Boolean,
    val carcassSanitized: Boolean,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Entity(tableName = "livelihood_assets")
data class LivelihoodAssetEntity(
    @PrimaryKey val assetId: String,
    val incidentId: String,
    val district: String,
    val sectorCode: String,
    val ownerCode: String,
    val assetName: String,
    val quantity: Int,
    val conditionCode: String,
    val insuranceCode: String,
    val estimatedLossRupiah: Long,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Entity(tableName = "livestock_feed_distributions")
data class LivestockFeedDistributionEntity(
    @PrimaryKey val distId: String,
    val incidentId: String,
    val shelterId: String,
    val shelterName: String,
    val supportTypeCode: String,
    val quantity: Double,
    val unitLabel: String,
    val sourceAgency: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val syncStatus: String
)

@Dao
interface LivestockLivelihoodDao {
    @Query("SELECT * FROM livestock_shelters ORDER BY updatedAt DESC")
    fun observeShelters(): Flow<List<LivestockShelterEntity>>

    @Query("SELECT * FROM livelihood_assets ORDER BY updatedAt DESC")
    fun observeAssets(): Flow<List<LivelihoodAssetEntity>>

    @Query("SELECT * FROM livestock_feed_distributions ORDER BY createdAt DESC")
    fun observeFeedDistributions(): Flow<List<LivestockFeedDistributionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShelter(entity: LivestockShelterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAsset(entity: LivelihoodAssetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeedDistribution(entity: LivestockFeedDistributionEntity)

    @Query("UPDATE livestock_shelters SET carcassSanitized = :sanitized, updatedAt = :updatedAt, syncStatus = 'PENDING_RELAY' WHERE shelterId = :shelterId")
    suspend fun updateCarcassSanitized(shelterId: String, sanitized: Boolean, updatedAt: Long)

    @Query("SELECT * FROM livestock_shelters WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingShelters(): List<LivestockShelterEntity>

    @Query("SELECT * FROM livelihood_assets WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingAssets(): List<LivelihoodAssetEntity>

    @Query("SELECT * FROM livestock_feed_distributions WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingFeedDistributions(): List<LivestockFeedDistributionEntity>

    @Query("UPDATE livestock_shelters SET syncStatus = :status WHERE shelterId = :id")
    suspend fun updateShelterSync(id: String, status: String)

    @Query("UPDATE livelihood_assets SET syncStatus = :status WHERE assetId = :id")
    suspend fun updateAssetSync(id: String, status: String)

    @Query("UPDATE livestock_feed_distributions SET syncStatus = :status WHERE distId = :id")
    suspend fun updateFeedSync(id: String, status: String)
}
