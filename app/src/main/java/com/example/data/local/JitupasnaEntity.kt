package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Rekam Kerusakan Fisik (Damage) per 5 Sektor sesuai Perka BNPB No. 15 Tahun 2011.
 */
@Entity(tableName = "jitupasna_damage_records")
data class JitupasnaDamageEntity(
    @PrimaryKey val damageId: String,
    val incidentId: String,
    val sectorCode: String,
    val subSector: String,
    val damageLevelCode: String,
    val district: String,
    val locationDetail: String,
    val volume: Double,
    val unitLabel: String,
    val unitCostRupiah: Long,
    val damageValueRupiah: Long,
    val recoveryNeedRupiah: Long,
    val photoUri: String,
    val statusCode: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val verifiedByName: String = "",
    val verifiedByNip: String = "",
    val assessmentDateIso: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

/**
 * Rekam Kerugian Ekonomi / Arus Pendapatan Hilang (Loss) per 5 Sektor sesuai Perka BNPB No. 15 Tahun 2011.
 */
@Entity(tableName = "jitupasna_loss_records")
data class JitupasnaLossEntity(
    @PrimaryKey val lossId: String,
    val incidentId: String,
    val sectorCode: String,
    val lossType: String,
    val district: String,
    val affectedUnitsOrHouseholds: Int,
    val durationDays: Int,
    val dailyLossRupiah: Long,
    val lossValueRupiah: Long,
    val statusCode: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String = "",
    val recordedByRole: String,
    val verifiedByName: String = "",
    val verifiedByNip: String = "",
    val assessmentDateIso: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Dao
interface JitupasnaDao {
    @Query("SELECT * FROM jitupasna_damage_records ORDER BY updatedAt DESC")
    fun observeDamages(): Flow<List<JitupasnaDamageEntity>>

    @Query("SELECT * FROM jitupasna_loss_records ORDER BY updatedAt DESC")
    fun observeLosses(): Flow<List<JitupasnaLossEntity>>

    @Query("SELECT * FROM jitupasna_damage_records WHERE damageId = :damageId LIMIT 1")
    suspend fun getDamageById(damageId: String): JitupasnaDamageEntity?

    @Query("SELECT * FROM jitupasna_loss_records WHERE lossId = :lossId LIMIT 1")
    suspend fun getLossById(lossId: String): JitupasnaLossEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDamage(entity: JitupasnaDamageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoss(entity: JitupasnaLossEntity)

    @Query(
        """
        UPDATE jitupasna_damage_records
        SET statusCode = :statusCode,
            verifiedByName = :verifiedByName,
            verifiedByNip = :verifiedByNip,
            updatedAt = :updatedAt,
            syncStatus = 'PENDING_RELAY'
        WHERE damageId = :damageId
        """
    )
    suspend fun updateDamageStatus(
        damageId: String,
        statusCode: String,
        verifiedByName: String,
        verifiedByNip: String,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE jitupasna_loss_records
        SET statusCode = :statusCode,
            verifiedByName = :verifiedByName,
            verifiedByNip = :verifiedByNip,
            updatedAt = :updatedAt,
            syncStatus = 'PENDING_RELAY'
        WHERE lossId = :lossId
        """
    )
    suspend fun updateLossStatus(
        lossId: String,
        statusCode: String,
        verifiedByName: String,
        verifiedByNip: String,
        updatedAt: Long
    )

    @Query("SELECT * FROM jitupasna_damage_records WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingDamages(): List<JitupasnaDamageEntity>

    @Query("SELECT * FROM jitupasna_loss_records WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingLosses(): List<JitupasnaLossEntity>

    @Query("UPDATE jitupasna_damage_records SET syncStatus = :syncStatus WHERE damageId = :damageId")
    suspend fun updateDamageSyncStatus(damageId: String, syncStatus: String)

    @Query("UPDATE jitupasna_loss_records SET syncStatus = :syncStatus WHERE lossId = :lossId")
    suspend fun updateLossSyncStatus(lossId: String, syncStatus: String)
}
