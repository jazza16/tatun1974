package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DonationEntityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDonation(donation: DonationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(donation: DonationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDonations(donations: List<DonationEntity>)

    @Query("SELECT * FROM donations ORDER BY receivedAt DESC")
    fun observeAllDonations(): Flow<List<DonationEntity>>

    @Query("SELECT * FROM donations ORDER BY receivedAt DESC")
    fun getAllFlow(): Flow<List<DonationEntity>>

    @Query("SELECT * FROM donations WHERE targetIncidentId = :incidentId ORDER BY receivedAt DESC")
    fun observeDonationsByIncident(incidentId: String): Flow<List<DonationEntity>>

    @Query("SELECT DISTINCT targetIncidentId FROM donations WHERE targetIncidentId != '' ORDER BY targetIncidentId ASC")
    fun observeDistinctIncidentIds(): Flow<List<String>>

    @Query("SELECT * FROM donations WHERE donationId = :donationId LIMIT 1")
    suspend fun getDonationById(donationId: String): DonationEntity?

    @Query("SELECT * FROM donations WHERE syncStatus = 'PENDING_RELAY' ORDER BY receivedAt ASC")
    suspend fun getPendingRelayDonations(): List<DonationEntity>

    @Query("SELECT * FROM donations WHERE syncStatus = 'PENDING_RELAY' ORDER BY receivedAt ASC")
    suspend fun getPending(): List<DonationEntity>

    @Query("UPDATE donations SET syncStatus = :syncStatus WHERE donationId = :donationId")
    suspend fun updateSyncStatus(donationId: String, syncStatus: String)

    @Query("SELECT COUNT(*) FROM donations WHERE receiptNo LIKE :prefixPattern")
    suspend fun countByReceiptPrefix(prefixPattern: String): Int

    @Query("SELECT EXISTS(SELECT 1 FROM donations WHERE receiptNo = :receiptNo)")
    suspend fun existsByReceiptNo(receiptNo: String): Boolean
}
