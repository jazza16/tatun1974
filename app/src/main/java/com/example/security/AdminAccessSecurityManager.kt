package com.example.security

import android.content.Context
import com.example.util.addWithVersion
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.data.api.AdminAuthApi
import com.example.data.api.NetworkClient
import com.example.data.local.AppDatabase
import com.example.data.local.PersonnelAuditLogEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Token akses sementara (Temporary Access Token) yang diterbitkan setelah verifikasi
 * sandi/PIN master admin berhasil.
 *
 * Masa berlaku dibatasi ketat antara 5 sampai 15 menit (default 10 menit) dan hanya disimpan
 * di memori (tidak ditulis plaintext ke penyimpanan lokal).
 */
data class AdminTemporaryAccessToken(
    val token: String,
    val issuedToNip: String,
    val issuedToName: String,
    val scope: String,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val verificationSource: String = "SUPABASE_EDGE:verify-admin-pin"
) {
    fun isValid(nowMs: Long = System.currentTimeMillis()): Boolean {
        return token.isNotBlank() && nowMs < expiresAtMs
    }

    fun isValidForOfficer(officerNip: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isValid(nowMs)) return false
        val normalizedTarget = officerNip.trim()
        val normalizedOwner = issuedToNip.trim()
        if (normalizedTarget.isBlank() || normalizedOwner.isBlank()) return false
        return normalizedTarget.equals(normalizedOwner, ignoreCase = true)
    }

    fun remainingSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val diff = expiresAtMs - nowMs
        return if (diff > 0L) (diff + 999L) / 1000L else 0L
    }
}

sealed class AdminVerificationResult {
    data class Authorized(
        val accessToken: AdminTemporaryAccessToken,
        val message: String
    ) : AdminVerificationResult()

    data class Denied(
        val message: String,
        val httpCode: Int? = null,
        val canRetry: Boolean = false,
        val errorCode: String? = null
    ) : AdminVerificationResult()
}

/**
 * Manajer Keamanan Otorisasi Menu Sensitif ("Kelola Personil", Database Explorer, dll.).
 *
 * Alur Verifikasi (100% Server-Side, tanpa Blaze & tanpa pembacaan field PIN klien):
 * 1. Memanggil Supabase Edge Function `verify-admin-pin` melalui [SupabaseAdminPinClient]
 *    dengan `x-sipagar-secret` + Firebase ID Token pengguna (hash/salt & rate limit di server).
 * 2. Opsional: `POST /api/verify-admin-pass` hanya bila `DOCUMENT_API_BASE_URL` disetel eksplisit.
 * 3. Menerbitkan Temporary Access Token (TTL 5–15 menit, default 10 menit) di memori
 *    dan mencatat jejak audit ke Room (`personnel_audit_logs`) + server (`admin_access_audit_logs`).
 */
object AdminAccessSecurityManager {

    private const val TAG = "AdminAccessSecMgr"
    private const val COLLECTION_ADMIN_AUDIT_LOGS = "admin_access_audit_logs"
    private const val DEFAULT_FIRESTORE_DB_ID = "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961"
    private const val API_TIMEOUT_MS = 10_000L

    const val FIRESTORE_COLLECTION_APP_SETTINGS = "app_settings"
    const val FIRESTORE_DOC_ADMIN_CONFIG = "admin_config"
    const val FIRESTORE_ADMIN_CONFIG_PATH = "$FIRESTORE_COLLECTION_APP_SETTINGS/$FIRESTORE_DOC_ADMIN_CONFIG"

    const val MIN_TOKEN_TTL_SECONDS = 5 * 60L       // 5 menit
    const val DEFAULT_TOKEN_TTL_SECONDS = 10 * 60L  // 10 menit
    const val MAX_TOKEN_TTL_SECONDS = 15 * 60L      // 15 menit

    const val ACTION_GRANTED = "ADMIN_ACCESS_GRANTED"
    const val ACTION_DENIED = "ADMIN_ACCESS_DENIED"
    const val ACTION_TOKEN_REUSED = "ADMIN_ACCESS_TOKEN_REUSED"
    const val ACTION_RBAC_GRANTED = "ADMIN_ACCESS_RBAC_GRANTED"
    const val ACTION_TOKEN_REVOKED = "ADMIN_ACCESS_TOKEN_REVOKED"

    private const val SUPABASE_EDGE_FN_VERIFY_ADMIN_PIN = "verify-admin-pin"

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var activeToken: AdminTemporaryAccessToken? = null

    @Volatile
    var overrideApiForTesting: AdminAuthApi? = null

    @Volatile
    var overrideBaseUrlForTesting: String? = null

    @Volatile
    var overrideSupabaseVerifierForTesting: (suspend (String, String, String, String, String) -> AdminVerificationResult)? = null

    @Volatile
    var disableFirestoreForTesting: Boolean = false

    @Volatile
    var clockProvider: () -> Long = { System.currentTimeMillis() }

    fun resetForTesting() {
        activeToken = null
        overrideApiForTesting = null
        overrideBaseUrlForTesting = null
        overrideSupabaseVerifierForTesting = null
        disableFirestoreForTesting = false
        clockProvider = { System.currentTimeMillis() }
    }

    /**
     * Memastikan FirebaseApp telah diinisialisasi (`FirebaseApp.initializeApp`) dan
     * instance `FirebaseFirestore` terhubung ke Named Database ID proyek (`firestore_database_id`)
     * sebelum operasi verifikasi dijalankan.
     */
    fun ensureFirestoreReady(context: Context): Result<FirebaseFirestore> {
        return try {
            val appContext = context.applicationContext
            val firebaseApp = if (FirebaseApp.getApps(appContext).isEmpty()) {
                logDebug("FirebaseApp belum terinisialisasi -> memanggil FirebaseApp.initializeApp(context)")
                FirebaseApp.initializeApp(appContext)
                    ?: return Result.failure(
                        IllegalStateException("FirebaseApp gagal diinisialisasi. Periksa konfigurasi google-services.json.")
                    )
            } else {
                FirebaseApp.getInstance()
            }

            val databaseId = try {
                appContext.getString(R.string.firestore_database_id).trim().ifBlank { DEFAULT_FIRESTORE_DB_ID }
            } catch (_: Exception) {
                DEFAULT_FIRESTORE_DB_ID
            }

            logDebug("Menggunakan Firestore Database ID: '$databaseId'")
            val firestore = FirebaseFirestore.getInstance(firebaseApp, databaseId)
            Result.success(firestore)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal inisialisasi Firebase/Firestore: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun hasRbacAdminRole(officerRole: String): Boolean {
        val normalized = officerRole.trim().lowercase()
        return normalized == "admin" ||
            normalized == "super admin" ||
            normalized == "administrator"
    }

    fun getActiveTokenForOfficer(officerNip: String): AdminTemporaryAccessToken? {
        val current = activeToken ?: return null
        val now = clockProvider()
        if (!current.isValid(now)) {
            activeToken = null
            return null
        }
        return if (current.isValidForOfficer(officerNip, now)) current else null
    }

    fun revokeToken() {
        activeToken = null
    }

    suspend fun recordTokenReuseAttempt(
        context: Context,
        officerNip: String,
        officerName: String,
        officerRole: String,
        actionTitle: String,
        token: AdminTemporaryAccessToken
    ) {
        val remainingSec = token.remainingSeconds(clockProvider())
        recordAuditLog(
            context = context,
            officerNip = officerNip,
            officerName = officerName,
            officerRole = officerRole,
            actionCode = ACTION_TOKEN_REUSED,
            actionTitle = actionTitle,
            success = true,
            detail = "Akses menggunakan Temporary Access Token aktif (sisa ${remainingSec} detik)"
        )
    }

    /**
     * Memverifikasi PIN/Sandi Master Admin secara server-side:
     * - Jalur opsional: `POST /api/verify-admin-pass` jika REST API dikonfigurasi eksplisit.
     * - Jalur utama (100%): Supabase Edge Function `verify-admin-pin` via [SupabaseAdminPinClient]
     *   tanpa pernah membaca field dokumen `app_settings/admin_config` di klien.
     */
    suspend fun verifyMasterPasswordAndIssueToken(
        context: Context,
        masterPassword: String,
        officerNip: String,
        officerName: String,
        officerRole: String,
        actionTitle: String
    ): AdminVerificationResult = withContext(Dispatchers.IO) {
        val safeNip = officerNip.trim().ifBlank { "UNKNOWN_NIP" }
        val safeName = officerName.trim().ifBlank { "Petugas Pusdalops" }
        val safeRole = officerRole.trim().ifBlank { "Petugas" }
        val trimmedPassword = masterPassword.trim()

        if (trimmedPassword.isEmpty()) {
            recordAuditLog(
                context = context,
                officerNip = safeNip,
                officerName = safeName,
                officerRole = safeRole,
                actionCode = ACTION_DENIED,
                actionTitle = actionTitle,
                success = false,
                detail = "Input PIN Master Admin kosong"
            )
            return@withContext AdminVerificationResult.Denied(
                message = "Masukkan PIN Master Admin terlebih dahulu.",
                canRetry = false
            )
        }

        // Jalur 1: Jika REST Server API (`POST /api/verify-admin-pass`) terkonfigurasi secara eksplisit
        val api = resolveApiClient()
        if (api != null) {
            return@withContext verifyViaRemoteRestApi(
                context = context,
                api = api,
                trimmedPassword = trimmedPassword,
                safeNip = safeNip,
                safeName = safeName,
                safeRole = safeRole,
                actionTitle = actionTitle
            )
        }

        // Jalur 2 (Utama - 100%): Verifikasi server-side via Supabase Edge Function `verify-admin-pin` (tanpa Blaze)
        return@withContext verifyViaSupabaseEdge(
            context = context,
            inputPin = trimmedPassword,
            safeNip = safeNip,
            safeName = safeName,
            safeRole = safeRole,
            actionTitle = actionTitle
        )
    }

    /**
     * Memanggil Supabase Edge Function `verify-admin-pin` dengan `x-sipagar-secret` dan
     * Firebase ID Token pengguna yang sedang login. Jalur utama tanpa Blaze/Cloud Functions.
     */
    private suspend fun verifyViaSupabaseEdge(
        context: Context,
        inputPin: String,
        safeNip: String,
        safeName: String,
        safeRole: String,
        actionTitle: String
    ): AdminVerificationResult {
        val deviceSummary = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android Mobile" }
        logDebug("Path verifikasi : Supabase Edge Function $SUPABASE_EDGE_FN_VERIFY_ADMIN_PIN")
        logDebug("Input PIN diterima : [REDACTED, panjang=${inputPin.length}]")

        overrideSupabaseVerifierForTesting?.let { verifier ->
            val testResult = verifier.invoke(inputPin, safeNip, safeName, safeRole, actionTitle)
            if (testResult is AdminVerificationResult.Authorized) {
                activeToken = testResult.accessToken
                recordLocalRoomAuditLog(
                    context = context,
                    officerNip = safeNip,
                    officerName = safeName,
                    officerRole = safeRole,
                    actionCode = ACTION_GRANTED,
                    actionTitle = actionTitle,
                    success = true,
                    detail = "Verifikasi Supabase Edge ($SUPABASE_EDGE_FN_VERIFY_ADMIN_PIN) berhasil",
                    deviceSummary = deviceSummary
                )
            } else {
                activeToken = null
                val denied = testResult as AdminVerificationResult.Denied
                recordLocalRoomAuditLog(
                    context = context,
                    officerNip = safeNip,
                    officerName = safeName,
                    officerRole = safeRole,
                    actionCode = ACTION_DENIED,
                    actionTitle = actionTitle,
                    success = false,
                    detail = "Ditolak Supabase Edge ($SUPABASE_EDGE_FN_VERIFY_ADMIN_PIN/${denied.errorCode ?: "ERR"}): ${denied.message}",
                    deviceSummary = deviceSummary
                )
            }
            return testResult
        }

        val result = SupabaseAdminPinClient.verifyPin(
            pin = inputPin,
            deviceModel = deviceSummary,
            officerNip = safeNip,
            officerName = safeName,
            officerRole = safeRole,
            actionTitle = actionTitle
        )

        return result.fold(
            onSuccess = { tokenRes ->
                val now = clockProvider()
                val clampedExpiresAt = tokenRes.expiresAtMs.takeIf { it > now }
                    ?: (now + tokenRes.ttlSeconds.coerceIn(MIN_TOKEN_TTL_SECONDS, MAX_TOKEN_TTL_SECONDS) * 1000L)
                val issuedToken = AdminTemporaryAccessToken(
                    token = tokenRes.token,
                    issuedToNip = safeNip,
                    issuedToName = safeName,
                    scope = "KELOLA_PERSONIL_ADMIN",
                    issuedAtMs = now,
                    expiresAtMs = clampedExpiresAt,
                    verificationSource = "SUPABASE_EDGE:$SUPABASE_EDGE_FN_VERIFY_ADMIN_PIN"
                )
                activeToken = issuedToken
                val validMinutes = ((clampedExpiresAt - now) / 60_000L).coerceAtLeast(1L)
                recordLocalRoomAuditLog(
                    context = context,
                    officerNip = safeNip,
                    officerName = safeName,
                    officerRole = safeRole,
                    actionCode = ACTION_GRANTED,
                    actionTitle = actionTitle,
                    success = true,
                    detail = "Verifikasi Supabase Edge ($SUPABASE_EDGE_FN_VERIFY_ADMIN_PIN) berhasil • TTL ${validMinutes} mnt",
                    deviceSummary = deviceSummary
                )
                AdminVerificationResult.Authorized(
                    accessToken = issuedToken,
                    message = "Verifikasi PIN Admin server berhasil. Token sementara aktif ${validMinutes} menit."
                )
            },
            onFailure = { err ->
                activeToken = null
                val pinEx = err as? SupabaseAdminPinException
                val errorMessage = err.message ?: "Verifikasi server gagal."
                val canRetry = pinEx?.canRetry ?: true
                recordLocalRoomAuditLog(
                    context = context,
                    officerNip = safeNip,
                    officerName = safeName,
                    officerRole = safeRole,
                    actionCode = ACTION_DENIED,
                    actionTitle = actionTitle,
                    success = false,
                    detail = "Ditolak Supabase Edge ($SUPABASE_EDGE_FN_VERIFY_ADMIN_PIN/${pinEx?.errorCode ?: "ERR"}): $errorMessage",
                    deviceSummary = deviceSummary
                )
                AdminVerificationResult.Denied(
                    message = errorMessage,
                    httpCode = pinEx?.httpCode,
                    canRetry = canRetry,
                    errorCode = pinEx?.errorCode ?: "SUPABASE_VERIFY_ERROR"
                )
            }
        )
    }

    private suspend fun recordLocalRoomAuditLog(
        context: Context,
        officerNip: String,
        officerName: String,
        officerRole: String,
        actionCode: String,
        actionTitle: String,
        success: Boolean,
        detail: String,
        deviceSummary: String
    ) {
        val now = clockProvider()
        val statusLabel = if (success) "BERHASIL" else "GAGAL"
        val auditDetail = "[$statusLabel] Menu: $actionTitle • $detail • Device: $deviceSummary"
        try {
            AppDatabase.getInstance(context).auditLogDao().insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = officerNip,
                    name = officerName,
                    role = officerRole,
                    shift = actionTitle,
                    action = actionCode,
                    timestamp = now,
                    deviceInfo = auditDetail
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyimpan audit log ke Room: ${e.message}")
        }
    }

    private suspend fun verifyViaRemoteRestApi(
        context: Context,
        api: AdminAuthApi,
        trimmedPassword: String,
        safeNip: String,
        safeName: String,
        safeRole: String,
        actionTitle: String
    ): AdminVerificationResult {
        logDebug("Path verifikasi : REST API POST /api/verify-admin-pass")
        logDebug("Input PIN diterima : [REDACTED, panjang=${trimmedPassword.length}]")

        val requestPayload = JSONObject().apply {
            put("officerNip", safeNip)
            put("officerName", safeName)
            put("officerRole", safeRole)
            put("actionTitle", actionTitle)
            put("password", trimmedPassword)
            put("requestedTtlMinutes", 10)
            put("timestamp", clockProvider())
            put("deviceModel", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
        }.toString()

        return try {
            val response = withTimeoutOrNull(API_TIMEOUT_MS) {
                api.verifyAdminPassword(requestPayload.toRequestBody(JSON_MEDIA_TYPE))
            }

            if (response == null) {
                recordAuditLog(
                    context = context,
                    officerNip = safeNip,
                    officerName = safeName,
                    officerRole = safeRole,
                    actionCode = ACTION_DENIED,
                    actionTitle = actionTitle,
                    success = false,
                    detail = "Timeout menghubungi POST /api/verify-admin-pass"
                )
                return AdminVerificationResult.Denied(
                    message = "Koneksi internet bermasalah (timeout menghubungi server verifikasi). Ketuk Coba Lagi.",
                    canRetry = true,
                    errorCode = "UNAVAILABLE"
                )
            }

            val rawBody = if (response.isSuccessful) {
                response.body()?.string().orEmpty()
            } else {
                response.errorBody()?.string().orEmpty()
            }
            val json = try {
                if (rawBody.isNotBlank()) JSONObject(rawBody) else JSONObject()
            } catch (_: Exception) {
                JSONObject()
            }

            if (response.isSuccessful) {
                val authorized = json.optBoolean("authorized", false) ||
                    json.optBoolean("success", false) ||
                    json.optBoolean("valid", false)
                val tokenStr = json.optString("accessToken")
                    .ifBlank { json.optString("temporaryToken") }
                    .ifBlank { json.optString("token") }
                    .trim()

                if (authorized && tokenStr.isNotBlank()) {
                    val now = clockProvider()
                    val serverTtlSeconds = when {
                        json.has("expiresInSeconds") -> json.optLong("expiresInSeconds", DEFAULT_TOKEN_TTL_SECONDS)
                        json.has("expiresInMinutes") -> json.optLong("expiresInMinutes", 10L) * 60L
                        json.has("expiresAtMs") -> ((json.optLong("expiresAtMs", 0L) - now) / 1000L)
                        else -> DEFAULT_TOKEN_TTL_SECONDS
                    }
                    val clampedTtlSeconds = serverTtlSeconds.coerceIn(MIN_TOKEN_TTL_SECONDS, MAX_TOKEN_TTL_SECONDS)
                    val expiresAtMs = now + (clampedTtlSeconds * 1000L)

                    val issuedToken = AdminTemporaryAccessToken(
                        token = tokenStr,
                        issuedToNip = safeNip,
                        issuedToName = safeName,
                        scope = json.optString("scope").ifBlank { "KELOLA_PERSONIL_ADMIN" },
                        issuedAtMs = now,
                        expiresAtMs = expiresAtMs,
                        verificationSource = "POST /api/verify-admin-pass"
                    )
                    activeToken = issuedToken

                    val serverMessage = json.optString("message")
                        .ifBlank { "Otorisasi server berhasil. Token akses sementara berlaku ${clampedTtlSeconds / 60} menit." }

                    recordAuditLog(
                        context = context,
                        officerNip = safeNip,
                        officerName = safeName,
                        officerRole = safeRole,
                        actionCode = ACTION_GRANTED,
                        actionTitle = actionTitle,
                        success = true,
                        detail = "Verifikasi server berhasil • TTL ${clampedTtlSeconds / 60} mnt • Scope: ${issuedToken.scope}"
                    )

                    return AdminVerificationResult.Authorized(
                        accessToken = issuedToken,
                        message = serverMessage
                    )
                }
            }

            activeToken = null
            val denialReason = json.optString("message")
                .ifBlank { json.optString("error") }
                .ifBlank { "PIN salah atau ditolak server (HTTP ${response.code()})." }

            recordAuditLog(
                context = context,
                officerNip = safeNip,
                officerName = safeName,
                officerRole = safeRole,
                actionCode = ACTION_DENIED,
                actionTitle = actionTitle,
                success = false,
                detail = "Ditolak server (HTTP ${response.code()}): $denialReason"
            )

            AdminVerificationResult.Denied(
                message = denialReason,
                httpCode = response.code(),
                canRetry = response.code() >= 500
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gagal verifikasi POST /api/verify-admin-pass: ${e.message}", e)
            recordAuditLog(
                context = context,
                officerNip = safeNip,
                officerName = safeName,
                officerRole = safeRole,
                actionCode = ACTION_DENIED,
                actionTitle = actionTitle,
                success = false,
                detail = "Kesalahan jaringan/server: ${e.localizedMessage ?: "unknown"}"
            )
            AdminVerificationResult.Denied(
                message = "Koneksi internet bermasalah saat menghubungi server: ${e.localizedMessage ?: "Periksa jaringan Anda."}",
                canRetry = true,
                errorCode = "UNAVAILABLE"
            )
        }
    }

    /**
     * Mencatat setiap percobaan akses menu admin (berhasil maupun gagal) ke:
     * 1. Database lokal Room (`personnel_audit_logs`)
     * 2. Database Cloud Firestore (`admin_access_audit_logs`) pada Named DB yang tepat
     * 3. Endpoint server opsional (`POST /api/admin-audit-log`)
     */
    suspend fun recordAuditLog(
        context: Context,
        officerNip: String,
        officerName: String,
        officerRole: String,
        actionCode: String,
        actionTitle: String,
        success: Boolean,
        detail: String
    ) = withContext(Dispatchers.IO) {
        val now = clockProvider()
        val safeNip = officerNip.trim().ifBlank { "UNKNOWN_NIP" }
        val safeName = officerName.trim().ifBlank { "Petugas Pusdalops" }
        val safeRole = officerRole.trim().ifBlank { "Petugas" }
        val statusLabel = if (success) "BERHASIL" else "GAGAL"
        val deviceSummary = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android Mobile" }
        val auditDetail = "[$statusLabel] Menu: $actionTitle • $detail • Device: $deviceSummary"

        try {
            val dao = AppDatabase.getInstance(context).auditLogDao()
            dao.insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = safeNip,
                    name = safeName,
                    role = safeRole,
                    shift = actionTitle,
                    action = actionCode,
                    timestamp = now,
                    deviceInfo = auditDetail
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyimpan audit log ke Room: ${e.message}")
        }

        if (!disableFirestoreForTesting) {
            try {
                val db = ensureFirestoreReady(context).getOrNull()
                if (db != null) {
                    val docData = hashMapOf(
                        "officerNip" to safeNip,
                        "officerName" to safeName,
                        "officerRole" to safeRole,
                        "actionCode" to actionCode,
                        "actionTitle" to actionTitle,
                        "success" to success,
                        "detail" to detail,
                        "timestamp" to now,
                        "deviceModel" to deviceSummary
                    )
                    db.collection(COLLECTION_ADMIN_AUDIT_LOGS).addWithVersion(docData)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menyinkronkan audit log ke Firestore: ${e.message}")
            }
        }

        val api = resolveApiClient()
        if (api != null) {
            try {
                val body = JSONObject().apply {
                    put("officerNip", safeNip)
                    put("officerName", safeName)
                    put("officerRole", safeRole)
                    put("actionCode", actionCode)
                    put("actionTitle", actionTitle)
                    put("success", success)
                    put("detail", detail)
                    put("timestamp", now)
                    put("deviceModel", deviceSummary)
                }.toString()
                withTimeoutOrNull(2_500L) {
                    api.recordAdminAuditLog(body.toRequestBody(JSON_MEDIA_TYPE))
                }
            } catch (_: Exception) {
                // Best-effort forward
            }
        }
    }

    private fun logDebug(message: String) {
        val formatted = "[AdminPinDebug] $message"
        println(formatted)
        try {
            Log.d(TAG, formatted)
        } catch (_: Exception) {
            // Safe on pure JVM tests
        }
    }

    private fun resolveApiClient(): AdminAuthApi? {
        overrideApiForTesting?.let { return it }
        val baseUrl = (overrideBaseUrlForTesting ?: BuildConfig.DOCUMENT_API_BASE_URL).trim()
        if (baseUrl.isBlank() || baseUrl.contains("YOUR_DOCUMENT_API_BASE_URL", ignoreCase = true)) {
            return null
        }
        if (!baseUrl.startsWith("https://", ignoreCase = true) && !baseUrl.startsWith("http://localhost", ignoreCase = true)) {
            return null
        }
        return NetworkClient.createAdminAuthApi(baseUrl, API_TIMEOUT_MS)
    }
}
