package com.example.data.fcm

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale

/**
 * Klien HTTP additive untuk mengirim permintaan uji push FCM melalui Supabase Edge Function
 * (`fcm-push`) sebagai pengganti Firebase Cloud Functions pada paket Spark (tanpa Blaze).
 *
 * Menggunakan `HttpURLConnection` + `org.json` bawaan Android tanpa dependency tambahan.
 * Tidak pernah mencetak `edgeSecret` atau token perangkat mentah ke log.
 */
object SupabaseFcmPushClient {
    private const val TAG = "SupabaseFcmPush"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val HEADER_SECRET = "x-sipagar-secret"
    private const val PLACEHOLDER_SECRET = "YOUR_EDGE_FCM_SECRET"
    private const val PLACEHOLDER_URL = "YOUR_SUPABASE_URL"

    const val DEFAULT_OFFICER_TOPIC = "bpbd_officer_alerts"
    const val ERROR_SECRET_MISSING = "EDGE_FCM_SECRET belum dikonfigurasi di AI Studio Secrets."

    /**
     * Memetakan label/tipe channel UI Diagnostik FCM ke kode channel backend Supabase `fcm-push`.
     */
    val CHANNEL_UI_TO_BACKEND: Map<String, String> = mapOf(
        "SOS Kritis" to "sos_critical",
        "Laporan Warga" to "citizen_report",
        "SLA >25 Menit" to "sla_overdue",
        "Peringatan Dini" to "early_warning",
        "Delegasi Mandat" to "delegation",
        "Pengingat Shift" to "shift_reminder",
        "Checklist Gagal" to "checklist_failed",
        "GBV (Senyap)" to "gbv_silent"
    )

    private val TYPE_TO_BACKEND: Map<String, String> = mapOf(
        "SOS" to "sos_critical",
        "LAPORAN_WARGA" to "citizen_report",
        "SLA_OVERDUE" to "sla_overdue",
        "PERINGATAN_DINI" to "early_warning",
        "DELEGASI_AKTIF" to "delegation",
        "SHIFT_REMINDER" to "shift_reminder",
        "CHECKLIST_FAILED" to "checklist_failed",
        "GBV_DARURAT" to "gbv_silent"
    )

    fun mapChannelToBackend(labelOrType: String): String {
        val trimmed = labelOrType.trim()
        CHANNEL_UI_TO_BACKEND[trimmed]?.let { return it }
        TYPE_TO_BACKEND[trimmed.uppercase(Locale.ROOT)]?.let { return it }
        return trimmed.lowercase(Locale.ROOT).replace(" ", "_")
    }

    fun isSecretConfigured(rawSecret: String?): Boolean {
        val clean = rawSecret?.trim().orEmpty()
        return clean.isNotEmpty() &&
            !clean.equals(PLACEHOLDER_SECRET, ignoreCase = true) &&
            !clean.startsWith("YOUR_", ignoreCase = true) &&
            !clean.contains("YOUR_EDGE", ignoreCase = true)
    }

    fun isSupabaseUrlValid(rawUrl: String?): Boolean {
        val clean = rawUrl?.trim().orEmpty()
        return clean.startsWith("https://", ignoreCase = true) &&
            !clean.equals(PLACEHOLDER_URL, ignoreCase = true) &&
            !clean.contains("YOUR_SUPABASE", ignoreCase = true) &&
            !clean.contains("YOUR_PROJECT", ignoreCase = true) &&
            clean.contains(".")
    }

    suspend fun sendTestPush(
        supabaseUrl: String,
        edgeSecret: String,
        channel: String,
        topic: String? = null,
        token: String? = null,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap()
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanSecret = edgeSecret.trim().trim('"', '\'')
        if (!isSecretConfigured(cleanSecret)) {
            Log.w(TAG, "Pengiriman dibatalkan: EDGE_FCM_SECRET masih placeholder atau kosong.")
            return@withContext Result.failure(
                IllegalStateException("EDGE_FCM_SECRET belum diatur di Secrets panel AI Studio (masih default/placeholder).")
            )
        }

        val cleanUrl = supabaseUrl.trim().trim('"', '\'').trimEnd('/')
        if (!isSupabaseUrlValid(cleanUrl)) {
            Log.w(TAG, "Pengiriman dibatalkan: SUPABASE_URL masih placeholder atau tidak valid.")
            return@withContext Result.failure(
                IllegalStateException("SUPABASE_URL belum diatur di Secrets panel AI Studio (masih default/placeholder 'YOUR_SUPABASE_URL').")
            )
        }

        val cleanTopic = topic?.trim()?.takeIf { it.isNotEmpty() }
        val cleanToken = token?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanTopic == null && cleanToken == null) {
            return@withContext Result.failure(
                IllegalStateException("Target pengiriman (topic atau token perangkat) wajib diisi.")
            )
        }

        val backendChannel = mapChannelToBackend(channel)
        val endpoint = "$cleanUrl/functions/v1/fcm-push"

        val payload = JSONObject().apply {
            put("title", title)
            put("body", body)
            put("channel", backendChannel)
            if (cleanToken != null) {
                put("token", cleanToken)
            } else {
                put("topic", cleanTopic)
            }
            if (data.isNotEmpty()) {
                val dataObj = JSONObject()
                data.forEach { (k, v) -> dataObj.put(k, v) }
                put("data", dataObj)
            }
        }

        var conn: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty(HEADER_SECRET, cleanSecret)
            }

            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyResp = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()

            if (code in 200..299) {
                val targetLabel = if (cleanToken != null) "token" else "topic=$cleanTopic"
                Log.i(TAG, "Push terkirim HTTP $code (channel=$backendChannel, target=$targetLabel)")
                Result.success(bodyResp)
            } else {
                val safeError = bodyResp.take(300).ifBlank { conn.responseMessage.orEmpty() }
                Log.w(TAG, "Push gagal HTTP $code (channel=$backendChannel): $safeError")
                Result.failure(IllegalStateException("HTTP $code: $safeError"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            val msg = "Koneksi ke Supabase Edge Function timeout (15s). Periksa apakah URL benar, Edge Function sudah di-deploy, atau jaringan seluler/Wi-Fi HP fisik stabil."
            Log.w(TAG, msg)
            Result.failure(IllegalStateException(msg, e))
        } catch (e: UnknownHostException) {
            val msg = "UnknownHost: Tidak dapat menghubungi server Supabase ($cleanUrl). Pastikan internet aktif dan SUPABASE_URL valid."
            Log.w(TAG, msg)
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            val msg = e.message?.take(240).orEmpty().ifBlank { e.javaClass.simpleName }
            Log.w(TAG, "Push gagal: $msg")
            Result.failure(IllegalStateException(msg, e))
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Mengekstrak potongan aman respons FCM (`name` / `messageId`) tanpa menampilkan secret/token mentah.
     */
    fun extractSafeResponseSummary(rawResponse: String): String {
        val trimmed = rawResponse.trim()
        if (trimmed.isEmpty()) return "Respons kosong."
        return runCatching {
            val json = JSONObject(trimmed)
            val directName = json.optString("name").takeIf { it.isNotBlank() }
            val directMsgId = json.optString("messageId").takeIf { it.isNotBlank() }
            val nestedFcm = json.optJSONObject("fcm")
            val nestedName = nestedFcm?.optString("name")?.takeIf { it.isNotBlank() }
            val nestedMsgId = nestedFcm?.optString("messageId")?.takeIf { it.isNotBlank() }
            val ref = directName ?: directMsgId ?: nestedName ?: nestedMsgId
            when {
                ref != null -> "Ref FCM: ${ref.take(80)}"
                else -> trimmed.take(120)
            }
        }.getOrElse {
            trimmed.take(120)
        }
    }
}
