package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.model.EOfficeMailRecord

/**
 * Helper notifikasi lokal berprioritas tinggi untuk modul Kesekretariatan (E-Office).
 * Memberi tahu petugas penerima disposisi secara real-time saat Manajer / Sekretaris / Kalak
 * menerbitkan disposisi baru pada koleksi `incoming_mails`.
 */
object EOfficeNotificationHelper {

    const val CHANNEL_ID = "bpbd_eoffice_disposition_channel"
    private const val CHANNEL_NAME = "Disposisi Surat Kesekretariatan (E-Office)"
    private const val NOTIFICATION_ID_BASE = 9400
    private const val PREFS_NAME = "bpbd_eoffice_notif_prefs"
    private const val KEY_NOTIFIED_DISPOSITION_KEYS = "notified_disposition_keys"

    fun initNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi penerimaan disposisi surat masuk bagi petugas BPBD Kabupaten Mukomuko"
                enableVibration(true)
                setShowBadge(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun wasDispositionNotified(context: Context, recipientNip: String, mailId: String, disposisiAtMillis: Long): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_NOTIFIED_DISPOSITION_KEYS, emptySet()) ?: emptySet()
        val key = "${recipientNip.trim().lowercase()}|${mailId.trim()}|$disposisiAtMillis"
        return existing.contains(key)
    }

    fun markDispositionNotified(context: Context, recipientNip: String, mailId: String, disposisiAtMillis: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_NOTIFIED_DISPOSITION_KEYS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val key = "${recipientNip.trim().lowercase()}|${mailId.trim()}|$disposisiAtMillis"
        existing.add(key)
        // Retain up to 200 recent keys
        val trimmed = if (existing.size > 200) existing.toList().takeLast(200).toSet() else existing
        prefs.edit().putStringSet(KEY_NOTIFIED_DISPOSITION_KEYS, trimmed).apply()
    }

    fun sendDispositionNotification(
        context: Context,
        mail: EOfficeMailRecord,
        recipientNip: String = mail.disposisiPenerimaNip
    ) {
        markDispositionNotified(context, recipientNip, mail.id, mail.disposisiAtMillis)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        initNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_NAVIGATE_TAB", 1)
            putExtra("EXTRA_OPEN_EOFFICE_MAIL_ID", mail.id)
        }

        val notifId = NOTIFICATION_ID_BASE + ((mail.id.hashCode() and 0x7FFF) % 500)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val recipientName = mail.disposisiPenerimaNama.ifBlank { "Petugas" }
        val sender = mail.pengirimTujuan.ifBlank { "Instansi Pengirim" }
        val summary = "Surat No. ${mail.nomorSurat} • ${mail.perihal}"
        val detail = buildString {
            appendLine("Penerima Disposisi: $recipientName")
            if (mail.disposisiPenerimaNip.isNotBlank()) {
                appendLine("NIP Penerima: ${mail.disposisiPenerimaNip}")
            }
            appendLine("Dari: $sender")
            appendLine("Perihal: ${mail.perihal}")
            appendLine("Instruksi: ${mail.disposisiInstruksi}")
            if (mail.disposisiBy.isNotBlank()) {
                append("Oleh: ${mail.disposisiBy}")
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("Disposisi Surat Masuk: ${mail.nomorSurat}")
            .setContentText("$recipientName — $summary")
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted
        }
    }

    private const val KEY_NOTIFIED_TTE_KEYS = "notified_tte_workflow_keys"

    fun wasTteEventNotified(context: Context, nip: String, requestId: String, status: String, tsMillis: Long): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_NOTIFIED_TTE_KEYS, emptySet()) ?: emptySet()
        val key = "${nip.trim().lowercase()}|${requestId.trim()}|${status.trim().uppercase()}|$tsMillis"
        return existing.contains(key)
    }

    fun markTteEventNotified(context: Context, nip: String, requestId: String, status: String, tsMillis: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_NOTIFIED_TTE_KEYS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val key = "${nip.trim().lowercase()}|${requestId.trim()}|${status.trim().uppercase()}|$tsMillis"
        existing.add(key)
        val trimmed = if (existing.size > 200) existing.toList().takeLast(200).toSet() else existing
        prefs.edit().putStringSet(KEY_NOTIFIED_TTE_KEYS, trimmed).apply()
    }

    private fun shouldSuppressTteRequestNotification(
        context: Context,
        signatoryNip: String,
        request: com.example.model.SignatureRequestRecord? = null
    ): Boolean {
        val auth = com.example.data.local.OfficerAuthManager(context)
        val isPureSystemAdmin = auth.isAdminTteNotificationExcludedSession()
        if (isPureSystemAdmin) {
            return true
        }
        val normalizedTarget = com.example.model.SignatureRequestRecord.normalizeNip(signatoryNip)
        if (normalizedTarget.isBlank()) {
            return true
        }
        if (auth.isOfficerLoggedIn()) {
            val activeNip = com.example.model.SignatureRequestRecord.normalizeNip(auth.getOfficerBadgeId())
            val activeRole = auth.getOfficerRole().trim()
            if (activeNip.isNotBlank() && !activeNip.equals(normalizedTarget, ignoreCase = true)) {
                return true
            }
            if (request != null && activeNip.isNotBlank()) {
                val effectiveReq = if (request.targetSignatory.isBlank()) {
                    request.copy(targetSignatory = normalizedTarget)
                } else {
                    request
                }
                if (!effectiveReq.isIntendedForSignatorySession(
                        activeNip = activeNip,
                        activeRole = activeRole,
                        isPureSystemAdminSession = isPureSystemAdmin
                    )
                ) {
                    return true
                }
            }
        }
        return false
    }

    fun sendTtePendingNotification(
        context: Context,
        pendingCount: Int,
        latestRequest: com.example.model.SignatureRequestRecord,
        signatoryNip: String
    ) {
        if (shouldSuppressTteRequestNotification(context, signatoryNip, latestRequest)) {
            return
        }
        markTteEventNotified(
            context,
            signatoryNip,
            latestRequest.id,
            latestRequest.status,
            latestRequest.timestampMillis
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        initNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_NAVIGATE_TAB", 1)
            putExtra("EXTRA_OPEN_TTE_INBOX", true)
            putExtra("EXTRA_OPEN_TTE_REQUEST_ID", latestRequest.id)
        }
        val notifId = 9800 + ((latestRequest.id.hashCode() and 0x7FFF) % 400)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val headline = "Anda memiliki $pendingCount dokumen yang menunggu TTE."
        val detail = buildString {
            appendLine(headline)
            appendLine("Dokumen: ${latestRequest.docTitle}")
            if (latestRequest.nomorSurat.isNotBlank()) appendLine("Nomor: ${latestRequest.nomorSurat}")
            append("Diajukan oleh: ${latestRequest.requestedByName.ifBlank { latestRequest.requestedBy }}")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Permintaan Persetujuan TTE QR")
            .setContentText(headline)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
        }
    }

    fun sendTteResultNotification(
        context: Context,
        request: com.example.model.SignatureRequestRecord,
        operatorNip: String
    ) {
        val ts = if (request.isApproved) request.approvedAtMillis else request.rejectedAtMillis
        markTteEventNotified(context, operatorNip, request.id, request.status, ts)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        initNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_NAVIGATE_TAB", 1)
            putExtra("EXTRA_OPEN_EOFFICE_MAIL_ID", request.mailId)
        }
        val notifId = 9900 + ((request.id.hashCode() and 0x7FFF) % 400)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (request.isApproved) {
            "TTE Berhasil Ditandatangani: ${request.nomorSurat.ifBlank { request.docTitle }}"
        } else {
            "Pengajuan TTE Ditolak: ${request.nomorSurat.ifBlank { request.docTitle }}"
        }
        val signerLabel = request.targetSignatoryName.ifBlank { request.targetSignatory }
        val summary = if (request.isApproved) {
            "Disetujui & dibubuhi QR Code TTE oleh $signerLabel. PDF baru siap diunduh."
        } else {
            "Ditolak oleh $signerLabel. Alasan: ${request.rejectionReason.ifBlank { "-" }}"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${request.docTitle}\n$summary"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
        }
    }

    private const val KEY_NOTIFIED_TTE_SLA_REMINDER_KEYS = "notified_tte_sla_reminder_keys"

    private fun todayDateTag(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return sdf.format(java.util.Date(nowMillis))
    }

    fun wasTteSlaReminderSentToday(
        context: Context,
        signatoryNip: String,
        requestId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_NOTIFIED_TTE_SLA_REMINDER_KEYS, emptySet()) ?: emptySet()
        val key = "${signatoryNip.trim().lowercase()}|${requestId.trim()}|${todayDateTag(nowMillis)}"
        return existing.contains(key)
    }

    fun markTteSlaReminderSentToday(
        context: Context,
        signatoryNip: String,
        requestId: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_NOTIFIED_TTE_SLA_REMINDER_KEYS, emptySet())?.toMutableSet()
            ?: mutableSetOf()
        val key = "${signatoryNip.trim().lowercase()}|${requestId.trim()}|${todayDateTag(nowMillis)}"
        existing.add(key)
        val trimmed = if (existing.size > 200) existing.toList().takeLast(200).toSet() else existing
        prefs.edit().putStringSet(KEY_NOTIFIED_TTE_SLA_REMINDER_KEYS, trimmed).apply()
    }

    /**
     * Mengirim pengingat (reminder) otomatis kepada ASN/Pejabat penandatangan jika terdapat dokumen
     * yang belum ditandatangani (PENDING) melebihi batas SLA 24 jam.
     */
    fun sendTteSlaOverdueReminderNotification(
        context: Context,
        overdueRequests: List<com.example.model.SignatureRequestRecord>,
        signatoryNip: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (overdueRequests.isEmpty() || signatoryNip.isBlank()) return false
        if (shouldSuppressTteRequestNotification(context, signatoryNip)) return false
        val intendedOverdueRequests = overdueRequests.filterNot { req ->
            shouldSuppressTteRequestNotification(context, signatoryNip, req)
        }
        if (intendedOverdueRequests.isEmpty()) return false
        val unreminded = intendedOverdueRequests.filter { req ->
            !wasTteSlaReminderSentToday(context, signatoryNip, req.id, nowMillis)
        }
        if (unreminded.isEmpty()) return false

        unreminded.forEach { req ->
            markTteSlaReminderSentToday(context, signatoryNip, req.id, nowMillis)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        initNotificationChannel(context)

        val oldest = unreminded.minByOrNull { it.submittedAtMillis } ?: unreminded.first()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_NAVIGATE_TAB", 1)
            putExtra("EXTRA_OPEN_TTE_INBOX", true)
            putExtra("EXTRA_OPEN_TTE_REQUEST_ID", oldest.id)
        }
        val notifId = 9750 + ((signatoryNip.hashCode() and 0x7FFF) % 50)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val count = overdueRequests.size
        val headline = "Pengingat SLA (> 24 Jam): $count dokumen belum di-TTE."
        val detail = buildString {
            appendLine(headline)
            appendLine("Dokumen terlama: ${oldest.docTitle}")
            appendLine("Status waktu: ${oldest.formatRelativeSubmittedTime(nowMillis)} (${oldest.formatSlaStatusLabel(nowMillis)})")
            append("Buka Kotak Masuk TTE & selesaikan verifikasi Biometrik/PIN untuk menandatangani.")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Pengingat TTE Melewati Batas 24 Jam")
            .setContentText(headline)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

