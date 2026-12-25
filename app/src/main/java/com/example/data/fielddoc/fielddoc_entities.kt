package com.example.data.fielddoc

import androidx.room.Entity
import androidx.room.PrimaryKey

object FieldDocKegiatan {
    const val EVAKUASI = "EVAKUASI"
    const val DISTRIBUSI = "DISTRIBUSI"
    const val POSKO = "POSKO"
    const val RAPAT = "RAPAT"
    const val KUNJUNGAN = "KUNJUNGAN"
    const val PEMBERSIHAN = "PEMBERSIHAN"
    const val LAINNYA = "LAINNYA"
}

@Entity(tableName = "field_documentations")
data class FieldDocumentationEntity(
    @PrimaryKey val docId: String,
    val incidentId: String,
    val poskoId: String? = null,
    val kegiatan: String,
    val judul: String,
    val deskripsi: String? = null,
    val fotoPath: String,
    val fotoUri: String? = null,
    val fotoHash: String,
    val fotoSize: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val akurasiGps: Float? = null,
    val watermarkText: String? = null,
    val petugasNip: String,
    val petugasName: String,
    val petugasRole: String,
    val timestamp: Long = System.currentTimeMillis(),
    val deviceId: String? = null,
    val syncStatus: String = "PENDING_RELAY",
    val attachedToReportId: String? = null
)

@Entity(tableName = "field_doc_report_links")
data class FieldDocDailyReportLinkEntity(
    @PrimaryKey val linkId: String,
    val docId: String,
    val reportId: String,
    val linkedAt: Long = System.currentTimeMillis(),
    val linkedByNip: String
)
