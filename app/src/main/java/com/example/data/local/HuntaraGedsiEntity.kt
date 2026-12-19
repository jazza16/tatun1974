package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Unit Bilik Hunian Sementara (Huntara) — Perka BNPB No. 3/2023 (min 3,5 m²/jiwa, privasi, aksesibilitas & CFS).
 */
@Entity(tableName = "huntara_units")
data class HuntaraUnitEntity(
    @PrimaryKey val unitId: String,
    val incidentId: String,
    val siteName: String,
    val district: String,
    val blockCode: String,
    val familyKkCount: Int,
    val occupantCount: Int,
    val floorAreaSqm: Double,
    val hasPrivacyPartition: Boolean,
    val hasVentilationLight: Boolean,
    val hasDisabilityRamp: Boolean,
    val hasChildFriendlyAccess: Boolean,
    val status: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

/**
 * Kebutuhan & Pemenuhan Alat Bantu Disabilitas — UU 8/2016, PP 42/2020 & Perka BNPB 14/2014 (ULD-PB).
 * Menggunakan kode penerima/bilik (non-PII penuh) sesuai UU PDP.
 */
@Entity(tableName = "disability_aid_needs")
data class DisabilityAidNeedEntity(
    @PrimaryKey val aidId: String,
    val incidentId: String,
    val huntaraUnitId: String,
    val beneficiaryCode: String,
    val ageGroup: String,
    val gender: String,
    val aidType: String,
    val quantity: Int,
    val fulfillmentStatus: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

/**
 * Kanal Aman Pencegahan & Pelaporan Kekerasan Berbasis Gender (GBV / TPKS) — UU No. 12/2022 Pasal 68.
 * Prinsip privasi sejak perancangan: TIDAK menyimpan nama lengkap atau nomor HP korban.
 */
@Entity(tableName = "gbv_protection_reports")
data class GbvProtectionReportEntity(
    @PrimaryKey val reportId: String,
    val incidentId: String,
    val huntaraOrPosko: String,
    val district: String,
    val category: String,
    val victimAliasCode: String,
    val isMinorUnder18: Boolean,
    val incidentSummary: String,
    val immediateSafetyAction: String,
    val referralAgency: String,
    val caseStatus: String,
    val confidentialityConsent: Boolean,
    val reportedByRole: String,
    val recordedByNip: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Dao
interface HuntaraGedsiDao {
    @Query("SELECT * FROM huntara_units ORDER BY updatedAt DESC")
    fun observeUnits(): Flow<List<HuntaraUnitEntity>>

    @Query("SELECT * FROM disability_aid_needs ORDER BY updatedAt DESC")
    fun observeAids(): Flow<List<DisabilityAidNeedEntity>>

    @Query("SELECT * FROM gbv_protection_reports ORDER BY createdAt DESC")
    fun observeGbvReports(): Flow<List<GbvProtectionReportEntity>>

    @Query("SELECT * FROM huntara_units WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingUnits(): List<HuntaraUnitEntity>

    @Query("SELECT * FROM disability_aid_needs WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingAids(): List<DisabilityAidNeedEntity>

    @Query("SELECT * FROM gbv_protection_reports WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingGbvReports(): List<GbvProtectionReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnit(unit: HuntaraUnitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAid(aid: DisabilityAidNeedEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGbvReport(report: GbvProtectionReportEntity)

    @Query("UPDATE disability_aid_needs SET fulfillmentStatus = :status, updatedAt = :updatedAt, syncStatus = 'PENDING_RELAY' WHERE aidId = :aidId")
    suspend fun updateAidStatus(aidId: String, status: String, updatedAt: Long)

    @Query("UPDATE gbv_protection_reports SET caseStatus = :status, referralAgency = :agency, updatedAt = :updatedAt, syncStatus = 'PENDING_RELAY' WHERE reportId = :reportId")
    suspend fun updateGbvStatus(reportId: String, status: String, agency: String, updatedAt: Long)

    @Query("UPDATE huntara_units SET syncStatus = :syncStatus WHERE unitId = :id")
    suspend fun updateUnitSync(id: String, syncStatus: String)

    @Query("UPDATE disability_aid_needs SET syncStatus = :syncStatus WHERE aidId = :id")
    suspend fun updateAidSync(id: String, syncStatus: String)

    @Query("UPDATE gbv_protection_reports SET syncStatus = :syncStatus WHERE reportId = :id")
    suspend fun updateGbvSync(id: String, syncStatus: String)
}
