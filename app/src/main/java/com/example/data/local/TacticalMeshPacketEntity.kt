package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object TacticalMeshRelayStatus {
    const val PENDING_RELAY = "PENDING_RELAY"
    const val SENT = "SENT"
}

object TacticalMeshDirection {
    const val OUTGOING = "OUTGOING"
    const val INCOMING = "INCOMING"
}

/**
 * Entitas lokal Room untuk menyimpan paket pesan Tactical Offline Mesh TRC (Store-and-Forward).
 * Semua paket masuk/keluar yang belum tersinkron ke Firestore disimpan dengan status PENDING_RELAY.
 */
@Entity(tableName = "tactical_mesh_packets")
data class TacticalMeshPacketEntity(
    @PrimaryKey
    val packetId: String,
    val trcId: String,
    val senderName: String,
    val senderRole: String,
    val lat: Double,
    val lon: Double,
    val status: String,
    val pesan: String,
    val timestamp: Long,
    val sessionKey: String,
    val relayStatus: String = TacticalMeshRelayStatus.PENDING_RELAY,
    val direction: String = TacticalMeshDirection.OUTGOING,
    val relayAttempts: Int = 0,
    val relayedAt: Long? = null
)
