package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShelterFacilityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFacility(facility: ShelterFacilityEntity)

    @Query("SELECT * FROM shelter_facilities ORDER BY timestamp DESC")
    fun observeAllFacilities(): Flow<List<ShelterFacilityEntity>>

    @Query("SELECT * FROM shelter_facilities WHERE poskoId = :poskoId LIMIT 1")
    fun observeFacilityForPosko(poskoId: String): Flow<ShelterFacilityEntity?>

    @Query("SELECT * FROM shelter_facilities WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingRelayFacilities(): List<ShelterFacilityEntity>

    @Query("UPDATE shelter_facilities SET syncStatus = 'SENT_CLOUD' WHERE facilityId = :facilityId")
    suspend fun markAsSent(facilityId: String)
}
