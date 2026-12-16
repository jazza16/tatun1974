package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DonationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDonation(item: DonationRecordEntity)

    @Query("SELECT * FROM donation_records ORDER BY timestamp DESC")
    fun observeAllDonations(): Flow<List<DonationRecordEntity>>

    @Query("SELECT * FROM donation_records WHERE donorCategory = :category ORDER BY timestamp DESC")
    fun observeDonationsByCategory(category: String): Flow<List<DonationRecordEntity>>

    @Query("SELECT * FROM donation_records WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingRelayDonations(): List<DonationRecordEntity>

    @Query("UPDATE donation_records SET syncStatus = 'SENT_CLOUD' WHERE donationId = :id")
    suspend fun markAsSent(id: String)
}
