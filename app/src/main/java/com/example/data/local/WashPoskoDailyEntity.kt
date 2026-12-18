package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Log harian pemantauan WASH (Water, Sanitation, and Hygiene) per Posko Pengungsian.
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
    val kondisiMck: String? = null, // BAIK / PERLU_PERBAIKAN / RUSAK
    val petugasNip: String,
    val petugasName: String,
    val catatan: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_RELAY"
)
