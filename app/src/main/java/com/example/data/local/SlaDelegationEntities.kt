package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object SlaDelegationStatus {
    const val ACTIVE = "ACTIVE"
    const val REVOKED = "REVOKED"
    const val EXPIRED = "EXPIRED"
}

object SlaDelegationSyncStatus {
    const val PENDING_RELAY = "PENDING_RELAY"
    const val SYNCED = "SYNCED"
}

/**
 * Room entity for SLA Delegation Mandate ("Ban Sarep") issued by Kalaksa BPBD.
 * Supports offline-first persistence (PENDING_RELAY -> Firestore SetOptions.merge()).
 */
@Entity(
    tableName = "sla_delegation_mandates",
    indices = [
        Index(value = ["status"]),
        Index(value = ["delegateNip"]),
        Index(value = ["delegatorNip"]),
        Index(value = ["expiresAt"])
    ]
)
data class SlaDelegationMandateEntity(
    @PrimaryKey
    val mandateId: String,
    val delegatorNip: String,
    val delegatorName: String,
    val delegatorRole: String,
    val delegateNip: String,
    val delegateName: String,
    val delegateRole: String,
    val scope: String = "SLA_REASON",
    val reason: String,
    val durationHours: Int,
    val activatedAt: Long,
    val expiresAt: Long,
    val status: String = SlaDelegationStatus.ACTIVE,
    val revokedAt: Long? = null,
    val revokedByNip: String? = null,
    val revokeReason: String? = null,
    val updatedAt: Long = activatedAt,
    val syncStatus: String = SlaDelegationSyncStatus.PENDING_RELAY
)

/**
 * Room entity for designated Standby Delegate ("Ban Sarep") selected by Kalaksa.
 * Single canonical active row keyed by [slotId] = "KALAKSA_SLA_STANDBY".
 */
@Entity(tableName = "sla_delegation_standby")
data class SlaDelegationStandbyEntity(
    @PrimaryKey
    val slotId: String = DEFAULT_SLOT_ID,
    val delegateNip: String,
    val delegateName: String,
    val delegateRole: String,
    val setByNip: String,
    val setByName: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SlaDelegationSyncStatus.PENDING_RELAY
) {
    companion object {
        const val DEFAULT_SLOT_ID = "KALAKSA_SLA_STANDBY"
    }
}
