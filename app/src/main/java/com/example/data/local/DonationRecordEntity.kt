package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entitas Room untuk Manajemen Donasi & Bantuan Pihak Ketiga (CSR/Donatur) & Tanda Terima Digital
 * di BPBD Kabupaten Mukomuko (Sipagar Kita).
 */
@Entity(tableName = "donation_records")
data class DonationRecordEntity(
    @PrimaryKey
    val donationId: String,
    val donorName: String,
    val donorCategory: String, // CSR_PERUSAHAAN, DONATUR_PUBLIK, LEMBAGA_NGO
    val itemCategory: String, // UANG_TUNAI, SEMBAKO, LOGISTIK, KESEHATAN
    val quantityOrAmount: String, // e.g. "Rp 25.000.000" or "50 Dus Mie Instan"
    val description: String? = null,
    val receiptNumber: String, // e.g. REC-2026-001
    val officerNip: String,
    val officerName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)
