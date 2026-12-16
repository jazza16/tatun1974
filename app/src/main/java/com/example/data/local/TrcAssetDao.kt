package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrcAssetDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAsset(asset: TrcAssetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: TrcAssetLogEntity)

    @Query("SELECT * FROM trc_assets ORDER BY name ASC")
    fun getAllAssetsFlow(): Flow<List<TrcAssetEntity>>

    @Query("SELECT * FROM trc_assets WHERE status = :status")
    suspend fun getAssetsByStatus(status: String): List<TrcAssetEntity>

    @Query("SELECT * FROM trc_assets WHERE assetId = :assetId LIMIT 1")
    suspend fun getAssetById(assetId: String): TrcAssetEntity?

    @Query("SELECT * FROM trc_asset_logs WHERE assetId = :assetId ORDER BY timestamp DESC")
    fun getLogsForAssetFlow(assetId: String): Flow<List<TrcAssetLogEntity>>

    @Query("SELECT * FROM trc_assets WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingAssets(): List<TrcAssetEntity>

    @Query("SELECT * FROM trc_asset_logs WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingLogs(): List<TrcAssetLogEntity>

    @Query("UPDATE trc_assets SET syncStatus = :status WHERE assetId = :assetId")
    suspend fun updateAssetSyncStatus(assetId: String, status: String)

    @Query("UPDATE trc_asset_logs SET syncStatus = :status WHERE logId = :logId")
    suspend fun updateLogSyncStatus(logId: String, status: String)
}
