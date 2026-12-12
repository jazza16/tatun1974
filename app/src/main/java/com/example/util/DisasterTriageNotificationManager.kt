package com.example.util

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.local.KarhutlaHotspotEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.PoskoLogisticCommodity
import com.example.model.AirQuality
import com.example.model.BmkgEarthquake
import com.example.model.CitizenDisasterReport
import com.example.model.DetailedEarlyWarning
import com.example.model.EarthquakeUrgency
import com.example.model.MarineWeather
import com.example.model.TidalData
import com.example.model.WeatherFullReport
import java.util.Locale

/**
 * Standar Triase Pewarnaan Siaga Bencana BPBD Kabupaten Mukomuko (SIPAGAR KITA):
 * - HIJAU (Aman / Normal): Hening, tidak mengirim notifikasi.
 * - KUNING (Waspada): Pemberitahuan kesiapsiagaan tingkat menengah.
 * - ORANYE (Siaga): Peringatan prioritas tinggi dengan getaran & tombol darurat 117.
 * - MERAH (Awas / Bahaya / Kritis): Alarm darurat prioritas maksimal + aksi panggil 117.
 */
enum class DisasterTriageLevel(
    val code: String,
    val statusLabel: String,
    val badgeLabel: String,
    val colorInt: Int,
    val colorHex: Long,
    val emoji: String,
    val priorityScore: Int,
    val cooldownMillis: Long
) {
    HIJAU_AMAN(
        code = "HIJAU",
        statusLabel = "Aman / Normal",
        badgeLabel = "TRIASE HIJAU • AMAN",
        colorInt = 0xFF16A34A.toInt(),
        colorHex = 0xFF16A34A,
        emoji = "🟢",
        priorityScore = 0,
        cooldownMillis = Long.MAX_VALUE
    ),
    KUNING_WASPADA(
        code = "KUNING",
        statusLabel = "Waspada",
        badgeLabel = "TRIASE KUNING • WASPADA",
        colorInt = 0xFFD97706.toInt(),
        colorHex = 0xFFD97706,
        emoji = "🟡",
        priorityScore = 1,
        cooldownMillis = 2L * 60L * 60_000L // 2 jam (Kondisional Anti-Spam)
    ),
    ORANYE_SIAGA(
        code = "ORANYE",
        statusLabel = "Siaga",
        badgeLabel = "TRIASE ORANYE • SIAGA",
        colorInt = 0xFFEA580C.toInt(),
        colorHex = 0xFFEA580C,
        emoji = "🟠",
        priorityScore = 2,
        cooldownMillis = 2L * 60L * 60_000L // 2 jam (Kondisional Anti-Spam)
    ),
    MERAH_AWAS(
        code = "MERAH",
        statusLabel = "Awas / Bahaya",
        badgeLabel = "TRIASE MERAH • AWAS",
        colorInt = 0xFFDC2626.toInt(),
        colorHex = 0xFFDC2626,
        emoji = "🔴",
        priorityScore = 3,
        cooldownMillis = 15L * 60_000L // 15 menit (Prioritas Darurat)
    );

    companion object {
        fun fromCode(code: String?): DisasterTriageLevel {
            return entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
                ?: KUNING_WASPADA
        }
    }
}

/**
 * Modul/Fitur sumber evaluasi tingkat Siaga Bencana di dalam aplikasi SIPAGAR KITA.
 * `targetTabIndex` diselaraskan dengan daftar tab di `WeatherTabs.kt`.
 */
enum class TriageFeatureSource(
    val key: String,
    val displayName: String,
    val targetTabIndex: Int,
    val requiresOfficerSession: Boolean = false,
    val isPrimaryNowcastingOrHydroFocus: Boolean = false
) {
    PERINGATAN_CUACA(
        key = "peringatan_cuaca",
        displayName = "Nowcasting BMKG & Peringatan Dini",
        targetTabIndex = 5,
        isPrimaryNowcastingOrHydroFocus = true
    ),
    CUACA_EKSTREM(
        key = "cuaca_ekstrem",
        displayName = "Anomali Cuaca & Hidrometeorologi",
        targetTabIndex = 5,
        isPrimaryNowcastingOrHydroFocus = true
    ),
    GEMPA_TSUNAMI(
        key = "gempa_tsunami",
        displayName = "Gempa Bumi & Tsunami WRS",
        targetTabIndex = 5,
        isPrimaryNowcastingOrHydroFocus = true
    ),
    MARITIM_GELOMBANG("maritim_gelombang", "Maritim & Gelombang Laut", targetTabIndex = 10),
    PASANG_ROB("pasang_rob", "Pasang Surut & Banjir Rob", targetTabIndex = 10),
    KARHUTLA_HOTSPOT("karhutla_hotspot", "Monitoring Karhutla (FIRMS/BMKG)", targetTabIndex = 6),
    KUALITAS_UDARA("kualitas_udara", "Kualitas Udara & Kabut Asap", targetTabIndex = 11),
    LAPORAN_DARURAT_WARGA(
        key = "laporan_darurat_warga",
        displayName = "Eskalasi Laporan Bencana (Petugas)",
        targetTabIndex = 1,
        requiresOfficerSession = true
    ),
    POSKO_LOGISTIK_KRITIS(
        key = "posko_logistik_kritis",
        displayName = "Logistik & FEFO Posko (Petugas)",
        targetTabIndex = 1,
        requiresOfficerSession = true
    )
}

/**
 * Hasil evaluasi triase pewarnaan dari satu modul/fitur aplikasi.
 */
data class DisasterTriageSignal(
    val source: TriageFeatureSource,
    val level: DisasterTriageLevel,
    val districtOrLocation: String,
    val headline: String,
    val metricSummary: String,
    val safetyAdvice: String,
    val signatureKey: String,
    val targetTabOverride: Int? = null,
    val eventDateTimeLabel: String? = null,
    val eventUniqueKey: String? = null,
    val timeoutAfterMillis: Long? = null,
    val footerDisclaimer: String? = null
) {
    val resolvedTargetTab: Int
        get() = targetTabOverride ?: source.targetTabIndex
}

/**
 * Porsi kegunaan notifikasi SIPAGAR KITA yang dapat berjalan otomatis di latar belakang
 * TANPA HARUS LOGIN, baik untuk masyarakat umum (Mode Warga) maupun personel BPBD/TRC (Mode Petugas).
 */
enum class NotificationRolePortion(
    val code: String,
    val shortLabel: String,
    val badgeHeader: String,
    val description: String
) {
    AUTO_DETECT(
        code = "AUTO",
        shortLabel = "Otomatis (Deteksi Warga / Petugas)",
        badgeHeader = "DETEKSI OTOMATIS PORSI PENGGUNA",
        description = "Mode Warga: hanya menerima peringatan dini bencana resmi tanpa notifikasi laporan masuk. Mode Petugas (sesi login aktif): menerima peringatan dini + notifikasi operasional laporan masuk."
    ),
    CITIZEN_PUBLIC(
        code = "WARGA",
        shortLabel = "Porsi Mode Warga (Peringatan Dini Publik)",
        badgeHeader = "PORSI WARGA • PERINGATAN DINI RESMI & EVAKUASI",
        description = "Khusus peringatan dini bencana resmi (BMKG, Gempa/Tsunami WRS, Maritim/Rob, Karhutla) & panduan evakuasi mandiri. Notifikasi panjang laporan masuk & sirene petugas dinonaktifkan."
    ),
    OFFICER_OPERATIONAL(
        code = "PETUGAS",
        shortLabel = "Porsi Mode Petugas / TRC (Operasional & Respon)",
        badgeHeader = "PORSI PETUGAS BPBD • KOMANDO & RESPON LAPANGAN",
        description = "Khusus sesi Petugas Resmi aktif: komando TRC/Pusdalops, notifikasi laporan warga masuk, koordinat GPS, triase korban, & kesiapan alat/EWS."
    ),
    DUAL_COMBINED(
        code = "GABUNGAN",
        shortLabel = "Porsi Gabungan (Warga + Operasional Petugas)",
        badgeHeader = "PORSI LENGKAP • PANDUAN WARGA & OPERASIONAL TRC",
        description = "Menampilkan panduan keselamatan masyarakat sekaligus instruksi teknis respon lapangan (notifikasi laporan masuk hanya aktif saat sesi Petugas Resmi login)."
    );

    companion object {
        fun fromCode(code: String?): NotificationRolePortion {
            return entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
                ?: AUTO_DETECT
        }
    }
}

/**
 * Pengaturan preferensi notifikasi berbasis Triase Pewarnaan Siaga Bencana.
 */
data class TriageNotificationSettings(
    val isEnabled: Boolean = true,
    val minimumLevel: DisasterTriageLevel = DisasterTriageLevel.KUNING_WASPADA,
    val onlySelectedDistrict: Boolean = true,
    val enableWeatherAndAlerts: Boolean = true,
    val enableEarthquakeTsunami: Boolean = true,
    val enableMarineAndRob: Boolean = true,
    val enableKarhutlaAndAirQuality: Boolean = true,
    val enableDisasterReportEscalation: Boolean = true,
    val enableOfficerPoskoAlerts: Boolean = true,
    val rolePortion: NotificationRolePortion = NotificationRolePortion.AUTO_DETECT,
    val focusNowcastingAndHydroAnomalyForKuningOranye: Boolean = true
) {
    fun isSourceEnabled(source: TriageFeatureSource): Boolean {
        if (!isEnabled) return false
        return when (source) {
            TriageFeatureSource.PERINGATAN_CUACA,
            TriageFeatureSource.CUACA_EKSTREM -> enableWeatherAndAlerts
            TriageFeatureSource.GEMPA_TSUNAMI -> enableEarthquakeTsunami
            TriageFeatureSource.MARITIM_GELOMBANG,
            TriageFeatureSource.PASANG_ROB -> enableMarineAndRob
            TriageFeatureSource.KARHUTLA_HOTSPOT,
            TriageFeatureSource.KUALITAS_UDARA -> enableKarhutlaAndAirQuality
            TriageFeatureSource.LAPORAN_DARURAT_WARGA -> enableDisasterReportEscalation
            TriageFeatureSource.POSKO_LOGISTIK_KRITIS -> enableOfficerPoskoAlerts
        }
    }
}

enum class TriageDispatchResult {
    POSTED,
    SKIPPED_SAFE_GREEN,
    SKIPPED_DISABLED,
    SKIPPED_BELOW_THRESHOLD,
    SKIPPED_OFFICER_SESSION_REQUIRED,
    SKIPPED_CONDITIONAL_NON_PRIMARY,
    SKIPPED_COOLDOWN_DUPLICATE,
    SKIPPED_NO_PERMISSION
}

/**
 * Mesin Terpadu Evaluasi & Notifikasi Siaga Bencana Berbasis Triase Pewarnaan SIPAGAR KITA.
 *
 * Fitur utama:
 * 1. Menyatukan seluruh modul pemantauan (Cuaca, Peringatan Dini, Gempa/Tsunami, Maritim,
 *    Pasang Rob, Karhutla FIRMS/BMKG, Kualitas Udara, Lonjakan Laporan, dan Logistik Posko Petugas).
 * 2. Menggunakan 3 NotificationChannel khusus sesuai warna triase (Merah, Oranye, Kuning) dan
 *    hening otomatis pada kondisi Hijau/Aman.
 * 3. Deduplikasi & Cooldown pintar berbasis SharedPreferences agar tidak spam, tetapi langsung
 *    menembus cooldown saat terjadi eskalasi tingkat bahaya (mis. Kuning -> Oranye -> Merah).
 * 4. Berjalan langsung di latar belakang (WorkManager + FCM) TANPA HARUS LOGIN baik untuk
 *    Mode Warga maupun Mode Petugas dengan membedakan porsi kegunaan masing-masing, sementara
 *    sinyal internal gudang (`POSKO_LOGISTIK_KRITIS`) tetap terisolasi khusus sesi petugas.
 */
object DisasterTriageNotificationManager {

    const val CHANNEL_TRIAGE_MERAH = "sipagar_triage_merah_awas_v2"
    const val CHANNEL_TRIAGE_ORANYE = "sipagar_triage_oranye_siaga_v2"
    const val CHANNEL_TRIAGE_KUNING = "sipagar_triage_kuning_waspada_v2"

    private const val LEGACY_CHANNEL_TRIAGE_MERAH = "sipagar_triage_merah_awas"
    private const val LEGACY_CHANNEL_TRIAGE_ORANYE = "sipagar_triage_oranye_siaga"
    private const val LEGACY_CHANNEL_TRIAGE_KUNING = "sipagar_triage_kuning_waspada"

    const val EXTRA_NAVIGATE_TAB = "EXTRA_NAVIGATE_TAB"
    const val EXTRA_TRIAGE_LEVEL = "EXTRA_TRIAGE_LEVEL"
    const val EXTRA_TRIAGE_SOURCE = "EXTRA_TRIAGE_SOURCE"
    const val EXTRA_OPEN_RUANG_KERJA = "EXTRA_OPEN_RUANG_KERJA"
    const val EXTRA_OPEN_TRC_COMMAND = "EXTRA_OPEN_TRC_COMMAND"
    const val EXTRA_OPEN_TRC_SUB_TAB = "EXTRA_OPEN_TRC_SUB_TAB"
    const val EXTRA_OPEN_POSKO_LOGISTICS = "EXTRA_OPEN_POSKO_LOGISTICS"
    const val EXTRA_OPEN_IC_INSTRUCTION_ID = "EXTRA_OPEN_IC_INSTRUCTION_ID"

    private const val PREFS_NAME = "sipagar_disaster_triage_notif_prefs"
    private const val KEY_ENABLED = "triage_enabled"
    private const val KEY_MIN_LEVEL = "triage_min_level"
    private const val KEY_ONLY_SELECTED_DISTRICT = "triage_only_selected_district"
    private const val KEY_ENABLE_WEATHER = "triage_enable_weather"
    private const val KEY_ENABLE_EARTHQUAKE = "triage_enable_earthquake"
    private const val KEY_ENABLE_MARINE = "triage_enable_marine"
    private const val KEY_ENABLE_KARHUTLA = "triage_enable_karhutla"
    private const val KEY_ENABLE_SURGE = "triage_enable_surge"
    private const val KEY_ENABLE_POSKO = "triage_enable_posko"
    private const val KEY_ROLE_PORTION = "triage_role_portion"
    private const val KEY_FOCUS_NOWCASTING_HYDRO_ONLY = "triage_focus_nowcasting_hydro_only"
    private const val KEY_SELECTED_DISTRICT_ID = "triage_selected_district_id"
    private const val KEY_LAST_BG_CHECK_EPOCH_MS = "triage_last_bg_check_epoch_ms"
    private const val KEY_LAST_CONDITIONAL_YO_TIME = "last_conditional_yo_time_ms"
    private const val KEY_LAST_CONDITIONAL_YO_SCORE = "last_conditional_yo_score"
    private const val KEY_PREFIX_EQ_LEDGER = "eq_ledger_"
    private const val EQ_LEDGER_RETENTION_MS = 7L * 24L * 60L * 60_000L
    const val CONDITIONAL_YELLOW_ORANGE_INTERVAL_MS = 2L * 60L * 60_000L // 2 jam jarak tayang Kuning/Oranye

    private const val NOTIFICATION_ID_BASE = 74000

    fun initNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        // Bersihkan kanal v1 lama agar konfigurasi suara, IMPORTANCE_HIGH, dan tampilan layar kunci v2 aktif bersih
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_TRIAGE_MERAH) }
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_TRIAGE_ORANYE) }
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_TRIAGE_KUNING) }

        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: defaultSound
        val emergencyAudioAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val redChannel = NotificationChannel(
            CHANNEL_TRIAGE_MERAH,
            "Triase Merah • Siaga Awas / Darurat Bencana",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alarm darurat prioritas maksimal saat fitur aplikasi mencatat status AWAS / MERAH (Tsunami, Gempa Kuat, Cuaca Ekstrem, Karhutla Kritis)."
            enableLights(true)
            lightColor = DisasterTriageLevel.MERAH_AWAS.colorInt
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 150, 500, 150, 700)
            setSound(alarmSound, emergencyAudioAttr)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val orangeChannel = NotificationChannel(
            CHANNEL_TRIAGE_ORANYE,
            "Triase Oranye • Siaga Bencana (Kondisional 2 Jam)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Peringatan Siaga kondisional (jeda minimal 2 jam anti-spam) berfokus pada Nowcasting BMKG serta Monitor Anomali Cuaca & Hidrometeorologi."
            enableLights(true)
            lightColor = DisasterTriageLevel.ORANYE_SIAGA.colorInt
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 150, 350, 150, 450)
            setSound(defaultSound, emergencyAudioAttr)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val yellowChannel = NotificationChannel(
            CHANNEL_TRIAGE_KUNING,
            "Triase Kuning • Waspada Bencana (Kondisional 2 Jam)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pemberitahuan Waspada kondisional (jeda minimal 2 jam anti-spam) berfokus pada Nowcasting BMKG serta Monitor Anomali Cuaca & Hidrometeorologi."
            enableLights(true)
            lightColor = DisasterTriageLevel.KUNING_WASPADA.colorInt
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 220, 140, 220)
            setSound(defaultSound, emergencyAudioAttr)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        manager.createNotificationChannel(redChannel)
        manager.createNotificationChannel(orangeChannel)
        manager.createNotificationChannel(yellowChannel)
    }

    fun recordLastBackgroundCheckEpoch(context: Context, epochMs: Long = System.currentTimeMillis()) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BG_CHECK_EPOCH_MS, epochMs)
            .apply()
    }

    fun getLastBackgroundCheckEpoch(context: Context): Long {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_BG_CHECK_EPOCH_MS, 0L)
    }

    fun getSettings(context: Context): TriageNotificationSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val minLevelCode = prefs.getString(KEY_MIN_LEVEL, DisasterTriageLevel.KUNING_WASPADA.code)
        val parsedLevel = DisasterTriageLevel.fromCode(minLevelCode).let {
            if (it == DisasterTriageLevel.HIJAU_AMAN) DisasterTriageLevel.KUNING_WASPADA else it
        }
        val rolePortionCode = prefs.getString(KEY_ROLE_PORTION, NotificationRolePortion.AUTO_DETECT.code)
        return TriageNotificationSettings(
            isEnabled = prefs.getBoolean(KEY_ENABLED, true),
            minimumLevel = parsedLevel,
            onlySelectedDistrict = prefs.getBoolean(KEY_ONLY_SELECTED_DISTRICT, true),
            enableWeatherAndAlerts = prefs.getBoolean(KEY_ENABLE_WEATHER, true),
            enableEarthquakeTsunami = prefs.getBoolean(KEY_ENABLE_EARTHQUAKE, true),
            enableMarineAndRob = prefs.getBoolean(KEY_ENABLE_MARINE, true),
            enableKarhutlaAndAirQuality = prefs.getBoolean(KEY_ENABLE_KARHUTLA, true),
            enableDisasterReportEscalation = prefs.getBoolean(KEY_ENABLE_SURGE, true),
            enableOfficerPoskoAlerts = prefs.getBoolean(KEY_ENABLE_POSKO, true),
            rolePortion = NotificationRolePortion.fromCode(rolePortionCode),
            focusNowcastingAndHydroAnomalyForKuningOranye = prefs.getBoolean(KEY_FOCUS_NOWCASTING_HYDRO_ONLY, true)
        )
    }

    fun saveSettings(context: Context, settings: TriageNotificationSettings) {
        val normalizedMin = if (settings.minimumLevel == DisasterTriageLevel.HIJAU_AMAN) {
            DisasterTriageLevel.KUNING_WASPADA
        } else {
            settings.minimumLevel
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.isEnabled)
            .putString(KEY_MIN_LEVEL, normalizedMin.code)
            .putBoolean(KEY_ONLY_SELECTED_DISTRICT, settings.onlySelectedDistrict)
            .putBoolean(KEY_ENABLE_WEATHER, settings.enableWeatherAndAlerts)
            .putBoolean(KEY_ENABLE_EARTHQUAKE, settings.enableEarthquakeTsunami)
            .putBoolean(KEY_ENABLE_MARINE, settings.enableMarineAndRob)
            .putBoolean(KEY_ENABLE_KARHUTLA, settings.enableKarhutlaAndAirQuality)
            .putBoolean(KEY_ENABLE_SURGE, settings.enableDisasterReportEscalation)
            .putBoolean(KEY_ENABLE_POSKO, settings.enableOfficerPoskoAlerts)
            .putString(KEY_ROLE_PORTION, settings.rolePortion.code)
            .putBoolean(KEY_FOCUS_NOWCASTING_HYDRO_ONLY, settings.focusNowcastingAndHydroAnomalyForKuningOranye)
            .apply()
        try {
            com.example.data.sync.OfficerPushNotificationHelper.syncOfficerTopicSubscription(context.applicationContext)
        } catch (_: Throwable) {
        }
    }

    fun saveSelectedDistrictForBackground(context: Context, districtId: String) {
        if (districtId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_DISTRICT_ID, districtId.trim())
            .apply()
    }

    fun getSelectedDistrictIdForBackground(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SELECTED_DISTRICT_ID, com.example.model.MukomukoDistricts.defaultDistrict.id)
            ?: com.example.model.MukomukoDistricts.defaultDistrict.id
    }

    /**
     * Menentukan porsi notifikasi efektif (Mode Warga vs Mode Petugas vs Gabungan) tanpa mewajibkan login.
     */
    fun resolveEffectiveRolePortion(
        context: Context,
        settings: TriageNotificationSettings = getSettings(context)
    ): NotificationRolePortion {
        return when (settings.rolePortion) {
            NotificationRolePortion.CITIZEN_PUBLIC -> NotificationRolePortion.CITIZEN_PUBLIC
            NotificationRolePortion.OFFICER_OPERATIONAL -> NotificationRolePortion.OFFICER_OPERATIONAL
            NotificationRolePortion.DUAL_COMBINED -> NotificationRolePortion.DUAL_COMBINED
            NotificationRolePortion.AUTO_DETECT -> {
                val isOfficerDevice = try {
                    com.example.data.sync.OfficerPushNotificationHelper.isDeviceLoggedInAsOfficer(context)
                } catch (_: Throwable) {
                    false
                }
                if (isOfficerDevice) {
                    NotificationRolePortion.OFFICER_OPERATIONAL
                } else {
                    NotificationRolePortion.CITIZEN_PUBLIC
                }
            }
        }
    }

    fun clearCooldownHistory(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        TriageFeatureSource.entries.forEach { src ->
            editor.remove("last_time_${src.key}")
            editor.remove("last_score_${src.key}")
            editor.remove("last_sig_${src.key}")
        }
        editor.remove(KEY_LAST_CONDITIONAL_YO_TIME)
        editor.remove(KEY_LAST_CONDITIONAL_YO_SCORE)
        prefs.all.keys.forEach { key ->
            if (key.startsWith(KEY_PREFIX_EQ_LEDGER)) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun channelIdForLevel(level: DisasterTriageLevel): String = when (level) {
        DisasterTriageLevel.MERAH_AWAS -> CHANNEL_TRIAGE_MERAH
        DisasterTriageLevel.ORANYE_SIAGA -> CHANNEL_TRIAGE_ORANYE
        DisasterTriageLevel.KUNING_WASPADA -> CHANNEL_TRIAGE_KUNING
        DisasterTriageLevel.HIJAU_AMAN -> CHANNEL_TRIAGE_KUNING
    }

    fun notificationIdForSource(source: TriageFeatureSource): Int =
        NOTIFICATION_ID_BASE + source.ordinal

    const val DEFAULT_ALERT_DISPLAY_TIMEOUT_MS = 2L * 60L * 60_000L

    fun formatCurrentEventDateTimeWindowLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val dateStr = com.example.ui.components.EmergencyWarningPopupPolicy.formatWibDateOnly(nowMillis)
        val startHm = com.example.ui.components.EmergencyWarningPopupPolicy.formatWibHourMinute(nowMillis)
        val endHm = com.example.ui.components.EmergencyWarningPopupPolicy.formatWibHourMinute(
            nowMillis + DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
        return "$dateStr • $startHm WIB (Durasi Berlaku 1–2 Jam s/d $endHm WIB)"
    }

    // =========================================================================
    // EVALUATOR TRIASE PEWARNAAN PER FITUR / MODUL APLIKASI
    // =========================================================================

    fun evaluateEarlyWarnings(
        warnings: List<DetailedEarlyWarning>,
        districtName: String,
        onlySelectedDistrict: Boolean = true
    ): DisasterTriageSignal {
        val relevantWarnings = if (!onlySelectedDistrict) {
            warnings
        } else {
            warnings.filter { warning ->
                warning.affectedDistricts.isEmpty() || warning.affectedDistricts.any { target ->
                    target.contains(districtName, ignoreCase = true) ||
                        target.contains("seluruh", ignoreCase = true) ||
                        target.contains("semua", ignoreCase = true) ||
                        target.contains("kabupaten mukomuko", ignoreCase = true) ||
                        target.contains("kab. mukomuko", ignoreCase = true)
                }
            }
        }
        val prioritized = relevantWarnings.maxWithOrNull(
            compareBy<DetailedEarlyWarning>(
                { severityToTriageLevel(it.severity).priorityScore },
                { warningFocusWeight(it) }
            )
        )
        if (prioritized == null) {
            val emptySummary = if (onlySelectedDistrict && warnings.isNotEmpty()) {
                "Tidak ada peringatan dini cuaca aktif khusus wilayah $districtName."
            } else {
                "Tidak ada peringatan dini cuaca aktif."
            }
            return safeSignal(
                source = TriageFeatureSource.PERINGATAN_CUACA,
                districtOrLocation = districtName,
                summary = emptySummary
            )
        }
        val level = severityToTriageLevel(prioritized.severity)
        if (level == DisasterTriageLevel.HIJAU_AMAN) {
            return safeSignal(TriageFeatureSource.PERINGATAN_CUACA, districtName, "Kondisi cuaca terpantau normal.")
        }
        val scopeLocation = if (onlySelectedDistrict) {
            districtName
        } else {
            prioritized.affectedDistricts.take(3).joinToString(", ").ifBlank { "Kab. Mukomuko (15 Kec.)" }
        }
        val advice = prioritized.safetyInstructions.firstOrNull()
            ?: "Pantau pembaruan resmi Pusdalops BPBD Mukomuko & BMKG."
        val eventWindowLabel = formatCurrentEventDateTimeWindowLabel()
        return DisasterTriageSignal(
            source = TriageFeatureSource.PERINGATAN_CUACA,
            level = level,
            districtOrLocation = scopeLocation,
            headline = prioritized.title,
            metricSummary = buildEarlyWarningIndicatorSummary(prioritized),
            safetyAdvice = advice,
            signatureKey = "${prioritized.id}|${level.code}|$scopeLocation|$onlySelectedDistrict",
            eventDateTimeLabel = eventWindowLabel,
            timeoutAfterMillis = DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
    }

    /**
     * Bobot prioritas fokus notifikasi peringatan dini:
     * 3 = Nowcasting BMKG (CAP XML resmi)
     * 2 = Monitor Anomali Cuaca, Hidrometeorologi (Kejenuhan Tanah/HTH) & TMA Sungai
     * 1 = Peringatan telemetri umum lainnya
     */
    fun warningFocusWeight(warning: DetailedEarlyWarning): Int {
        val idLower = warning.id.lowercase(Locale.ROOT)
        val catLower = warning.category.lowercase(Locale.ROOT)
        val titleLower = warning.title.lowercase(Locale.ROOT)
        return when {
            idLower.startsWith("bmkg_cap") ||
                catLower.contains("nowcasting") ||
                titleLower.contains("nowcasting") ||
                (catLower.contains("bmkg") && !catLower.contains("maritim")) -> 3
            idLower.startsWith("real_cum_rain") ||
                idLower.startsWith("real_hth") ||
                idLower.startsWith("tma_") ||
                idLower.startsWith("anomaly") ||
                catLower.contains("anomali") ||
                catLower.contains("hidrometeorologi") ||
                catLower.contains("tma") ||
                catLower.contains("meteorologi") -> 2
            else -> 1
        }
    }

    private fun buildEarlyWarningIndicatorSummary(warning: DetailedEarlyWarning): String {
        val cleanedDesc = warning.description
            .trim()
            .replace(Regex("^(?i)Prakiraan\\s+BMKG(?:\\s+Maritim)?\\s*:\\s*"), "")
            .replace(Regex("(?i)\\bberlaku\\b[^•\\n]*"), "")
            .trim()
            .trimEnd('.', '•', ' ')
        val firstSentence = cleanedDesc
            .split(Regex("(?<!\\d)\\.(?!\\d)\\s+"))
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?: ""
        val candidate = if (firstSentence.isNotBlank()) {
            firstSentence
        } else {
            warning.safetyInstructions
                .firstOrNull { it.isNotBlank() }
                ?.trim()
                ?.trimEnd('.')
                ?: "${warning.affectedDistricts.size.coerceAtLeast(1)} kecamatan terdampak"
        }
        val compactExplanation = if (candidate.length > 135) {
            val cut = candidate.take(132)
            val lastSpace = cut.lastIndexOf(' ')
            if (lastSpace > 40) cut.substring(0, lastSpace).trimEnd(',', ';', ' ') else cut
        } else {
            candidate
        }
        return if (compactExplanation.isNotBlank()) {
            "${warning.category} • $compactExplanation"
        } else {
            warning.category
        }
    }

    fun evaluateWeatherTelemetry(
        report: WeatherFullReport,
        anomalySnapshot: com.example.data.api.HydrometeorologyAnomalySnapshot? = null
    ): DisasterTriageSignal {
        val districtName = report.district.name
        val current = report.current
        val wind = current.windSpeed
        val precip = current.precipitation
        val code = current.weatherCode
        val conditionText = current.weatherInfo.conditionText
        val uv = report.daily.firstOrNull()?.uvIndexMax ?: 0.0

        val syncedAnomaly = anomalySnapshot?.takeIf { it.isRealTelemetrySynced }
        val soilLevel = syncedAnomaly?.soilSaturationLevel
        val rain3d = syncedAnomaly?.rain3DaysCumulativeMm ?: 0.0
        val rain7d = syncedAnomaly?.rain7DaysCumulativeMm ?: 0.0
        val apiMm = syncedAnomaly?.apiSaturationIndexMm ?: 0.0
        val hthDays = syncedAnomaly?.consecutiveDryDaysHth ?: 0

        val (level, headline, metric, advice) = when {
            wind >= 60.0 || precip >= 30.0 || code in setOf(96, 99) || (code >= 95 && wind >= 45.0) -> Quad(
                DisasterTriageLevel.MERAH_AWAS,
                "Cuaca Ekstrem & Badai Petir Berbahaya",
                "Angin ${wind.toInt()} km/jam • Hujan ${String.format(Locale.US, "%.1f", precip)} mm • $conditionText • ${current.temperature.toInt()}°C",
                "Segera berlindung di dalam bangunan kokoh, jauhi pohon rindang, tiang listrik, dan papan reklame."
            )
            soilLevel == com.example.data.api.SoilSaturationRiskLevel.AWAS_KRITIS -> Quad(
                DisasterTriageLevel.MERAH_AWAS,
                "Awas Kejenuhan Tanah Kritis & Hujan Kumulatif Tinggi",
                "Hujan 3 Hari ${String.format(Locale.US, "%.1f", rain3d)} mm • 7 Hari ${String.format(Locale.US, "%.1f", rain7d)} mm • Indeks API ${String.format(Locale.US, "%.1f", apiMm)} mm",
                "Waspadai banjir bandang & tanah longsor tebing meskipun hujan sesaat mereda; pantau TMA DAS."
            )
            wind >= 40.0 || precip >= 15.0 || code in setOf(65, 82, 95) || uv >= 11.0 -> Quad(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Hujan Lebat / Angin Kencang",
                "Angin ${wind.toInt()} km/jam • Hujan ${String.format(Locale.US, "%.1f", precip)} mm • $conditionText",
                "Waspadai genangan air, pohon tumbang, dan kurangi aktivitas luar ruangan serta pelayaran."
            )
            soilLevel == com.example.data.api.SoilSaturationRiskLevel.SIAGA_JENUH -> Quad(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Tanah Jenuh Air (Akumulasi Hujan Multi-Hari)",
                "Hujan 3 Hari ${String.format(Locale.US, "%.1f", rain3d)} mm • 7 Hari ${String.format(Locale.US, "%.1f", rain7d)} mm • Indeks API ${String.format(Locale.US, "%.1f", apiMm)} mm",
                "Tanah mulai jenuh air; pantau kenaikan Tinggi Muka Air (TMA) sungai dan lereng rawan longsor."
            )
            hthDays >= 21 -> Quad(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Anomali Kering (HTH $hthDays Hari Berturut-turut)",
                "Hari Tanpa Hujan: $hthDays Hari • ${syncedAnomaly?.bmkgRainfallNature?.label ?: "Bawah Normal"}",
                "Larangan keras pembakaran lahan (Zero Burning) dan aktifkan gilir giring irigasi pertanian."
            )
            wind >= 28.0 || precip >= 7.0 || code in setOf(63, 81) || uv >= 8.0 -> Quad(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Perubahan Cuaca Signifikan",
                "Angin ${wind.toInt()} km/jam • $conditionText • UV ${String.format(Locale.US, "%.1f", uv)}",
                "Siapkan perlengkapan pelindung hujan/panas dan pantau perkembangan cuaca kecamatan."
            )
            soilLevel == com.example.data.api.SoilSaturationRiskLevel.WASPADA_LEMBAB -> Quad(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Akumulasi Hujan & Kelembaban Tanah",
                "Hujan 3 Hari ${String.format(Locale.US, "%.1f", rain3d)} mm • Indeks API ${String.format(Locale.US, "%.1f", apiMm)} mm • $conditionText",
                "Periksa kelancaran saluran drainase permukiman dan pantau prakiraan hujan lanjutan."
            )
            hthDays in 11..20 -> Quad(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Hari Tanpa Hujan ($hthDays Hari Berturut-turut)",
                "HTH $hthDays Hari • Kategori BMKG Menengah • $conditionText",
                "Waspadai potensi kekeringan lahan pertanian dan kerawanan titik panas Karhutla."
            )
            else -> return safeSignal(
                source = TriageFeatureSource.CUACA_EKSTREM,
                districtOrLocation = districtName,
                summary = "Cuaca $conditionText, angin ${wind.toInt()} km/jam (Normal)."
            )
        }

        val eventWindowLabel = formatCurrentEventDateTimeWindowLabel()
        return DisasterTriageSignal(
            source = TriageFeatureSource.CUACA_EKSTREM,
            level = level,
            districtOrLocation = districtName,
            headline = headline,
            metricSummary = metric,
            safetyAdvice = advice,
            signatureKey = "weather_${report.district.id}_${level.code}_${code}_${soilLevel?.code ?: "N"}_$hthDays",
            eventDateTimeLabel = eventWindowLabel,
            timeoutAfterMillis = DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
    }

    fun evaluateMarineWave(
        marine: MarineWeather,
        districtName: String
    ): DisasterTriageSignal {
        val h = marine.waveHeight
        val condLower = marine.seaCondition.lowercase(Locale.ROOT)
        val safetyLower = marine.fishermanSafety.lowercase(Locale.ROOT)

        val (level, headline, advice) = when {
            h >= 4.0 || condLower.contains("ekstrem") || condLower.contains("sangat tinggi") || safetyLower.contains("bahaya") -> Triple(
                DisasterTriageLevel.MERAH_AWAS,
                "Gelombang Laut Sangat Tinggi / Berbahaya",
                "LARANGAN MELAUT untuk perahu nelayan & kapal kecil. Amankan perahu ke tambatan terlindung."
            )
            h >= 2.5 || condLower.contains("tinggi") || safetyLower.contains("tunda") || safetyLower.contains("siaga") -> Triple(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Gelombang Tinggi Perairan Mukomuko",
                "Nelayan perahu katir & kapal motor tradisional diimbau menunda pelayaran sementara."
            )
            h >= 1.25 || condLower.contains("sedang") || safetyLower.contains("waspada") -> Triple(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Gelombang Sedang Samudra Hindia",
                "Tingkatkan kewaspadaan saat melaut dan gunakan jaket pelampung serta alat komunikasi aktif."
            )
            else -> return safeSignal(
                source = TriageFeatureSource.MARITIM_GELOMBANG,
                districtOrLocation = districtName,
                summary = "Tinggi gelombang ${String.format(Locale.US, "%.1f", h)} m (${marine.seaCondition})."
            )
        }

        val eventWindowLabel = formatCurrentEventDateTimeWindowLabel()
        return DisasterTriageSignal(
            source = TriageFeatureSource.MARITIM_GELOMBANG,
            level = level,
            districtOrLocation = districtName,
            headline = headline,
            metricSummary = "Gelombang ${String.format(Locale.US, "%.1f", h)} m • ${marine.seaCondition} • ${marine.fishermanSafety}",
            safetyAdvice = advice,
            signatureKey = "marine_${districtName}_${level.code}_${String.format(Locale.US, "%.1f", h)}",
            eventDateTimeLabel = eventWindowLabel,
            timeoutAfterMillis = DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
    }

    fun evaluateTidalRob(
        tidalData: TidalData,
        districtName: String
    ): DisasterTriageSignal {
        val riskLower = tidalData.robFloodRiskLevel.lowercase(Locale.ROOT)
        val wl = tidalData.currentWaterLevelMeters.toDouble()

        val (level, headline, advice) = when {
            riskLower.contains("awas") || riskLower.contains("bahaya") || riskLower.contains("kritis") || wl >= 2.6 -> Triple(
                DisasterTriageLevel.MERAH_AWAS,
                "Awas Pasang Maksimum & Banjir Rob Pesisir",
                "Segera amankan barang berharga, matikan instalasi listrik area tergenang, dan jauhi bibir pantai."
            )
            riskLower.contains("siaga") || riskLower.contains("tinggi") || wl >= 2.1 -> Triple(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Potensi Banjir Rob Pesisir",
                "Warga pesisir & tambak waspada luapan air pasang menuju permukiman dataran rendah."
            )
            riskLower.contains("waspada") || riskLower.contains("sedang") || wl >= 1.7 -> Triple(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Kenaikan Pasang Air Laut",
                "Pantau tinggi muka air laut saat ${tidalData.nextEventType} pukul ${tidalData.nextEventTime} (${tidalData.highTideEveningHeight})."
            )
            else -> return safeSignal(
                source = TriageFeatureSource.PASANG_ROB,
                districtOrLocation = districtName,
                summary = "Muka air laut ${String.format(Locale.US, "%.2f", wl)} m • Risiko Rob: ${tidalData.robFloodRiskLevel}."
            )
        }

        val eventWindowLabel = formatCurrentEventDateTimeWindowLabel()
        return DisasterTriageSignal(
            source = TriageFeatureSource.PASANG_ROB,
            level = level,
            districtOrLocation = districtName,
            headline = headline,
            metricSummary = "Muka Air ${String.format(Locale.US, "%.2f", wl)} m (${tidalData.tideMovementText}) • Risiko Rob: ${tidalData.robFloodRiskLevel}",
            safetyAdvice = advice,
            signatureKey = "tidal_${districtName}_${level.code}_${tidalData.robFloodRiskLevel}",
            eventDateTimeLabel = eventWindowLabel,
            timeoutAfterMillis = DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
    }

    fun evaluateAirQuality(
        airQuality: AirQuality,
        districtName: String
    ): DisasterTriageSignal {
        val statusLower = airQuality.status.lowercase(Locale.ROOT)
        val aqi = airQuality.aqi
        val pm25 = airQuality.pm25

        val (level, headline, advice) = when {
            aqi >= 201 || pm25 >= 150.5 || statusLower.contains("berbahaya") || statusLower.contains("sangat tidak sehat") -> Triple(
                DisasterTriageLevel.MERAH_AWAS,
                "Kualitas Udara Berbahaya / Kabut Asap Pekat",
                "Hentikan aktivitas luar ruangan, tutup ventilasi rumah, gunakan masker N95, lindungi balita & lansia."
            )
            aqi >= 151 || pm25 >= 55.5 || statusLower.contains("tidak sehat") -> Triple(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Kualitas Udara Tidak Sehat",
                "Kurangi aktivitas fisik di luar ruangan dan gunakan masker pelindung pernapasan."
            )
            aqi >= 101 || pm25 >= 35.5 || statusLower.contains("sensitif") -> Triple(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Penurunan Kualitas Udara",
                "Kelompok rentan (balita, lansia, penderita asma) disarankan membatasi paparan udara luar."
            )
            else -> return safeSignal(
                source = TriageFeatureSource.KUALITAS_UDARA,
                districtOrLocation = districtName,
                summary = "AQI $aqi • PM2.5 ${String.format(Locale.US, "%.1f", pm25)} µg/m³ (${airQuality.status})."
            )
        }

        val eventWindowLabel = formatCurrentEventDateTimeWindowLabel()
        return DisasterTriageSignal(
            source = TriageFeatureSource.KUALITAS_UDARA,
            level = level,
            districtOrLocation = districtName,
            headline = headline,
            metricSummary = "AQI $aqi (${airQuality.status}) • PM2.5 ${String.format(Locale.US, "%.1f", pm25)} µg/m³",
            safetyAdvice = advice,
            signatureKey = "aqi_${districtName}_${level.code}",
            eventDateTimeLabel = eventWindowLabel,
            timeoutAfterMillis = DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
    }

    fun evaluateEarthquake(
        earthquake: BmkgEarthquake,
        nowMillis: Long = System.currentTimeMillis()
    ): DisasterTriageSignal {
        // FILTER 1: WILAYAH LOKAL PROVINSI BENGKULU
        if (!earthquake.isBengkuluProvinceAffected) {
            return safeSignal(
                source = TriageFeatureSource.GEMPA_TSUNAMI,
                districtOrLocation = earthquake.region,
                summary = "Gempa M ${earthquake.magnitude} di luar Provinsi Bengkulu (${earthquake.region}) — notifikasi dibisukan (filter lokal Provinsi Bengkulu)."
            )
        }

        // FILTER 2: DATA NYATA & JENDELA WAKTU KEJADIAN (MAKSIMAL 2 JAM DARI WAKTU KEJADIAN)
        // Data fallback offline atau kejadian lampau (> 2 jam) dikembalikan sebagai HIJAU_AMAN
        // agar tidak memunculkan notifikasi lama atau berulang.
        if (earthquake.isFallbackData ||
            !com.example.model.BengkuluEarthquakeScope.isWithinNotificationWindow(earthquake, nowMillis)
        ) {
            return safeSignal(
                source = TriageFeatureSource.GEMPA_TSUNAMI,
                districtOrLocation = earthquake.region,
                summary = "Data gempa ${earthquake.date} (${earthquake.timeWib}) di luar jendela aktif 1–2 jam kejadian — tidak memicu notifikasi."
            )
        }

        val hasTsunamiPotential = earthquake.potentialTsunami.contains("BERPOTENSI TSUNAMI", ignoreCase = true) &&
            !earthquake.potentialTsunami.contains("tidak berpotensi", ignoreCase = true)
        val hasFeltInBengkulu = com.example.model.BengkuluEarthquakeScope.containsBengkuluKeyword(earthquake.feltDescription)

        val (level, headline, advice, targetTab) = when {
            hasTsunamiPotential -> QuadTab(
                DisasterTriageLevel.MERAH_AWAS,
                "AWAS TSUNAMI BENGKULU! Gempa M ${earthquake.magnitude}",
                "Segera evakuasi mandiri ke dataran tinggi (>= 20m dpl / >= 2 km dari pantai). Rumus 20-20-20!",
                7
            )
            earthquake.magnitude >= 6.0 || (earthquake.isNearMukomuko && earthquake.magnitude >= 5.0) -> QuadTab(
                DisasterTriageLevel.MERAH_AWAS,
                "Gempa Kuat M ${earthquake.magnitude} Wilayah Bengkulu",
                "Lakukan Drop-Cover-Hold On, keluar bangunan secara tertib setelah guncangan reda, waspada gempa susulan.",
                5
            )
            earthquake.magnitude >= 5.0 || (earthquake.isNearMukomuko && earthquake.magnitude >= 4.5) -> QuadTab(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Gempa Lokal Bengkulu M ${earthquake.magnitude} (${earthquake.depth})",
                "Periksa kondisi bangunan sekitar dan pantau rilis resmi BMKG serta arahan Pusdalops BPBD Bengkulu/Mukomuko.",
                5
            )
            earthquake.magnitude >= 3.0 || hasFeltInBengkulu -> QuadTab(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Gempa Lokal Terasa M ${earthquake.magnitude} (Bengkulu)",
                "Tetap tenang, pantau informasi resmi BMKG dan hindari bangunan retak.",
                5
            )
            else -> return safeSignal(
                source = TriageFeatureSource.GEMPA_TSUNAMI,
                districtOrLocation = earthquake.region,
                summary = "Gempa mikro lokal M ${earthquake.magnitude} (${earthquake.region}) — tidak berdampak signifikan."
            )
        }

        val cleanTimeWib = com.example.ui.components.EmergencyWarningPopupPolicy.normalizeTimeWib(earthquake.timeWib)
        val eventDateTimeText = listOf(earthquake.date.trim(), cleanTimeWib)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

        val feltSuffix = if (earthquake.feltDescription.isNotBlank() && earthquake.feltDescription != "-") {
            " • Dirasakan: ${earthquake.feltDescription}"
        } else {
            ""
        }

        val coordsLabel = com.example.model.BengkuluEarthquakeScope.formatCoordinatesLsBt(
            earthquake.latitude,
            earthquake.longitude
        )
        val coordsPart = if (coordsLabel != "-") " • Lok: $coordsLabel" else ""

        val eventIdentity = com.example.model.BengkuluEarthquakeScope.buildEarthquakeEventIdentity(earthquake)
        val displayTimeoutMs = com.example.model.BengkuluEarthquakeScope.computeNotificationDisplayTimeoutMs(earthquake, nowMillis)

        return DisasterTriageSignal(
            source = TriageFeatureSource.GEMPA_TSUNAMI,
            level = level,
            districtOrLocation = earthquake.region,
            headline = headline,
            metricSummary = "Tanggal: $eventDateTimeText$coordsPart • M ${earthquake.magnitude} • Kedalaman ${earthquake.depth} • Jarak ~${earthquake.distanceKmToMukomuko} km$feltSuffix ::BMKG",
            safetyAdvice = advice,
            signatureKey = "${eventIdentity}_${level.code}",
            targetTabOverride = targetTab,
            eventDateTimeLabel = "$eventDateTimeText (Durasi Aktif 1–2 Jam)",
            eventUniqueKey = eventIdentity,
            timeoutAfterMillis = displayTimeoutMs,
            footerDisclaimer = com.example.model.BengkuluEarthquakeScope.BMKG_OFFICIAL_DISCLAIMER
        )
    }

    /**
     * Memilih kejadian gempa lokal Provinsi Bengkulu yang masih dalam jendela waktu kejadian (maks 2 jam)
     * dengan tingkat triase tertinggi dari daftar gempa BMKG (gabungan autogempa + gempadirasakan).
     */
    fun evaluateEarthquakesForBengkulu(
        earthquakes: List<BmkgEarthquake>,
        fallbackLocation: String = "Provinsi Bengkulu",
        nowMillis: Long = System.currentTimeMillis()
    ): DisasterTriageSignal {
        val localSignals = earthquakes
            .filter {
                it.isBengkuluProvinceAffected &&
                    !it.isFallbackData &&
                    com.example.model.BengkuluEarthquakeScope.isWithinNotificationWindow(it, nowMillis)
            }
            .map { evaluateEarthquake(it, nowMillis) }
        return localSignals.maxByOrNull { it.level.priorityScore }
            ?: safeSignal(
                source = TriageFeatureSource.GEMPA_TSUNAMI,
                districtOrLocation = fallbackLocation,
                summary = "Tidak ada kejadian gempa lokal Bengkulu dalam 2 jam terakhir."
            )
    }

    fun evaluateKarhutlaHotspots(
        hotspots: List<KarhutlaHotspotEntity>,
        fallbackDistrict: String = "Kab. Mukomuko",
        includeSimulation: Boolean = false
    ): DisasterTriageSignal {
        val active = if (includeSimulation) hotspots else hotspots.filter { !it.isSimulation }
        if (active.isEmpty()) {
            return safeSignal(
                source = TriageFeatureSource.KARHUTLA_HOTSPOT,
                districtOrLocation = fallbackDistrict,
                summary = "Nihil titik panas (hotspot) terdeteksi di Kabupaten Mukomuko."
            )
        }

        val highCount = active.count { it.confidenceLabel.equals("HIGH", ignoreCase = true) }
        val nominalCount = active.count { it.confidenceLabel.equals("NOMINAL", ignoreCase = true) }
        val matchedCount = active.count { it.isMatchedWithCrossSource }
        val primaryDistrict = active
            .groupingBy { it.nearestSubDistrict.ifBlank { fallbackDistrict } }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: fallbackDistrict

        val (level, headline, advice) = when {
            highCount >= 2 || (highCount >= 1 && matchedCount >= 1) || active.size >= 10 -> Triple(
                DisasterTriageLevel.MERAH_AWAS,
                "Awas Klaster Titik Panas Karhutla Kritis",
                "Segera laporkan asap/api ke Pusdalops 117, hentikan pembakaran lahan, dan siagakan TRC pemadaman."
            )
            highCount >= 1 || matchedCount >= 1 || nominalCount >= 3 -> Triple(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Titik Panas Karhutla Terdeteksi Satelit",
                "Tingkatkan patroli darat di sekitar Kec. $primaryDistrict dan verifikasi lapangan segera."
            )
            nominalCount >= 1 || active.size >= 2 -> Triple(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Deteksi Awal Hotspot Karhutla",
                "Pantau perkembangan satelit NASA FIRMS & BMKG serta hindari aktivitas pemicu percikan api."
            )
            else -> return safeSignal(
                source = TriageFeatureSource.KARHUTLA_HOTSPOT,
                districtOrLocation = primaryDistrict,
                summary = "${active.size} titik confidence rendah — dalam pemantauan normal."
            )
        }

        val eventWindowLabel = formatCurrentEventDateTimeWindowLabel()
        return DisasterTriageSignal(
            source = TriageFeatureSource.KARHUTLA_HOTSPOT,
            level = level,
            districtOrLocation = primaryDistrict,
            headline = headline,
            metricSummary = "Total ${active.size} titik panas • High: $highCount • Terkonfirmasi Ganda: $matchedCount",
            safetyAdvice = advice,
            signatureKey = "karhutla_${level.code}_${primaryDistrict}_${active.size}_$highCount",
            eventDateTimeLabel = eventWindowLabel,
            timeoutAfterMillis = DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
    }

    fun evaluateDisasterReportSurge(
        reports: List<CitizenDisasterReport>,
        fallbackDistrict: String = "Kab. Mukomuko",
        onlySelectedDistrict: Boolean = false
    ): DisasterTriageSignal {
        val activeReports = reports.filter { rep ->
            val unresolved = !com.example.model.CitizenReportStatusHelper.isResolved(rep.status)
            val districtMatch = !onlySelectedDistrict ||
                rep.district.isBlank() ||
                rep.district.contains(fallbackDistrict, ignoreCase = true) ||
                fallbackDistrict.contains(rep.district, ignoreCase = true)
            unresolved && districtMatch
        }
        if (activeReports.isEmpty()) {
            return safeSignal(
                source = TriageFeatureSource.LAPORAN_DARURAT_WARGA,
                districtOrLocation = fallbackDistrict,
                summary = if (onlySelectedDistrict) {
                    "Tidak ada laporan kejadian bencana aktif di wilayah $fallbackDistrict."
                } else {
                    "Tidak ada laporan kejadian bencana aktif yang menunggu penanganan."
                }
            )
        }

        val criticalCount = activeReports.count { rep ->
            val typeLower = rep.disasterType.lowercase(Locale.ROOT)
            val notesLower = rep.additionalNotes.lowercase(Locale.ROOT)
            rep.casualtiesDead > 0 ||
                rep.casualtiesMissing > 0 ||
                rep.casualtiesInjured >= 3 ||
                typeLower.contains("tsunami") ||
                typeLower.contains("banjir bandang") ||
                typeLower.contains("tanah longsor") ||
                notesLower.contains("darurat") ||
                notesLower.contains("kritis")
        }
        val topDistrict = activeReports
            .groupingBy { rep -> rep.district.ifBlank { fallbackDistrict } }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: fallbackDistrict

        val (level, headline, advice) = when {
            criticalCount >= 3 || activeReports.size >= 8 -> Triple(
                DisasterTriageLevel.MERAH_AWAS,
                "Awas Eskalasi Kejadian Bencana Aktif",
                "Terdapat $criticalCount laporan berstatus darurat/berdampak korban. Ikuti arahan evakuasi BPBD & hubungi 117 bila terancam."
            )
            criticalCount >= 1 || activeReports.size >= 4 -> Triple(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Laporan Kejadian Bencana Aktif",
                "Waspadai kondisi lingkungan sekitar Kec. $topDistrict dan pantau status penanganan Pusdalops."
            )
            activeReports.size >= 2 -> Triple(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Peningkatan Laporan Bencana Warga",
                "Tetap waspada terhadap potensi dampak lanjutan di wilayah terdampak."
            )
            else -> Triple(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada Laporan Kejadian Bencana Warga Masuk",
                "Terdapat laporan kejadian bencana aktif di Kec. $topDistrict. Hindari titik rawan dan pantau pembaruan BPBD."
            )
        }

        val eventWindowLabel = formatCurrentEventDateTimeWindowLabel()
        return DisasterTriageSignal(
            source = TriageFeatureSource.LAPORAN_DARURAT_WARGA,
            level = level,
            districtOrLocation = topDistrict,
            headline = headline,
            metricSummary = "${activeReports.size} laporan aktif ($criticalCount prioritas darurat) • Fokus: $topDistrict",
            safetyAdvice = advice,
            signatureKey = "surge_${level.code}_${activeReports.size}_$criticalCount",
            eventDateTimeLabel = eventWindowLabel,
            timeoutAfterMillis = DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
    }

    /**
     * Evaluator KHUSUS PETUGAS (Posko & Logistik).
     * Isolasi Mode Warga dijaga ketat pada `evaluateAndNotify(...)`: sinyal ini tidak pernah
     * dikirimkan apabila sesi login petugas tidak aktif.
     */
    fun evaluatePoskoLogistics(
        commodities: List<PoskoLogisticCommodity>
    ): DisasterTriageSignal {
        if (commodities.isEmpty()) {
            return safeSignal(
                source = TriageFeatureSource.POSKO_LOGISTIK_KRITIS,
                districtOrLocation = "Gudang & Posko BPBD",
                summary = "Belum ada data komoditas logistik posko."
            )
        }

        val criticalItems = commodities.filter { it.isCritical }
        val expiredItems = commodities.filter { it.isExpired }
        val expiringSoonItems = commodities.filter { it.isExpiringSoonFefo }
        val lowBufferItems = commodities.filter { !it.isCritical && it.currentStock in it.minThreshold..(it.minThreshold + 4) }

        val (level, headline, metric, advice) = when {
            criticalItems.isNotEmpty() || expiredItems.isNotEmpty() -> {
                val sampleNames = (criticalItems + expiredItems).distinctBy { it.code }.take(2).joinToString(", ") {
                    "${it.name} (${it.currentStock} ${it.unit})"
                }
                Quad(
                    DisasterTriageLevel.MERAH_AWAS,
                    "Stok Logistik Posko KRITIS (< 10) / Kedaluwarsa",
                    "Kritis: ${criticalItems.size} item • Kedaluwarsa: ${expiredItems.size} item ($sampleNames)",
                    "Segera lakukan pengadaan/droping logistik darurat dan tarik item kedaluwarsa dari distribusi."
                )
            }
            expiringSoonItems.size >= 2 || lowBufferItems.isNotEmpty() -> Quad(
                DisasterTriageLevel.ORANYE_SIAGA,
                "Siaga Penipisan Stok / Peringatan FEFO Posko",
                "Menipis: ${lowBufferItems.size} item • FEFO <=30 hari: ${expiringSoonItems.size} item",
                "Prioritaskan penyaluran batch FEFO terdekat dan siapkan pengisian ulang gudang posko."
            )
            expiringSoonItems.size == 1 -> Quad(
                DisasterTriageLevel.KUNING_WASPADA,
                "Waspada 1 Komoditas Mendekati Batas FEFO",
                "Komoditas ${expiringSoonItems.first().name} mendekati kedaluwarsa (${expiringSoonItems.first().expiryDateIso ?: "-"}).",
                "Jadwalkan rotasi stok FEFO saat distribusi posko berikutnya."
            )
            else -> return safeSignal(
                source = TriageFeatureSource.POSKO_LOGISTIK_KRITIS,
                districtOrLocation = "Gudang & Posko BPBD",
                summary = "Seluruh ${commodities.size} komoditas logistik posko dalam batas aman."
            )
        }

        val poskoLoc = (criticalItems.firstOrNull() ?: expiringSoonItems.firstOrNull() ?: commodities.first()).poskoCode
        val eventWindowLabel = formatCurrentEventDateTimeWindowLabel()
        return DisasterTriageSignal(
            source = TriageFeatureSource.POSKO_LOGISTIK_KRITIS,
            level = level,
            districtOrLocation = poskoLoc,
            headline = headline,
            metricSummary = metric,
            safetyAdvice = advice,
            signatureKey = "posko_${level.code}_${criticalItems.size}_${expiredItems.size}_${expiringSoonItems.size}",
            eventDateTimeLabel = eventWindowLabel,
            timeoutAfterMillis = DEFAULT_ALERT_DISPLAY_TIMEOUT_MS
        )
    }

    // =========================================================================
    // DISPATCHER NOTIFIKASI DENGAN DEDUPLIKASI, ESKALASI & ISOLASI SESI PETUGAS
    // =========================================================================

    fun evaluateAndNotify(
        context: Context,
        signal: DisasterTriageSignal,
        forceBypassCooldown: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): TriageDispatchResult {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val timeKey = "last_time_${signal.source.key}"
        val scoreKey = "last_score_${signal.source.key}"
        val sigKey = "last_sig_${signal.source.key}"

        // 1. HIJAU (Aman) tidak pernah memicu notifikasi & mereset status eskalasi sebelumnya
        if (signal.level == DisasterTriageLevel.HIJAU_AMAN) {
            prefs.edit()
                .putInt(scoreKey, DisasterTriageLevel.HIJAU_AMAN.priorityScore)
                .remove(sigKey)
                .apply()
            return TriageDispatchResult.SKIPPED_SAFE_GREEN
        }

        // 2. Isolasi Mode Warga: sinyal khusus petugas (termasuk laporan warga masuk & logistik posko)
        // HANYA boleh muncul jika sesi login Petugas Resmi sedang aktif.
        if (signal.source.requiresOfficerSession &&
            !com.example.data.sync.OfficerPushNotificationHelper.isDeviceLoggedInAsOfficer(appContext)
        ) {
            return TriageDispatchResult.SKIPPED_OFFICER_SESSION_REQUIRED
        }

        // 3. Cek preferensi pengguna
        val settings = getSettings(appContext)
        if (!forceBypassCooldown && !settings.isSourceEnabled(signal.source)) {
            return TriageDispatchResult.SKIPPED_DISABLED
        }

        // 4. Cek ambang batas warna triase minimum
        if (!forceBypassCooldown && signal.level.priorityScore < settings.minimumLevel.priorityScore) {
            return TriageDispatchResult.SKIPPED_BELOW_THRESHOLD
        }

        // 4B. Kebijakan Kondisional Anti-Spam Kuning & Oranye:
        // Fokus utama notifikasi Kuning & Oranye diarahkan ke Nowcasting BMKG, Monitor Anomali Cuaca
        // & Hidrometeorologi, serta Gempa lokal Bengkulu. Modul sekunder tetap tampil di status aplikasi
        // dan langsung mengirim notifikasi darurat bila eskalasi ke MERAH (Awas).
        val isYellowOrOrange = signal.level == DisasterTriageLevel.KUNING_WASPADA ||
            signal.level == DisasterTriageLevel.ORANYE_SIAGA
        if (!forceBypassCooldown &&
            isYellowOrOrange &&
            settings.focusNowcastingAndHydroAnomalyForKuningOranye &&
            !signal.source.isPrimaryNowcastingOrHydroFocus
        ) {
            return TriageDispatchResult.SKIPPED_CONDITIONAL_NON_PRIMARY
        }

        // 5. Cek Deduplikasi, Jarak Durasi 2 Jam (Kuning/Oranye) & Eskalasi
        val lastTime = prefs.getLong(timeKey, 0L)
        val lastScore = prefs.getInt(scoreKey, 0)
        val lastSig = prefs.getString(sigKey, null)
        val isEscalation = signal.level.priorityScore > lastScore

        // KHUSUS GEMPA BUMI: Kejadian gempa dengan identitas event yang sama tidak boleh
        // berulang lagi setelah cooldown habis maupun setelah aplikasi dibuka ulang,
        // kecuali terjadi eskalasi level bahaya yang lebih tinggi pada event yang sama.
        val eqEventUniqueKey = signal.eventUniqueKey
        if (!forceBypassCooldown &&
            signal.source == TriageFeatureSource.GEMPA_TSUNAMI &&
            eqEventUniqueKey != null
        ) {
            val ledgerRaw = prefs.getString(KEY_PREFIX_EQ_LEDGER + eqEventUniqueKey.hashCode(), null)
            val prevEqScore = ledgerRaw?.substringBefore("|")?.toIntOrNull() ?: -1
            if (prevEqScore >= signal.level.priorityScore) {
                return TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE
            }
        } else if (!forceBypassCooldown && isYellowOrOrange) {
            // Per-source cooldown 2 jam ketat untuk Kuning/Oranye (tidak re-trigger meski angka minor berubah)
            if (!isEscalation &&
                lastTime > 0L &&
                (nowMillis - lastTime) < CONDITIONAL_YELLOW_ORANGE_INTERVAL_MS
            ) {
                return TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE
            }
            // Global pacing kondisional 2 jam lintas modul Kuning/Oranye agar tidak terasa spam;
            // tetap langsung tembus bila terjadi eskalasi level (mis. Kuning -> Oranye)
            val lastGlobalYoTime = prefs.getLong(KEY_LAST_CONDITIONAL_YO_TIME, 0L)
            val lastGlobalYoScore = prefs.getInt(KEY_LAST_CONDITIONAL_YO_SCORE, 0)
            val withinGlobalYoWindow = lastGlobalYoTime > 0L &&
                (nowMillis - lastGlobalYoTime) < CONDITIONAL_YELLOW_ORANGE_INTERVAL_MS
            if (withinGlobalYoWindow && signal.level.priorityScore <= lastGlobalYoScore) {
                return TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE
            }
        } else if (!forceBypassCooldown &&
            !isEscalation &&
            lastSig == signal.signatureKey &&
            (nowMillis - lastTime) < signal.level.cooldownMillis
        ) {
            return TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE
        }

        // 6. Cek izin POST_NOTIFICATIONS Android 13+
        initNotificationChannels(appContext)
        if (!hasNotificationPermission(appContext)) {
            return TriageDispatchResult.SKIPPED_NO_PERMISSION
        }

        // 7. Bangun dan tampilkan notifikasi sesuai warna triase & porsi pengguna (Warga vs Petugas)
        val posted = postTriageNotificationInternal(appContext, signal)
        if (!posted) {
            return TriageDispatchResult.SKIPPED_NO_PERMISSION
        }

        // 8. Simpan jejak deduplikasi, jeda kondisional 2 jam Kuning/Oranye & buku besar persisten gempa
        val editor = prefs.edit()
            .putLong(timeKey, nowMillis)
            .putInt(scoreKey, signal.level.priorityScore)
            .putString(sigKey, signal.signatureKey)

        if (!forceBypassCooldown &&
            isYellowOrOrange &&
            signal.source != TriageFeatureSource.GEMPA_TSUNAMI
        ) {
            editor.putLong(KEY_LAST_CONDITIONAL_YO_TIME, nowMillis)
            editor.putInt(KEY_LAST_CONDITIONAL_YO_SCORE, signal.level.priorityScore)
        }

        if (!forceBypassCooldown &&
            signal.source == TriageFeatureSource.GEMPA_TSUNAMI &&
            eqEventUniqueKey != null
        ) {
            prefs.all.forEach { (k, v) ->
                if (k.startsWith(KEY_PREFIX_EQ_LEDGER) && v is String) {
                    val recordedAt = v.substringAfter("|", "0").toLongOrNull() ?: 0L
                    if ((nowMillis - recordedAt) > EQ_LEDGER_RETENTION_MS) {
                        editor.remove(k)
                    }
                }
            }
            editor.putString(
                KEY_PREFIX_EQ_LEDGER + eqEventUniqueKey.hashCode(),
                "${signal.level.priorityScore}|$nowMillis"
            )
        }
        editor.apply()

        return TriageDispatchResult.POSTED
    }

    /**
     * Memicu notifikasi uji coba untuk pratinjau visual & suara tiap warna triase (Kuning, Oranye, Merah).
     */
    fun postTestTriageNotification(
        context: Context,
        level: DisasterTriageLevel,
        districtName: String
    ): Boolean {
        if (level == DisasterTriageLevel.HIJAU_AMAN) return false
        val sampleSignal = when (level) {
            DisasterTriageLevel.MERAH_AWAS -> DisasterTriageSignal(
                source = TriageFeatureSource.PERINGATAN_CUACA,
                level = DisasterTriageLevel.MERAH_AWAS,
                districtOrLocation = districtName,
                headline = "Simulasi Status AWAS (Triase Merah)",
                metricSummary = "Contoh indikasi darurat: Nowcasting BMKG Awas / Gempa kuat / Gelombang >= 4.0 m / Karhutla kritis.",
                safetyAdvice = "Segera lakukan langkah evakuasi aman sesuai SOP BPBD Mukomuko dan hubungi Call Center 117.",
                signatureKey = "test_merah_${System.currentTimeMillis()}"
            )
            DisasterTriageLevel.ORANYE_SIAGA -> DisasterTriageSignal(
                source = TriageFeatureSource.PERINGATAN_CUACA,
                level = DisasterTriageLevel.ORANYE_SIAGA,
                districtOrLocation = districtName,
                headline = "Simulasi Nowcasting BMKG • SIAGA (Triase Oranye)",
                metricSummary = "Fokus Kondisional (Jeda 2 Jam): Peringatan Dini Nowcasting BMKG Hujan Lebat & Anomali Hidrometeorologi Siaga.",
                safetyAdvice = "Tingkatkan kesiapsiagaan keluarga, pantau TMA sungai & rilis resmi Pusdalops BPBD.",
                signatureKey = "test_oranye_${System.currentTimeMillis()}"
            )
            DisasterTriageLevel.KUNING_WASPADA -> DisasterTriageSignal(
                source = TriageFeatureSource.CUACA_EKSTREM,
                level = DisasterTriageLevel.KUNING_WASPADA,
                districtOrLocation = districtName,
                headline = "Simulasi Anomali Cuaca & Hidrometeorologi • WASPADA (Kuning)",
                metricSummary = "Fokus Kondisional (Jeda 2 Jam): Monitor Anomali Hujan Kumulatif / Kejenuhan Tanah / Nowcasting BMKG Waspada.",
                safetyAdvice = "Pantau perkembangan informasi secara berkala pada aplikasi SIPAGAR KITA.",
                signatureKey = "test_kuning_${System.currentTimeMillis()}"
            )
            DisasterTriageLevel.HIJAU_AMAN -> return false
        }
        return evaluateAndNotify(
            context = context,
            signal = sampleSignal,
            forceBypassCooldown = true
        ) == TriageDispatchResult.POSTED
    }

    /**
     * Menyusun panduan khusus PORSI MODE WARGA (perlindungan diri, evakuasi keluarga, hindari titik bahaya).
     */
    fun buildCitizenPublicInstruction(signal: DisasterTriageSignal): String {
        val base = signal.safetyAdvice
        val supplement = when (signal.source) {
            TriageFeatureSource.PERINGATAN_CUACA,
            TriageFeatureSource.CUACA_EKSTREM ->
                "Amankan dokumen penting & Tas Siaga Bencana (TSB) keluarga, jauhi bantaran sungai/lereng curam di ${signal.districtOrLocation}."
            TriageFeatureSource.GEMPA_TSUNAMI ->
                "Ikuti jalur evakuasi mandiri menuju Titik Kumpul / TES terdekat di ${signal.districtOrLocation} sesuai KRB 2026–2030."
            TriageFeatureSource.MARITIM_GELOMBANG,
            TriageFeatureSource.PASANG_ROB ->
                "Warga pesisir & nelayan diimbau menjauhi sempadan pantai 100 m (Perda RTRW Pasal 92) hingga kondisi gelombang/pasang surut aman."
            TriageFeatureSource.KARHUTLA_HOTSPOT,
            TriageFeatureSource.KUALITAS_UDARA ->
                "Gunakan masker pelindung pernapasan, larangan keras membakar lahan/sampah, dan laporkan titik api ke 117."
            TriageFeatureSource.LAPORAN_DARURAT_WARGA ->
                "Hindari mendekati titik lokasi kejadian di ${signal.districtOrLocation} agar tidak menghambat jalur evakuasi & unit respon BPBD."
            TriageFeatureSource.POSKO_LOGISTIK_KRITIS ->
                "Informasi internal logistik Posko BPBD."
        }
        return "$base\n• Panduan Warga: $supplement"
    }

    /**
     * Menyusun instruksi komando & tindakan teknis khusus PORSI MODE PETUGAS / TRC BPBD
     * (dapat diterima di HP petugas meskipun tidak sedang login aktif).
     */
    fun buildOperationalOfficerInstruction(signal: DisasterTriageSignal): String {
        return when (signal.source) {
            TriageFeatureSource.PERINGATAN_CUACA,
            TriageFeatureSource.CUACA_EKSTREM ->
                "Siagakan regu piket TRC & Pusdalops wilayah ${signal.districtOrLocation}, pantau debit DAS utama (Manjunto/Selagan/Bantal), dan siapkan perahu karet & peralatan evakuasi."
            TriageFeatureSource.GEMPA_TSUNAMI ->
                "Aktifkan SOP Tanggap Cepat Gempa/Tsunami Pusdalops, periksa fungsi sirene EWS pesisir, dan kerahkan TRC kaji cepat kerusakan (JITUPASNA awal) & evakuasi kelompok rentan."
            TriageFeatureSource.MARITIM_GELOMBANG,
            TriageFeatureSource.PASANG_ROB ->
                "Koordinasikan Pos Pantau Pantai & kelompok nelayan di ${signal.districtOrLocation}, awasi zona sempadan pantai Perda RTRW Pasal 92, dan siagakan tim SAR perairan."
            TriageFeatureSource.KARHUTLA_HOTSPOT,
            TriageFeatureSource.KUALITAS_UDARA ->
                "Kerahkan tim patroli darat & pemadaman Karhutla ke koordinat hotspot ${signal.districtOrLocation}, koordinasi Manggala Agni/TNI-Polri, dan siapkan distribusi masker."
            TriageFeatureSource.LAPORAN_DARURAT_WARGA ->
                "Segera lakukan verifikasi lapangan & kaji cepat TRC atas laporan warga di ${signal.districtOrLocation}, validasi bukti foto GPS, dan perbarui status penanganan Pusdalops."
            TriageFeatureSource.POSKO_LOGISTIK_KRITIS ->
                "Lakukan rotasi stok FEFO, tarik komoditas kedaluwarsa, dan ajukan pemenuhan buffer stock gudang Posko BPBD."
        }
    }

    private fun postTriageNotificationInternal(
        context: Context,
        signal: DisasterTriageSignal
    ): Boolean {
        val channelId = channelIdForLevel(signal.level)
        val notifId = notificationIdForSource(signal.source)
        val effectivePortion = if (signal.source.requiresOfficerSession) {
            NotificationRolePortion.OFFICER_OPERATIONAL
        } else {
            resolveEffectiveRolePortion(context)
        }

        val rolePrefixTag = when (effectivePortion) {
            NotificationRolePortion.OFFICER_OPERATIONAL -> "PETUGAS/TRC"
            NotificationRolePortion.DUAL_COMBINED -> "WARGA & TRC"
            else -> "INFO WARGA"
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAVIGATE_TAB, signal.resolvedTargetTab)
            putExtra(EXTRA_TRIAGE_LEVEL, signal.level.code)
            putExtra(EXTRA_TRIAGE_SOURCE, signal.source.key)
            if (effectivePortion == NotificationRolePortion.OFFICER_OPERATIONAL &&
                signal.source == TriageFeatureSource.LAPORAN_DARURAT_WARGA
            ) {
                putExtra(EXTRA_OPEN_RUANG_KERJA, true)
                putExtra("extra_open_officer_reports", true)
            } else if (signal.source == TriageFeatureSource.POSKO_LOGISTIK_KRITIS) {
                putExtra(EXTRA_NAVIGATE_TAB, 1)
                putExtra(EXTRA_OPEN_RUANG_KERJA, true)
                putExtra(EXTRA_OPEN_POSKO_LOGISTICS, true)
            }
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "${signal.level.emoji} [$rolePrefixTag • ${signal.level.badgeLabel}] ${signal.headline}"
        val subtitle = buildString {
            append(signal.source.displayName)
            if (!signal.eventDateTimeLabel.isNullOrBlank()) {
                append(" • ${signal.eventDateTimeLabel}")
            }
            append(" • ${signal.districtOrLocation}")
        }
        val detailedText = buildString {
            append("Status Triase: ${signal.level.badgeLabel}\n")
            append("Fitur Sumber: ${signal.source.displayName}\n")
            if (!signal.eventDateTimeLabel.isNullOrBlank()) {
                append("Tanggal & Waktu Kejadian: ${signal.eventDateTimeLabel}\n")
            }
            append("Wilayah / Lokasi: ${signal.districtOrLocation}\n\n")
            append("Indikator Tercatat:\n${signal.metricSummary}\n\n")
            when (effectivePortion) {
                NotificationRolePortion.CITIZEN_PUBLIC -> {
                    append("Arahan Keselamatan & Evakuasi Warga (Tanpa Login):\n")
                    append(buildCitizenPublicInstruction(signal))
                }
                NotificationRolePortion.OFFICER_OPERATIONAL -> {
                    append("Instruksi Operasional Petugas / TRC BPBD (Siaga Tanpa Login):\n")
                    append(buildOperationalOfficerInstruction(signal))
                    append("\n\nImbauan Publik Terkait:\n${signal.safetyAdvice}")
                }
                else -> {
                    append("1. Panduan Keselamatan Warga:\n")
                    append(buildCitizenPublicInstruction(signal))
                    append("\n\n2. Instruksi Operasional Petugas / TRC BPBD:\n")
                    append(buildOperationalOfficerInstruction(signal))
                }
            }
            if (signal.level.priorityScore >= DisasterTriageLevel.ORANYE_SIAGA.priorityScore) {
                append("\n\nCall Center Darurat BPBD Mukomuko (Bebas Pulsa): 117")
            }
            if (!signal.footerDisclaimer.isNullOrBlank()) {
                append("\n\n${signal.footerDisclaimer}")
            }
        }

        val priority = when (signal.level) {
            DisasterTriageLevel.MERAH_AWAS -> NotificationCompat.PRIORITY_MAX
            DisasterTriageLevel.ORANYE_SIAGA -> NotificationCompat.PRIORITY_HIGH
            DisasterTriageLevel.KUNING_WASPADA -> NotificationCompat.PRIORITY_DEFAULT
            DisasterTriageLevel.HIJAU_AMAN -> NotificationCompat.PRIORITY_LOW
        }

        val soundUri = when (signal.level) {
            DisasterTriageLevel.MERAH_AWAS ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }

        val vibration = when (signal.level) {
            DisasterTriageLevel.MERAH_AWAS -> longArrayOf(0, 500, 150, 500, 150, 700)
            DisasterTriageLevel.ORANYE_SIAGA -> longArrayOf(0, 350, 150, 350, 150, 450)
            else -> longArrayOf(0, 220, 140, 220)
        }

        val primaryActionLabel = when (effectivePortion) {
            NotificationRolePortion.CITIZEN_PUBLIC -> "Peta & SOP Evakuasi"
            NotificationRolePortion.OFFICER_OPERATIONAL,
            NotificationRolePortion.DUAL_COMBINED -> when (signal.source) {
                TriageFeatureSource.POSKO_LOGISTIK_KRITIS -> "Cek Posko & Logistik"
                TriageFeatureSource.LAPORAN_DARURAT_WARGA -> "Buka Ruang Kerja"
                else -> "Buka Komando TRC"
            }
            else -> "Peta & SOP Evakuasi"
        }

        val actionAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TRIAGE_LEVEL, signal.level.code)
            putExtra(EXTRA_TRIAGE_SOURCE, signal.source.key)
            if (effectivePortion == NotificationRolePortion.CITIZEN_PUBLIC) {
                putExtra(EXTRA_NAVIGATE_TAB, 7)
            } else {
                putExtra(EXTRA_NAVIGATE_TAB, 1)
                putExtra(EXTRA_OPEN_RUANG_KERJA, true)
                when (signal.source) {
                    TriageFeatureSource.POSKO_LOGISTIK_KRITIS -> {
                        putExtra(EXTRA_OPEN_POSKO_LOGISTICS, true)
                    }
                    TriageFeatureSource.LAPORAN_DARURAT_WARGA -> {
                        putExtra("extra_open_officer_reports", true)
                    }
                    else -> {
                        putExtra(EXTRA_OPEN_TRC_COMMAND, true)
                        putExtra(EXTRA_OPEN_TRC_SUB_TAB, 0)
                    }
                }
            }
        }
        val actionPendingIntent = PendingIntent.getActivity(
            context,
            notifId + 100,
            actionAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailedText))
            .setPriority(priority)
            .setCategory(
                if (signal.level.priorityScore >= DisasterTriageLevel.ORANYE_SIAGA.priorityScore) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_REMINDER
                }
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(signal.level.colorInt)
            .setColorized(signal.level.priorityScore >= DisasterTriageLevel.ORANYE_SIAGA.priorityScore)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setSound(soundUri)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_menu_view, primaryActionLabel, actionPendingIntent)
            .setVibrate(vibration)

        signal.timeoutAfterMillis?.takeIf { it > 0L }?.let { timeoutMs ->
            builder.setTimeoutAfter(timeoutMs)
        }

        if (signal.level.priorityScore >= DisasterTriageLevel.ORANYE_SIAGA.priorityScore) {
            val dial117Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:117")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val dial117PendingIntent = PendingIntent.getActivity(
                context,
                notifId + 500,
                dial117Intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(android.R.drawable.ic_menu_call, "Panggil 117", dial117PendingIntent)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun severityToTriageLevel(rawSeverity: String): DisasterTriageLevel {
        val norm = rawSeverity.trim().uppercase(Locale.ROOT)
        return when {
            norm.contains("AWAS") || norm.contains("MERAH") || norm.contains("BAHAYA") || norm.contains("KRITIS") || norm.contains("DARURAT") ->
                DisasterTriageLevel.MERAH_AWAS
            norm.contains("SIAGA") || norm.contains("ORANYE") || norm.contains("TINGGI") ->
                DisasterTriageLevel.ORANYE_SIAGA
            norm.contains("WASPADA") || norm.contains("KUNING") || norm.contains("SEDANG") ->
                DisasterTriageLevel.KUNING_WASPADA
            else -> DisasterTriageLevel.HIJAU_AMAN
        }
    }

    private fun safeSignal(
        source: TriageFeatureSource,
        districtOrLocation: String,
        summary: String
    ): DisasterTriageSignal = DisasterTriageSignal(
        source = source,
        level = DisasterTriageLevel.HIJAU_AMAN,
        districtOrLocation = districtOrLocation,
        headline = "Status Normal / Aman",
        metricSummary = summary,
        safetyAdvice = "Kondisi dalam batas aman. Tetap pantau informasi resmi BPBD Mukomuko.",
        signatureKey = "safe_${source.key}"
    )

    private data class Quad(
        val level: DisasterTriageLevel,
        val headline: String,
        val metric: String,
        val advice: String
    )

    private data class QuadTab(
        val level: DisasterTriageLevel,
        val headline: String,
        val advice: String,
        val targetTab: Int
    )
}
