package com.example.data.fcm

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
import com.example.data.local.OfficerAuthManager
import com.example.data.sync.OfficerPushNotificationHelper
import com.example.util.SessionManager
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Definisi 8 Notification Channel Android 8+ untuk modul FCM SIPAGAR KITA.
 */
object FcmNotificationChannels {
    const val CH_SOS_CRITICAL = "sos_critical"
    const val CH_LAPORAN_MASUK = "laporan_masuk"
    const val CH_SLA_OVERDUE = "sla_overdue"
    const val CH_PERINGATAN_DINI = "peringatan_dini"
    const val CH_DELEGASI_AKTIF = "delegasi_aktif"
    const val CH_SHIFT_REMINDER = "shift_reminder"
    const val CH_CHECKLIST_FAILED = "checklist_failed"
    const val CH_GBV_DARURAT = "gbv_darurat"

    fun initAllChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notifSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val notifAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channels = listOf(
            // 1. SOS Critical — importance HIGH, bunyi sirene/alarm, getar kuat, bypass DND bila diizinkan
            NotificationChannel(
                CH_SOS_CRITICAL,
                "SOS Darurat Kritis",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Panggilan darurat SOS prioritas tertinggi dengan alarm & getaran kuat"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 200, 600, 200, 800)
                setSound(alarmSound, alarmAttrs)
                setBypassDnd(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
            // 2. Laporan Masuk — importance HIGH, bunyi notifikasi biasa
            NotificationChannel(
                CH_LAPORAN_MASUK,
                "Laporan Warga Masuk",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi laporan bencana baru dari masyarakat"
                enableVibration(true)
                setSound(notifSound, notifAttrs)
            },
            // 3. SLA Overdue — importance HIGH, bunyi peringatan
            NotificationChannel(
                CH_SLA_OVERDUE,
                "Eskalasi SLA >25 Menit",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Peringatan laporan warga yang melewati batas SLA 25 menit"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
                setSound(notifSound, notifAttrs)
            },
            // 4. Peringatan Dini — importance HIGH
            NotificationChannel(
                CH_PERINGATAN_DINI,
                "Peringatan Dini Bencana",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Peringatan dini cuaca ekstrem, gempa, banjir, dan karhutla"
                enableVibration(true)
                setSound(notifSound, notifAttrs)
            },
            // 5. Delegasi Aktif — importance DEFAULT (setara NORMAL)
            NotificationChannel(
                CH_DELEGASI_AKTIF,
                "Delegasi Mandat Aktif",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pemberitahuan mandat delegasi SLA/komando yang aktif"
                setSound(notifSound, notifAttrs)
            },
            // 6. Shift Reminder — importance DEFAULT
            NotificationChannel(
                CH_SHIFT_REMINDER,
                "Pengingat Shift Pusdalops",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pengingat pengisian checklist awal shift dan serah terima"
                setSound(notifSound, notifAttrs)
            },
            // 7. Checklist Failed — importance DEFAULT (setara NORMAL)
            NotificationChannel(
                CH_CHECKLIST_FAILED,
                "Temuan Checklist Kesiapan",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pemberitahuan temuan gagal pada checklist kesiapan harian"
                setSound(notifSound, notifAttrs)
            },
            // 8. GBV Darurat — importance HIGH, SILENT (tanpa suara/getar) untuk perlindungan korban
            NotificationChannel(
                CH_GBV_DARURAT,
                "Perlindungan Darurat (Senyap)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Peringatan perlindungan sensitif secara senyap demi keamanan"
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_SECRET
            }
        )

        channels.forEach { nm.createNotificationChannel(it) }
    }

    fun resolveChannelId(type: String): String = when (type.uppercase(Locale.ROOT)) {
        "SOS" -> CH_SOS_CRITICAL
        "LAPORAN_WARGA" -> CH_LAPORAN_MASUK
        "SLA_OVERDUE" -> CH_SLA_OVERDUE
        "PERINGATAN_DINI" -> CH_PERINGATAN_DINI
        "DELEGASI_AKTIF" -> CH_DELEGASI_AKTIF
        "SHIFT_REMINDER" -> CH_SHIFT_REMINDER
        "CHECKLIST_FAILED" -> CH_CHECKLIST_FAILED
        "GBV_DARURAT" -> CH_GBV_DARURAT
        else -> CH_LAPORAN_MASUK
    }
}

/**
 * Service FCM additive untuk modul `com.example.data.fcm`:
 * - Mendaftarkan & menyinkronkan token baru ke Room + Firestore (`fcm_tokens`).
 * - Mem-parsing payload terstruktur (`type`, `title`, `body`, `priority`, `deepLink`, `incidentId`, `extra`).
 * - Memilih channel yang sesuai (termasuk `gbv_darurat` senyap) dan menyusun deep link internal.
 * - Mengirim broadcast internal ter-scope package agar UI foreground dapat merespons bila diinginkan.
 */
class SipagarFcmService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM", "Token baru: $token")
        Log.i(TAG, "FCM token baru diterima: ${token.take(12)}...")
        OfficerPushNotificationHelper.handleLegacyOnNewToken(applicationContext, token)
        FcmTokenManager.onNewTokenReceivedAsync(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val rawType = data["type"]?.trim()?.uppercase(Locale.ROOT).orEmpty()

        // Delegasikan payload legacy (IC Command, Background Alert Sync, Triase Pewarnaan, Laporan Warga)
        // ke helper resmi agar tidak ada fitur lama yang hilang saat service FCM disatukan.
        if (rawType !in STRUCTURED_FCM_TYPES) {
            if (OfficerPushNotificationHelper.handleLegacyRemoteMessage(applicationContext, message)) {
                return
            }
        }

        val type = rawType.ifEmpty { "LAPORAN_WARGA" }
        val priority = data["priority"]?.trim()?.uppercase(Locale.ROOT).orEmpty().ifEmpty { "NORMAL" }
        val incidentId = data["incidentId"]?.trim().orEmpty()
            .ifEmpty { data["reportId"]?.trim().orEmpty() }
        val extra = data["extra"]?.trim().orEmpty()
        val deepLink = data["deepLink"]?.trim().orEmpty().ifEmpty {
            defaultDeepLinkFor(type, incidentId)
        }

        val isGbv = type == "GBV_DARURAT"
        val title = if (isGbv) {
            "Pembaruan Layanan Internal"
        } else {
            data["title"]?.takeIf { it.isNotBlank() }
                ?: message.notification?.title?.takeIf { it.isNotBlank() }
                ?: defaultTitleFor(type)
        }
        val body = if (isGbv) {
            "Terdapat pembaruan status yang perlu ditinjau di aplikasi."
        } else {
            data["body"]?.takeIf { it.isNotBlank() }
                ?: message.notification?.body?.takeIf { it.isNotBlank() }
                ?: "Ketuk untuk membuka detail di SIPAGAR KITA."
        }

        Log.d("FCM", "Message received: type=$type, title=$title")

        val officerNip = runCatching {
            OfficerAuthManager(applicationContext).getOfficerBadgeId()
                .ifBlank { SessionManager(applicationContext).getNipPetugas() }
        }.getOrDefault("")
        serviceScope.launch {
            FcmAuditLogger.logMessageReceived(applicationContext, officerNip, type)
        }

        // Delegate ke UI foreground via package-scoped broadcast
        runCatching {
            val fgIntent = Intent(ACTION_FCM_FOREGROUND_EVENT).apply {
                setPackage(packageName)
                putExtra(EXTRA_TYPE, type)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_PRIORITY, priority)
                putExtra(EXTRA_DEEP_LINK, deepLink)
                putExtra(EXTRA_INCIDENT_ID, incidentId)
                putExtra(EXTRA_PAYLOAD_JSON, extra)
            }
            sendBroadcast(fgIntent)
        }

        FcmNotificationChannels.initAllChannels(applicationContext)
        val notifId = ("fcm_${type}_${incidentId.ifBlank { System.currentTimeMillis().toString() }}").hashCode()
        val notification = buildNotification(
            notifId = notifId,
            type = type,
            priority = priority,
            title = title,
            body = body,
            deepLink = deepLink,
            incidentId = incidentId,
            extra = extra
        ) ?: return

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(notifId, notification)
        }.onFailure { e ->
            Log.w(TAG, "Gagal menampilkan notifikasi FCM ($type): ${e.message}")
        }
    }

    internal fun getChannelForType(type: String): String =
        FcmNotificationChannels.resolveChannelId(type)

    private fun buildNotification(
        notifId: Int,
        type: String,
        priority: String,
        title: String,
        body: String,
        deepLink: String,
        incidentId: String,
        extra: String
    ): Notification? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.d(TAG, "Izin POST_NOTIFICATIONS belum diberikan; notifikasi FCM '$type' dilewati.")
                return null
            }
        }

        val channelId = getChannelForType(type)
        val isSilent = channelId == FcmNotificationChannels.CH_GBV_DARURAT
        val isCritical = channelId == FcmNotificationChannels.CH_SOS_CRITICAL || priority == "HIGH"

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = runCatching { Uri.parse(deepLink) }.getOrNull()
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TYPE, type)
            putExtra(EXTRA_DEEP_LINK, deepLink)
            putExtra(EXTRA_INCIDENT_ID, incidentId)
            putExtra(EXTRA_PAYLOAD_JSON, extra)
            putExtra("EXTRA_NAVIGATE_TAB", defaultTabIndexFor(type))
        }

        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setColor(resolveAccentColor(type))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(
                when {
                    isSilent -> NotificationCompat.PRIORITY_HIGH
                    isCritical -> NotificationCompat.PRIORITY_HIGH
                    else -> NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setVisibility(
                if (isSilent) NotificationCompat.VISIBILITY_SECRET
                else NotificationCompat.VISIBILITY_PUBLIC
            )

        if (isSilent) {
            builder.setSilent(true)
        } else if (channelId == FcmNotificationChannels.CH_SOS_CRITICAL) {
            builder.setCategory(NotificationCompat.CATEGORY_ALARM)
        }

        return builder.build()
    }

    private fun resolveAccentColor(type: String): Int = when (type) {
        "SOS" -> 0xFFDC2626.toInt()
        "LAPORAN_WARGA" -> 0xFFEA580C.toInt()
        "SLA_OVERDUE" -> 0xFFB91C1C.toInt()
        "PERINGATAN_DINI" -> 0xFFD97706.toInt()
        "DELEGASI_AKTIF" -> 0xFF0284C7.toInt()
        "SHIFT_REMINDER" -> 0xFF0EA5E9.toInt()
        "CHECKLIST_FAILED" -> 0xFFF59E0B.toInt()
        "GBV_DARURAT" -> 0xFF475569.toInt()
        else -> 0xFF0284C7.toInt()
    }

    private fun defaultDeepLinkFor(type: String, incidentId: String): String {
        val suffix = if (incidentId.isNotBlank()) "/$incidentId" else ""
        return when (type) {
            "SOS" -> "sipagar://sos$suffix"
            "LAPORAN_WARGA" -> "sipagar://laporan$suffix"
            "SLA_OVERDUE" -> "sipagar://sla$suffix"
            "PERINGATAN_DINI" -> "sipagar://ews$suffix"
            "DELEGASI_AKTIF" -> "sipagar://delegasi$suffix"
            "SHIFT_REMINDER" -> "sipagar://shift/serah-terima"
            "CHECKLIST_FAILED" -> "sipagar://checklist$suffix"
            "GBV_DARURAT" -> "sipagar://gbv$suffix"
            else -> "sipagar://home"
        }
    }

    private fun defaultTabIndexFor(type: String): Int = when (type) {
        "SOS", "LAPORAN_WARGA", "SLA_OVERDUE", "DELEGASI_AKTIF", "SHIFT_REMINDER", "CHECKLIST_FAILED", "GBV_DARURAT" -> 1
        "PERINGATAN_DINI" -> 5
        else -> 0
    }

    private fun defaultTitleFor(type: String): String = when (type) {
        "SOS" -> "SOS Darurat Masuk"
        "LAPORAN_WARGA" -> "Laporan Warga Baru"
        "SLA_OVERDUE" -> "Eskalasi SLA >25 Menit"
        "PERINGATAN_DINI" -> "Peringatan Dini Bencana"
        "DELEGASI_AKTIF" -> "Delegasi Mandat Aktif"
        "SHIFT_REMINDER" -> "Pengingat Shift Pusdalops"
        "CHECKLIST_FAILED" -> "Temuan Checklist Kesiapan"
        else -> "Notifikasi SIPAGAR KITA"
    }

    companion object {
        private const val TAG = "SipagarFcmService"
        const val ACTION_FCM_FOREGROUND_EVENT = "com.example.data.fcm.FOREGROUND_EVENT"
        const val EXTRA_TYPE = "fcm_type"
        const val EXTRA_TITLE = "fcm_title"
        const val EXTRA_BODY = "fcm_body"
        const val EXTRA_PRIORITY = "fcm_priority"
        const val EXTRA_DEEP_LINK = "fcm_deep_link"
        const val EXTRA_INCIDENT_ID = "fcm_incident_id"
        const val EXTRA_PAYLOAD_JSON = "fcm_extra"

        val STRUCTURED_FCM_TYPES: Set<String> = setOf(
            "SOS",
            "LAPORAN_WARGA",
            "SLA_OVERDUE",
            "PERINGATAN_DINI",
            "DELEGASI_AKTIF",
            "SHIFT_REMINDER",
            "CHECKLIST_FAILED",
            "GBV_DARURAT"
        )
    }
}
