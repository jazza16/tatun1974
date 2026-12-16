package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entitas Room lokal untuk riwayat pemeliharaan, serah-terima, inspeksi, dan perbaikan aset TRC.
 */
@Entity(tableName = "trc_asset_logs")
data class TrcAssetLogEntity(
    @PrimaryKey
    val logId: String,
    val assetId: String,
    val type: String,
    val timestamp: Long = System.currentTimeMillis(),
    val officerNip: String,
    val officerName: String,
    val conditionBefore: String? = null,
    val conditionAfter: String? = null,
    val cost: Long? = null,
    val vendor: String? = null,
    val notes: String? = null,
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val syncStatus: String = TrcAssetSyncStatus.PENDING_RELAY
)
