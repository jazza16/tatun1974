package com.example.data.meshchat

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO offline-first untuk membaca, menyimpan, dan memperbarui status pesan Mesh Chat TRC.
 */
@Dao
interface MeshChatDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(msg: MeshChatMessageEntity)

    @Query("SELECT * FROM mesh_chat_messages ORDER BY timestamp ASC")
    fun getAllFlow(): Flow<List<MeshChatMessageEntity>>

    @Query("SELECT * FROM mesh_chat_messages WHERE messageId = :id LIMIT 1")
    suspend fun getById(id: String): MeshChatMessageEntity?

    @Query("SELECT * FROM mesh_chat_messages WHERE syncStatus = 'PENDING_RELAY' ORDER BY timestamp ASC")
    suspend fun getPendingRelay(): List<MeshChatMessageEntity>

    @Query("UPDATE mesh_chat_messages SET deliveryStatus = :status WHERE messageId = :id")
    suspend fun updateDeliveryStatus(id: String, status: String)

    @Query("UPDATE mesh_chat_messages SET syncStatus = :status WHERE messageId = :id")
    suspend fun updateSyncStatus(id: String, status: String)

    @Query("DELETE FROM mesh_chat_messages WHERE timestamp < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)
}
