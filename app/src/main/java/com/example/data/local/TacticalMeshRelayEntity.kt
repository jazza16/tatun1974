package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tactical_mesh_relay_packets")
data class TacticalMeshRelayPacketEntity(
    @PrimaryKey val packetId: String,
    val originNodeId: String,
    val originNodeType: String, // TRC_HP | DRONE_RELAY | GATEWAY
    val viaNodeId: String,
    val hopCount: Int,
    val ttl: Int,
    val seenByCsv: String,
    val priorityCode: String, // SOS_CRITICAL | URGENT | NORMAL
    val payloadType: String,
    val summaryText: String,
    val lat: Double,
    val lon: Double,
    val batteryPct: Int,
    val rssiDbm: Int,
    val isDroneBridgeReady: Boolean,
    val isSimulation: Boolean,
    val recordedByName: String,
    val recordedByNip: String,
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String // PENDING_RELAY | SENT_CLOUD
)

@Dao
interface TacticalMeshRelayDao {
    @Query("SELECT * FROM tactical_mesh_relay_packets ORDER BY CASE priorityCode WHEN 'SOS_CRITICAL' THEN 0 WHEN 'URGENT' THEN 1 ELSE 2 END, updatedAt DESC")
    fun observePackets(): Flow<List<TacticalMeshRelayPacketEntity>>

    @Query("SELECT COUNT(*) FROM tactical_mesh_relay_packets")
    suspend fun countPackets(): Int

    @Query("SELECT * FROM tactical_mesh_relay_packets WHERE packetId = :packetId LIMIT 1")
    suspend fun getPacketById(packetId: String): TacticalMeshRelayPacketEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPacket(entity: TacticalMeshRelayPacketEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPacketsIfAbsent(entities: List<TacticalMeshRelayPacketEntity>)

    @Query("SELECT * FROM tactical_mesh_relay_packets WHERE syncStatus != 'SENT_CLOUD'")
    suspend fun getPendingPackets(): List<TacticalMeshRelayPacketEntity>

    @Query("UPDATE tactical_mesh_relay_packets SET syncStatus = :syncStatus WHERE packetId = :packetId")
    suspend fun updateSyncStatus(packetId: String, syncStatus: String)
}
