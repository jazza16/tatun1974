package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PublicTransparencyDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSummary(item: PublicTransparencySummaryEntity)

    @Query("SELECT * FROM public_transparency_summaries ORDER BY districtName ASC")
    fun observeAllSummaries(): Flow<List<PublicTransparencySummaryEntity>>

    @Query("SELECT * FROM public_transparency_summaries WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingRelaySummaries(): List<PublicTransparencySummaryEntity>

    @Query("UPDATE public_transparency_summaries SET syncStatus = 'SENT_CLOUD' WHERE summaryId = :id")
    suspend fun markAsSent(id: String)
}
