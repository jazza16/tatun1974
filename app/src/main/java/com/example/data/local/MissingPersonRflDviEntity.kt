package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Tabel offline-first Pelacakan Korban Hilang, Reuni Keluarga (RFL/PHK), & Antemortem DVI.
 * Menyimpan data terpilah (Perban BNPB 9/2023) & indikator Formulir Ante-Mortem Merah/Pink (Perkap 12/2011).
 * Akses & penyajian publik wajib mematuhi penyamaran (masking) UU PDP No. 27/2022 Pasal 4(2).
 */
@Entity(tableName = "missing_person_rfl_dvi_records")
data class MissingPersonRflDviEntity(
    @PrimaryKey val caseId: String,
    val incidentId: String,
    val caseCategory: String,
    val status: String,
    val fullName: String,
    val ageYears: Int,
    val gender: String,
    val isChildUnder18: Boolean,
    val district: String,
    val villageOrPosko: String,
    val lastSeenLocation: String,
    val lastSeenDateIso: String,
    val reporterName: String,
    val reporterRelation: String,
    val reporterPhone: String,
    val pdpConsentGranted: Boolean,
    val currentPoskoId: String,
    val currentPoskoName: String,
    val reunionNotes: String,
    val dviStage: String,
    val amHasFingerprintRef: Boolean,
    val amHasDentalRecord: Boolean,
    val amHasDnaFamilySample: Boolean,
    val amPhysicalMarks: String,
    val amClothingAndProperty: String,
    val amMedicalNotes: String,
    val amBloodType: String,
    val referralAgency: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String,
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String,
    val antemortemDetailNotes: String = "",
    val antemortemPhotoUri: String = ""
)

@Entity(tableName = "family_reunion_queries")
data class FamilyReunionQueryEntity(
    @PrimaryKey val queryId: String,
    val namaPencari: String,
    val hubungan: String,
    val kontakPencariMasked: String,
    val targetNama: String,
    val targetUsia: Int,
    val targetGender: String,
    val targetCiri: String,
    val missingIdRef: String,
    val pesan: String,
    val statusCode: String, // "MENUNJUK_TINJAUAN" | "DITINJAU_PETUGAS" | "TERHUBUNG"
    val timestamp: Long,
    val syncStatus: String
)

@Dao
interface MissingPersonRflDviDao {
    @Query("SELECT * FROM missing_person_rfl_dvi_records ORDER BY updatedAt DESC")
    fun observeAllRecords(): Flow<List<MissingPersonRflDviEntity>>

    @Query("SELECT * FROM missing_person_rfl_dvi_records WHERE incidentId = :incidentId ORDER BY updatedAt DESC")
    fun observeByIncident(incidentId: String): Flow<List<MissingPersonRflDviEntity>>

    @Query("SELECT * FROM missing_person_rfl_dvi_records WHERE caseId = :caseId LIMIT 1")
    suspend fun getById(caseId: String): MissingPersonRflDviEntity?

    @Query("SELECT * FROM missing_person_rfl_dvi_records WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingRelay(): List<MissingPersonRflDviEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: MissingPersonRflDviEntity)

    @Query(
        """
        UPDATE missing_person_rfl_dvi_records
        SET status = :status,
            currentPoskoId = :currentPoskoId,
            currentPoskoName = :currentPoskoName,
            referralAgency = :referralAgency,
            dviStage = :dviStage,
            reunionNotes = :reunionNotes,
            updatedAt = :updatedAt,
            syncStatus = 'PENDING_RELAY'
        WHERE caseId = :caseId
        """
    )
    suspend fun updateCaseProgress(
        caseId: String,
        status: String,
        currentPoskoId: String,
        currentPoskoName: String,
        referralAgency: String,
        dviStage: String,
        reunionNotes: String,
        updatedAt: Long
    )

    @Query("UPDATE missing_person_rfl_dvi_records SET syncStatus = :syncStatus WHERE caseId = :caseId")
    suspend fun updateSyncStatus(caseId: String, syncStatus: String)

    @Query("SELECT * FROM family_reunion_queries ORDER BY timestamp DESC LIMIT 100")
    fun observeReunionQueries(): Flow<List<FamilyReunionQueryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReunionQuery(query: FamilyReunionQueryEntity)

    @Query("UPDATE family_reunion_queries SET statusCode = :statusCode, missingIdRef = :missingIdRef WHERE queryId = :queryId")
    suspend fun updateReunionQueryStatus(queryId: String, statusCode: String, missingIdRef: String)
}
