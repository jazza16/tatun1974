package com.example.data.fcm

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Utility pengujian & diagnostik FCM untuk SIPAGAR KITA:
 * 1. Mengirim permintaan uji push FCM melalui Cloud Function HTTP `sendTestFcmNotification`.
 * 2. Memicu smoke-test lokal untuk seluruh 8 channel notifikasi Android 8+.
 */
object FcmTestHelper {
    private const val TAG = "FcmTestHelper"
    private const val FUNCTIONS_REGION = "asia-southeast2"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    suspend fun sendTestFcmViaCloudFunction(
        context: Context,
        type: String = "SOS",
        title: String = "Test SOS",
        body: String = "Test dari Aplikasi SIPAGAR KITA"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext ?: context
            val fcmToken = FcmTokenManager.getLastRegisteredToken(appCtx)
                ?: return@withContext Result.failure(
                    IllegalStateException("Token FCM belum tersedia. Periksa koneksi atau status FCM.")
                )

            val user = FirebaseAuth.getInstance().currentUser
                ?: return@withContext Result.failure(
                    IllegalStateException("Pengguna belum terautentikasi Firebase.")
                )
            val idToken = user.getIdToken(false).await().token
                ?: return@withContext Result.failure(
                    IllegalStateException("Gagal memperoleh Firebase ID Token.")
                )

            val projectId = FirebaseApp.getInstance().options.projectId ?: "jazzakallah"
            val url = "https://$FUNCTIONS_REGION-$projectId.cloudfunctions.net/sendTestFcmNotification"

            val jsonBody = JSONObject().apply {
                put("fcmToken", fcmToken)
                put("type", type.trim().uppercase(Locale.ROOT))
                put("title", title)
                put("body", body)
            }.toString()

            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $idToken")
                .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("HTTP ${response.code}: $raw")
                    )
                }
                Log.d("FCM", "Test FCM dikirim: $raw")
                Result.success(raw)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengirim uji FCM: ${e.message}")
            Result.failure(e)
        }
    }

    fun triggerLocalChannelSmokeTest(
        context: Context,
        type: String,
        title: String,
        body: String
    ): Boolean {
        val appCtx = context.applicationContext ?: context
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        FcmNotificationChannels.initAllChannels(appCtx)
        val cleanType = type.trim().uppercase(Locale.ROOT)
        val channelId = FcmNotificationChannels.resolveChannelId(cleanType)
        val isSilent = channelId == FcmNotificationChannels.CH_GBV_DARURAT
        val deepLink = "sipagar://${cleanType.lowercase(Locale.ROOT)}/test"

        val intent = Intent(appCtx, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(deepLink)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(SipagarFcmService.EXTRA_TYPE, cleanType)
            putExtra(SipagarFcmService.EXTRA_DEEP_LINK, deepLink)
            putExtra(SipagarFcmService.EXTRA_INCIDENT_ID, "TEST-001")
        }
        val notifId = ("fcm_test_$cleanType").hashCode()
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appCtx, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(
                if (channelId == FcmNotificationChannels.CH_DELEGASI_AKTIF ||
                    channelId == FcmNotificationChannels.CH_SHIFT_REMINDER ||
                    channelId == FcmNotificationChannels.CH_CHECKLIST_FAILED
                ) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
        if (isSilent) {
            builder.setSilent(true)
        }

        return runCatching {
            NotificationManagerCompat.from(appCtx).notify(notifId, builder.build())
            Log.d("FCM", "Local channel smoke test: type=$cleanType, channel=$channelId")
            true
        }.getOrDefault(false)
    }
}
