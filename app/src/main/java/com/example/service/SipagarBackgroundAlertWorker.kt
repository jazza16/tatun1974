package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.local.CitizenDisasterReportEntity
import com.example.data.repository.KarhutlaHotspotRepository
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.repository.WeatherRepository
import com.example.data.sync.OfficerPushNotificationHelper
import com.example.model.BengkuluEarthquakeScope
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReportStatusHelper
import com.example.model.MukomukoDistricts
import com.example.model.TidalDataHelper
import com.example.util.DisasterTriageNotificationManager
import com.example.util.EarthquakeNotificationHelper
import com.example.util.TriageDispatchResult
import com.example.util.WeatherNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Worker Latar Belakang 24 Jam SIPAGAR KITA (BPBD Kabupaten Mukomuko).
 *
 * Memastikan seluruh notifikasi Triase Kuning (Waspada), Oranye (Siaga), dan Merah (Awas) terkait:
 * 1. Laporan warga yang masuk & stok logistik posko (khusus sesi Petugas Resmi aktif),
 * 2. Kejadian bencana nyata (`Gempa Bumi & Tsunami WRS BMKG`),
 * 3. Potensi ancaman (`Peringatan Dini Cuaca CAP BMKG, Cuaca Ekstrem, Anomali Hidrometeorologi,
 *    TMA DAS, Gelombang Laut Maritim, Pasang Rob, Kualitas Udara, dan Hotspot Karhutla`),
 * tetap muncul langsung di HP pengguna MESKIPUN APLIKASI DITUTUP / TIDAK DIJALANKAN DI FOREGROUND,
 * serta TANPA HARUS LOGIN pada Mode Warga maupun Mode Petugas.
 */
class SipagarBackgroundAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        // Saling menjaga dengan AlarmManager Doze-resilient agar tidak mati di perangkat OEM/Doze
        SipagarBackgroundAlertScheduler.scheduleDozeResilientWakeupAlarm(applicationContext)
        return try {
            val dispatchedCount = SipagarBackgroundAlertEngine.runBackgroundAlertCheckNow(applicationContext)
            Log.d(TAG, "SipagarBackgroundAlertWorker selesai. Notifikasi baru dikirim: $dispatchedCount")
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "SipagarBackgroundAlertWorker kendala jaringan sementara: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        const val TAG = "SipagarBgAlertWorker"
        const val WORK_NAME_PERIODIC = "sipagar_background_alert_periodic_15m"
        const val WORK_NAME_IMMEDIATE = "sipagar_background_alert_immediate_once"
    }
}

/**
 * Receiver pendamping tahan Doze Mode (`AlarmManager.setAndAllowWhileIdle`) yang 100% patuh
 * kebijakan Google Play (TIDAK membutuhkan izin terlarang `SCHEDULE_EXACT_ALARM` atau
 * `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`).
 *
 * Berfungsi sebagai lapisan cadangan aktif di samping WorkManager agar notifikasi Triase
 * Kuning, Oranye, dan Merah tetap berjalan otomatis setiap ~15 menit meskipun aplikasi ditutup,
 * dihapus dari Recent Apps, atau layar ponsel dalam kondisi terkunci/Doze Mode.
 */
class SipagarAlertWakeupReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appCtx = context.applicationContext
        Log.i(TAG, "Sinyal bangun latar belakang Doze-resilient diterima -> memeriksa notifikasi Kuning/Oranye/Merah.")

        // 1. Segera jadwalkan siklus berikutnya agar rantai pemantauan 24 jam tidak pernah terputus
        SipagarBackgroundAlertScheduler.scheduleDozeResilientWakeupAlarm(appCtx)
        SipagarBackgroundAlertScheduler.ensurePeriodicWorkEnqueued(appCtx)

        // 2. Jalankan pemeriksaan latar belakang segera dengan goAsync() + batas waktu aman
        val pendingResult = goAsync()
        val powerManager = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = try {
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "sipagarkita:BgTriageAlertWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(25_000L)
            }
        } catch (_: Throwable) {
            null
        }

        receiverScope.launch {
            try {
                val completed = withTimeoutOrNull(22_000L) {
                    SipagarBackgroundAlertEngine.runBackgroundAlertCheckNow(appCtx)
                }
                if (completed == null) {
                    // Jika jaringan lambat, serahkan ke WorkManager OneTime segera
                    SipagarBackgroundAlertScheduler.enqueueImmediateBackgroundCheck(appCtx)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Pemeriksaan wakeup receiver dialihkan ke WorkManager: ${t.message}")
                SipagarBackgroundAlertScheduler.enqueueImmediateBackgroundCheck(appCtx)
            } finally {
                try {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release()
                    }
                } catch (_: Throwable) {
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SipagarWakeupReceiver"
        const val ACTION_PERIODIC_ALERT_CHECK = "com.example.action.SIPAGAR_PERIODIC_ALERT_CHECK"
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

/**
 * Mesin eksekusi pengecekan latar belakang terpadu yang dapat dipanggil oleh WorkManager,
 * AlarmManager Doze-resilient Receiver, FCM, maupun pengujian terisolasi.
 */
object SipagarBackgroundAlertEngine {
    private const val TAG = "SipagarBgAlertEngine"
    private const val FRESH_REPORT_WINDOW_MS = 30L * 60_000L // 30 menit
    private const val MIN_DEDUP_RUN_INTERVAL_MS = 60_000L // 60 detik anti-eksekusi ganda bersamaan
    private val lastCompletedRunEpochMs = AtomicLong(0L)

    suspend fun runBackgroundAlertCheckNow(
        context: Context,
        forceRun: Boolean = false
    ): Int {
        val appCtx = context.applicationContext
        val nowStart = System.currentTimeMillis()
        val prevRun = lastCompletedRunEpochMs.get()
        if (!forceRun && prevRun > 0L && (nowStart - prevRun) < MIN_DEDUP_RUN_INTERVAL_MS) {
            Log.d(TAG, "Pemeriksaan latar belakang dilewati (baru saja selesai ${(nowStart - prevRun) / 1000} dtk lalu).")
            return 0
        }

        DisasterTriageNotificationManager.initNotificationChannels(appCtx)
        OfficerPushNotificationHelper.ensureNotificationChannels(appCtx)
        EarthquakeNotificationHelper.initNotificationChannel(appCtx)
        WeatherNotificationHelper.initNotificationChannel(appCtx)
        com.example.util.IcCommandNotificationHelper.initNotificationChannel(appCtx)
        OfficerPushNotificationHelper.registerAppContext(appCtx)

        val settings = DisasterTriageNotificationManager.getSettings(appCtx)
        if (!settings.isEnabled) {
            return 0
        }

        var dispatchedNotifications = 0
        val database = AppDatabase.getInstance(appCtx)
        val repository = WeatherRepository(database.weatherDao())

        val selectedDistrictId = DisasterTriageNotificationManager.getSelectedDistrictIdForBackground(appCtx)
        val selectedDistrict = MukomukoDistricts.list.firstOrNull { it.id == selectedDistrictId }
            ?: MukomukoDistricts.defaultDistrict

        // =====================================================================
        // 1. PEMANTAUAN LAPORAN WARGA & LOGISTIK POSKO (KHUSUS SESI PETUGAS RESMI AKTIF)
        // Mode Warga dinonaktifkan agar HP masyarakat tidak terganggu notifikasi panjang
        // laporan masuk dan hanya menerima peringatan dini bencana resmi (Bagian 2–4).
        // =====================================================================
        val isOfficerSessionActive = OfficerPushNotificationHelper.isDeviceLoggedInAsOfficer(appCtx)
        if (isOfficerSessionActive) {
            try {
                repository.syncCitizenDisasterReportsOnline()
            } catch (e: Exception) {
                Log.d(TAG, "Sinkronisasi laporan online latar belakang dilewati: ${e.message}")
            }

            val allReportEntities = try {
                database.weatherDao().getAllCitizenDisasterReportsSync()
            } catch (_: Exception) {
                emptyList()
            }
            val allReports = allReportEntities.map { it.toDomainModel() }

            val nowMsForReports = System.currentTimeMillis()
            if (!OfficerPushNotificationHelper.isBaselineInitialized(appCtx)) {
                val olderIds = allReports
                    .filter { (nowMsForReports - it.timestamp) > FRESH_REPORT_WINDOW_MS }
                    .map { it.id }
                OfficerPushNotificationHelper.registerInitialBaselineReports(appCtx, olderIds)
            }

            val pendingNewReports = allReports
                .filter { rep ->
                    val isPending = CitizenReportStatusHelper.isPending(rep.status) ||
                        rep.status.equals("Pending", ignoreCase = true)
                    isPending && !OfficerPushNotificationHelper.hasReportBeenNotified(appCtx, rep.id)
                }
                .sortedBy { it.timestamp }

            for (newReport in pendingNewReports) {
                val posted = OfficerPushNotificationHelper.dispatchRoleAwareNewReportNotification(
                    context = appCtx,
                    report = newReport
                )
                if (posted) {
                    dispatchedNotifications++
                }
            }

            // Evaluasi sinyal eskalasi laporan warga (Khusus Petugas)
            if (allReports.isNotEmpty()) {
                val surgeSignal = DisasterTriageNotificationManager.evaluateDisasterReportSurge(
                    reports = allReports,
                    fallbackDistrict = selectedDistrict.name,
                    onlySelectedDistrict = settings.onlySelectedDistrict
                )
                if (DisasterTriageNotificationManager.evaluateAndNotify(appCtx, surgeSignal) == TriageDispatchResult.POSTED) {
                    dispatchedNotifications++
                }
            }

            // Evaluasi stok & FEFO logistik posko (Khusus Petugas)
            try {
                val commodities = PoskoLogisticsRepository.getInstance(appCtx).logisticStocks.value
                if (commodities.isNotEmpty()) {
                    val poskoSignal = DisasterTriageNotificationManager.evaluatePoskoLogistics(commodities)
                    if (DisasterTriageNotificationManager.evaluateAndNotify(appCtx, poskoSignal) == TriageDispatchResult.POSTED) {
                        dispatchedNotifications++
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Evaluasi logistik posko latar belakang dilewati: ${e.message}")
            }
        }
        val nowMs = System.currentTimeMillis()

        // =====================================================================
        // 2. PEMANTAUAN KEJADIAN GEMPA BUMI & TSUNAMI WRS BMKG (PROV. BENGKULU)
        // =====================================================================
        try {
            val latestEq = repository.fetchLatestEarthquake()
            val feltEqs = repository.fetchFeltEarthquakes()
            val eqCandidates = (listOf(latestEq) + feltEqs)
                .distinctBy { it.id }
                .filter {
                    !it.isFallbackData &&
                        it.isBengkuluProvinceAffected &&
                        BengkuluEarthquakeScope.isWithinNotificationWindow(it, nowMs)
                }
            if (eqCandidates.isNotEmpty()) {
                val eqSignal = DisasterTriageNotificationManager.evaluateEarthquakesForBengkulu(
                    earthquakes = eqCandidates,
                    fallbackLocation = selectedDistrict.name,
                    nowMillis = nowMs
                )
                if (DisasterTriageNotificationManager.evaluateAndNotify(appCtx, eqSignal, nowMillis = nowMs) == TriageDispatchResult.POSTED) {
                    dispatchedNotifications++
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Pemeriksaan gempa BMKG latar belakang dilewati: ${e.message}")
        }

        // =====================================================================
        // 3. PEMANTAUAN POTENSI ANCAMAN (BMKG CAP, TMA NYATA, HUJAN KUMULATIF/ANOMALI, CUACA, MARITIM, ROB, UDARA)
        // =====================================================================
        val liveWeatherReport = try {
            repository.fetchWeatherReport(selectedDistrict)
        } catch (e: Exception) {
            Log.d(TAG, "Fetch telemetri cuaca latar belakang dilewati: ${e.message}")
            null
        }

        // Paksa refresh live BMKG CAP di latar belakang agar peringatan Kuning/Oranye/Merah terbaru langsung terbaca
        val liveCapResult = try {
            com.example.data.api.BmkgNowcastingCapService.fetchLiveBmkgNowcastingCap(appCtx, forceRefresh = true)
        } catch (_: Exception) {
            com.example.data.api.BmkgNowcastingCapService.getCachedResult(appCtx)
        }

        val liveAnomalySnap = try {
            com.example.data.api.HydrometeorologyAnomalyService.fetchLiveAnomalySnapshot(appCtx, selectedDistrict, forceRefresh = false)
        } catch (_: Exception) {
            com.example.data.api.HydrometeorologyAnomalyService.getCachedSnapshot(appCtx, selectedDistrict)
        }

        try {
            com.example.data.repository.TmaMonitoringRepository.syncRealTmaObservationsOnline(appCtx)
        } catch (_: Exception) {
        }

        try {
            val warnings = repository.getDetailedEarlyWarnings(
                currentDistrict = selectedDistrict,
                context = appCtx,
                liveReport = liveWeatherReport,
                capSyncResult = liveCapResult,
                anomalySnapshot = liveAnomalySnap
            )
            val warningSignal = DisasterTriageNotificationManager.evaluateEarlyWarnings(
                warnings = warnings,
                districtName = selectedDistrict.name,
                onlySelectedDistrict = settings.onlySelectedDistrict
            )
            if (DisasterTriageNotificationManager.evaluateAndNotify(appCtx, warningSignal) == TriageDispatchResult.POSTED) {
                dispatchedNotifications++
            }
        } catch (e: Exception) {
            Log.d(TAG, "Evaluasi peringatan dini latar belakang dilewati: ${e.message}")
        }

        if (liveWeatherReport != null) {
            try {
                val weatherSignal = DisasterTriageNotificationManager.evaluateWeatherTelemetry(
                    report = liveWeatherReport,
                    anomalySnapshot = liveAnomalySnap
                )
                val marineSignal = DisasterTriageNotificationManager.evaluateMarineWave(liveWeatherReport.marine, selectedDistrict.name)
                val aqiSignal = DisasterTriageNotificationManager.evaluateAirQuality(liveWeatherReport.airQuality, selectedDistrict.name)

                listOf(weatherSignal, marineSignal, aqiSignal).forEach { sig ->
                    if (DisasterTriageNotificationManager.evaluateAndNotify(appCtx, sig) == TriageDispatchResult.POSTED) {
                        dispatchedNotifications++
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Evaluasi sinyal cuaca/maritim latar belakang dilewati: ${e.message}")
            }
        }

        try {
            val tidal = TidalDataHelper.getTidalForecastForDistrict(selectedDistrict)
            val tidalSignal = DisasterTriageNotificationManager.evaluateTidalRob(tidal, selectedDistrict.name)
            if (DisasterTriageNotificationManager.evaluateAndNotify(appCtx, tidalSignal) == TriageDispatchResult.POSTED) {
                dispatchedNotifications++
            }
        } catch (e: Exception) {
            Log.d(TAG, "Evaluasi pasang rob latar belakang dilewati: ${e.message}")
        }

        // =====================================================================
        // 4. PEMANTAUAN TITIK PANAS KARHUTLA (NASA FIRMS & BMKG)
        // =====================================================================
        try {
            val karhutlaRepo = KarhutlaHotspotRepository(appCtx)
            val karhutlaSignal = karhutlaRepo.evaluateAndNotifyKarhutlaTriage(dayRange = 2)
            if (karhutlaSignal.level != com.example.util.DisasterTriageLevel.HIJAU_AMAN) {
                dispatchedNotifications++
            }
        } catch (e: Exception) {
            Log.d(TAG, "Evaluasi hotspot Karhutla latar belakang dilewati: ${e.message}")
        }

        val completedAt = System.currentTimeMillis()
        lastCompletedRunEpochMs.set(completedAt)
        DisasterTriageNotificationManager.recordLastBackgroundCheckEpoch(appCtx, completedAt)
        return dispatchedNotifications
    }

    private fun CitizenDisasterReportEntity.toDomainModel(): CitizenDisasterReport {
        return CitizenDisasterReport(
            id = id,
            disasterType = disasterType,
            incidentTime = incidentTime,
            incidentLocation = incidentLocation,
            district = district,
            village = village,
            latitude = latitude,
            longitude = longitude,
            gpsAccuracyMeters = gpsAccuracyMeters,
            isGpsVerified = isGpsVerified,
            casualtiesDead = casualtiesDead,
            casualtiesInjured = casualtiesInjured,
            casualtiesMissing = casualtiesMissing,
            photoUri = photoUri,
            proofPhotoUri = proofPhotoUri,
            reporterName = reporterName,
            reporterPhone = reporterPhone,
            additionalNotes = additionalNotes,
            timestamp = timestamp,
            status = status,
            updatedAt = updatedAt,
            handledByOfficerName = handledByOfficerName,
            handledByOfficerNip = handledByOfficerNip,
            handledByOfficerRole = handledByOfficerRole,
            isSyncedToCloud = isSyncedToCloud
        )
    }
}

/**
 * Penjadwal resmi pemantauan latar belakang 24 jam SIPAGAR KITA (Lapis Ganda: WorkManager +
 * AlarmManager Doze-resilient `setAndAllowWhileIdle`).
 *
 * Menjamin perangkat tetap menerima notifikasi Triase Kuning, Oranye, dan Merah (potensi ancaman,
 * kejadian bencana, dan laporan petugas) meskipun aplikasi ditutup, dihapus dari Recent Apps,
 * layar terkunci/Doze Mode, atau perangkat baru saja dinyalakan ulang (reboot).
 */
object SipagarBackgroundAlertScheduler {
    private const val TAG = "SipagarBgScheduler"
    private const val WAKEUP_ALARM_REQUEST_CODE = 74015
    private const val WAKEUP_INTERVAL_MS = 15L * 60_000L // 15 menit

    fun ensureBackgroundMonitoringArmed(context: Context) {
        scheduleBackgroundMonitoring(
            context = context,
            triggerImmediateCheck = false,
            replaceExisting = false
        )
    }

    fun scheduleBackgroundMonitoring(
        context: Context,
        triggerImmediateCheck: Boolean = false,
        replaceExisting: Boolean = false
    ) {
        val appCtx = context.applicationContext
        ensurePeriodicWorkEnqueued(appCtx, replaceExisting = replaceExisting)
        scheduleDozeResilientWakeupAlarm(appCtx)
        if (triggerImmediateCheck) {
            enqueueImmediateBackgroundCheck(appCtx)
        }
    }

    fun ensurePeriodicWorkEnqueued(
        context: Context,
        replaceExisting: Boolean = false
    ) {
        val appCtx = context.applicationContext
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicRequest = PeriodicWorkRequestBuilder<SipagarBackgroundAlertWorker>(
                15L, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5L, TimeUnit.MINUTES)
                .addTag(SipagarBackgroundAlertWorker.WORK_NAME_PERIODIC)
                .build()

            val workManager = WorkManager.getInstance(appCtx)
            workManager.enqueueUniquePeriodicWork(
                SipagarBackgroundAlertWorker.WORK_NAME_PERIODIC,
                if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
            Log.i(TAG, "Pemantauan WorkManager 24 jam SIPAGAR KITA aktif (interval 15 menit, tanpa perlu login).")
        } catch (e: Exception) {
            Log.w(TAG, "WorkManager belum diinisialisasi di environment ini: ${e.message}")
        }
    }

    fun enqueueImmediateBackgroundCheck(context: Context) {
        val appCtx = context.applicationContext
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val immediateRequest = OneTimeWorkRequestBuilder<SipagarBackgroundAlertWorker>()
                .setConstraints(constraints)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .addTag(SipagarBackgroundAlertWorker.WORK_NAME_IMMEDIATE)
                .build()
            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                SipagarBackgroundAlertWorker.WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                immediateRequest
            )
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menjadwalkan pemeriksaan instan WorkManager: ${e.message}")
        }
    }

    /**
     * Menjadwalkan alarm inexact tahan Doze Mode (`setAndAllowWhileIdle`) setiap ~15 menit.
     * Tidak membutuhkan `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` (100% patuh Google Play Policy).
     */
    fun scheduleDozeResilientWakeupAlarm(
        context: Context,
        delayMillis: Long = WAKEUP_INTERVAL_MS
    ) {
        val appCtx = context.applicationContext
        try {
            val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(appCtx, SipagarAlertWakeupReceiver::class.java).apply {
                action = SipagarAlertWakeupReceiver.ACTION_PERIODIC_ALERT_CHECK
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appCtx,
                WAKEUP_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAtElapsed = SystemClock.elapsedRealtime() + delayMillis.coerceAtLeast(5L * 60_000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent
                )
            }
            Log.d(TAG, "Alarm latar belakang Doze-resilient SIPAGAR KITA dijadwalkan ${delayMillis / 60_000L} menit ke depan.")
        } catch (t: Throwable) {
            Log.w(TAG, "Gagal menjadwalkan alarm Doze-resilient: ${t.message}")
        }
    }
}
