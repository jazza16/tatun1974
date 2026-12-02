package com.example.model

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Kategori resmi seluruh dokumen BPBD Kabupaten Mukomuko yang membutuhkan
 * alur persetujuan Tanda Tangan Elektronik (TTE) QR Code oleh ASN/Pejabat berwenang.
 *
 * Panjang kode dijaga <= 32 karakter agar sesuai skema `signature_requests.mail_type`
 * di Firestore Security Rules, dan label <= 60 karakter agar sesuai `digital_signatures.jenis_dokumen`.
 */
object TteDocumentCategory {
    const val OUTGOING_MAIL = "OUTGOING"
    const val SPT_TRC = "SPT_TRC"
    const val SURAT_JALAN_LOGISTIK = "SURAT_JALAN"
    const val SURAT_TUGAS_RELAWAN = "SURAT_TUGAS_RELAWAN"
    const val LAPORAN_HARIAN = "LAPORAN_HARIAN"
    const val REKAP_LAPORAN_BENCANA = "REKAP_LAPORAN"
    const val LAPORAN_DALA = "LAPORAN_DALA"
    const val BERITA_ACARA_OPNAME = "STOCK_OPNAME"
    const val ANALISIS_TREN_BENCANA = "TREN_BENCANA"
    const val DIREKTORI_RELAWAN = "DIREKTORI_RELAWAN"
    const val SOP_OPERASIONAL = "SOP_OPERASIONAL"

    fun toDisplayLabel(code: String?): String = when (code?.trim()?.uppercase(Locale.ROOT)) {
        OUTGOING_MAIL -> "Surat Keluar"
        "INCOMING" -> "Dokumen E-Office"
        SPT_TRC -> "Surat Perintah Tugas (SPT) TRC"
        SURAT_JALAN_LOGISTIK -> "Surat Jalan Logistik & Serah Terima"
        SURAT_TUGAS_RELAWAN -> "Surat Tugas Relawan BPBD"
        LAPORAN_HARIAN -> "Laporan Harian Pusdalops-PB"
        REKAP_LAPORAN_BENCANA -> "Rekapitulasi Laporan Bencana"
        LAPORAN_DALA -> "Laporan Pasca Bencana (DaLA)"
        BERITA_ACARA_OPNAME -> "Berita Acara Stock Opname BMN/BMD"
        ANALISIS_TREN_BENCANA -> "Laporan Tren Bencana Bulanan"
        DIREKTORI_RELAWAN -> "Direktori Relawan Kebencanaan"
        SOP_OPERASIONAL -> "SOP Operasional SIPAGAR KITA"
        else -> "Dokumen Resmi BPBD"
    }

    /**
     * Membentuk `documentKey` yang stabil, unik, dan aman untuk disimpan pada `signature_requests.mail_id`
     * (maks. 128 karakter, alfanumerik/underscore/dash).
     */
    fun buildStableKey(category: String, rawId: String): String {
        val cleanCat = category.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_]"), "_").take(24)
        val cleanId = rawId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "DOC" }.take(92)
        return "${cleanCat}_${cleanId}".take(128)
    }

    fun writeDraftPdfBytesToTempFile(
        context: Context,
        safeFileName: String,
        pdfBytes: ByteArray
    ): File {
        val dir = File(context.cacheDir, "tte_draft_pdfs").apply {
            if (!exists()) mkdirs()
        }
        val cleanName = safeFileName.replace(Regex("[^A-Za-z0-9_.-]"), "_").ifBlank {
            "draft_tte_${System.currentTimeMillis()}.pdf"
        }
        val finalName = if (cleanName.endsWith(".pdf", ignoreCase = true)) cleanName else "$cleanName.pdf"
        val outFile = File(dir, finalName)
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }
        return outFile
    }
}

/**
 * Spesifikasi dokumen draf yang akan diajukan oleh Operator/Petugas ke Pejabat Penandatangan
 * melalui alur persetujuan TTE (Approval Workflow) universal.
 */
data class TteDocumentDraftSpec(
    val documentKey: String,
    val category: String,
    val nomorSurat: String,
    val docTitle: String,
    val perihal: String,
    val pengirimTujuan: String,
    val tanggal: String = EOfficeMailRecord.todayIsoDate(),
    val generateDraftPdfFile: suspend () -> File
)
