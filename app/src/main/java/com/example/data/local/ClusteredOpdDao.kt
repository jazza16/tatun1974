package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClusteredOpdDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCoordination(item: ClusteredOpdCoordinationEntity)

    @Query("SELECT * FROM clustered_opd_coordinations ORDER BY timestamp DESC")
    fun observeAllCoordinations(): Flow<List<ClusteredOpdCoordinationEntity>>

    @Query("SELECT * FROM clustered_opd_coordinations WHERE clusterName = :clusterName ORDER BY timestamp DESC")
    fun observeCoordinationsByCluster(clusterName: String): Flow<List<ClusteredOpdCoordinationEntity>>

    @Query("SELECT * FROM clustered_opd_coordinations WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingRelayCoordinations(): List<ClusteredOpdCoordinationEntity>

    @Query("UPDATE clustered_opd_coordinations SET status = :newStatus WHERE coordinationId = :id")
    suspend fun updateStatus(id: String, newStatus: String)

    @Query("UPDATE clustered_opd_coordinations SET syncStatus = 'SENT_CLOUD' WHERE coordinationId = :id")
    suspend fun markAsSent(id: String)
}
