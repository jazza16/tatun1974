package com.example.data.jitupasna

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface JitupasnaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDamage(damage: JitupasnaDamageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoss(loss: JitupasnaLossEntity)

    @Query("SELECT * FROM jitupasna_damage WHERE incidentId = :incidentId ORDER BY sektor, subSektor")
    fun getDamageByIncidentFlow(incidentId: String): Flow<List<JitupasnaDamageEntity>>

    @Query("SELECT * FROM jitupasna_loss WHERE incidentId = :incidentId ORDER BY sektor")
    fun getLossByIncidentFlow(incidentId: String): Flow<List<JitupasnaLossEntity>>

    @Query("SELECT * FROM jitupasna_damage WHERE incidentId = :incidentId AND sektor = :sektor")
    fun getDamageBySectorFlow(incidentId: String, sektor: String): Flow<List<JitupasnaDamageEntity>>

    @Query("SELECT * FROM jitupasna_loss WHERE incidentId = :incidentId AND sektor = :sektor")
    fun getLossBySectorFlow(incidentId: String, sektor: String): Flow<List<JitupasnaLossEntity>>

    @Query("SELECT SUM(nilaiKerusakan) FROM jitupasna_damage WHERE incidentId = :incidentId")
    fun getTotalDamageFlow(incidentId: String): Flow<Long?>

    @Query("SELECT SUM(nilaiKerugianTotal) FROM jitupasna_loss WHERE incidentId = :incidentId")
    fun getTotalLossFlow(incidentId: String): Flow<Long?>

    @Query("SELECT SUM(nilaiKerusakan) FROM jitupasna_damage WHERE incidentId = :incidentId AND sektor = :sektor")
    fun getDamageBySectorTotalFlow(incidentId: String, sektor: String): Flow<Long?>

    @Query("SELECT SUM(nilaiKerugianTotal) FROM jitupasna_loss WHERE incidentId = :incidentId AND sektor = :sektor")
    fun getLossBySectorTotalFlow(incidentId: String, sektor: String): Flow<Long?>

    @Query("SELECT * FROM jitupasna_damage WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingDamage(): List<JitupasnaDamageEntity>

    @Query("SELECT * FROM jitupasna_loss WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingLoss(): List<JitupasnaLossEntity>

    @Query("UPDATE jitupasna_damage SET syncStatus = :status WHERE damageId = :id")
    suspend fun updateDamageSync(id: String, status: String)

    @Query("UPDATE jitupasna_loss SET syncStatus = :status WHERE lossId = :id")
    suspend fun updateLossSync(id: String, status: String)

    @Query("DELETE FROM jitupasna_damage WHERE damageId = :id")
    suspend fun deleteDamage(id: String)

    @Query("DELETE FROM jitupasna_loss WHERE lossId = :id")
    suspend fun deleteLoss(id: String)
}
