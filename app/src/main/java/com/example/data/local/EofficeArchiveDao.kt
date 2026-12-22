package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO untuk tabel `eoffice_archives` (Arsip Surat Laporan Warga Terkompresi).
 */
@Dao
interface EofficeArchiveDao {

    @Query("SELECT * FROM eoffice_archives ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<EofficeArchiveEntity>>

    @Query("SELECT * FROM eoffice_archives ORDER BY createdAt DESC")
    suspend fun getAllSync(): List<EofficeArchiveEntity>

    @Query("SELECT * FROM eoffice_archives WHERE archiveId = :archiveId LIMIT 1")
    suspend fun getById(archiveId: String): EofficeArchiveEntity?

    @Query("SELECT * FROM eoffice_archives WHERE reportId = :reportId LIMIT 1")
    suspend fun getByReportId(reportId: String): EofficeArchiveEntity?

    @Query("SELECT * FROM eoffice_archives WHERE tahun = :tahun AND bulan = :bulan ORDER BY createdAt DESC")
    suspend fun getByYearMonth(tahun: Int, bulan: Int): List<EofficeArchiveEntity>

    @Query("SELECT * FROM eoffice_archives WHERE tahun = :tahun ORDER BY bulan ASC, createdAt DESC")
    suspend fun getByYear(tahun: Int): List<EofficeArchiveEntity>

    @Query("SELECT * FROM eoffice_archives WHERE syncStatus = 'PENDING_RELAY' ORDER BY createdAt ASC")
    suspend fun getPendingRelay(): List<EofficeArchiveEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EofficeArchiveEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<EofficeArchiveEntity>)

    @Query(
        "UPDATE eoffice_archives SET status = :status, petugasVerifikasi = :petugasVerifikasi, " +
            "syncStatus = :syncStatus WHERE archiveId = :archiveId"
    )
    suspend fun updateStatusAndVerifier(
        archiveId: String,
        status: String,
        petugasVerifikasi: String,
        syncStatus: String = EofficeArchiveSyncStatus.PENDING_RELAY
    ): Int

    @Query(
        "UPDATE eoffice_archives SET fileUrl = :fileUrl, thumbnailUrl = :thumbnailUrl, " +
            "syncStatus = :syncStatus WHERE archiveId = :archiveId"
    )
    suspend fun updateUploadedUrls(
        archiveId: String,
        fileUrl: String,
        thumbnailUrl: String,
        syncStatus: String = EofficeArchiveSyncStatus.SYNCED
    ): Int

    @Query("UPDATE eoffice_archives SET syncStatus = :syncStatus WHERE archiveId = :archiveId")
    suspend fun updateSyncStatus(archiveId: String, syncStatus: String): Int

    @Query("DELETE FROM eoffice_archives WHERE archiveId = :archiveId")
    suspend fun deleteById(archiveId: String): Int
}
