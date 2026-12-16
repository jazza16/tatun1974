package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "rehabilitation_progress")
data class RehabilitationProgressEntity(
    @PrimaryKey
    val rehabId: String,
    val beneficiaryName: String,
    val nikMasked: String,
    val damageLevel: String,
    val villageName: String,
    val stimulantAmount: Double = 0.0,
    val progressPercent: Int = 0,
    val disburseStatus: String = "PENDING",
    val officerNip: String,
    val officerName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)
