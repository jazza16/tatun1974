package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "vulnerable_evac_priorities")
data class VulnerableEvacPriorityEntity(
    @PrimaryKey val recordId: String,
    val fullName: String,
    val maskedName: String,
    val ageYears: Int,
    val categoryCode: String,
    val district: String,
    val villageName: String,
    val addressDetail: String,
    val latitude: Double?,
    val longitude: Double?,
    val hazardZoneCode: String,
    val roadAccessCode: String,
    val needsMedicalDevice: Boolean,
    val needsAmbulanceOrStretcher: Boolean,
    val needsWheelchair: Boolean,
    val needsSpecialEscort: Boolean,
    val needsRubberBoat: Boolean,
    val livesAloneNoCaregiver: Boolean,
    val medicalNotes: String,
    val caregiverName: String,
    val caregiverPhone: String,
    val dataSourceCode: String,
    val priorityScore: Int,
    val priorityTierCode: String,
    val evacStatusCode: String,
    val pdpConsentConfirmed: Boolean,
    val lastVerifiedAt: Long,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String,
    val nikMasked: String = ""
)

@Dao
interface VulnerableEvacPriorityDao {
    @Query("SELECT * FROM vulnerable_evac_priorities ORDER BY priorityScore DESC, updatedAt DESC")
    fun observeAll(): Flow<List<VulnerableEvacPriorityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VulnerableEvacPriorityEntity)

    @Query(
        "UPDATE vulnerable_evac_priorities SET evacStatusCode = :statusCode, updatedAt = :updatedAt, syncStatus = 'PENDING_RELAY' WHERE recordId = :recordId"
    )
    suspend fun updateEvacStatus(recordId: String, statusCode: String, updatedAt: Long)

    @Query(
        "UPDATE vulnerable_evac_priorities SET lastVerifiedAt = :verifiedAt, updatedAt = :verifiedAt, recordedByName = :officerName, recordedByNip = :officerNip, recordedByRole = :officerRole, syncStatus = 'PENDING_RELAY' WHERE recordId = :recordId"
    )
    suspend fun markVerified(recordId: String, verifiedAt: Long, officerName: String, officerNip: String = "", officerRole: String)

    @Query("SELECT * FROM vulnerable_evac_priorities WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingSync(): List<VulnerableEvacPriorityEntity>

    @Query("UPDATE vulnerable_evac_priorities SET syncStatus = :status WHERE recordId = :recordId")
    suspend fun updateSyncStatus(recordId: String, status: String)
}
