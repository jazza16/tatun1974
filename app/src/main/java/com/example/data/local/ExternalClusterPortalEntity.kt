package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "external_cluster_accounts")
data class ExternalClusterAccountEntity(
    @PrimaryKey val accountId: String,
    val agencyName: String,
    val externalRoleCode: String, // EKSTERNAL_OPD | EKSTERNAL_TNI_POLRI | EKSTERNAL_BASARNAS | EKSTERNAL_PMI
    val clusterScope: String,
    val liaisonName: String,
    val liaisonBadgeMasked: String,
    val phoneMasked: String,
    val skApprovalRef: String,
    val approvalStatus: String, // PENDING | APPROVED | REVOKED
    val approvedByNip: String,
    val approvedByName: String,
    val isSimulation: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String // PENDING_RELAY | SENT_CLOUD
)

@Entity(tableName = "external_cluster_tasks")
data class ExternalClusterTaskEntity(
    @PrimaryKey val taskId: String,
    val incidentId: String,
    val sourceCoordinationId: String,
    val title: String,
    val description: String,
    val clusterScope: String,
    val assignedAgency: String,
    val priority: String,
    val statusCode: String, // ASSIGNED | IN_PROGRESS | BLOCKED | COMPLETED
    val progressNote: String,
    val bkoPersonnelCount: Int,
    val spmtNumber: String,
    val isSimulation: Boolean,
    val updatedByName: String,
    val updatedByNip: String,
    val updatedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Entity(tableName = "external_bko_logs")
data class ExternalBkoLogEntity(
    @PrimaryKey val bkoId: String,
    val incidentId: String,
    val agencyName: String,
    val externalRoleCode: String,
    val spmtNumber: String,
    val personnelCount: Int,
    val commanderNameMasked: String,
    val deploymentSector: String,
    val statusCode: String, // ACTIVE_BKO | ROTATED | DEMOBILIZED
    val startDateIso: String,
    val endDateIso: String,
    val isSimulation: Boolean,
    val recordedByName: String,
    val recordedByNip: String,
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Dao
interface ExternalClusterPortalDao {
    @Query("SELECT * FROM external_cluster_accounts ORDER BY updatedAt DESC")
    fun observeAccounts(): Flow<List<ExternalClusterAccountEntity>>

    @Query("SELECT COUNT(*) FROM external_cluster_accounts")
    suspend fun countAccounts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(entity: ExternalClusterAccountEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccountsIfAbsent(entities: List<ExternalClusterAccountEntity>)

    @Query("SELECT * FROM external_cluster_accounts WHERE accountId = :accountId LIMIT 1")
    suspend fun getAccountById(accountId: String): ExternalClusterAccountEntity?

    @Query("SELECT * FROM external_cluster_accounts WHERE syncStatus != 'SENT_CLOUD'")
    suspend fun getPendingAccounts(): List<ExternalClusterAccountEntity>

    @Query("UPDATE external_cluster_accounts SET syncStatus = :syncStatus WHERE accountId = :accountId")
    suspend fun updateAccountSyncStatus(accountId: String, syncStatus: String)

    @Query("SELECT * FROM external_cluster_tasks ORDER BY updatedAt DESC")
    fun observeTasks(): Flow<List<ExternalClusterTaskEntity>>

    @Query("SELECT COUNT(*) FROM external_cluster_tasks")
    suspend fun countTasks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(entity: ExternalClusterTaskEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTasksIfAbsent(entities: List<ExternalClusterTaskEntity>)

    @Query("SELECT * FROM external_cluster_tasks WHERE taskId = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: String): ExternalClusterTaskEntity?

    @Query("SELECT * FROM external_cluster_tasks WHERE syncStatus != 'SENT_CLOUD'")
    suspend fun getPendingTasks(): List<ExternalClusterTaskEntity>

    @Query("UPDATE external_cluster_tasks SET syncStatus = :syncStatus WHERE taskId = :taskId")
    suspend fun updateTaskSyncStatus(taskId: String, syncStatus: String)

    @Query("SELECT * FROM external_bko_logs ORDER BY updatedAt DESC")
    fun observeBkoLogs(): Flow<List<ExternalBkoLogEntity>>

    @Query("SELECT COUNT(*) FROM external_bko_logs")
    suspend fun countBkoLogs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBkoLog(entity: ExternalBkoLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBkoLogsIfAbsent(entities: List<ExternalBkoLogEntity>)

    @Query("SELECT * FROM external_bko_logs WHERE syncStatus != 'SENT_CLOUD'")
    suspend fun getPendingBkoLogs(): List<ExternalBkoLogEntity>

    @Query("UPDATE external_bko_logs SET syncStatus = :syncStatus WHERE bkoId = :bkoId")
    suspend fun updateBkoSyncStatus(bkoId: String, syncStatus: String)
}
