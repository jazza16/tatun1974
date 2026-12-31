package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.EmergencyBudgetDao
import com.example.data.local.EmergencyBudgetExpenseEntity
import com.example.data.local.EmergencyBudgetPlanEntity
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.model.BudgetPlanStatus
import com.example.model.DisbursementChannel
import com.example.model.EmergencyBudgetCategory
import com.example.model.EmergencyBudgetEvaluator
import com.example.model.EmergencyFundingSource
import com.example.model.ProcurementMethod
import com.example.model.SpjVerificationStatus
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pengelola offline-first Operasional Realisasi BTT & DSP (Room v27 + Cloud Firestore bernama).
 */
class EmergencyBudgetManager(
    private val dao: EmergencyBudgetDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observePlans(): Flow<List<EmergencyBudgetPlanEntity>> = dao.observePlans()
    fun observeExpenses(): Flow<List<EmergencyBudgetExpenseEntity>> = dao.observeExpenses()

    suspend fun createPlan(
        incidentId: String,
        fundingSource: EmergencyFundingSource,
        planTitle: String,
        skStatusRef: String,
        skBttRef: String,
        disbursementChannel: DisbursementChannel,
        totalPaguRupiah: Long,
        startDateIso: String,
        endDateIso: String,
        reqSuratPermohonan: Boolean,
        reqSkStatusDarurat: Boolean,
        reqRkbOperasi: Boolean,
        reqRabDetail: Boolean,
        reqKajiCepatTeknis: Boolean,
        reqSkPosko: Boolean,
        reqLaporanKejadian: Boolean,
        notes: String,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<EmergencyBudgetPlanEntity> {
        EmergencyBudgetEvaluator.validatePlanInput(officerRole, planTitle, totalPaguRupiah, skStatusRef)
            .onFailure { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val planId = "RKB-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val entity = EmergencyBudgetPlanEntity(
            planId = planId,
            incidentId = incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            fundingSource = fundingSource.code,
            planTitle = planTitle.trim(),
            skStatusRef = skStatusRef.trim(),
            skBttRef = skBttRef.trim(),
            disbursementChannel = disbursementChannel.code,
            totalPaguRupiah = totalPaguRupiah,
            startDateIso = startDateIso.trim().ifBlank { EmergencyBudgetEvaluator.todayIsoWib() },
            endDateIso = endDateIso.trim().ifBlank { EmergencyBudgetEvaluator.todayIsoWib() },
            status = BudgetPlanStatus.DRAFT_RKB.code,
            reqSuratPermohonan = reqSuratPermohonan,
            reqSkStatusDarurat = reqSkStatusDarurat,
            reqRkbOperasi = reqRkbOperasi,
            reqRabDetail = reqRabDetail,
            reqKajiCepatTeknis = reqKajiCepatTeknis,
            reqSkPosko = reqSkPosko,
            reqLaporanKejadian = reqLaporanKejadian,
            notes = notes.trim(),
            createdByName = officerName.trim().ifBlank { "Petugas BPBD" },
            createdByNip = officerNip.trim(),
            createdByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertPlan(entity)
        attemptImmediateRelay(context)
        return Result.success(entity)
    }

    suspend fun advancePlanStatus(
        planId: String,
        newStatus: BudgetPlanStatus,
        officerRole: String,
        context: Context? = null,
        officerName: String = "",
        officerNip: String = ""
    ): Result<Unit> {
        if ((newStatus == BudgetPlanStatus.DISETUJUI ||
                newStatus == BudgetPlanStatus.DITOLAK ||
                newStatus == BudgetPlanStatus.SELESAI_LPJ) &&
            !EmergencyBudgetEvaluator.canApprovePlanOrVerifySpj(officerRole)
        ) {
            return Result.failure(SecurityException("RBAC: Persetujuan/Penolakan RKB & Selesai LPJ hanya oleh pimpinan atau pejabat pengelola keuangan/administrasi."))
        }
        if (!EmergencyBudgetEvaluator.canRecordBudgetAndExpense(officerRole)) {
            return Result.failure(SecurityException("RBAC: Akses tidak diizinkan."))
        }
        val existing = dao.getPlanById(planId)
            ?: return Result.failure(IllegalArgumentException("RKB $planId tidak ditemukan."))
        val currentStatus = BudgetPlanStatus.fromCode(existing.status)
        if (!EmergencyBudgetEvaluator.canTransitionPlanStatus(currentStatus, newStatus)) {
            return Result.failure(
                IllegalStateException("Alur RKB tidak sah: ${currentStatus.shortLabel} -> ${newStatus.shortLabel}. Ajukan RKB terlebih dahulu sebelum persetujuan.")
            )
        }
        val now = System.currentTimeMillis()
        if (newStatus == BudgetPlanStatus.DISETUJUI || newStatus == BudgetPlanStatus.DITOLAK) {
            dao.updatePlanStatusWithApproval(
                planId = planId,
                status = newStatus.code,
                approvedByName = officerName.trim().ifBlank { officerRole.trim() },
                approvedByNip = officerNip.trim(),
                approvedAt = now,
                updatedAt = now
            )
        } else {
            dao.updatePlanStatus(planId, newStatus.code, now)
        }
        attemptImmediateRelay(context)
        return Result.success(Unit)
    }

    suspend fun recordExpense(
        plan: EmergencyBudgetPlanEntity,
        category: EmergencyBudgetCategory,
        procurementMethod: ProcurementMethod,
        description: String,
        vendorOrReceiver: String,
        amountRupiah: Long,
        expenseDateIso: String,
        evidenceNumber: String,
        evidenceUri: String = "",
        notes: String = "",
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<EmergencyBudgetExpenseEntity> {
        EmergencyBudgetEvaluator.validateExpenseInput(
            officerRole = officerRole,
            planId = plan.planId,
            description = description,
            vendorOrReceiver = vendorOrReceiver,
            amountRupiah = amountRupiah
        ).onFailure { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val expenseId = "SPJ-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val cleanEvidence = evidenceNumber.trim()
        val entity = EmergencyBudgetExpenseEntity(
            expenseId = expenseId,
            planId = plan.planId,
            incidentId = plan.incidentId,
            fundingSource = plan.fundingSource,
            category = category.code,
            procurementMethod = procurementMethod.code,
            description = description.trim(),
            vendorOrReceiver = vendorOrReceiver.trim(),
            amountRupiah = amountRupiah,
            expenseDateIso = expenseDateIso.trim().ifBlank { EmergencyBudgetEvaluator.todayIsoWib() },
            evidenceNumber = cleanEvidence,
            evidenceUri = evidenceUri.trim(),
            spjStatus = if (cleanEvidence.length >= 3) {
                SpjVerificationStatus.MENUNGGU_VERIFIKASI.code
            } else {
                SpjVerificationStatus.BELUM_SPJ.code
            },
            verifiedByName = "",
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas BPBD" },
            recordedByNip = officerNip.trim(),
            recordedByRole = officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertExpense(entity)
        attemptImmediateRelay(context)
        return Result.success(entity)
    }

    suspend fun verifyExpenseSpj(
        expense: EmergencyBudgetExpenseEntity,
        newStatus: SpjVerificationStatus,
        officerName: String,
        officerRole: String,
        context: Context? = null
    ): Result<Unit> {
        EmergencyBudgetEvaluator.validateSpjVerification(officerRole, newStatus, expense.evidenceNumber)
            .onFailure { return Result.failure(it) }
        dao.updateExpenseSpjStatus(
            expenseId = expense.expenseId,
            spjStatus = newStatus.code,
            verifiedByName = officerName.trim().ifBlank { "Verifikator Keuangan" },
            updatedAt = System.currentTimeMillis()
        )
        attemptImmediateRelay(context)
        return Result.success(Unit)
    }

    private suspend fun attemptImmediateRelay(context: Context?) {
        val isSandboxOrDemo = context != null && (
            OfficerAuthManager.isDemoSessionActive(context) ||
                SandboxTrainingManager.isSandboxModeActive()
            )
        if (!isSandboxOrDemo) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Relay BTT/DSP tertunda (tersimpan di Room): ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        val pendingPlans = runCatching { dao.getPendingPlans() }.getOrDefault(emptyList())
        for (plan in pendingPlans) {
            try {
                db.collection(COLLECTION_PLANS)
                    .document(plan.planId)
                    .setMergeWithVersion(plan.toFirestoreMap())
                    .await()
                dao.updatePlanSyncStatus(plan.planId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal relay RKB ${plan.planId}: ${e.message}")
            }
        }
        val pendingExpenses = runCatching { dao.getPendingExpenses() }.getOrDefault(emptyList())
        for (exp in pendingExpenses) {
            try {
                db.collection(COLLECTION_EXPENSES)
                    .document(exp.expenseId)
                    .setMergeWithVersion(exp.toFirestoreMap())
                    .await()
                dao.updateExpenseSyncStatus(exp.expenseId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal relay SPJ ${exp.expenseId}: ${e.message}")
            }
        }
        return synced
    }

    fun observeConnectivityAndSync(context: Context, scope: CoroutineScope) {
        if (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive()) return
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        if (isNetworkOnline(cm)) {
            scope.launch(Dispatchers.IO) { runCatching { syncPendingToFirestore() } }
        }
        if (!isCallbackRegistered.compareAndSet(false, true)) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch(Dispatchers.IO) { runCatching { syncPendingToFirestore() } }
            }
        }
        networkCallback = callback
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, callback)
        }.onFailure {
            networkCallback = null
            isCallbackRegistered.set(false)
        }
    }

    fun unregisterConnectivityObserver(context: Context) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        val cb = networkCallback ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
        networkCallback = null
        isCallbackRegistered.set(false)
    }

    private fun isNetworkOnline(cm: ConnectivityManager): Boolean {
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun EmergencyBudgetPlanEntity.toFirestoreMap(): Map<String, Any> = mapOf(
        "planId" to planId,
        "incidentId" to incidentId,
        "fundingSource" to fundingSource,
        "planTitle" to planTitle,
        "skStatusRef" to skStatusRef,
        "skBttRef" to skBttRef,
        "disbursementChannel" to disbursementChannel,
        "totalPaguRupiah" to totalPaguRupiah,
        "startDateIso" to startDateIso,
        "endDateIso" to endDateIso,
        "status" to status,
        "reqSuratPermohonan" to reqSuratPermohonan,
        "reqSkStatusDarurat" to reqSkStatusDarurat,
        "reqRkbOperasi" to reqRkbOperasi,
        "reqRabDetail" to reqRabDetail,
        "reqKajiCepatTeknis" to reqKajiCepatTeknis,
        "reqSkPosko" to reqSkPosko,
        "reqLaporanKejadian" to reqLaporanKejadian,
        "notes" to notes,
        "createdByName" to createdByName,
        "createdByNip" to createdByNip,
        "createdByRole" to createdByRole,
        "approvedByName" to approvedByName,
        "approvedByNip" to approvedByNip,
        "approvedAt" to approvedAt,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
        "syncStatus" to STATUS_SENT_CLOUD
    )

    private fun EmergencyBudgetExpenseEntity.toFirestoreMap(): Map<String, Any> = mapOf(
        "expenseId" to expenseId,
        "planId" to planId,
        "incidentId" to incidentId,
        "fundingSource" to fundingSource,
        "category" to category,
        "procurementMethod" to procurementMethod,
        "description" to description,
        "vendorOrReceiver" to vendorOrReceiver,
        "amountRupiah" to amountRupiah,
        "expenseDateIso" to expenseDateIso,
        "evidenceNumber" to evidenceNumber,
        "evidenceUri" to evidenceUri,
        "spjStatus" to spjStatus,
        "verifiedByName" to verifiedByName,
        "notes" to notes,
        "recordedByName" to recordedByName,
        "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
        "syncStatus" to STATUS_SENT_CLOUD
    )

    companion object {
        private const val TAG = "EmergencyBudgetMgr"
        const val COLLECTION_PLANS = "emergency_budget_plans"
        const val COLLECTION_EXPENSES = "emergency_budget_expenses"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun createDefault(context: Context): EmergencyBudgetManager {
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getInstance(appCtx).emergencyBudgetDao()
            return EmergencyBudgetManager(
                dao = dao,
                firestoreProvider = {
                    FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull()
                }
            )
        }
    }
}
