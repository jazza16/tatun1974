package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "dibi_export_audit_logs")
data class DibiExportAuditEntity(
    @PrimaryKey val exportId: String,
    val incidentId: String,
    val mapperVersion: String,
    val formatCode: String, // JSON_SATUDATA | CSV_EXCEL_DIBI | XML_DIBI_BNPB
    val kemendagriCode: String,
    val districtName: String,
    val hazardCode: String,
    val recordSummaryNonPii: String,
    val sha256Checksum: String,
    val fileSizeBytes: Int,
    val exportedByName: String,
    val exportedByNip: String,
    val exportedByRole: String,
    val exportedAt: Long,
    val syncStatus: String // PENDING_RELAY | SENT_CLOUD
)

@Dao
interface DibiExportAuditDao {
    @Query("SELECT * FROM dibi_export_audit_logs ORDER BY exportedAt DESC")
    fun observeExports(): Flow<List<DibiExportAuditEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExportLog(entity: DibiExportAuditEntity)

    @Query("SELECT * FROM dibi_export_audit_logs WHERE syncStatus != 'SENT_CLOUD'")
    suspend fun getPendingExports(): List<DibiExportAuditEntity>

    @Query("UPDATE dibi_export_audit_logs SET syncStatus = :syncStatus WHERE exportId = :exportId")
    suspend fun updateSyncStatus(exportId: String, syncStatus: String)
}
