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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.repository.IcInstructionEntry
import com.example.data.repository.IncidentCommandRecord
import com.example.ui.components.OfficerAlarmPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Status aktif Notifikasi Primer Komando Puncak Incident Commander (IC) di dalam aplikasi.
 */
data class ActivePrimaryIcAlert(
    val record: IncidentCommandRecord,
    val entry: IcInstructionEntry
)

/**
 * Helper khusus NOTIFIKASI PRIMER — KOMANDO PUNCAK INSIDEN (IC).
 *
 * Kedudukan arsitektural notifikasi ini adalah "PUNCAK DARI SEMUA" notifikasi di SIPAGAR KITA:
 * - Kanal terpisah berprioritas tertinggi (`sipagar_ic_command_primary_channel`) dengan nada alarm,
 *   bypass Do-Not-Disturb, lampu darurat merah, dan pola getar komando tegas.
 * - Penampilan crimson (`#B91C1C`) colorized, `CATEGORY_ALARM`, `PRIORITY_MAX`, dan tanpa timeout
 *   sehingga tetap menempel sebagai mandat utama sampai ditindaklanjuti.
 * - Mengarahkan ketukan langsung ke Tab 1 → Ruang Kerja → Modul Komando TRC → Sub-tab 1 (Insiden Komando IC).
 */
object IcCommandNotificationHelper {
    private const val TAG = "IcPrimaryNotif"

    const val CHANNEL_ID = "sipagar_ic_command_primary_channel"
    const val CHANNEL_NAME = "KOMANDO UTAMA IC (NOTIFIKASI PRIMER DARURAT)"
    private const val PRIMARY_NOTIF_BASE_ID = 88_100

    private const val PREFS_NAME = "sipagar_ic_primary_notif_prefs"
    private const val KEY_NOTIFIED_IDS = "notified_ic_instruction_ids"
    private const val KEY_ACKNOWLEDGED_IDS = "acknowledged_ic_instruction_ids"
    private const val KEY_BASELINE_INITIALIZED = "ic_baseline_initialized"

    private val SEEDED_DEFAULT_IDS = setOf("IC-INS-001", "IC-INS-002")
    private val PRIMARY_VIBRATION_PATTERN = longArrayOf(0L, 600L, 150L, 600L, 150L, 800L, 200L, 600L)
    private const val FRESH_INSTRUCTION_WINDOW_MS = 15L * 60_000L

    private val _activePrimaryAlert = MutableStateFlow<ActivePrimaryIcAlert?>(null)
    val activePrimaryAlert: StateFlow<ActivePrimaryIcAlert?> = _activePrimaryAlert.asStateFlow()

    @Volatile
    var suppressHardwareAlarmForTesting: Boolean = false

    fun initNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi Primer tingkat puncak untuk Instruksi & Mandat Langsung Incident Commander (IC). Menuntut perhatian segera seluruh jajaran."
                    enableLights(true)
                    lightColor = 0xFFDC2626.toInt()
                    enableVibration(true)
                    vibrationPattern = PRIMARY_VIBRATION_PATTERN
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                    if (alarmSound != null) {
                        setSound(alarmSound, audioAttrs)
                    }
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun isSeededDefaultId(instructionId: String): Boolean {
        val clean = instructionId.trim()
        return clean.isBlank() || clean in SEEDED_DEFAULT_IDS
    }

    fun notificationIdForInstruction(instructionId: String): Int {
        return PRIMARY_NOTIF_BASE_ID + (instructionId.hashCode() and 0x7FFF)
    }

    fun isBaselineInitialized(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BASELINE_INITIALIZED, false)
    }

    fun markBaselineInitialized(context: Context, existingIds: Collection<String>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val merged = (prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet()) ?: emptySet())
            .toMutableSet()
            .apply { addAll(existingIds.filter { it.isNotBlank() }) }
        prefs.edit()
            .putStringSet(KEY_NOTIFIED_IDS, merged)
            .putBoolean(KEY_BASELINE_INITIALIZED, true)
            .apply()
    }

    fun hasNotifiedInstruction(context: Context, instructionId: String): Boolean {
        if (isSeededDefaultId(instructionId)) return true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet()) ?: emptySet()
        return instructionId in stored
    }

    fun isInstructionAcknowledged(context: Context, instructionId: String): Boolean {
        if (isSeededDefaultId(instructionId)) return true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(KEY_ACKNOWLEDGED_IDS, emptySet()) ?: emptySet()
        return instructionId in stored
    }

    fun acknowledgePrimaryInstruction(context: Context, instructionId: String) {
        val cleanId = instructionId.trim()
        if (cleanId.isNotBlank()) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val updated = (prefs.getStringSet(KEY_ACKNOWLEDGED_IDS, emptySet()) ?: emptySet())
                .toMutableSet()
                .apply { add(cleanId) }
            prefs.edit().putStringSet(KEY_ACKNOWLEDGED_IDS, updated).apply()
        }
        val currentActive = _activePrimaryAlert.value
        if (currentActive == null || currentActive.entry.id == cleanId) {
            _activePrimaryAlert.value = null
        }
        try {
            OfficerAlarmPlayer.stopActiveRingtone()
        } catch (_: Throwable) {
        }
    }

    fun extractEpochMillisFromId(instructionId: String): Long? {
        val match = Regex("^IC-INS-(\\d{10,})$").find(instructionId.trim()) ?: return null
        return match.groupValues[1].toLongOrNull()
    }

    fun isFreshInstruction(entry: IcInstructionEntry, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val epoch = extractEpochMillisFromId(entry.id) ?: return false
        val ageMs = nowMillis - epoch
        return ageMs in -60_000L..FRESH_INSTRUCTION_WINDOW_MS
    }

    /**
     * Memposting Notifikasi Primer Komando Puncak IC dengan prioritas tertinggi dan
     * routing langsung ke Tab 1 -> Ruang Kerja -> Komando TRC -> Sub-tab 1 (Insiden Komando IC).
     */
    fun postPrimaryIcCommandNotification(
        context: Context,
        commandRecord: IncidentCommandRecord,
        entry: IcInstructionEntry,
        forceAlert: Boolean = false
    ): Boolean {
        val appCtx = context.applicationContext
        if (isSeededDefaultId(entry.id)) {
            return false
        }
        initNotificationChannel(appCtx)

        if (!forceAlert && hasNotifiedInstruction(appCtx, entry.id)) {
            return false
        }

        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val notifiedSet = (prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet()) ?: emptySet())
            .toMutableSet()
            .apply { add(entry.id) }
        prefs.edit()
            .putStringSet(KEY_NOTIFIED_IDS, notifiedSet)
            .putBoolean(KEY_BASELINE_INITIALIZED, true)
            .apply()

        _activePrimaryAlert.value = ActivePrimaryIcAlert(record = commandRecord, entry = entry)

        val notifId = notificationIdForInstruction(entry.id)
        val normalizedIcName = IncidentCommandRecord.normalizeLegacyBupatiIcName(entry.icName)
        val priorityUpper = entry.priority.trim().ifBlank { "KOMANDO UTAMA" }.uppercase(Locale.ROOT)
        val statusUpper = commandRecord.status.trim().ifBlank { IncidentCommandRecord.STATUS_TANGGAP_DARURAT }
            .uppercase(Locale.ROOT)

        val openCommandIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DisasterTriageNotificationManager.EXTRA_NAVIGATE_TAB, 1)
            putExtra(DisasterTriageNotificationManager.EXTRA_OPEN_RUANG_KERJA, true)
            putExtra(DisasterTriageNotificationManager.EXTRA_OPEN_TRC_COMMAND, true)
            putExtra(DisasterTriageNotificationManager.EXTRA_OPEN_TRC_SUB_TAB, 0)
            putExtra(DisasterTriageNotificationManager.EXTRA_OPEN_IC_INSTRUCTION_ID, entry.id)
        }
        val openPendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            openCommandIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openActionPendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId + 100,
            openCommandIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dial117Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:117")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val dial117PendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId + 500,
            dial117Intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "🚨⚡ [PERINTAH PRIMER IC • $priorityUpper] $statusUpper"
        val contentText = "MANDAT LANGSUNG $normalizedIcName: ${entry.instructionText}"
        val detailedText = buildString {
            append("⚡ NOTIFIKASI PRIMER — KOMANDO PUNCAK INSIDEN (IC)\n")
            append("Status Operasi: $statusUpper\n")
            append("Insiden: ${commandRecord.incidentName}\n")
            append("Lokasi: ${commandRecord.location}\n")
            append("Dasar SK Penunjukan: ${commandRecord.skNumber}\n")
            append("Komandan Insiden (IC): $normalizedIcName (${entry.icTitleAgency})\n")
            append("Prioritas & Waktu: $priorityUpper • ${entry.timestampWib}\n\n")
            append("MANDAT / INSTRUKSI SEGERA:\n")
            append("\"${entry.instructionText}\"\n\n")
            append("ARAHAN PUNCAK LINTAS SEKSI:\n")
            append("Seluruh Seksi Operasi (TRC), Perencanaan (DALA), Logistik & Administrasi wajib memprioritaskan perintah IC ini segera.")
        }

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailedText))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFB91C1C.toInt())
            .setColorized(true)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setVibrate(PRIMARY_VIBRATION_PATTERN)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_view,
                "Buka Instruksi Komando IC",
                openActionPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_call,
                "Panggil 117",
                dial117PendingIntent
            )

        val posted = postNotificationSafely(appCtx, notifId, builder.build())

        if (!suppressHardwareAlarmForTesting) {
            try {
                OfficerAlarmPlayer.triggerStrongVibration(appCtx)
                OfficerAlarmPlayer.playShortAlarmSiren(appCtx)
            } catch (t: Throwable) {
                Log.w(TAG, "Alarm perangkat keras Komando IC gagal dipicu: ${t.message}")
            }
        }

        return posted
    }

    private fun postNotificationSafely(
        appCtx: Context,
        notificationId: Int,
        notification: Notification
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
                nm?.notify(notificationId, notification)
                nm != null
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Gagal mengirim notifikasi primer IC: ${t.message}")
            false
        }
    }

    fun resetForTesting(context: Context) {
        _activePrimaryAlert.value = null
        suppressHardwareAlarmForTesting = false
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }
}
