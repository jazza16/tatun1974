package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Status sinkronisasi lokal Room ke Cloud Firestore untuk modul Dapur Umum & WASH Posko.
 */
object KitchenWashSyncStatus {
    const val PENDING_RELAY = "PENDING_RELAY"
    const val SENT_CLOUD = "SENT_CLOUD"
}

/**
 * Nilai standar kondisi fasilitas MCK/WASH di Posko Pengungsian.
 */
object WashMckCondition {
    const val BAIK = "BAIK"
    const val PERLU_PERBAIKAN = "PERLU_PERBAIKAN"
    const val RUSAK = "RUSAK"
}

/**
 * Log operasional harian Dapur Umum Lapangan per Posko Pengungsian.
 */
@Entity(tableName = "dapur_umum_logs")
data class DapurUmumLogEntity(
    @PrimaryKey
    val logId: String,
    val poskoId: String,
    val tanggal: Long,
    val porsiPagi: Int,
    val porsiSiang: Int,
    val porsiMalam: Int,
    val porsiBayiMpasi: Int,
    val porsiIbuMenyusui: Int,
    val porsiLansia: Int,
    val bahanBakuHarian: String? = null,
    val kebutuhanBahanKurang: String? = null,
    val petugasNip: String,
    val petugasName: String,
    val catatan: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = KitchenWashSyncStatus.PENDING_RELAY
)

/**
 * Log harian pemantauan WASH (Water, Sanitation, and Hygiene) di Posko Pengungsian.
 */
@Entity(tableName = "wash_posko_daily")
data class WashPoskoDailyEntity(
    @PrimaryKey
    val washId: String,
    val poskoId: String,
    val tanggal: Long,
    val totalPengungsi: Int,
    val jumlahJamban: Int,
    val jambanBerfungsi: Int,
    val airBersihLiterPerHari: Double,
    val bilikAmanPerempuan: Int,
    val bilikAmanAnak: Int,
    val tempatSampahTerpisah: Boolean,
    val pengelolaanLimbahMedis: Boolean,
    val kondisiMck: String? = null,
    val petugasNip: String,
    val petugasName: String,
    val catatan: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = KitchenWashSyncStatus.PENDING_RELAY
)
