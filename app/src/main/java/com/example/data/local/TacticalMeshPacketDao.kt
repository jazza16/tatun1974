package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TacticalMeshPacketDao {

    @Query("SELECT * FROM tactical_mesh_packets ORDER BY timestamp DESC")
    fun observeAllPackets(): Flow<List<TacticalMeshPacketEntity>>

    @Query("SELECT COUNT(*) FROM tactical_mesh_packets WHERE relayStatus = 'PENDING_RELAY'")
    fun observePendingRelayCount(): Flow<Int>

    @Query("SELECT * FROM tactical_mesh_packets WHERE relayStatus = 'PENDING_RELAY' ORDER BY timestamp ASC")
    suspend fun getPendingRelayPackets(): List<TacticalMeshPacketEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM tactical_mesh_packets WHERE packetId = :packetId)")
    suspend fun exists(packetId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(packet: TacticalMeshPacketEntity): Long

    @Query("UPDATE tactical_mesh_packets SET relayStatus = 'SENT', relayedAt = :relayedAt WHERE packetId = :packetId")
    suspend fun markAsSent(packetId: String, relayedAt: Long)

    @Query("UPDATE tactical_mesh_packets SET relayAttempts = relayAttempts + 1 WHERE packetId = :packetId")
    suspend fun incrementRelayAttempt(packetId: String)
}
