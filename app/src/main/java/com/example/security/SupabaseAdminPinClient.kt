package com.example.security

import android.util.Log
import com.example.BuildConfig
import com.example.data.fcm.SupabaseFcmPushClient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class AdminTokenResult(
    val token: String,
    val expiresAtMs: Long,
    val ttlSeconds: Long
)

class SupabaseAdminPinException(
    val httpCode: Int? = null,
    val errorCode: String? = null,
    val attemptsRemaining: Int? = null,
    val lockedUntilMs: Long? = null,
    val canRetry: Boolean = false,
    override val message: String
) : IllegalStateException(message)

/**
 * Klien HTTP additive untuk verifikasi PIN Master Admin secara server-side melalui
 * Supabase Edge Function `verify-admin-pin` (tanpa Firebase Blaze / Cloud Functions).
 *
 * Menggunakan `HttpURLConnection` + `org.json` + Firebase Auth bawaan tanpa dependency Gradle baru.
 * Tidak pernah mencatat PIN mentah, token, atau secret ke log.
 */
object SupabaseAdminPinClient {

    private const val TAG = "SupabaseAdminPin"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val HEADER_SECRET = "x-sipagar-secret"

    suspend fun verifyPin(
        pin: String,
        deviceModel: String,
        officerNip: String = "",
        officerName: String = "",
        officerRole: String = "",
        actionTitle: String = "Otorisasi Administrator"
    ): Result<AdminTokenResult> = withContext(Dispatchers.IO) {
        val cleanPin = pin.trim()
        if (cleanPin.isEmpty()) {
            return@withContext Result.failure(
                SupabaseAdminPinException(
                    httpCode = 400,
                    errorCode = "PIN_WAJIB_DIISI",
                    canRetry = false,
                    message = "Masukkan PIN Master Admin terlebih dahulu."
                )
            )
        }

        val cleanUrl = BuildConfig.SUPABASE_URL.trim().trim('"', '\'').trimEnd('/')
        if (!SupabaseFcmPushClient.isSupabaseUrlValid(cleanUrl)) {
            Log.w(TAG, "Verifikasi dibatalkan: SUPABASE_URL belum dikonfigurasi.")
            return@withContext Result.failure(
                SupabaseAdminPinException(
                    errorCode = "SUPABASE_URL_MISSING",
                    canRetry = false,
                    message = "SUPABASE_URL belum diatur di Secrets panel AI Studio."
                )
            )
        }

        val cleanSecret = BuildConfig.EDGE_FCM_SECRET.trim().trim('"', '\'')
        if (!SupabaseFcmPushClient.isSecretConfigured(cleanSecret)) {
            Log.w(TAG, "Verifikasi dibatalkan: EDGE_FCM_SECRET belum dikonfigurasi.")
            return@withContext Result.failure(
                SupabaseAdminPinException(
                    errorCode = "EDGE_SECRET_MISSING",
                    canRetry = false,
                    message = "EDGE_FCM_SECRET belum diatur di Secrets panel AI Studio."
                )
            )
        }

        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: return@withContext Result.failure(
                SupabaseAdminPinException(
                    httpCode = 401,
                    errorCode = "FIREBASE_AUTH_REQUIRED",
                    canRetry = false,
                    message = "Sesi Google/Firebase belum aktif. Hubungkan akun Google Petugas terlebih dahulu."
                )
            )

        val idToken = runCatching { currentUser.getIdToken(false).await().token }.getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return@withContext Result.failure(
                SupabaseAdminPinException(
                    httpCode = 401,
                    errorCode = "FIREBASE_ID_TOKEN_EMPTY",
                    canRetry = true,
                    message = "Sesi Google/Firebase belum aktif atau token gagal diambil. Silakan hubungkan ulang Google Petugas."
                )
            )

        val endpoint = "$cleanUrl/functions/v1/verify-admin-pin"
        val payload = JSONObject().apply {
            put("pin", cleanPin)
            put("deviceModel", deviceModel.trim().ifBlank { "Android Mobile" })
            put("appVersionCode", BuildConfig.VERSION_CODE)
            put("appVersionName", BuildConfig.VERSION_NAME)
            if (officerNip.isNotBlank()) put("officerNip", officerNip.trim())
            if (officerName.isNotBlank()) put("officerName", officerName.trim())
            if (officerRole.isNotBlank()) put("officerRole", officerRole.trim())
            if (actionTitle.isNotBlank()) put("actionTitle", actionTitle.trim())
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty(HEADER_SECRET, cleanSecret)
                setRequestProperty("Authorization", "Bearer $idToken")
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
            val json = runCatching {
                if (bodyResp.isNotBlank()) JSONObject(bodyResp) else JSONObject()
            }.getOrElse { JSONObject() }

            if (code in 200..299 && json.optBoolean("ok", false)) {
                val issuedToken = json.optString("token").trim()
                if (issuedToken.isEmpty()) {
                    Log.w(TAG, "Respons HTTP $code tidak memuat token sementara.")
                    return@withContext Result.failure(
                        SupabaseAdminPinException(
                            httpCode = code,
                            errorCode = "INVALID_RESPONSE",
                            canRetry = true,
                            message = "Server tidak mengembalikan token akses sementara yang valid."
                        )
                    )
                }
                val now = System.currentTimeMillis()
                val ttlSeconds = json.optLong("ttlSeconds", 600L).coerceIn(60L, 3600L)
                val expiresAtMs = json.optLong("expiresAt", now + ttlSeconds * 1000L)
                Log.i(TAG, "Verifikasi admin berhasil (HTTP $code, ttl=${ttlSeconds}s)")
                return@withContext Result.success(
                    AdminTokenResult(
                        token = issuedToken,
                        expiresAtMs = expiresAtMs,
                        ttlSeconds = ttlSeconds
                    )
                )
            }

            val errorCode = json.optString("error").trim()
            val exception = mapErrorResponse(code = code, errorCode = errorCode, json = json)
            Log.w(TAG, "Verifikasi admin ditolak HTTP $code (error=$errorCode)")
            Result.failure(exception)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "Koneksi ke verify-admin-pin timeout")
            Result.failure(
                SupabaseAdminPinException(
                    errorCode = "UNAVAILABLE",
                    canRetry = true,
                    message = "Koneksi ke server verifikasi habis waktu (timeout). Periksa internet lalu ketuk Coba Lagi."
                )
            )
        } catch (e: UnknownHostException) {
            Log.w(TAG, "Host Supabase tidak terjangkau")
            Result.failure(
                SupabaseAdminPinException(
                    errorCode = "UNAVAILABLE",
                    canRetry = true,
                    message = "Server Supabase tidak terjangkau (offline/DNS). Periksa koneksi internet lalu ketuk Coba Lagi."
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Verifikasi gagal: ${e.javaClass.simpleName}")
            Result.failure(
                SupabaseAdminPinException(
                    errorCode = "NETWORK_ERROR",
                    canRetry = true,
                    message = e.localizedMessage?.take(200)?.ifBlank { null }
                        ?: "Gagal menghubungi server verifikasi. Silakan coba lagi."
                )
            )
        } finally {
            conn?.disconnect()
        }
    }

    internal fun mapErrorResponse(
        code: Int,
        errorCode: String,
        json: JSONObject,
        nowMs: Long = System.currentTimeMillis()
    ): SupabaseAdminPinException {
        return when (code) {
            401 -> {
                val hasAttempts = json.has("attemptsRemaining") && !json.isNull("attemptsRemaining")
                val attemptsRemaining = if (hasAttempts) json.optInt("attemptsRemaining", -1).takeIf { it >= 0 } else null
                val msg = when {
                    errorCode == "TOKEN_FIREBASE_TIDAK_VALID" ->
                        "Sesi Google/Firebase tidak valid atau kedaluwarsa. Hubungkan ulang akun Google Petugas."
                    errorCode == "UNAUTHORIZED" ->
                        "Secret otorisasi backend ditolak server (HTTP 401)."
                    attemptsRemaining != null ->
                        "PIN Master Admin salah. Sisa percobaan: $attemptsRemaining kali."
                    else ->
                        "PIN Master Admin salah atau ditolak server (HTTP 401)."
                }
                SupabaseAdminPinException(
                    httpCode = 401,
                    errorCode = errorCode.ifBlank { "PIN_SALAH" },
                    attemptsRemaining = attemptsRemaining,
                    canRetry = false,
                    message = msg
                )
            }
            429 -> {
                val lockedUntil = json.optLong("lockedUntil", 0L).takeIf { it > 0L }
                val msg = if (lockedUntil != null && lockedUntil > nowMs) {
                    val waitMin = ((lockedUntil - nowMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                    val timeLabel = formatWibTime(lockedUntil)
                    "Terlalu banyak percobaan PIN salah. Terkunci hingga pukul $timeLabel WIB (±$waitMin menit lagi)."
                } else {
                    "Terlalu banyak percobaan PIN salah. Silakan tunggu beberapa menit sebelum mencoba lagi."
                }
                SupabaseAdminPinException(
                    httpCode = 429,
                    errorCode = "TERLALU_BANYAK_PERCOBAAN",
                    lockedUntilMs = lockedUntil,
                    canRetry = false,
                    message = msg
                )
            }
            400 -> SupabaseAdminPinException(
                httpCode = 400,
                errorCode = errorCode.ifBlank { "BAD_REQUEST" },
                canRetry = false,
                message = "Input PIN tidak valid. Pastikan PIN Master Admin terisi dengan benar (HTTP 400)."
            )
            404 -> SupabaseAdminPinException(
                httpCode = 404,
                errorCode = "NOT_FOUND",
                canRetry = true,
                message = "Endpoint Supabase verify-admin-pin belum ditemukan/di-deploy (HTTP 404)."
            )
            else -> {
                val safeMsg = when {
                    errorCode.contains("admin_config", ignoreCase = true) ||
                        errorCode == "KONFIGURASI_ADMIN_BELUM_LENGKAP" ->
                        "Konfigurasi hash PIN Master Admin di server (app_settings/admin_config) belum lengkap."
                    code >= 500 ->
                        "Server verifikasi sedang bermasalah (HTTP $code). Silakan coba lagi."
                    else ->
                        "Verifikasi ditolak server (HTTP $code)."
                }
                SupabaseAdminPinException(
                    httpCode = code,
                    errorCode = errorCode.ifBlank { "HTTP_$code" },
                    canRetry = code >= 500,
                    message = safeMsg
                )
            }
        }
    }

    private fun formatWibTime(epochMs: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(epochMs))
    }
}
