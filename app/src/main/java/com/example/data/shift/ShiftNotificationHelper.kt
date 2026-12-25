package com.example.data.shift

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.training.SandboxTrainingManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Helper notifikasi lokal & penjadwalan pengingat WorkManager untuk modul Manajemen Shift Pusdalops:
 * 1. Pengingat checklist AWAL_SHIFT (5 menit setelah shift dimulai bila belum diisi).
 * 2. Pengingat serah terima shift (15 menit sebelum jam selesai shift).
 * 3. Peringatan Manajer/Kalaksa bila checklist tersimpan dengan temuan gagal.
 * 4. Notifikasi eskalasi SLA 25 menit yang diarahkan ke petugas shift aktif (atau fallback Manajer/Kalaksa).
 */
object ShiftNotificationHelper {
    private const val TAG = "ShiftNotificationHelper"
    const val CHANNEL_ID = "shift_pusdalops_channel"
    private const val CHANNEL_NAME = "Manajemen Shift Pusdalops"
    private const val CHANNEL_DESC = "Pengingat checklist kesiapan, serah terima shift, dan eskalasi SLA"

    const val KEY_SHIFT_ID = "shift_id"
    const val KEY_REMINDER_TYPE = "reminder_type"
    const val TYPE_CHECKLIST_REMINDER = "CHECKLIST_REMINDER"
    const val TYPE_HANDOVER_REMINDER = "HANDOVER_REMINDER"

    private const val CHECKLIST_DELAY_MIN = 5L
    private const val HANDOVER_BEFORE_END_MS = 15L * 60L * 1000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC
                    enableVibration(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun showLocalNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        isUrgent: Boolean = false
    ) {
        val appCtx = context.applicationContext ?: context
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.d(TAG, "Izin POST_NOTIFICATIONS belum diberikan; notifikasi '$title' dilewati.")
                return
            }
        }

        ensureChannel(appCtx)
        val iconRes = if (isUrgent) {
            android.R.drawable.ic_dialog_alert
        } else {
            android.R.drawable.ic_dialog_info
        }

        val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
            .setSmallIcon(iconRes)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(if (isUrgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(appCtx).notify(notificationId, notification)
        }.onFailure { e ->
            Log.w(TAG, "Gagal menampilkan notifikasi '$title': ${e.message}")
        }
    }

    fun scheduleShiftReminders(context: Context, shift: PUSShiftsEntity) {
        val appCtx = context.applicationContext ?: context
        val wm = runCatching { WorkManager.getInstance(appCtx) }.getOrNull() ?: return

        // 1. Pengingat checklist AWAL_SHIFT (+5 menit)
        val checklistWork = OneTimeWorkRequestBuilder<ShiftReminderWorker>()
            .setInitialDelay(CHECKLIST_DELAY_MIN, TimeUnit.MINUTES)
            .setInputData(
                Data.Builder()
                    .putString(KEY_SHIFT_ID, shift.shiftId)
                    .putString(KEY_REMINDER_TYPE, TYPE_CHECKLIST_REMINDER)
                    .build()
            )
            .build()

        wm.enqueueUniqueWork(
            checklistWorkName(shift.shiftId),
            ExistingWorkPolicy.REPLACE,
            checklistWork
        )

        // 2. Pengingat serah terima (15 menit sebelum jam selesai)
        val now = System.currentTimeMillis()
        val handoverDelayMs = shift.jamSelesai - HANDOVER_BEFORE_END_MS - now
        if (handoverDelayMs > 0L) {
            val handoverWork = OneTimeWorkRequestBuilder<ShiftReminderWorker>()
                .setInitialDelay(handoverDelayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    Data.Builder()
                        .putString(KEY_SHIFT_ID, shift.shiftId)
                        .putString(KEY_REMINDER_TYPE, TYPE_HANDOVER_REMINDER)
                        .build()
                )
                .build()

            wm.enqueueUniqueWork(
                handoverWorkName(shift.shiftId),
                ExistingWorkPolicy.REPLACE,
                handoverWork
            )
        }
    }

    fun cancelShiftReminders(context: Context, shiftId: String) {
        val appCtx = context.applicationContext ?: context
        val wm = runCatching { WorkManager.getInstance(appCtx) }.getOrNull() ?: return
        wm.cancelUniqueWork(checklistWorkName(shiftId))
        wm.cancelUniqueWork(handoverWorkName(shiftId))
    }

    fun notifyChecklistFailed(
        context: Context,
        shift: PUSShiftsEntity,
        warnings: List<String>
    ) {
        val summary = if (warnings.isEmpty()) {
            "Terdapat item kesiapan yang belum memenuhi standar."
        } else {
            warnings.joinToString(separator = "; ")
        }
        val title = "Peringatan Checklist Shift ${shift.shiftType} (Manajer/Kalaksa)"
        val body = "Petugas ${shift.petugasName} (${shift.petugasNip}) melaporkan temuan gagal: $summary"
        showLocalNotification(
            context = context,
            notificationId = ("chk_${shift.shiftId}").hashCode(),
            title = title,
            message = body,
            isUrgent = true
        )
    }

    fun notifySlaEscalation(
        context: Context,
        reportId: String,
        activeShift: PUSShiftsEntity?
    ) {
        val targetLabel = if (activeShift != null) {
            "Petugas Shift ${activeShift.shiftType}: ${activeShift.petugasName} (${activeShift.petugasNip})"
        } else {
            "Fallback Manajer/Kalaksa (tidak ada shift aktif)"
        }
        showLocalNotification(
            context = context,
            notificationId = ("sla_$reportId").hashCode(),
            title = "Eskalasi SLA >25 Menit",
            message = "Laporan #$reportId melewati batas SLA 25 menit. Diteruskan ke: $targetLabel.",
            isUrgent = true
        )
    }

    private fun checklistWorkName(shiftId: String) = "SHIFT_CHECKLIST_REMINDER_$shiftId"
    private fun handoverWorkName(shiftId: String) = "SHIFT_HANDOVER_REMINDER_$shiftId"
}

class ShiftReminderWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (SandboxTrainingManager.isSandboxModeActive()) {
            return@withContext Result.success()
        }
        val shiftId = inputData.getString(ShiftNotificationHelper.KEY_SHIFT_ID)
            ?.trim()
            .orEmpty()
        val type = inputData.getString(ShiftNotificationHelper.KEY_REMINDER_TYPE)
            ?.trim()
            .orEmpty()
        if (shiftId.isEmpty() || type.isEmpty()) {
            return@withContext Result.success()
        }

        try {
            val shiftDao = AppDatabase.getInstance(appContext).shiftDao()
            val shift = shiftDao.getShiftById(shiftId) ?: return@withContext Result.success()
            if (shift.status != ShiftStatus.AKTIF) {
                return@withContext Result.success()
            }

            when (type) {
                ShiftNotificationHelper.TYPE_CHECKLIST_REMINDER -> {
                    val checklists = shiftDao.getChecklistsByShiftFlow(shiftId).first()
                    val hasAwal = checklists.any {
                        it.checklistType.equals(ShiftManager.CHECKLIST_AWAL, ignoreCase = true)
                    }
                    if (!hasAwal) {
                        ShiftNotificationHelper.showLocalNotification(
                            context = appContext,
                            notificationId = ("rem_awal_$shiftId").hashCode(),
                            title = "Pengingat Checklist Awal Shift",
                            message = "Shift ${shift.shiftType} (${shift.petugasName}) belum mengisi checklist AWAL_SHIFT setelah 5 menit bertugas.",
                            isUrgent = true
                        )
                    }
                }
                ShiftNotificationHelper.TYPE_HANDOVER_REMINDER -> {
                    if (!shift.isSerahTerimaDone) {
                        val hasPerm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                appContext,
                                android.Manifest.permission.POST_NOTIFICATIONS
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        } else {
                            true
                        }
                        if (hasPerm) {
                            com.example.data.fcm.FcmNotificationChannels.initAllChannels(appContext)
                            val deepLink = "sipagar://shift/serah-terima"
                            val launchIntent = android.content.Intent(appContext, com.example.MainActivity::class.java).apply {
                                action = android.content.Intent.ACTION_VIEW
                                data = android.net.Uri.parse(deepLink)
                                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
                                putExtra(com.example.data.fcm.SipagarFcmService.EXTRA_TYPE, "SHIFT_REMINDER")
                                putExtra(com.example.data.fcm.SipagarFcmService.EXTRA_DEEP_LINK, deepLink)
                                putExtra(com.example.data.fcm.SipagarFcmService.EXTRA_INCIDENT_ID, shiftId)
                            }
                            val notifId = ("rem_handover_$shiftId").hashCode()
                            val pendingIntent = android.app.PendingIntent.getActivity(
                                appContext,
                                notifId,
                                launchIntent,
                                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                            )
                            val notif = androidx.core.app.NotificationCompat.Builder(
                                appContext,
                                com.example.data.fcm.FcmNotificationChannels.CH_SHIFT_REMINDER
                            )
                                .setSmallIcon(android.R.drawable.ic_dialog_info)
                                .setColor(0xFF0EA5E9.toInt())
                                .setContentTitle("Shift Segera Berakhir")
                                .setContentText("15 menit lagi. Segera lakukan serah terima.")
                                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
                                .setAutoCancel(true)
                                .setContentIntent(pendingIntent)
                                .build()
                            runCatching {
                                androidx.core.app.NotificationManagerCompat.from(appContext).notify(notifId, notif)
                            }
                        }
                    }
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ShiftReminderWorker", "Gagal memproses pengingat shift ($type): ${e.message}")
            Result.retry()
        }
    }
}
