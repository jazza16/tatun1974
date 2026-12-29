package com.example.data.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.auth.AuthManager
import com.example.data.local.OfficerAuthManager
import com.example.model.CitizenDisasterReport
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Layanan Firebase Cloud Messaging (FCM) resmi untuk SIPAGAR KITA BPBD Kabupaten Mukomuko.
 *
 * Mendukung penerimaan notifikasi langsung di HP pengguna TANPA HARUS LOGIN, baik pada
 * Mode Warga (topik `bpbd_public_alerts` & `bpbd_citizen_incidents`) maupun Mode Petugas/TRC
 * (topik `bpbd_officer_alerts`), dengan membedakan porsi kegunaan informasi masing-masing.
 */
class OfficerFcmMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        OfficerPushNotificationHelper.handleLegacyOnNewToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        OfficerPushNotificationHelper.handleLegacyRemoteMessage(applicationContext, message)
    }

    companion object {
        private const val TAG = "OfficerFcmService"
    }
}

/**
 * Helper terpusat untuk manajemen langganan topik FCM Publik & Petugas, deduplikasi ID laporan,
 * serta pengiriman Push Notification Laporan Warga Masuk tanpa harus login dengan porsi kegunaan
 * berbeda antara Mode Warga (Kewaspadaan & Evakuasi Publik) dan Mode Petugas (Respon Operasional TRC).
 */
object OfficerPushNotificationHelper {
    private const val TAG = "OfficerPushNotif"
    const val OFFICER_ALERT_TOPIC = "bpbd_officer_alerts"
    const val PUBLIC_ALERT_TOPIC = "bpbd_public_alerts"
    const val CITIZEN_INCIDENT_TOPIC = "bpbd_citizen_incidents"

    const val OFFICER_ALERT_CHANNEL_ID = "bpbd_pusdalops_officer_alerts"
    const val CITIZEN_ALERT_CHANNEL_ID = "bpbd_citizen_public_incident_alerts"

    private const val PREFS_NAME = "bpbd_officer_fcm_alerts"
    private const val KEY_FCM_TOKEN = "fcm_registration_token"
    private const val KEY_NOTIFIED_REPORT_IDS = "notified_report_ids"
    private const val KEY_BASELINE_INITIALIZED = "baseline_initialized"

    @Volatile
    var overrideOfficerSessionForTesting: Boolean? = null

    @Volatile
    private var cachedAppContext: Context? = null

    fun registerAppContext(context: Context) {
        cachedAppContext = context.applicationContext
    }

    fun getAppContext(): Context? = cachedAppContext

    /**
     * Penanganan pembaruan token legacy (penyimpanan lokal & sinkronisasi topik warga/petugas).
     * Dipanggil langsung oleh [com.example.data.fcm.SipagarFcmService.onNewToken].
     */
    fun handleLegacyOnNewToken(context: Context, token: String) {
        val appCtx = context.applicationContext ?: context
        registerAppContext(appCtx)
        Log.i(TAG, "FCM Token baru diterima untuk perangkat SIPAGAR KITA: ${token.take(12)}...")
        saveFcmToken(appCtx, token)
        syncOfficerTopicSubscription(appCtx)
    }

    /**
     * Penanganan pesan FCM legacy (IC Command, Background Alert Sync, Triase Pewarnaan,
     * dan Laporan Bencana Warga role-aware). Mengembalikan `true` jika pesan telah ditangani
     * oleh pipeline legacy sehingga tidak diduplikasi oleh [com.example.data.fcm.SipagarFcmService].
     */
    fun handleLegacyRemoteMessage(context: Context, message: RemoteMessage): Boolean {
        val appCtx = context.applicationContext ?: context
        registerAppContext(appCtx)
        Log.i(TAG, "Pesan FCM diterima dari: ${message.from}, data=${message.data}")

        val data = message.data
        val msgType = data["type"]?.trim().orEmpty()
        val icInstructionId = data["icInstructionId"]?.trim().orEmpty()
        val instructionText = data["instructionText"]?.trim().orEmpty()
        val isIcCommandPush = msgType.equals("IC_COMMAND", ignoreCase = true) ||
            msgType.equals("PRIMARY_IC_COMMAND", ignoreCase = true) ||
            (icInstructionId.isNotBlank() && instructionText.isNotBlank())

        if (isIcCommandPush) {
            val isOfficerDevice = isDeviceLoggedInAsOfficer(appCtx)
            if (isOfficerDevice) {
                val baseRecord = try {
                    com.example.data.repository.IncidentCommandRepository.getInstance(appCtx)
                        .incidentCommand.value
                } catch (_: Throwable) {
                    com.example.data.repository.IncidentCommandRecord()
                }
                val entryId = icInstructionId.ifBlank { "IC-INS-${System.currentTimeMillis()}" }
                val entry = com.example.data.repository.IcInstructionEntry(
                    id = entryId,
                    timestampWib = data["timestampWib"]?.takeIf { it.isNotBlank() } ?: "Baru saja WIB",
                    icName = data["icName"]?.takeIf { it.isNotBlank() } ?: baseRecord.icName,
                    icTitleAgency = data["icTitleAgency"]?.takeIf { it.isNotBlank() } ?: baseRecord.icTitleAgency,
                    instructionText = instructionText.ifBlank {
                        message.notification?.body ?: "Segera laksanakan instruksi Incident Commander (IC)."
                    },
                    priority = data["priority"]?.takeIf { it.isNotBlank() } ?: "KOMANDO UTAMA"
                )
                val pushRecord = baseRecord.copy(
                    incidentName = data["incidentName"]?.takeIf { it.isNotBlank() } ?: baseRecord.incidentName,
                    location = data["location"]?.takeIf { it.isNotBlank() } ?: baseRecord.location,
                    status = data["status"]?.takeIf { it.isNotBlank() } ?: baseRecord.status,
                    icName = entry.icName,
                    icTitleAgency = entry.icTitleAgency,
                    skNumber = data["skNumber"]?.takeIf { it.isNotBlank() } ?: baseRecord.skNumber
                )
                com.example.util.IcCommandNotificationHelper.postPrimaryIcCommandNotification(
                    context = appCtx,
                    commandRecord = pushRecord,
                    entry = entry,
                    forceAlert = true
                )
            }
            return true
        }

        // 2. Tangani sinyal sinkronisasi latar belakang via FCM (memicu cek langsung Kuning/Oranye/Merah)
        if (msgType.equals("BACKGROUND_ALERT_SYNC", ignoreCase = true) ||
            msgType.equals("SYNC_ALERTS", ignoreCase = true)
        ) {
            com.example.service.SipagarBackgroundAlertScheduler.scheduleBackgroundMonitoring(
                context = appCtx,
                triggerImmediateCheck = true
            )
            return true
        }

        // 3. Tangani Push Notification Triase Pewarnaan (KUNING / ORANYE / MERAH) dari topik publik
        //    (`bpbd_public_alerts`) atau payload `triageLevel` / `severity` langsung saat aplikasi ditutup
        val rawTriageLevel = data["triageLevel"]?.trim().orEmpty()
            .ifBlank { data["severity"]?.trim().orEmpty() }
        val isFromPublicAlertTopic = message.from?.contains(PUBLIC_ALERT_TOPIC, ignoreCase = true) == true
        val isTriageDisasterPush = msgType.equals("TRIAGE_ALERT", ignoreCase = true) ||
            msgType.equals("DISASTER_TRIAGE", ignoreCase = true) ||
            msgType.equals("EARLY_WARNING", ignoreCase = true) ||
            msgType.equals("PUBLIC_ALERT", ignoreCase = true) ||
            msgType.equals("EARTHQUAKE_ALERT", ignoreCase = true) ||
            msgType.equals("WEATHER_ALERT", ignoreCase = true) ||
            rawTriageLevel.isNotBlank() ||
            (isFromPublicAlertTopic && data["reportId"].isNullOrBlank())

        if (isTriageDisasterPush) {
            val resolvedLevel = if (rawTriageLevel.isNotBlank()) {
                com.example.util.DisasterTriageNotificationManager.severityToTriageLevel(rawTriageLevel)
            } else {
                com.example.util.DisasterTriageLevel.ORANYE_SIAGA
            }
            if (resolvedLevel != com.example.util.DisasterTriageLevel.HIJAU_AMAN) {
                val sourceKey = data["triageSource"]?.trim().orEmpty().ifBlank { data["source"]?.trim().orEmpty() }
                val resolvedSource = com.example.util.TriageFeatureSource.entries.firstOrNull {
                    it.key.equals(sourceKey, ignoreCase = true) || it.name.equals(sourceKey, ignoreCase = true)
                } ?: when {
                    msgType.equals("EARTHQUAKE_ALERT", ignoreCase = true) ->
                        com.example.util.TriageFeatureSource.GEMPA_TSUNAMI
                    else -> com.example.util.TriageFeatureSource.PERINGATAN_CUACA
                }

                val districtLabel = data["district"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: data["location"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Kabupaten Mukomuko"
                val headline = data["headline"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: data["title"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: message.notification?.title?.takeIf { it.isNotBlank() }
                    ?: "Peringatan Dini Bencana BPBD Mukomuko"
                val metricSummary = data["metricSummary"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: data["body"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: message.notification?.body?.takeIf { it.isNotBlank() }
                    ?: "Pembaruan status siaga ${resolvedLevel.statusLabel} di wilayah $districtLabel."
                val safetyAdvice = data["safetyAdvice"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Ikuti arahan resmi Pusdalops BPBD Kabupaten Mukomuko dan hubungi 117 bila darurat."
                val signatureKey = data["signatureKey"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: data["alertId"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: "fcm_${resolvedSource.key}_${resolvedLevel.code}_${headline.hashCode()}"

                val triageSignal = com.example.util.DisasterTriageSignal(
                    source = resolvedSource,
                    level = resolvedLevel,
                    districtOrLocation = districtLabel,
                    headline = headline,
                    metricSummary = metricSummary,
                    safetyAdvice = safetyAdvice,
                    signatureKey = signatureKey,
                    eventDateTimeLabel = data["eventDateTimeLabel"]?.trim()?.takeIf { it.isNotBlank() }
                        ?: com.example.util.DisasterTriageNotificationManager.formatCurrentEventDateTimeWindowLabel(),
                    timeoutAfterMillis = com.example.util.DisasterTriageNotificationManager.DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
                )
                com.example.util.DisasterTriageNotificationManager.evaluateAndNotify(
                    context = appCtx,
                    signal = triageSignal,
                    forceBypassCooldown = data["forceAlert"]?.equals("true", ignoreCase = true) == true
                )
            }
            return true
        }

        // 4. Tangani payload laporan bencana warga (memiliki reportId/id/disasterType/incidentLocation)
        val hasCitizenReportFields = !data["reportId"].isNullOrBlank() ||
            !data["disasterType"].isNullOrBlank() ||
            !data["incidentLocation"].isNullOrBlank() ||
            (message.from?.contains(OFFICER_ALERT_TOPIC, ignoreCase = true) == true) ||
            (message.from?.contains(CITIZEN_INCIDENT_TOPIC, ignoreCase = true) == true)

        if (!hasCitizenReportFields) {
            return false
        }

        val reportId = data["reportId"]
            ?: data["id"]
            ?: "LAP-MMK-FCM-${System.currentTimeMillis()}"
        val disasterType = data["disasterType"]
            ?: message.notification?.title
            ?: "Laporan Bencana Warga"
        val district = data["district"] ?: "Kota Mukomuko"
        val village = data["village"] ?: "-"
        val incidentLocation = data["incidentLocation"]
            ?: message.notification?.body
            ?: "Lokasi dilaporkan warga"
        val reporterName = data["reporterName"] ?: "Warga Mukomuko"
        val reporterPhone = data["reporterPhone"] ?: "-"
        val photoUrl = data["fotoUrl"] ?: data["fotoLampiran"] ?: data["photoUri"]
        val timestamp = data["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()

        val syntheticReport = CitizenDisasterReport(
            id = reportId,
            disasterType = disasterType,
            incidentTime = data["incidentTime"] ?: "Baru saja",
            incidentLocation = incidentLocation,
            district = district,
            village = village,
            latitude = data["latitude"]?.toDoubleOrNull() ?: -2.5833,
            longitude = data["longitude"]?.toDoubleOrNull() ?: 101.1167,
            gpsAccuracyMeters = data["gpsAccuracyMeters"]?.toFloatOrNull(),
            isGpsVerified = data["isGpsVerified"]?.toBooleanStrictOrNull() ?: true,
            casualtiesDead = data["casualtiesDead"]?.toIntOrNull() ?: 0,
            casualtiesInjured = data["casualtiesInjured"]?.toIntOrNull() ?: 0,
            casualtiesMissing = data["casualtiesMissing"]?.toIntOrNull() ?: 0,
            photoUri = photoUrl,
            reporterName = reporterName,
            reporterPhone = reporterPhone,
            additionalNotes = data["additionalNotes"] ?: "",
            timestamp = timestamp,
            status = data["status"] ?: "Diproses",
            updatedAt = timestamp,
            isSyncedToCloud = true
        )

        // Kirim notifikasi langsung tanpa harus login sesuai porsi kegunaan (Mode Warga vs Mode Petugas)
        dispatchRoleAwareNewReportNotification(
            context = appCtx,
            report = syntheticReport
        )
        return true
    }

    /**
     * Memeriksa apakah perangkat saat ini memiliki SESI LOGIN PETUGAS RESMI YANG AKTIF.
     *
     * Pemisahan ketat Mode Warga vs Mode Petugas:
     * Identitas NIP tersimpan di perangkat (untuk kemudahan login biometrik berikutnya)
     * TIDAK boleh membuat perangkat yang sedang berada di Mode Warga / sudah logout
     * diperlakukan sebagai HP Petugas atau menerima alarm/notifikasi laporan masuk.
     */
    fun isDeviceLoggedInAsOfficer(context: Context): Boolean {
        overrideOfficerSessionForTesting?.let { return it }
        val appCtx = context.applicationContext
        cachedAppContext = appCtx
        val isOfficerSessionActive = try {
            OfficerAuthManager(appCtx).isOfficerLoggedIn()
        } catch (_: Exception) {
            false
        }
        if (isOfficerSessionActive) return true

        val pusdalopsSessionActive = try {
            AuthManager.getInstance(appCtx).isSessionActive()
        } catch (_: Exception) {
            false
        }
        return pusdalopsSessionActive
    }

    /**
     * Menyimpan token FCM perangkat untuk keperluan diagnostik dan pengiriman terarah.
     */
    fun saveFcmToken(context: Context, token: String) {
        if (token.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, token.trim())
            .apply()
    }

    fun getSavedFcmToken(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
    }

    /**
     * Menyinkronkan langganan topik FCM berdasarkan pemisahan tegas alur Mode Warga vs Mode Petugas:
     * - Mode Warga: HANYA berlangganan topik peringatan dini bencana resmi publik (`bpbd_public_alerts`),
     *   dan berhenti berlangganan topik laporan masuk (`bpbd_officer_alerts` & `bpbd_citizen_incidents`)
     *   agar ponsel warga tidak terganggu notifikasi panjang laporan masuk / alarm petugas.
     * - Mode Petugas Resmi (Sesi Aktif): Berlangganan topik publik (`bpbd_public_alerts`) sekaligus
     *   topik operasional petugas (`bpbd_officer_alerts`).
     */
    fun syncOfficerTopicSubscription(context: Context, forceOfficerActive: Boolean? = null) {
        registerAppContext(context)
        val appCtx = context.applicationContext
        val shouldSubscribeOfficerTopic = forceOfficerActive ?: isDeviceLoggedInAsOfficer(appCtx)
        try {
            val messaging = FirebaseMessaging.getInstance()
            // Topik peringatan dini resmi publik selalu aktif untuk warga maupun petugas
            messaging.subscribeToTopic(PUBLIC_ALERT_TOPIC)
            // Nonaktifkan topik broadcast laporan masuk untuk warga agar HP warga tidak terus berbunyi
            messaging.unsubscribeFromTopic(CITIZEN_INCIDENT_TOPIC)

            if (shouldSubscribeOfficerTopic) {
                messaging.subscribeToTopic(OFFICER_ALERT_TOPIC)
                    .addOnSuccessListener {
                        Log.i(TAG, "Perangkat Petugas aktif pada topik FCM [$OFFICER_ALERT_TOPIC, $PUBLIC_ALERT_TOPIC].")
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Gagal subscribe topik FCM [$OFFICER_ALERT_TOPIC]: ${e.message}")
                    }
            } else {
                messaging.unsubscribeFromTopic(OFFICER_ALERT_TOPIC)
                    .addOnSuccessListener {
                        Log.i(TAG, "Perangkat Mode Warga aktif khusus topik peringatan dini publik [$PUBLIC_ALERT_TOPIC].")
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Gagal unsubscribe topik FCM [$OFFICER_ALERT_TOPIC]: ${e.message}")
                    }
            }
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseMessaging belum tersedia di environment ini: ${e.message}")
        }
    }

    /**
     * Menghentikan sirene/alarm petugas yang mungkin sedang berbunyi serta membersihkan seluruh
     * notifikasi laporan warga masuk & triase eskalasi laporan saat pengguna keluar sesi petugas
     * atau beralih ke Mode Warga.
     */
    fun cancelOfficerReportNotifications(context: Context) {
        val appCtx = context.applicationContext
        try {
            com.example.ui.components.OfficerAlarmPlayer.stopActiveRingtone()
        } catch (_: Throwable) {
        }
        try {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.cancel(
                com.example.util.DisasterTriageNotificationManager.notificationIdForSource(
                    com.example.util.TriageFeatureSource.LAPORAN_DARURAT_WARGA
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.activeNotifications.forEach { sbn ->
                    val chId = sbn.notification?.channelId
                    if (chId == OFFICER_ALERT_CHANNEL_ID || chId == CITIZEN_ALERT_CHANNEL_ID) {
                        nm.cancel(sbn.tag, sbn.id)
                    }
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Gagal membersihkan notifikasi laporan masuk saat beralih ke Mode Warga: ${e.message}")
        }
    }

    /**
     * Mencatat kumpulan ID laporan awal (baseline) yang sudah ada di server saat aplikasi pertama kali dipasang
     * agar hanya dokumen laporan BARU di `citizen_disaster_reports` yang membunyikan push notification.
     */
    fun registerInitialBaselineReports(context: Context, existingReportIds: Collection<String>) {
        registerAppContext(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentSet = prefs.getStringSet(KEY_NOTIFIED_REPORT_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        currentSet.addAll(existingReportIds.filter { it.isNotBlank() })
        prefs.edit()
            .putStringSet(KEY_NOTIFIED_REPORT_IDS, currentSet)
            .putBoolean(KEY_BASELINE_INITIALIZED, true)
            .apply()
    }

    fun isBaselineInitialized(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_BASELINE_INITIALIZED, false)
    }

    fun hasReportBeenNotified(context: Context, reportId: String): Boolean {
        if (reportId.isBlank()) return true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val notified = prefs.getStringSet(KEY_NOTIFIED_REPORT_IDS, emptySet()).orEmpty()
        return notified.contains(reportId)
    }

    fun markReportNotified(context: Context, reportId: String) {
        if (reportId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet(KEY_NOTIFIED_REPORT_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        updated.add(reportId)
        val trimmed = if (updated.size > 400) updated.toList().takeLast(400).toSet() else updated
        prefs.edit().putStringSet(KEY_NOTIFIED_REPORT_IDS, trimmed).apply()
    }

    fun clearNotificationHistoryForTesting(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    /**
     * Dispatcher notifikasi laporan warga masuk dengan pemisahan alur ketat:
     * - **Mode Warga (Tanpa Login / Tamu)**: Notifikasi panjang laporan warga masuk dan alarm
     *   DINONAKTIFKAN sepenuhnya agar ponsel masyarakat tidak terus-menerus berbunyi. Warga hanya
     *   menerima peringatan dini bencana resmi (BMKG, WRS Gempa/Tsunami, Maritim/Rob, Karhutla).
     * - **Mode Petugas Resmi (Sesi Aktif)**: Mengirim notifikasi operasional real-time
     *   `[PORSI PETUGAS/TRC]` beserta bunyi peringatan singkat berbatas waktu untuk respon cepat TRC.
     */
    fun dispatchRoleAwareNewReportNotification(
        context: Context,
        report: CitizenDisasterReport,
        bypassDuplicateCheckForTest: Boolean = false
    ): Boolean {
        val appCtx = context.applicationContext
        cachedAppContext = appCtx

        // Pemisahan alur ketat: Mode Warga TIDAK menerima notifikasi panjang & alarm laporan masuk.
        if (!isDeviceLoggedInAsOfficer(appCtx)) {
            if (!bypassDuplicateCheckForTest && !isInvalidOrSeedReport(report)) {
                markReportNotified(appCtx, report.id)
            }
            return false
        }

        // Bila dalam mode unit test spesifik officer session override, delegasikan ke notifyOfficerForNewReport
        if (overrideOfficerSessionForTesting != null) {
            return notifyOfficerForNewReport(appCtx, report)
        }

        val settings = com.example.util.DisasterTriageNotificationManager.getSettings(appCtx)
        if (!settings.isEnabled && !bypassDuplicateCheckForTest) {
            return false
        }

        return notifyOfficerStandbyForNewReport(
            context = appCtx,
            report = report,
            includeCitizenSection = false,
            bypassDuplicateCheck = bypassDuplicateCheckForTest
        )
    }

    /**
     * Mengirim Push Notification Laporan Warga Masuk dengan **PORSI MODE WARGA (PUBLIK)** tanpa login.
     * Melindungi data pribadi/nomor HP pelapor, namun memberikan peringatan kewaspadaan lokasi kejadian,
     * panduan keselamatan diri, dan akses cepat ke Peta/Pantauan Warga & Call Center 117.
     */
    fun notifyCitizenPublicForNewReport(
        context: Context,
        report: CitizenDisasterReport,
        bypassDuplicateCheck: Boolean = false
    ): Boolean {
        val appCtx = context.applicationContext
        cachedAppContext = appCtx
        if (isInvalidOrSeedReport(report)) return false
        if (!bypassDuplicateCheck && hasReportBeenNotified(appCtx, report.id)) {
            return false
        }

        ensureNotificationChannels(appCtx)
        if (!bypassDuplicateCheck) {
            markReportNotified(appCtx, report.id)
        }

        val openTabIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(com.example.util.DisasterTriageNotificationManager.EXTRA_NAVIGATE_TAB, 1)
            putExtra("extra_open_report_id", report.id)
        }
        val openPendingIntent = PendingIntent.getActivity(
            appCtx,
            report.id.hashCode() + 11,
            openTabIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dial117Intent = Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:117")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val dial117PendingIntent = PendingIntent.getActivity(
            appCtx,
            report.id.hashCode() + 19,
            dial117Intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val gpsBadge = if (report.isGpsVerified) "Terverifikasi GPS" else "Laporan Warga"
        val title = "📢 [PORSI WARGA] Laporan Kejadian ${report.disasterType} • Kec. ${report.district}"
        val shortBody = "Desa ${report.village.ifBlank { "-" }}, Kec. ${report.district} (${report.incidentLocation}) • Hindari titik rawan & tetap waspada."
        val detailedBody = buildString {
            appendLine("Jenis Kejadian: ${report.disasterType} ($gpsBadge)")
            appendLine("Wilayah Terdampak: Desa ${report.village.ifBlank { "-" }}, Kec. ${report.district}")
            appendLine("Titik Lokasi: ${report.incidentLocation}")
            if (report.additionalNotes.isNotBlank()) {
                appendLine("Situasi Lapangan: ${report.additionalNotes}")
            }
            appendLine()
            appendLine("Panduan Keselamatan Warga (Tanpa Perlu Login):")
            appendLine("• Hindari mendekati titik lokasi kejadian agar aman dari bahaya susulan & tidak menghambat jalur evakuasi TRC BPBD.")
            appendLine("• Siapkan Tas Siaga Bencana (TSB) bila berada di radius rawan sekitar Desa ${report.village.ifBlank { report.district }}.")
            append("• Hubungi Call Center Darurat 117 (Bebas Pulsa) jika membutuhkan bantuan evakuasi.")
        }

        val notifSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notification = NotificationCompat.Builder(appCtx, CITIZEN_ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bpbd)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailedBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFEA580C.toInt())
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setSound(notifSound)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_menu_mapmode, "Pantauan & Peta Warga", openPendingIntent)
            .addAction(android.R.drawable.ic_menu_call, "Panggil 117", dial117PendingIntent)
            .setVibrate(longArrayOf(0, 300, 150, 300))
            .build()

        val posted = postSystemNotificationSafely(appCtx, report.id.hashCode(), notification)
        if (posted) {
            Log.i(TAG, "Notifikasi Porsi Mode Warga laporan baru [${report.id}] terkirim tanpa login.")
        }
        return posted
    }

    /**
     * Mengirim Push Notification Laporan Warga Masuk dengan **PORSI MODE PETUGAS / TRC SIAGA**
     * tanpa mengharuskan petugas sedang membuka sesi login di aplikasi.
     */
    fun notifyOfficerStandbyForNewReport(
        context: Context,
        report: CitizenDisasterReport,
        includeCitizenSection: Boolean = false,
        bypassDuplicateCheck: Boolean = false
    ): Boolean {
        val appCtx = context.applicationContext
        cachedAppContext = appCtx
        if (isInvalidOrSeedReport(report)) return false
        if (!bypassDuplicateCheck && hasReportBeenNotified(appCtx, report.id)) {
            return false
        }

        ensureNotificationChannels(appCtx)
        if (!bypassDuplicateCheck) {
            markReportNotified(appCtx, report.id)
        }

        val intent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(com.example.util.DisasterTriageNotificationManager.EXTRA_NAVIGATE_TAB, 1)
            putExtra("extra_open_report_id", report.id)
            putExtra("extra_open_officer_reports", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            report.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dial117Intent = Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:117")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val dial117PendingIntent = PendingIntent.getActivity(
            appCtx,
            report.id.hashCode() + 29,
            dial117Intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hasPhotoLabel = if (!report.photoUri.isNullOrBlank()) "📸 Foto GPS Terlampir" else "Tanpa Foto"
        val coordsText = String.format(java.util.Locale.US, "%.4f, %.4f", report.latitude, report.longitude)
        val casualtySummary = "MD: ${report.casualtiesDead} • Luka: ${report.casualtiesInjured} • Hilang: ${report.casualtiesMissing}"
        val prefix = if (includeCitizenSection) "🚨 [WARGA & TRC]" else "🚨 [PORSI PETUGAS/TRC]"
        val title = "$prefix LAPORAN DARURAT: ${report.disasterType.uppercase()}"
        val shortBody = "[${report.id}] Desa ${report.village.ifBlank { "-" }}, Kec. ${report.district} • $casualtySummary • $hasPhotoLabel"
        val detailedBody = buildString {
            appendLine("ID Tiket: ${report.id} • Status: ${report.status}")
            appendLine("Wilayah: Desa ${report.village.ifBlank { "-" }}, Kec. ${report.district}")
            appendLine("Titik Lokasi: ${report.incidentLocation} (GPS: $coordsText)")
            appendLine("Triase Dampak Korban: $casualtySummary")
            appendLine("Pelapor: ${report.reporterName} (${report.reporterPhone.ifBlank { "Tanpa No. HP" }})")
            appendLine("Bukti Lampiran: $hasPhotoLabel")
            appendLine()
            appendLine("Instruksi Operasional Petugas / TRC:")
            append("• Lakukan verifikasi lapangan & validasi bukti foto GPS, siagakan personel TRC menuju titik koordinat, dan perbarui status penanganan Pusdalops.")
            if (includeCitizenSection) {
                appendLine()
                appendLine()
                appendLine("Imbauan Keselamatan Warga Sekitar:")
                append("• Jauhi radius bahaya di Desa ${report.village.ifBlank { report.district }}, amankan keluarga, dan beri akses prioritas bagi kendaraan operasional BPBD.")
            }
        }

        val officerSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val notification = NotificationCompat.Builder(appCtx, OFFICER_ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bpbd)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailedBody))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFDC2626.toInt())
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setSound(officerSound)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_view, "Verifikasi & Tindak Lanjut", pendingIntent)
            .addAction(android.R.drawable.ic_menu_call, "Hubungi Posko 117", dial117PendingIntent)
            .setVibrate(longArrayOf(0, 500, 200, 500, 200, 650))
            .build()

        val posted = postSystemNotificationSafely(appCtx, report.id.hashCode(), notification)
        if (isDeviceLoggedInAsOfficer(appCtx)) {
            try {
                com.example.ui.components.OfficerAlarmPlayer.triggerSirenAndVibration(
                    context = appCtx,
                    report = report,
                    dispatchSystemNotification = false
                )
            } catch (_: Throwable) {
            }
        }
        if (posted) {
            Log.i(TAG, "Notifikasi Porsi Mode Petugas/TRC laporan warga baru [${report.id}] terkirim real-time.")
        }
        return posted
    }

    /**
     * Mengirim Push Notification Darurat secara real-time khusus untuk perangkat yang sedang
     * dalam sesi/identitas Petugas Pusdalops. Dipertahankan kompatibilitasnya untuk pengujian
     * isolasi sesi petugas (`CitizenReportPhotoUploadAndDisplayTest`).
     */
    fun notifyOfficerForNewReport(
        context: Context,
        report: CitizenDisasterReport
    ): Boolean {
        val appCtx = context.applicationContext
        cachedAppContext = appCtx
        if (!isDeviceLoggedInAsOfficer(appCtx)) {
            return false
        }
        return notifyOfficerStandbyForNewReport(
            context = appCtx,
            report = report,
            includeCitizenSection = false,
            bypassDuplicateCheck = false
        )
    }

    private fun isInvalidOrSeedReport(report: CitizenDisasterReport): Boolean {
        if (report.id.isBlank() || report.id.startsWith("LAP-MMK-20261025-00")) {
            return true
        }
        if (com.example.data.local.FirestoreHelper.isLegacyPreV110SimulationReport(report.id, report.status)) {
            return true
        }
        return false
    }

    private fun postSystemNotificationSafely(
        appCtx: Context,
        notificationId: Int,
        notification: android.app.Notification
    ): Boolean {
        return try {
            val hasPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    appCtx,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            if (hasPerm) {
                NotificationManagerCompat.from(appCtx).notify(notificationId, notification)
                true
            } else {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (nm != null) {
                    nm.notify(notificationId, notification)
                    true
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menampilkan push notification sistem: ${e.message}")
            false
        }
    }

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttr = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (nm.getNotificationChannel(OFFICER_ALERT_CHANNEL_ID) == null) {
                val officerChannel = NotificationChannel(
                    OFFICER_ALERT_CHANNEL_ID,
                    "Porsi Petugas/TRC • Laporan Darurat & Respon Lapangan",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi real-time Porsi Mode Petugas/TRC saat laporan bencana warga baru masuk (tanpa harus membuka sesi login)"
                    enableLights(true)
                    lightColor = android.graphics.Color.RED
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 650)
                    setSound(defaultSound, audioAttr)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(officerChannel)
            }
            if (nm.getNotificationChannel(CITIZEN_ALERT_CHANNEL_ID) == null) {
                val citizenChannel = NotificationChannel(
                    CITIZEN_ALERT_CHANNEL_ID,
                    "Porsi Warga • Info Kejadian & Kewaspadaan Publik",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi real-time Porsi Mode Warga saat terdapat laporan kejadian bencana di sekitar wilayah Mukomuko tanpa harus login"
                    enableLights(true)
                    lightColor = 0xFFEA580C.toInt()
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 300, 150, 300)
                    setSound(defaultSound, audioAttr)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(citizenChannel)
            }
        }
    }
}
