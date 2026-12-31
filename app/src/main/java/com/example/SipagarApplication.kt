package com.example

import android.app.Application
import android.util.Log
import com.example.data.sync.OfficerPushNotificationHelper
import com.example.service.KarhutlaSyncScheduler
import com.example.service.PreparednessEducationScheduler
import com.example.service.SipagarBackgroundAlertScheduler
import com.example.util.DisasterTriageNotificationManager
import com.example.util.EOfficeNotificationHelper
import com.example.util.EarthquakeNotificationHelper
import com.example.util.IcCommandNotificationHelper
import com.example.util.PreparednessEducationNotificationHelper
import com.example.util.WeatherNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Kelas Application resmi SIPAGAR KITA (BPBD Kabupaten Mukomuko).
 *
 * Menjamin bahwa ketika proses Android dibangunkan di latar belakang (WorkManager,
 * AlarmManager Doze-resilient, FCM, atau BOOT_COMPLETED) saat aplikasi DITUTUP,
 * seluruh bootstrap penting — termasuk Firebase App Check, kanal notifikasi Triase
 * Kuning/Oranye/Merah, topik FCM, dan penjadwal pemantauan 24 jam — selalu aktif
 * tanpa harus menunggu pengguna membuka MainActivity terlebih dahulu.
 */
class SipagarApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // STEP 0 (Clean Slate v2.3.0 / epoch 20270101): wajib sinkron paling awal
        // SEBELUM AppDatabase, SipagarFirestore, WorkManager, dan listener aktif.
        runCatching { com.example.util.CleanSlateManager.runSynchronousPreLaunchPurgeIfNeeded(this) }
            .onFailure { Log.w(TAG, "CleanSlateManager di Application dilewati: ${it.message}") }

        try {
            // Pasang App Check provider sesuai build variant (Debug vs Play Integrity Release)
            // SEBELUM inisialisasi pertama FirebaseFirestore agar token provider terikat dengan benar.
            configureAppCheck(this, null)
            // Aktifkan PersistentCacheSettings offline-first agar tulis/baca tetap aman saat backend error.
            com.example.data.local.FirestoreHelper.ensureOfflinePersistenceEnabled(this)
        } catch (t: Throwable) {
            Log.w(TAG, "Bootstrap AppCheck di Application dilewati: ${t.message}")
            runCatching { com.example.data.local.FirestoreHelper.ensureOfflinePersistenceEnabled(this) }
        }

        runCatching { OfficerPushNotificationHelper.registerAppContext(this) }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                DisasterTriageNotificationManager.initNotificationChannels(this@SipagarApplication)
                OfficerPushNotificationHelper.ensureNotificationChannels(this@SipagarApplication)
                EarthquakeNotificationHelper.initNotificationChannel(this@SipagarApplication)
                WeatherNotificationHelper.initNotificationChannel(this@SipagarApplication)
                WeatherNotificationHelper.initAppUpdateNotificationChannel(this@SipagarApplication)
                EOfficeNotificationHelper.initNotificationChannel(this@SipagarApplication)
                IcCommandNotificationHelper.initNotificationChannel(this@SipagarApplication)
                PreparednessEducationNotificationHelper.initNotificationChannel(this@SipagarApplication)
                OfficerPushNotificationHelper.syncOfficerTopicSubscription(this@SipagarApplication)
                com.example.data.fcm.FcmNotificationChannels.initAllChannels(this@SipagarApplication)
                com.example.data.fcm.FcmTokenManager.bootstrapOnAppStart(this@SipagarApplication)
                com.example.data.fcm.FcmSyncManager.observeConnectivityAndSync(this@SipagarApplication)
                com.example.util.ReportExporter.warmUpBpbdFooterLogo(this@SipagarApplication)
            } catch (t: Throwable) {
                Log.w(TAG, "Inisialisasi kanal notifikasi/FCM di Application dilewati: ${t.message}")
            }

            try {
                SipagarBackgroundAlertScheduler.ensureBackgroundMonitoringArmed(this@SipagarApplication)
                KarhutlaSyncScheduler.schedulePeriodicSync(this@SipagarApplication)
                PreparednessEducationScheduler.schedulePeriodic(this@SipagarApplication)
                com.example.data.sync.SlaMonitorScheduler.schedulePeriodic(this@SipagarApplication)
            } catch (t: Throwable) {
                Log.w(TAG, "Penjadwalan pemantauan latar belakang di Application dilewati: ${t.message}")
            }

            // Additive listener remote Clean Slate epoch (tanpa perlu rilis APK baru di masa depan)
            runCatching {
                com.example.data.repository.CleanSlateEpochRepository.getInstance(this@SipagarApplication)
                    .startListener()
            }

            // Warm up Room database & verify schema off the Main Thread
            runCatching { com.example.data.local.AppDatabase.getDatabase(this@SipagarApplication) }

            try {
                com.example.data.meshchat.MeshChatManager.cleanupOldMessages(
                    context = this@SipagarApplication,
                    days = 30
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Cleanup Mesh Chat di Application dilewati: ${t.message}")
            }
        }
    }

    companion object {
        private const val TAG = "SipagarApplication"
    }
}
