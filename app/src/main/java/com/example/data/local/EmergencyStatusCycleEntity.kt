package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Riwayat hukum resmi Siklus Waktu Status Keadaan Darurat Bencana Kabupaten Mukomuko
 * (Penetapan SK Baru, Perpanjangan SK ke-N, Transisi Darurat ke Pemulihan, dan Pengakhiran Status).
 */
@Entity(tableName = "emergency_status_cycle_logs")
data class EmergencyStatusCycleLogEntity(
    @PrimaryKey
    val cycleId: String,
    val incidentId: String,
    val actionType: String, // PENETAPAN / PERPANJANGAN / TRANSISI_FASE / PENUTUPAN
    val phaseCode: String, // NORMAL / SIAGA_DARURAT / TANGGAP_DARURAT / TRANSISI_DARURAT
    val phaseLabel: String,
    val skNumber: String,
    val skDateIso: String,
    val startDateIso: String,
    val endDateIso: String,
    val durationDays: Int,
    val extensionNumber: Int,
    val legalBasisSummary: String,
    val rationale: String,
    val sarEvaluated: Boolean = false,
    val decidedByName: String,
    val decidedByNip: String,
    val decidedByRole: String,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_RELAY"
)

@Dao
interface EmergencyStatusCycleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(entry: EmergencyStatusCycleLogEntity)

    @Query("SELECT * FROM emergency_status_cycle_logs WHERE incidentId = :incidentId ORDER BY createdAt DESC")
    fun observeLogsByIncident(incidentId: String): Flow<List<EmergencyStatusCycleLogEntity>>

    @Query("SELECT * FROM emergency_status_cycle_logs ORDER BY createdAt DESC LIMIT 100")
    fun observeAllLogs(): Flow<List<EmergencyStatusCycleLogEntity>>

    @Query("SELECT * FROM emergency_status_cycle_logs WHERE incidentId = :incidentId ORDER BY createdAt DESC")
    suspend fun getLogsByIncident(incidentId: String): List<EmergencyStatusCycleLogEntity>

    @Query("SELECT * FROM emergency_status_cycle_logs WHERE syncStatus = 'PENDING_RELAY' ORDER BY createdAt ASC")
    suspend fun getPendingRelayLogs(): List<EmergencyStatusCycleLogEntity>

    @Query("UPDATE emergency_status_cycle_logs SET syncStatus = :status WHERE cycleId = :cycleId")
    suspend fun updateSyncStatus(cycleId: String, status: String)
}
