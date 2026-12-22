package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room Entity untuk Arsip Surat Laporan Warga Terkompresi yang terintegrasi ke E-Office.
 * Offline-first: setiap perubahan ditulis lokal dengan [syncStatus] = `PENDING_RELAY`
 * lalu disinkronkan ke Firestore `eoffice_archives` menggunakan `SetOptions.merge()`.
 */
@Entity(
    tableName = "eoffice_archives",
    indices = [
        Index(value = ["reportId"]),
        Index(value = ["tahun", "bulan"]),
        Index(value = ["kecamatan"]),
        Index(value = ["jenisPelapor"]),
        Index(value = ["kategoriArsip"]),
        Index(value = ["status"]),
        Index(value = ["syncStatus"])
    ]
)
data class EofficeArchiveEntity(
    @PrimaryKey
    val archiveId: String,
    val reportId: String,
    val jenisPelapor: String = "WARGA",
    val asalInstansi: String = "",
    val kecamatan: String = "",
    val nomorSurat: String = "",
    val tanggalSurat: Long = 0L,
    val perihalSurat: String = "",
    val kategoriArsip: String = EofficeArchiveCategories.UMUM,
    val fileUrl: String = "",
    val thumbnailUrl: String = "",
    val fileSize: Long = 0L,
    val fileSizeOriginal: Long = 0L,
    val mimeType: String = "application/pdf",
    val tahun: Int,
    val bulan: Int,
    val petugasVerifikasi: String = "",
    val status: String = EofficeArchiveStatus.BARU,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: String = EofficeArchiveSyncStatus.PENDING_RELAY
) {
    /**
     * Jumlah byte yang berhasil dihemat oleh proses kompresi.
     */
    fun savedBytes(): Long = (fileSizeOriginal - fileSize).coerceAtLeast(0L)

    /**
     * Persentase penghematan ukuran file (0..100).
     */
    fun savedPercent(): Int {
        if (fileSizeOriginal <= 0L) return 0
        return ((savedBytes().toDouble() / fileSizeOriginal.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }
}

object EofficeArchiveStatus {
    const val BARU = "BARU"
    const val DIVERIFIKASI = "DIVERIFIKASI"
    const val ARSIP_FINAL = "ARSIP_FINAL"

    val ALL: List<String> = listOf(BARU, DIVERIFIKASI, ARSIP_FINAL)

    fun normalize(raw: String?): String {
        val clean = raw?.trim()?.uppercase().orEmpty()
        return if (clean in ALL) clean else BARU
    }

    fun displayLabel(raw: String?): String = when (normalize(raw)) {
        DIVERIFIKASI -> "Diverifikasi"
        ARSIP_FINAL -> "Arsip Final"
        else -> "Baru"
    }
}

object EofficeArchiveCategories {
    const val DARURAT = "DARURAT"
    const val LOGISTIK = "LOGISTIK"
    const val NORMALISASI = "NORMALISASI"
    const val BANTUAN = "BANTUAN"
    const val UMUM = "UMUM"

    val ALL: List<String> = listOf(DARURAT, LOGISTIK, NORMALISASI, BANTUAN, UMUM)

    fun normalize(raw: String?): String {
        val clean = raw?.trim()?.uppercase().orEmpty()
        return if (clean in ALL) clean else UMUM
    }
}

object EofficeArchiveSyncStatus {
    const val PENDING_RELAY = "PENDING_RELAY"
    const val SYNCED = "SYNCED"
}
