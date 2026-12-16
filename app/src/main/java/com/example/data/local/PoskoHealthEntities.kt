package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Konstanta status sinkronisasi lokal Room ke Cloud Firestore untuk modul
 * Surveilans Kesehatan & Psikososial Posko.
 */
object PoskoHealthSyncStatus {
    const val PENDING_RELAY = "PENDING_RELAY"
    const val SENT_CLOUD = "SENT_CLOUD"
}

/**
 * 1. Laporan surveilans kesehatan harian pengungsi di Posko.
 */
@Entity(tableName = "shelter_health_daily")
data class ShelterHealthDailyEntity(
    @PrimaryKey
    val healthDailyId: String,
    val poskoId: String,
    val tanggal: String,
    val totalPengungsi: Int = 0,
    val balita: Int = 0,
    val ibuHamil: Int = 0,
    val lansia: Int = 0,
    val disabilitas: Int = 0,
    val kasusDiare: Int = 0,
    val kasusDemam: Int = 0,
    val kasusIspa: Int = 0,
    val kasusLain: Int = 0,
    val keluhanUtama: String? = null,
    val catatan: String? = null,
    val petugasNip: String,
    val petugasName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)

/**
 * 2. Stok obat & perbekalan kesehatan darurat per Posko.
 */
@Entity(tableName = "shelter_medicine_stocks")
data class ShelterMedicineStockEntity(
    @PrimaryKey
    val medicineId: String,
    val poskoId: String,
    val namaObat: String,
    val kategori: String,
    val stok: Int = 0,
    val satuan: String,
    val expiredAt: Long? = null,
    val stokKritisMin: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)

/**
 * 3. Data rujukan medis pasien & status ambulans dari Posko ke fasilitas rujukan.
 * Catatan privasi: NIK disimpan dalam format tersamar (`nikMasked`).
 */
@Entity(tableName = "patient_referrals")
data class PatientReferralEntity(
    @PrimaryKey
    val referralId: String,
    val poskoId: String,
    val patientLabel: String,
    val nikMasked: String = "",
    val keluhan: String,
    val triase: String,
    val tujuanRs: String,
    val statusAmbulans: String,
    val petugasNip: String,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)

/**
 * 4. Log layanan dukungan psikososial (trauma healing / konseling) pengungsi di Posko.
 */
@Entity(tableName = "psychosocial_logs")
data class PsychosocialLogEntity(
    @PrimaryKey
    val sessionId: String,
    val poskoId: String,
    val kelompokSasaran: String,
    val metode: String,
    val jumlahPeserta: Int = 0,
    val fasilitator: String,
    val catatan: String? = null,
    val butuhRujukanPsikolog: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)
