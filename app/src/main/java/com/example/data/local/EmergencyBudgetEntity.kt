package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Rencana Kebutuhan Belanja (RKB) / Pagu BTT & DSP (Permendagri 77/2020 & Perban BNPB 4/2020).
 */
@Entity(tableName = "emergency_budget_plans")
data class EmergencyBudgetPlanEntity(
    @PrimaryKey val planId: String,
    val incidentId: String,
    val fundingSource: String,
    val planTitle: String,
    val skStatusRef: String,
    val skBttRef: String,
    val disbursementChannel: String,
    val totalPaguRupiah: Long,
    val startDateIso: String,
    val endDateIso: String,
    val status: String,
    val reqSuratPermohonan: Boolean,
    val reqSkStatusDarurat: Boolean,
    val reqRkbOperasi: Boolean,
    val reqRabDetail: Boolean,
    val reqKajiCepatTeknis: Boolean,
    val reqSkPosko: Boolean,
    val reqLaporanKejadian: Boolean,
    val notes: String,
    val createdByName: String,
    val createdByNip: String,
    val createdByRole: String,
    val approvedByName: String = "",
    val approvedByNip: String = "",
    val approvedAt: Long = 0L,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

/**
 * Catatan Realisasi Belanja Harian & Bukti SPJ/LPJ (BKU Tersendiri BTT/DSP).
 * Bersifat append-only (audit Inspektorat & BPK).
 */
@Entity(tableName = "emergency_budget_expenses")
data class EmergencyBudgetExpenseEntity(
    @PrimaryKey val expenseId: String,
    val planId: String,
    val incidentId: String,
    val fundingSource: String,
    val category: String,
    val procurementMethod: String,
    val description: String,
    val vendorOrReceiver: String,
    val amountRupiah: Long,
    val expenseDateIso: String,
    val evidenceNumber: String,
    val evidenceUri: String,
    val spjStatus: String,
    val verifiedByName: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String,
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Dao
interface EmergencyBudgetDao {
    @Query("SELECT * FROM emergency_budget_plans ORDER BY updatedAt DESC")
    fun observePlans(): Flow<List<EmergencyBudgetPlanEntity>>

    @Query("SELECT * FROM emergency_budget_expenses ORDER BY createdAt DESC")
    fun observeExpenses(): Flow<List<EmergencyBudgetExpenseEntity>>

    @Query("SELECT * FROM emergency_budget_plans WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingPlans(): List<EmergencyBudgetPlanEntity>

    @Query("SELECT * FROM emergency_budget_expenses WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingExpenses(): List<EmergencyBudgetExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: EmergencyBudgetPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: EmergencyBudgetExpenseEntity)

    @Query("SELECT * FROM emergency_budget_plans WHERE planId = :planId LIMIT 1")
    suspend fun getPlanById(planId: String): EmergencyBudgetPlanEntity?

    @Query("UPDATE emergency_budget_plans SET status = :status, updatedAt = :updatedAt, syncStatus = 'PENDING_RELAY' WHERE planId = :planId")
    suspend fun updatePlanStatus(planId: String, status: String, updatedAt: Long)

    @Query("UPDATE emergency_budget_plans SET status = :status, approvedByName = :approvedByName, approvedByNip = :approvedByNip, approvedAt = :approvedAt, updatedAt = :updatedAt, syncStatus = 'PENDING_RELAY' WHERE planId = :planId")
    suspend fun updatePlanStatusWithApproval(
        planId: String,
        status: String,
        approvedByName: String,
        approvedByNip: String,
        approvedAt: Long,
        updatedAt: Long
    )

    @Query("UPDATE emergency_budget_expenses SET spjStatus = :spjStatus, verifiedByName = :verifiedByName, updatedAt = :updatedAt, syncStatus = 'PENDING_RELAY' WHERE expenseId = :expenseId")
    suspend fun updateExpenseSpjStatus(expenseId: String, spjStatus: String, verifiedByName: String, updatedAt: Long)

    @Query("UPDATE emergency_budget_plans SET syncStatus = :syncStatus WHERE planId = :planId")
    suspend fun updatePlanSyncStatus(planId: String, syncStatus: String)

    @Query("UPDATE emergency_budget_expenses SET syncStatus = :syncStatus WHERE expenseId = :expenseId")
    suspend fun updateExpenseSyncStatus(expenseId: String, syncStatus: String)
}
