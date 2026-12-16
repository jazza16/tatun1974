package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entitas Room untuk Portal Transparansi Publik Terkendali (Agregat Korban & Kerusakan Tanpa PII)
 * sesuai UU PDP No. 27/2022 di BPBD Kabupaten Mukomuko (Sipagar Kita).
 */
@Entity(tableName = "public_transparency_summaries")
data class PublicTransparencySummaryEntity(
    @PrimaryKey
    val summaryId: String,
    val districtName: String,
    val totalRefugees: Int = 0,
    val housesHeavyDamaged: Int = 0,
    val housesModerateDamaged: Int = 0,
    val housesLightDamaged: Int = 0,
    val logisticPackagesDistributed: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)
