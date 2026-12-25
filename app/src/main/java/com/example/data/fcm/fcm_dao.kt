package com.example.data.fcm

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface FcmTokenDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertToken(token: FcmTokenEntity)

    @Query("SELECT * FROM fcm_tokens WHERE isActive = 1 AND LOWER(officerRole) LIKE '%' || LOWER(:role) || '%' ORDER BY lastSeenAt DESC")
    suspend fun getActiveTokensForRole(role: String): List<FcmTokenEntity>

    @Query("SELECT * FROM fcm_tokens WHERE isActive = 1 AND officerNip = :nip ORDER BY lastSeenAt DESC")
    suspend fun getActiveTokensForNip(nip: String): List<FcmTokenEntity>

    @Query("UPDATE fcm_tokens SET isActive = 0, syncStatus = 'PENDING_RELAY' WHERE officerNip = :nip AND fcmToken != :currentToken AND isActive = 1")
    suspend fun deactivateOldTokensForNip(nip: String, currentToken: String)

    @Query("UPDATE fcm_tokens SET isActive = 0, syncStatus = 'PENDING_RELAY' WHERE officerNip = :nip AND fcmToken != :currentToken AND isActive = 1")
    suspend fun deactivateOldTokens(nip: String, currentToken: String)

    @Query("UPDATE fcm_tokens SET isActive = 0, syncStatus = 'PENDING_RELAY' WHERE officerNip = :nip AND isActive = 1")
    suspend fun deactivateAllTokensForNip(nip: String)

    @Query("SELECT * FROM fcm_tokens WHERE syncStatus = 'PENDING_RELAY' ORDER BY lastSeenAt DESC")
    suspend fun getPendingTokens(): List<FcmTokenEntity>

    @Query("UPDATE fcm_tokens SET syncStatus = :status WHERE tokenId = :tokenId")
    suspend fun updateTokenSync(tokenId: String, status: String)

    @Query("SELECT * FROM fcm_tokens WHERE fcmToken = :fcmToken LIMIT 1")
    suspend fun getTokenByValue(fcmToken: String): FcmTokenEntity?
}
