package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "destana_assessments")
data class DestanaAssessmentEntity(
    @PrimaryKey val assessmentId: String,
    val villageName: String,
    val district: String,
    val skDestanaNumber: String,
    val indicatorScoresCsv: String,
    val totalScore: Int,
    val tierCode: String,
    val volunteerCount: Int,
    val femaleVolunteerCount: Int,
    val assemblyPointCount: Int,
    val signageCount: Int,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Entity(tableName = "ksb_spab_units")
data class KsbSpabUnitEntity(
    @PrimaryKey val unitId: String,
    val programTypeCode: String, // KSB / SPAB
    val unitName: String,
    val district: String,
    val villageName: String,
    val activeMembersCount: Int,
    val femaleMembersCount: Int,
    val hasEmergencyBarnOrKit: Boolean, // Lumbung Sosial KSB / Tas Siaga SPAB
    val pilar1SafeFacility: Boolean,
    val pilar2DisasterMgmt: Boolean,
    val pilar3RiskEducation: Boolean,
    val assemblyPointDesc: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Entity(tableName = "community_drill_logs")
data class CommunityDrillLogEntity(
    @PrimaryKey val drillId: String,
    val programTypeCode: String, // DESTANA / KSB / SPAB
    val locationName: String,
    val district: String,
    val hazardScenario: String,
    val drillDateLabel: String,
    val participantsCount: Int,
    val evacuationMinutes: Int,
    val statusCode: String, // DIJADWALKAN / SELESAI_TERVERIFIKASI / DITUNDA
    val reportMinutesSummary: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val syncStatus: String,
    val beritaAcaraPhotoUri: String = ""
)

@Dao
interface DestanaKsbSpabDao {
    @Query("SELECT * FROM destana_assessments ORDER BY updatedAt DESC")
    fun observeDestanaAssessments(): Flow<List<DestanaAssessmentEntity>>

    @Query("SELECT * FROM ksb_spab_units ORDER BY updatedAt DESC")
    fun observeKsbSpabUnits(): Flow<List<KsbSpabUnitEntity>>

    @Query("SELECT * FROM community_drill_logs ORDER BY createdAt DESC")
    fun observeDrillLogs(): Flow<List<CommunityDrillLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDestana(entity: DestanaAssessmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnit(entity: KsbSpabUnitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrill(entity: CommunityDrillLogEntity)

    @Query("UPDATE community_drill_logs SET statusCode = :statusCode, syncStatus = 'PENDING_RELAY' WHERE drillId = :drillId")
    suspend fun updateDrillStatus(drillId: String, statusCode: String)

    @Query("SELECT * FROM destana_assessments WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingDestana(): List<DestanaAssessmentEntity>

    @Query("SELECT * FROM ksb_spab_units WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingUnits(): List<KsbSpabUnitEntity>

    @Query("SELECT * FROM community_drill_logs WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingDrills(): List<CommunityDrillLogEntity>

    @Query("UPDATE destana_assessments SET syncStatus = :status WHERE assessmentId = :id")
    suspend fun updateDestanaSync(id: String, status: String)

    @Query("UPDATE ksb_spab_units SET syncStatus = :status WHERE unitId = :id")
    suspend fun updateUnitSync(id: String, status: String)

    @Query("UPDATE community_drill_logs SET syncStatus = :status WHERE drillId = :id")
    suspend fun updateDrillSync(id: String, status: String)
}
