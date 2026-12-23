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
        try {
            configureAppCheck(this, null)
            com.example.data.local.FirestoreHelper.ensureOfflinePersistenceEnabled(this)
        } catch (t: Throwable) {
            Log.w(TAG, "Bootstrap AppCheck di Application dilewati: ${t.message}")
            runCatching { com.example.data.local.FirestoreHelper.ensureOfflinePersistenceEnabled(this) }
        }

        try {
            DisasterTriageNotificationManager.initNotificationChannels(this)
            OfficerPushNotificationHelper.ensureNotificationChannels(this)
            EarthquakeNotificationHelper.initNotificationChannel(this)
            WeatherNotificationHelper.initNotificationChannel(this)
            WeatherNotificationHelper.initAppUpdateNotificationChannel(this)
            EOfficeNotificationHelper.initNotificationChannel(this)
            IcCommandNotificationHelper.initNotificationChannel(this)
            PreparednessEducationNotificationHelper.initNotificationChannel(this)
            OfficerPushNotificationHelper.registerAppContext(this)
            OfficerPushNotificationHelper.syncOfficerTopicSubscription(this)
        } catch (t: Throwable) {
            Log.w(TAG, "Inisialisasi kanal notifikasi/FCM di Application dilewati: ${t.message}")
        }

        try {
            SipagarBackgroundAlertScheduler.ensureBackgroundMonitoringArmed(this)
            KarhutlaSyncScheduler.schedulePeriodicSync(this)
            PreparednessEducationScheduler.schedulePeriodic(this)
            com.example.data.sync.SlaMonitorScheduler.schedulePeriodic(this)
        } catch (t: Throwable) {
            Log.w(TAG, "Penjadwalan pemantauan latar belakang di Application dilewati: ${t.message}")
        }

        try {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                com.example.data.meshchat.MeshChatManager.cleanupOldMessages(
                    context = this@SipagarApplication,
                    days = 30
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Cleanup Mesh Chat di Application dilewati: ${t.message}")
        }
    }

    companion object {
        private const val TAG = "SipagarApplication"
    }
}
