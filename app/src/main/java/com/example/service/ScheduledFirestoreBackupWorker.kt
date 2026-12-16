package com.example.service

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.backup.ScheduledBackupFrequency
import com.example.data.backup.ScheduledFirestoreBackupManager
import com.example.data.local.OfficerAuthManager
import com.example.training.SandboxTrainingManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.concurrent.TimeUnit

/**
 * Worker Periodik Mingguan (7 hari):
 * Menjalankan arsip cadangan terkompresi Firestore + Room ke Cloud Storage apabila perangkat
 * sedang login sebagai Petugas terautentikasi Google & jadwal mingguan diaktifkan Admin.
 */
class ScheduledWeeklyBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (SandboxTrainingManager.isSandboxModeActive()) return Result.success()
        val config = ScheduledFirestoreBackupManager.loadLocalConfig(applicationContext)
        if (!config.weeklyEnabled || !config.clientAutoSyncEnabled) {
            Log.d(TAG, "Backup mingguan dilewati (jadwal nonaktif).")
            return Result.success()
        }
        val officerAuth = OfficerAuthManager(applicationContext)
        if (!officerAuth.isOfficerLoggedIn() || Firebase.auth.currentUser == null) {
            Log.d(TAG, "Backup mingguan ditunda: belum ada sesi Google Petugas aktif.")
            return Result.success()
        }
        val now = System.currentTimeMillis()
        if (config.lastWeeklyBackupAt > 0L && (now - config.lastWeeklyBackupAt) < MIN_WEEKLY_GAP_MS) {
            return Result.success()
        }

        val outcome = ScheduledFirestoreBackupManager.executeClientBackupToCloudStorage(
            context = applicationContext,
            frequency = ScheduledBackupFrequency.WEEKLY,
            mode = "CLIENT_WORKMANAGER_STORAGE"
        )
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val TAG = "ScheduledWeeklyBackup"
        const val WORK_NAME = "sipagar_scheduled_weekly_firestore_backup"
        private const val MIN_WEEKLY_GAP_MS = 6L * 24L * 60L * 60L * 1000L
    }
}

/**
 * Worker Periodik Bulanan (pemeriksaan 15 hari, eksekusi minimal jeda 28 hari):
 * Memastikan cadangan bulanan tetap terbentuk otomatis sebagai pelengkap Cloud Function bulanan.
 */
class ScheduledMonthlyBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (SandboxTrainingManager.isSandboxModeActive()) return Result.success()
        val config = ScheduledFirestoreBackupManager.loadLocalConfig(applicationContext)
        if (!config.monthlyEnabled || !config.clientAutoSyncEnabled) {
            Log.d(TAG, "Backup bulanan dilewati (jadwal nonaktif).")
            return Result.success()
        }
        val officerAuth = OfficerAuthManager(applicationContext)
        if (!officerAuth.isOfficerLoggedIn() || Firebase.auth.currentUser == null) {
            Log.d(TAG, "Backup bulanan ditunda: belum ada sesi Google Petugas aktif.")
            return Result.success()
        }
        val now = System.currentTimeMillis()
        if (config.lastMonthlyBackupAt > 0L && (now - config.lastMonthlyBackupAt) < MIN_MONTHLY_GAP_MS) {
            return Result.success()
        }

        val outcome = ScheduledFirestoreBackupManager.executeClientBackupToCloudStorage(
            context = applicationContext,
            frequency = ScheduledBackupFrequency.MONTHLY,
            mode = "CLIENT_WORKMANAGER_STORAGE"
        )
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val TAG = "ScheduledMonthlyBackup"
        const val WORK_NAME = "sipagar_scheduled_monthly_firestore_backup"
        private const val MIN_MONTHLY_GAP_MS = 28L * 24L * 60L * 60L * 1000L
    }
}

class ImmediateBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val freqName = inputData.getString(KEY_FREQUENCY) ?: ScheduledBackupFrequency.MANUAL.name
        val frequency = ScheduledBackupFrequency.entries.firstOrNull { it.name == freqName }
            ?: ScheduledBackupFrequency.MANUAL
        val outcome = ScheduledFirestoreBackupManager.executeClientBackupToCloudStorage(
            context = applicationContext,
            frequency = frequency,
            mode = "CLIENT_MANUAL_STORAGE"
        )
        return if (outcome.isSuccess) Result.success() else Result.failure()
    }

    companion object {
        const val WORK_NAME = "sipagar_immediate_firestore_backup"
        const val KEY_FREQUENCY = "frequency"
    }
}

object ScheduledBackupScheduler {

    fun schedulePeriodicBackups(
        context: Context,
        replaceExisting: Boolean = false
    ) {
        val appContext = context.applicationContext
        val config = ScheduledFirestoreBackupManager.loadLocalConfig(appContext)
        val workManager = WorkManager.getInstance(appContext)
        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        if (config.clientAutoSyncEnabled && config.weeklyEnabled) {
            val weeklyRequest = PeriodicWorkRequestBuilder<ScheduledWeeklyBackupWorker>(
                7L,
                TimeUnit.DAYS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .addTag(ScheduledWeeklyBackupWorker.WORK_NAME)
                .build()

            workManager.enqueueUniquePeriodicWork(
                ScheduledWeeklyBackupWorker.WORK_NAME,
                policy,
                weeklyRequest
            )
        } else {
            workManager.cancelUniqueWork(ScheduledWeeklyBackupWorker.WORK_NAME)
        }

        if (config.clientAutoSyncEnabled && config.monthlyEnabled) {
            val monthlyRequest = PeriodicWorkRequestBuilder<ScheduledMonthlyBackupWorker>(
                15L,
                TimeUnit.DAYS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .addTag(ScheduledMonthlyBackupWorker.WORK_NAME)
                .build()

            workManager.enqueueUniquePeriodicWork(
                ScheduledMonthlyBackupWorker.WORK_NAME,
                policy,
                monthlyRequest
            )
        } else {
            workManager.cancelUniqueWork(ScheduledMonthlyBackupWorker.WORK_NAME)
        }
    }

    fun triggerImmediateWorkBackup(
        context: Context,
        frequency: ScheduledBackupFrequency = ScheduledBackupFrequency.MANUAL
    ) {
        val appContext = context.applicationContext
        val request = OneTimeWorkRequestBuilder<ImmediateBackupWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(
                androidx.work.workDataOf(ImmediateBackupWorker.KEY_FREQUENCY to frequency.name)
            )
            .build()

        WorkManager.getInstance(appContext)
            .enqueueUniqueWork(
                ImmediateBackupWorker.WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
    }
}
