package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PoskoHealthDao {

    // -------------------------------------------------------------------------
    // Insert / Upsert
    // -------------------------------------------------------------------------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealthDaily(entry: ShelterHealthDailyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedicineStock(stock: ShelterMedicineStockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPatientReferral(referral: PatientReferralEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPsychosocialLog(log: PsychosocialLogEntity)

    // -------------------------------------------------------------------------
    // Flow per Posko & Global
    // -------------------------------------------------------------------------

    @Query("SELECT * FROM shelter_health_daily WHERE poskoId = :poskoId ORDER BY tanggal DESC, timestamp DESC")
    fun getHealthDailyByPoskoFlow(poskoId: String): Flow<List<ShelterHealthDailyEntity>>

    @Query("SELECT * FROM shelter_health_daily ORDER BY tanggal DESC, timestamp DESC")
    fun getAllHealthDailyFlow(): Flow<List<ShelterHealthDailyEntity>>

    @Query("SELECT * FROM shelter_medicine_stocks WHERE poskoId = :poskoId ORDER BY namaObat ASC")
    fun getMedicineStockByPoskoFlow(poskoId: String): Flow<List<ShelterMedicineStockEntity>>

    @Query("SELECT * FROM shelter_medicine_stocks ORDER BY namaObat ASC")
    fun getAllMedicineStockFlow(): Flow<List<ShelterMedicineStockEntity>>

    @Query("SELECT * FROM patient_referrals WHERE poskoId = :poskoId ORDER BY timestamp DESC")
    fun getPatientReferralsByPoskoFlow(poskoId: String): Flow<List<PatientReferralEntity>>

    @Query("SELECT * FROM patient_referrals ORDER BY timestamp DESC")
    fun getAllPatientReferralsFlow(): Flow<List<PatientReferralEntity>>

    @Query("SELECT * FROM psychosocial_logs WHERE poskoId = :poskoId ORDER BY timestamp DESC")
    fun getPsychosocialLogsByPoskoFlow(poskoId: String): Flow<List<PsychosocialLogEntity>>

    @Query("SELECT * FROM psychosocial_logs ORDER BY timestamp DESC")
    fun getAllPsychosocialLogsFlow(): Flow<List<PsychosocialLogEntity>>

    // -------------------------------------------------------------------------
    // Antrean Sinkronisasi PENDING_RELAY & Pembaruan Status
    // -------------------------------------------------------------------------

    @Query("SELECT * FROM shelter_health_daily WHERE syncStatus = 'PENDING_RELAY' ORDER BY timestamp ASC")
    suspend fun getPendingHealthDaily(): List<ShelterHealthDailyEntity>

    @Query("SELECT * FROM shelter_medicine_stocks WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingMedicineStocks(): List<ShelterMedicineStockEntity>

    @Query("SELECT * FROM patient_referrals WHERE syncStatus = 'PENDING_RELAY' ORDER BY timestamp ASC")
    suspend fun getPendingPatientReferrals(): List<PatientReferralEntity>

    @Query("SELECT * FROM psychosocial_logs WHERE syncStatus = 'PENDING_RELAY' ORDER BY timestamp ASC")
    suspend fun getPendingPsychosocialLogs(): List<PsychosocialLogEntity>

    @Query("UPDATE shelter_health_daily SET syncStatus = :status WHERE healthDailyId = :healthDailyId")
    suspend fun updateHealthDailySyncStatus(healthDailyId: String, status: String)

    @Query("UPDATE shelter_medicine_stocks SET syncStatus = :status WHERE medicineId = :medicineId")
    suspend fun updateMedicineStockSyncStatus(medicineId: String, status: String)

    @Query("UPDATE patient_referrals SET syncStatus = :status WHERE referralId = :referralId")
    suspend fun updatePatientReferralSyncStatus(referralId: String, status: String)

    @Query("UPDATE psychosocial_logs SET syncStatus = :status WHERE sessionId = :sessionId")
    suspend fun updatePsychosocialLogSyncStatus(sessionId: String, status: String)
}
