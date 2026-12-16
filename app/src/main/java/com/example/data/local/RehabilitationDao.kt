package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RehabilitationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRehab(item: RehabilitationProgressEntity)

    @Query("SELECT * FROM rehabilitation_progress ORDER BY timestamp DESC")
    fun observeAllRehab(): Flow<List<RehabilitationProgressEntity>>

    @Query("SELECT * FROM rehabilitation_progress WHERE damageLevel = :level ORDER BY timestamp DESC")
    fun observeRehabByLevel(level: String): Flow<List<RehabilitationProgressEntity>>

    @Query("SELECT * FROM rehabilitation_progress WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingRelayRehab(): List<RehabilitationProgressEntity>

    @Query("UPDATE rehabilitation_progress SET progressPercent = :percent, disburseStatus = :status WHERE rehabId = :id")
    suspend fun updateProgress(id: String, percent: Int, status: String)

    @Query("UPDATE rehabilitation_progress SET syncStatus = 'SENT_CLOUD' WHERE rehabId = :id")
    suspend fun markAsSent(id: String)
}
