package com.example.data.fielddoc

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FieldDocDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDoc(doc: FieldDocumentationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLink(link: FieldDocDailyReportLinkEntity)

    @Query("SELECT * FROM field_documentations WHERE incidentId = :incidentId ORDER BY timestamp DESC")
    fun getByIncidentFlow(incidentId: String): Flow<List<FieldDocumentationEntity>>

    @Query("SELECT * FROM field_documentations ORDER BY timestamp DESC LIMIT 100")
    fun getAllDocsFlow(): Flow<List<FieldDocumentationEntity>>

    @Query("SELECT * FROM field_documentations WHERE petugasNip = :nip ORDER BY timestamp DESC LIMIT 50")
    fun getByPetugasFlow(nip: String): Flow<List<FieldDocumentationEntity>>

    @Query("SELECT * FROM field_documentations WHERE docId = :docId LIMIT 1")
    suspend fun getById(docId: String): FieldDocumentationEntity?

    @Query("SELECT * FROM field_documentations WHERE syncStatus = 'PENDING_RELAY' ORDER BY timestamp ASC")
    suspend fun getPendingRelay(): List<FieldDocumentationEntity>

    @Query("UPDATE field_documentations SET syncStatus = :status, fotoUri = :uri WHERE docId = :docId")
    suspend fun updateSyncAndUri(docId: String, status: String, uri: String?)

    @Query("SELECT d.* FROM field_documentations d INNER JOIN field_doc_report_links l ON d.docId = l.docId WHERE l.reportId = :reportId ORDER BY d.timestamp DESC")
    fun getDocsByReportFlow(reportId: String): Flow<List<FieldDocumentationEntity>>

    @Query("SELECT * FROM field_doc_report_links WHERE docId = :docId")
    suspend fun getLinksByDoc(docId: String): List<FieldDocDailyReportLinkEntity>

    @Query("SELECT * FROM field_doc_report_links ORDER BY linkedAt ASC")
    suspend fun getAllLinks(): List<FieldDocDailyReportLinkEntity>

    @Query("DELETE FROM field_doc_report_links WHERE docId = :docId AND reportId = :reportId")
    suspend fun unlinkDocFromReport(docId: String, reportId: String)

    @Query("DELETE FROM field_documentations WHERE docId = :docId")
    suspend fun deleteDoc(docId: String)
}
