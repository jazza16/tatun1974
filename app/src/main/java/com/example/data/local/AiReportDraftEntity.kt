package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Entity Room additive untuk menampung draf Laporan Harian hasil ekstraksi AI (`ai-proxy`)
 * dari notifikasi grup WhatsApp resmi (`WA_NLS`) atau Share Intent (`WA_SHARE`).
 *
 * ATURAN MUTLAK:
 * - Record baru dari `NotificationListenerService` SELALU berstatus `DRAFT_AI` dan
 *   TIDAK pernah otomatis disimpan ke `laporan_harian` atau disinkronkan ke Cloud Firestore.
 * - Teks mentah disimpan dalam bentuk teredaksi PII (`redactedRawText`) + hash SHA-256 (`rawTextHash`).
 */
@Entity(
    tableName = "ai_report_drafts",
    indices = [
        Index(value = ["status"]),
        Index(value = ["rawTextHash"]),
        Index(value = ["createdAt"])
    ]
)
data class AiReportDraftEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val batchId: String = "",
    val draftTitle: String = "",
    val incidentType: String = "",
    val groupName: String = "",
    val rawTextHash: String = "",
    val redactedRawText: String = "",
    val parsedJson: String = "",
    val status: String = STATUS_DRAFT_AI,
    val source: String = SOURCE_WA_NLS,
    val linkedLaporanId: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_DRAFT_AI = "DRAFT_AI"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SYNCED = "SYNCED"
        const val STATUS_DISCARDED = "DISCARDED"

        const val SOURCE_WA_NLS = "WA_NLS"
        const val SOURCE_WA_SHARE = "WA_SHARE"
    }
}

@Dao
interface AiReportDraftDao {

    @Query("SELECT * FROM ai_report_drafts WHERE status != 'DISCARDED' ORDER BY createdAt DESC, id DESC")
    fun observeAllActiveDrafts(): Flow<List<AiReportDraftEntity>>

    @Query("SELECT COUNT(*) FROM ai_report_drafts WHERE status = 'DRAFT_AI'")
    fun observePendingDraftCount(): Flow<Int>

    @Query("SELECT * FROM ai_report_drafts WHERE status != 'DISCARDED' ORDER BY createdAt DESC, id DESC")
    suspend fun getAllActiveDraftsSync(): List<AiReportDraftEntity>

    @Query("SELECT * FROM ai_report_drafts WHERE status = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingRelayDrafts(): List<AiReportDraftEntity>

    @Query("SELECT * FROM ai_report_drafts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AiReportDraftEntity?

    @Query("SELECT COUNT(*) FROM ai_report_drafts WHERE rawTextHash = :rawTextHash AND status != 'DISCARDED'")
    suspend fun countByRawTextHash(rawTextHash: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraft(draft: AiReportDraftEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDrafts(drafts: List<AiReportDraftEntity>): List<Long>

    @Query(
        "UPDATE ai_report_drafts SET status = :status, linkedLaporanId = :linkedLaporanId, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateStatusAndLinkedLaporan(
        id: Long,
        status: String,
        linkedLaporanId: Int?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE ai_report_drafts SET draftTitle = :draftTitle, parsedJson = :parsedJson, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateParsedJson(
        id: Long,
        draftTitle: String,
        parsedJson: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE ai_report_drafts SET status = 'DISCARDED', updatedAt = :updatedAt WHERE id = :id")
    suspend fun discardDraft(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM ai_report_drafts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
