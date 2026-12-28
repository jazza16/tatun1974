package com.example.data.shift

import androidx.room.Entity
import androidx.room.PrimaryKey

object ShiftType {
    const val PAGI = "PAGI"     // 07:00 - 15:00
    const val SIANG = "SIANG"   // 15:00 - 23:00
    const val MALAM = "MALAM"   // 23:00 - 07:00
}

object ShiftStatus {
    const val TERJADWAL = "TERJADWAL"
    const val AKTIF = "AKTIF"
    const val SELESAI = "SELESAI"
    const val DITUTUP = "DITUTUP"
}

@Entity(tableName = "pusdalops_shifts")
data class PUSShiftsEntity(
    @PrimaryKey val shiftId: String,
    val shiftType: String,
    val tanggal: Long,
    val jamMulai: Long,
    val jamSelesai: Long,
    val petugasNip: String,
    val petugasName: String,
    val petugasRole: String,
    val status: String = ShiftStatus.AKTIF,
    val catatanShift: String? = null,
    val jumlahLaporanDitangani: Int = 0,
    val jumlahSOSDitangani: Int = 0,
    val isSerahTerimaDone: Boolean = false,
    val serahTerimaKeNip: String? = null,
    val serahTerimaKeName: String? = null,
    val serahTerimaAt: Long? = null,
    val catatanSerahTerima: String? = null,
    val petugasMasukBerikutnya: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_RELAY"
)

@Entity(tableName = "shift_checklists")
data class ShiftChecklistEntity(
    @PrimaryKey val checklistId: String,
    val shiftId: String,
    val petugasNip: String,
    val petugasName: String,
    val tanggal: Long = System.currentTimeMillis(),
    val checklistType: String = "AWAL_SHIFT",
    val htBerfungsi: Boolean? = null,
    val htBateraiPersen: Int? = null,
    val kendaraanSiap: Boolean? = null,
    val kendaraanBbmPersen: Int? = null,
    val sirineBerfungsi: Boolean? = null,
    val p3kLengkap: Boolean? = null,
    val logistikStokKritis: Int? = null,
    val laptopBerfungsi: Boolean? = null,
    val gensetBerfungsi: Boolean? = null,
    val pompaAirBerfungsi: Boolean? = null,
    val perahuKaretSiap: Boolean? = null,
    val catatan: String? = null,
    val allChecksPassed: Boolean = false,
    val warningList: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_RELAY"
)
