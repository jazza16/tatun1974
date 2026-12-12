package com.example.service

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.repository.PreparednessEducationRepository
import com.example.util.PreparednessEducationNotificationHelper
import java.util.concurrent.TimeUnit

/**
 * WorkManager Worker berkala untuk menyampaikan notifikasi edukasi kesiapsiagaan
 * secara acak tanpa pengulangan kepada seluruh masyarakat Kabupaten Mukomuko.
 *
 * Bekerja offline-first: tidak mensyaratkan koneksi internet agar 36 pesan kesiapsiagaan
 * bawaan tetap tersampaikan, sekaligus otomatis menyinkronkan pesan baru dari Pusdalops
 * via Cloud Firestore saat koneksi internet tersedia.
 */
class PreparednessEducationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            PreparednessEducationNotificationHelper.initNotificationChannel(applicationContext)
            val repository = PreparednessEducationRepository.getInstance(applicationContext)

            // Coba tarik pesan terbaru dari Cloud Pusdalops bila sedang online (tidak memblokir mode offline)
            repository.syncCloudMessagesOnce()

            val shouldDeliver = PreparednessEducationNotificationHelper.shouldDeliverScheduledNow(
                context = applicationContext,
                repository = repository
            )
            if (!shouldDeliver) {
                Log.d(TAG, "Jadwal edukasi kesiapsiagaan belum memenuhi jendela waktu/preferensi; menunggu siklus berikutnya.")
                return Result.success()
            }

            val message = repository.pickNextNonRepeatingMessage(recordAsDelivered = true)
            val sent = PreparednessEducationNotificationHelper.showEducationNotification(
                context = applicationContext,
                message = message,
                isTestPreview = false
            )
            Log.i(TAG, "Edukasi kesiapsiagaan [${message.id}] selesai diproses (notifikasi tampil=$sent).")
            Result.success()
        } catch (t: Throwable) {
            Log.w(TAG, "PreparednessEducationWorker mengalami kendala sementara: ${t.message}")
            Result.success()
        }
    }

    companion object {
        private const val TAG = "PreparednessEduWorker"
    }
}

/**
 * Penjadwal WorkManager periodik (evaluasi tiap 6 jam) untuk notifikasi edukasi kesiapsiagaan.
 * Evaluasi internal menghormati jam aktif 08:00–20:00 WIB, interval pilihan warga (1/2/3 hari),
 * serta penundaan otomatis ketika status darurat aktif sedang berlangsung.
 */
object PreparednessEducationScheduler {

    private const val TAG = "PreparednessEduSched"
    const val UNIQUE_WORK_NAME = "sipagar_preparedness_education_periodic_v1"

    fun schedulePeriodic(
        context: Context,
        replaceExisting: Boolean = false
    ) {
        try {
            val appCtx = context.applicationContext
            PreparednessEducationNotificationHelper.initNotificationChannel(appCtx)
            val request = PeriodicWorkRequestBuilder<PreparednessEducationWorker>(
                6L,
                TimeUnit.HOURS,
                45L,
                TimeUnit.MINUTES
            )
                .addTag(UNIQUE_WORK_NAME)
                .build()

            val policy = if (replaceExisting) {
                ExistingPeriodicWorkPolicy.UPDATE
            } else {
                ExistingPeriodicWorkPolicy.KEEP
            }
            WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                policy,
                request
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Gagal menjadwalkan PreparednessEducationWorker: ${t.message}")
        }
    }
}
