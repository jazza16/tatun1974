package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entitas Room lokal untuk inventaris & kesiapan peralatan operasional TRC.
 */
@Entity(tableName = "trc_assets")
data class TrcAssetEntity(
    @PrimaryKey
    val assetId: String,
    val name: String,
    val category: String,
    val brandType: String,
    val serialOrPlate: String,
    val yearAcquired: Int? = null,
    val storageLocation: String,
    val status: String = TrcAssetStatus.READY,
    val lastServiceDate: Long? = null,
    val nextServiceDate: Long? = null,
    val engineHours: Double? = null,
    val assignedIncidentId: String? = null,
    val assignedToNip: String? = null,
    val notes: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = TrcAssetSyncStatus.PENDING_RELAY
)
