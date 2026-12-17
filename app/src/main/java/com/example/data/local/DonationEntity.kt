package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object DonationSyncStatus {
    const val PENDING_RELAY = "PENDING_RELAY"
    const val SENT_CLOUD = "SENT_CLOUD"
}

object DonationType {
    const val UANG = "UANG"
    const val BARANG = "BARANG"
    const val JASA = "JASA"

    val ALL = listOf(UANG, BARANG, JASA)

    fun displayLabel(type: String): String = when (type.uppercase()) {
        UANG -> "Dana / Uang Tunai"
        BARANG -> "Logistik / Barang"
        JASA -> "Jasa / Tenaga / Alat"
        else -> type
    }
}

/**
 * Entitas Room untuk modul Donasi & CSR BPBD Kabupaten Mukomuko.
 * Disimpan offline-first di tabel `donations` dengan status awal `PENDING_RELAY`
 * sebelum disinkronkan ke koleksi Cloud Firestore `donations` via `SetOptions.merge()`.
 */
@Entity(tableName = "donations")
data class DonationEntity(
    @PrimaryKey
    val donationId: String,
    val donorName: String,
    val donorOrg: String,
    val type: String,
    val amountOrQty: Double,
    val unit: String,
    val receivedAt: Long,
    val receivedByNip: String,
    val targetIncidentId: String,
    val receiptNo: String,
    val notes: String = "",
    val syncStatus: String = DonationSyncStatus.PENDING_RELAY
)
