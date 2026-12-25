package com.example.data.fcm

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entitas Room untuk menyimpan token Firebase Cloud Messaging (FCM) per petugas & perangkat.
 * Mendukung mode offline-first (`PENDING_RELAY` -> `SYNCED`) sebelum dikirim ke Firestore `fcm_tokens`.
 */
@Entity(tableName = "fcm_tokens")
data class FcmTokenEntity(
    @PrimaryKey val tokenId: String,
    val officerNip: String,
    val officerName: String,
    val officerRole: String,
    val fcmToken: String,
    val deviceId: String,
    val deviceModel: String,
    val osVersion: String,
    val isActive: Boolean = true,
    val lastSeenAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_RELAY"
)
