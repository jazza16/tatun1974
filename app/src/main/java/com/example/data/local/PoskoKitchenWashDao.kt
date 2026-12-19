package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO untuk pencatatan operasional Dapur Umum Lapangan dan WASH Posko Pengungsian.
 */
@Dao
interface PoskoKitchenWashDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDapur(log: DapurUmumLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWash(log: WashPoskoDailyEntity)

    @Query("SELECT * FROM dapur_umum_logs WHERE poskoId = :poskoId ORDER BY tanggal DESC, timestamp DESC")
    fun getDapurByPoskoFlow(poskoId: String): Flow<List<DapurUmumLogEntity>>

    @Query("SELECT * FROM wash_posko_daily WHERE poskoId = :poskoId ORDER BY tanggal DESC, timestamp DESC")
    fun getWashByPoskoFlow(poskoId: String): Flow<List<WashPoskoDailyEntity>>

    @Query("SELECT * FROM dapur_umum_logs ORDER BY tanggal DESC, timestamp DESC")
    fun observeAllDapur(): Flow<List<DapurUmumLogEntity>>

    @Query("SELECT * FROM wash_posko_daily ORDER BY tanggal DESC, timestamp DESC")
    fun observeAllWash(): Flow<List<WashPoskoDailyEntity>>

    @Query("SELECT * FROM wash_posko_daily WHERE poskoId = :poskoId ORDER BY tanggal DESC, timestamp DESC LIMIT 1")
    suspend fun getLatestWash(poskoId: String): WashPoskoDailyEntity?

    @Query("SELECT * FROM dapur_umum_logs WHERE syncStatus = 'PENDING_RELAY' ORDER BY timestamp ASC")
    suspend fun getPendingDapur(): List<DapurUmumLogEntity>

    @Query("SELECT * FROM wash_posko_daily WHERE syncStatus = 'PENDING_RELAY' ORDER BY timestamp ASC")
    suspend fun getPendingWash(): List<WashPoskoDailyEntity>

    @Query("UPDATE dapur_umum_logs SET syncStatus = :status WHERE logId = :logId")
    suspend fun updateDapurSync(logId: String, status: String)

    @Query("UPDATE wash_posko_daily SET syncStatus = :status WHERE washId = :washId")
    suspend fun updateWashSync(washId: String, status: String)
}
