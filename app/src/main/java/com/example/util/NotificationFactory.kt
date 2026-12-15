package com.example.util

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import com.example.R

/**
 * Factory pusat pembuatan notifikasi terstandarisasi untuk aplikasi SIPAGAR KITA.
 * Menggunakan gaya standar Android agar hanya 1 logo aplikasi utuh (24dp) tampil di header kiri atas
 * dan siluet putih di status bar tanpa duplikasi logo pada isi notifikasi.
 */
object NotificationFactory {

    fun buildStandardNotification(
        context: Context,
        channelId: String,
        title: String,
        message: String
    ): Notification {
        val appCtx = context.applicationContext
        return NotificationCompat.Builder(appCtx, channelId)
            .setSmallIcon(R.drawable.ic_stat_bpbd)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .build()
    }
}
