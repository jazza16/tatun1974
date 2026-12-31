package com.example.data.sync

import android.content.Context
import com.example.util.setMergeWithVersion
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.shift.ShiftNotificationHelper
import com.example.model.CitizenReporterTypes
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class SlaMonitorWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (SandboxTrainingManager.isSandboxModeActive()) {
            return@withContext Result.success()
        }
        try {
            val appDb = AppDatabase.getInstance(appContext)
            val dao = appDb.weatherDao()
            val now = System.currentTimeMillis()
            runCatching {
                appDb.slaDelegationDao().expireOldMandates(now)
            }
            val threshold = now - SLA_MS
            val overdue = dao.getOverdueSlaReports(threshold)
                .filterNot { CitizenReporterTypes.isSlaExempt(it.jenisPelapor) }
            if (overdue.isEmpty()) return@withContext Result.success()

            val activeShift = runCatching { appDb.shiftDao().getActiveShift() }.getOrNull()
            val assignedNip = activeShift?.petugasNip ?: "FALLBACK_MANAJER_KALAKSA"
            val assignedName = activeShift?.petugasName ?: "Manajer/Kalaksa"
            val assignedShiftId = activeShift?.shiftId ?: "FALLBACK_MANAJER_KALAKSA"

            val db = FirestoreHelper.getFirestoreOrThrow().getOrNull()
            for (report in overdue) {
                try {
                    dao.updateSlaExceeded(report.id, now)
                    db?.collection(COLLECTION_CITIZEN_REPORTS)
                        ?.document(report.id)
                        ?.setMergeWithVersion(
                            mapOf(
                                "slaExceededAt" to now,
                                "updatedAt" to now,
                                "slaAssignedToNip" to assignedNip,
                                "slaAssignedToName" to assignedName,
                                "slaAssignedShiftId" to assignedShiftId
                            )
                        )
                        ?.await()
                    ShiftNotificationHelper.notifySlaEscalation(
                        context = appContext,
                        reportId = report.id,
                        activeShift = activeShift
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal relay slaExceededAt untuk ${report.id}: ${e.message}")
                }
            }
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "SlaMonitorWorker gagal: ${e.message}", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "SlaMonitorWorker"
        private const val COLLECTION_CITIZEN_REPORTS = "citizen_disaster_reports"
        const val SLA_MS = 25L * 60 * 1000 // 25 menit (1.500.000 ms)
    }
}

object SlaMonitorScheduler {
    private const val PERIODIC_WORK_NAME = "SLA_MONITOR"

    fun schedulePeriodic(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()
        val request = PeriodicWorkRequestBuilder<SlaMonitorWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun scheduleOneTimeCheck(context: Context, reportId: String, jenisPelapor: String? = null) {
        if (CitizenReporterTypes.isSlaExempt(jenisPelapor)) return
        val uniqueName = "SLA_ONETIME_$reportId"
        val request = OneTimeWorkRequestBuilder<SlaMonitorWorker>()
            .setInitialDelay(25, TimeUnit.MINUTES)
            .addTag(uniqueName)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
