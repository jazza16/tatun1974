package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.IncidentCommandRepository
import com.example.data.repository.PreparednessEducationRepository
import com.example.model.PreparednessCategory
import com.example.model.PreparednessEducationMessage
import com.example.model.PreparednessNotificationPrefs
import java.util.Calendar
import java.util.TimeZone

/**
 * Pengelola kanal & penyampaian Notifikasi Edukasi Kesiapsiagaan Acak (Mode Warga).
 *
 * Dirancang terpisah total dari kanal Sirene Darurat / Gempa / Triase Merah agar:
 * - Tidak mengganggu ketenangan warga di malam hari (Jam Tenang / Quiet Hours 20:00–08:00 WIB).
 * - Otomatis ditunda sementara apabila BPBD sedang menetapkan status Tanggap Darurat aktif
 *   dengan pembaruan instruksi komando baru (< 6 jam) agar warga fokus pada instruksi darurat.
 * - Menggunakan `BigTextStyle` agar kutipan kesiapsiagaan terbaca penuh, lengkap dengan tombol
 *   "Bagikan" serta deep-link menuju pembaca edukasi penuh di `MainActivity`.
 */
object PreparednessEducationNotificationHelper {

    private const val TAG = "PreparednessEduNotif"

    const val CHANNEL_ID = "sipagar_preparedness_education_v1"
    const val CHANNEL_NAME = "Edukasi Kesiapsiagaan Bencana"
    const val CHANNEL_DESCRIPTION = "Pesan edukasi kesiapsiagaan bencana berkala untuk seluruh masyarakat Kabupaten Mukomuko"

    const val EXTRA_OPEN_PREPAREDNESS_MESSAGE_ID = "EXTRA_OPEN_PREPAREDNESS_MESSAGE_ID"
    private const val NOTIFICATION_ID = 47210
    private const val EMERGENCY_SUPPRESSION_WINDOW_MS = 6L * 60L * 60L * 1000L // 6 jam

    fun initNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return

            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESCRIPTION
                enableLights(true)
                enableVibration(false)
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Memeriksa apakah jam WIB saat ini berada pada rentang jam aktif (bukan jam istirahat malam).
     * Default: aktif pukul 08:00 s.d. 19:59 WIB (`quietEndHourWib = 8`, `quietStartHourWib = 20`).
     */
    fun isWithinActiveHoursWib(
        hourWib: Int,
        prefs: PreparednessNotificationPrefs
    ): Boolean {
        val startActive = prefs.quietEndHourWib.coerceIn(5, 11)
        val stopActive = prefs.quietStartHourWib.coerceIn(17, 23)
        return hourWib in startActive until stopActive
    }

    fun getCurrentHourWib(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
        cal.timeInMillis = nowMs
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    /**
     * Mengevaluasi apakah notifikasi edukasi terjadwal layak dikirim pada waktu `nowMs`:
     * 1. Preferensi warga aktif (`prefs.enabled == true`).
     * 2. Berada pada jam aktif WIB (08:00–20:00 WIB).
     * 3. Jeda minimal sejak pengiriman terakhir telah terpenuhi (`intervalDays * 22 jam` untuk toleransi drift WorkManager).
     * 4. Tidak sedang dalam puncak darurat aktif (status Tanggap Darurat < 6 jam terakhir).
     */
    fun shouldDeliverScheduledNow(
        prefs: PreparednessNotificationPrefs,
        lastDeliveredAtMs: Long,
        isEmergencySuppressionActive: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        hourWib: Int = getCurrentHourWib(nowMs)
    ): Boolean {
        if (!prefs.enabled) return false
        if (!isWithinActiveHoursWib(hourWib, prefs)) return false
        if (isEmergencySuppressionActive) return false

        if (lastDeliveredAtMs <= 0L) return true
        val minIntervalMs = prefs.intervalDays.coerceIn(1, 7).toLong() * 22L * 60L * 60L * 1000L
        return (nowMs - lastDeliveredAtMs) >= minIntervalMs
    }

    /**
     * Memeriksa apakah status Komando Insiden (ICS) sedang Tanggap Darurat dengan pembaruan
     * komando terkini dalam 6 jam terakhir.
     */
    fun isEmergencySuppressionActive(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        return try {
            val activeRecord = IncidentCommandRepository.getInstance(context).incidentCommand.value
            val isTanggapDarurat = activeRecord.status.equals("Tanggap Darurat", ignoreCase = true)
            val isRecentUpdate = activeRecord.updatedAt > 0L &&
                (nowMs - activeRecord.updatedAt) in 0L..EMERGENCY_SUPPRESSION_WINDOW_MS
            isTanggapDarurat && isRecentUpdate
        } catch (e: Throwable) {
            Log.w(TAG, "Pengecekan status darurat ICS dilewati: ${e.message}")
            false
        }
    }

    /**
     * Evaluasi penuh menggunakan repository & status ICS aktual.
     */
    fun shouldDeliverScheduledNow(
        context: Context,
        repository: PreparednessEducationRepository,
        nowMs: Long = System.currentTimeMillis(),
        hourWib: Int = getCurrentHourWib(nowMs)
    ): Boolean {
        return shouldDeliverScheduledNow(
            prefs = repository.notificationPrefs.value,
            lastDeliveredAtMs = repository.getLastDeliveredAtMs(),
            isEmergencySuppressionActive = isEmergencySuppressionActive(context, nowMs),
            nowMs = nowMs,
            hourWib = hourWib
        )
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

    fun buildShareableMessageText(message: PreparednessEducationMessage): String {
        val categoryLabel = PreparednessCategory.fromCode(message.category).label
        val tipLine = if (message.actionTip.isNotBlank()) "\n\nLangkah Aksi: ${message.actionTip}" else ""
        return buildString {
            append("[KESIAPSIAGAAN • $categoryLabel]\n")
            append("${message.title}\n\n")
            append(message.body)
            append(tipLine)
            append("\n\n— SIPAGAR KITA • Pusdalops-PB BPBD Kabupaten Mukomuko")
        }
    }

    /**
     * Menampilkan notifikasi edukasi kesiapsiagaan dengan `BigTextStyle`, tombol Bagikan,
     * dan deep link ke dialog pembaca pesan lengkap di `MainActivity`.
     */
    fun showEducationNotification(
        context: Context,
        message: PreparednessEducationMessage,
        isTestPreview: Boolean = false
    ): Boolean {
        initNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "Izin POST_NOTIFICATIONS belum diberikan; notifikasi edukasi dilewati.")
            return false
        }

        val category = PreparednessCategory.fromCode(message.category)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_PREPAREDNESS_MESSAGE_ID, message.id)
            putExtra("EXTRA_NAVIGATE_TAB", 0)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Pesan Kesiapsiagaan — SIPAGAR KITA BPBD Mukomuko")
            putExtra(Intent.EXTRA_TEXT, buildShareableMessageText(message))
        }
        val chooserIntent = Intent.createChooser(shareIntent, "Bagikan Pesan Kesiapsiagaan").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val sharePendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID + 1,
            chooserIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subTextLabel = buildString {
            append(if (isTestPreview) "Uji Edukasi • " else "Kesiapsiagaan • ")
            append(category.label)
            if (message.isCloudCurated) append(" • Pusdalops")
        }

        val expandedBody = buildString {
            append(message.body)
            if (message.actionTip.isNotBlank()) {
                append("\n\nLangkah Aksi: ")
                append(message.actionTip)
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_bpbd)
            .setColor(0xFFEA580C.toInt())
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setSubText(subTextLabel)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(message.title)
                    .bigText(expandedBody)
                    .setSummaryText("SIPAGAR KITA • BPBD Kabupaten Mukomuko")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_share,
                "Bagikan",
                sharePendingIntent
            )
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException saat menampilkan notifikasi edukasi: ${se.message}")
            false
        } catch (t: Throwable) {
            Log.w(TAG, "Gagal menampilkan notifikasi edukasi: ${t.message}")
            false
        }
    }
}
