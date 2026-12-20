package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for SLA Delegation Mandates and Standby Delegate ("Ban Sarep").
 */
@Dao
interface SlaDelegationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMandate(mandate: SlaDelegationMandateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStandby(standby: SlaDelegationStandbyEntity)

    @Query(
        "SELECT * FROM sla_delegation_mandates " +
            "WHERE status = 'ACTIVE' AND expiresAt > :now " +
            "ORDER BY activatedAt DESC LIMIT 1"
    )
    fun observeActiveMandate(now: Long): Flow<SlaDelegationMandateEntity?>

    @Query(
        "SELECT * FROM sla_delegation_mandates " +
            "WHERE status = 'ACTIVE' AND expiresAt > :now " +
            "ORDER BY activatedAt DESC LIMIT 1"
    )
    suspend fun getActiveMandateSync(now: Long): SlaDelegationMandateEntity?

    @Query("SELECT * FROM sla_delegation_mandates ORDER BY activatedAt DESC LIMIT :limit")
    fun observeMandateHistory(limit: Int = 20): Flow<List<SlaDelegationMandateEntity>>

    @Query("SELECT * FROM sla_delegation_mandates WHERE mandateId = :mandateId LIMIT 1")
    suspend fun getMandateById(mandateId: String): SlaDelegationMandateEntity?

    @Query(
        "UPDATE sla_delegation_mandates " +
            "SET status = 'REVOKED', revokedAt = :now, revokedByNip = :revokedByNip, " +
            "revokeReason = :revokeReason, updatedAt = :now, syncStatus = 'PENDING_RELAY' " +
            "WHERE mandateId = :mandateId AND status = 'ACTIVE'"
    )
    suspend fun revokeMandate(
        mandateId: String,
        now: Long,
        revokedByNip: String,
        revokeReason: String?
    ): Int

    @Query(
        "UPDATE sla_delegation_mandates " +
            "SET status = 'EXPIRED', updatedAt = :now, syncStatus = 'PENDING_RELAY' " +
            "WHERE status = 'ACTIVE' AND expiresAt <= :now"
    )
    suspend fun expireOldMandates(now: Long): Int

    @Query(
        "UPDATE sla_delegation_mandates SET syncStatus = 'SYNCED' " +
            "WHERE mandateId = :mandateId"
    )
    suspend fun markMandateSynced(mandateId: String)

    @Query("SELECT * FROM sla_delegation_standby WHERE slotId = :slotId LIMIT 1")
    fun observeStandby(
        slotId: String = SlaDelegationStandbyEntity.DEFAULT_SLOT_ID
    ): Flow<SlaDelegationStandbyEntity?>

    @Query("SELECT * FROM sla_delegation_standby WHERE slotId = :slotId LIMIT 1")
    suspend fun getStandbySync(
        slotId: String = SlaDelegationStandbyEntity.DEFAULT_SLOT_ID
    ): SlaDelegationStandbyEntity?

    @Query(
        "UPDATE sla_delegation_standby SET syncStatus = 'SYNCED' " +
            "WHERE slotId = :slotId"
    )
    suspend fun markStandbySynced(
        slotId: String = SlaDelegationStandbyEntity.DEFAULT_SLOT_ID
    )

    @Query("SELECT * FROM sla_delegation_mandates WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingMandates(): List<SlaDelegationMandateEntity>
}
