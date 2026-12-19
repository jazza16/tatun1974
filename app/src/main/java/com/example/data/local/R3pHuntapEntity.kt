package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Program Aksi Rencana Rehabilitasi dan Rekonstruksi Pascabencana (R3P) Multi-Tahun & Multi-Pendanaan
 * sesuai Peraturan BNPB No. 5 Tahun 2017.
 */
@Entity(tableName = "r3p_program_items")
data class R3pProgramEntity(
    @PrimaryKey val programId: String,
    val incidentId: String,
    val sourceJitupasnaId: String,
    val sectorCode: String,
    val activityTitle: String,
    val fundingSourceCode: String,
    val fiscalYear: Int,
    val targetDistrict: String,
    val budgetPaguRupiah: Long,
    val realizationRupiah: Long,
    val physicalProgressPercent: Int,
    val statusCode: String,
    val picAgency: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val approvedByName: String = "",
    val approvedByNip: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

/**
 * Pemantauan Progres Hunian Tetap (Huntap) & Relokasi Aman KRB / RTRW.
 */
@Entity(tableName = "huntap_relocation_units")
data class HuntapProgressEntity(
    @PrimaryKey val huntapId: String,
    val incidentId: String,
    val siteName: String,
    val district: String,
    val originHazardZone: String,
    val isRelocationSafeKrb: Boolean,
    val targetUnits: Int,
    val completedUnits: Int,
    val stageCode: String,
    val progressPercent: Int,
    val hasCleanWaterPsu: Boolean,
    val hasElectricityAccess: Boolean,
    val hasDisabilityRamp: Boolean,
    val photoUri: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Dao
interface R3pHuntapDao {
    @Query("SELECT * FROM r3p_program_items ORDER BY fiscalYear ASC, updatedAt DESC")
    fun observePrograms(): Flow<List<R3pProgramEntity>>

    @Query("SELECT * FROM huntap_relocation_units ORDER BY updatedAt DESC")
    fun observeHuntaps(): Flow<List<HuntapProgressEntity>>

    @Query("SELECT * FROM r3p_program_items WHERE programId = :programId LIMIT 1")
    suspend fun getProgramById(programId: String): R3pProgramEntity?

    @Query("SELECT * FROM r3p_program_items WHERE sourceJitupasnaId = :sourceId LIMIT 1")
    suspend fun getProgramBySourceJitupasnaId(sourceId: String): R3pProgramEntity?

    @Query("SELECT * FROM huntap_relocation_units WHERE huntapId = :huntapId LIMIT 1")
    suspend fun getHuntapById(huntapId: String): HuntapProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgram(entity: R3pProgramEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHuntap(entity: HuntapProgressEntity)

    @Query(
        """
        UPDATE r3p_program_items
        SET statusCode = :statusCode,
            realizationRupiah = :realizationRupiah,
            physicalProgressPercent = :physicalProgressPercent,
            approvedByName = CASE WHEN :approvedByName != '' THEN :approvedByName ELSE approvedByName END,
            approvedByNip = CASE WHEN :approvedByNip != '' THEN :approvedByNip ELSE approvedByNip END,
            updatedAt = :updatedAt,
            syncStatus = 'PENDING_RELAY'
        WHERE programId = :programId
        """
    )
    suspend fun updateProgramProgress(
        programId: String,
        statusCode: String,
        realizationRupiah: Long,
        physicalProgressPercent: Int,
        approvedByName: String,
        approvedByNip: String,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE huntap_relocation_units
        SET stageCode = :stageCode,
            completedUnits = :completedUnits,
            progressPercent = :progressPercent,
            hasCleanWaterPsu = :hasCleanWaterPsu,
            hasElectricityAccess = :hasElectricityAccess,
            hasDisabilityRamp = :hasDisabilityRamp,
            photoUri = CASE WHEN :photoUri != '' THEN :photoUri ELSE photoUri END,
            updatedAt = :updatedAt,
            syncStatus = 'PENDING_RELAY'
        WHERE huntapId = :huntapId
        """
    )
    suspend fun updateHuntapProgress(
        huntapId: String,
        stageCode: String,
        completedUnits: Int,
        progressPercent: Int,
        hasCleanWaterPsu: Boolean,
        hasElectricityAccess: Boolean,
        hasDisabilityRamp: Boolean,
        photoUri: String,
        updatedAt: Long
    )

    @Query("SELECT * FROM r3p_program_items WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingPrograms(): List<R3pProgramEntity>

    @Query("SELECT * FROM huntap_relocation_units WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingHuntaps(): List<HuntapProgressEntity>

    @Query("UPDATE r3p_program_items SET syncStatus = :syncStatus WHERE programId = :programId")
    suspend fun updateProgramSyncStatus(programId: String, syncStatus: String)

    @Query("UPDATE huntap_relocation_units SET syncStatus = :syncStatus WHERE huntapId = :huntapId")
    suspend fun updateHuntapSyncStatus(huntapId: String, syncStatus: String)
}
