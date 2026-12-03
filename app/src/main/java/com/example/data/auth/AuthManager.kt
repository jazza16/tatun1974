package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.util.DisplayScaleLockHelper
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Central Authentication Manager for BPBD Kabupaten Mukomuko (SIPAGAR KITA).
 * Manages Firebase Authentication sessions and links authenticated sessions
 * with the Pusdalops & TRC Personnel database to secure the 'Ruang Kerja' module.
 */
class AuthManager(private val context: Context) {

    private val auth: FirebaseAuth by lazy { Firebase.auth }
    private val officerAuthManager = OfficerAuthManager(context)
    private val database = AppDatabase.getInstance(context)
    private val credentialMutex = Mutex()
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastAutoSignInAttemptElapsedMs: Long = -AUTO_SIGN_IN_COOLDOWN_MS

    private val _isAuthenticated = MutableStateFlow(checkInitialAuthState())
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _currentUserEmail = MutableStateFlow<String?>(auth.currentUser?.email)
    val currentUserEmail: StateFlow<String?> = _currentUserEmail.asStateFlow()

    private fun checkInitialAuthState(): Boolean {
        // Strict security boundary: Ruang Kerja session MUST require an explicit active officer session
        // verified via Cloud PIN or Biometric, never merely a cached Google/Firebase Auth user.
        return officerAuthManager.isOfficerLoggedIn()
    }

    /**
     * Returns true ONLY if an explicit duty officer session is currently active in OfficerAuthManager.
     * Prevents cached Firebase Google accounts from bypassing Ruang Kerja PIN authentication.
     */
    fun isSessionActive(): Boolean {
        val active = officerAuthManager.isOfficerLoggedIn()
        _isAuthenticated.value = active
        return active
    }

    /**
     * Returns current FirebaseUser if available.
     */
    fun getCurrentUser(): FirebaseUser? {
        return auth.currentUser
    }

    /**
     * Returns the active officer profile name or fallback authenticated email.
     */
    fun getDisplayName(): String {
        val officerName = officerAuthManager.getOfficerName()
        if (officerName.isNotBlank()) return officerName
        return auth.currentUser?.displayName
            ?: auth.currentUser?.email
            ?: "Petugas Terverifikasi"
    }

    /**
     * Returns the active officer badge ID / NIP or UID.
     */
    fun getBadgeOrUid(): String {
        val badge = officerAuthManager.getOfficerBadgeId()
        if (badge.isNotBlank()) return badge
        return auth.currentUser?.uid?.take(8) ?: "PUSDALOPS-MMK"
    }

    /**
     * Authenticate staff member using official NIP/PIN credential against Cloud Firestore & BPBD Personnel database.
     * Incorporates Play Integrity API (Classic mode) token validation before finalizing a user session
     * in the Ruang Kerja module. Logs any failed validation attempts to the local security audit log.
     */
    suspend fun signInOfficer(name: String, nip: String, pin: String, role: String, shift: String): Boolean {
        val smartAuthRepo = com.example.data.repository.SmartOfficerAuthRepository.getInstance(context)
        val authResult = smartAuthRepo.authenticateOfficer(nip = nip, inputPin = pin)
        if (authResult.isFailure) {
            try {
                database.auditLogDao().insertAuditLog(
                    com.example.data.local.PersonnelAuditLogEntity(
                        nip = nip,
                        name = name,
                        role = role,
                        shift = shift,
                        action = "AUTH_PIN_VERIFICATION_FAILED",
                        deviceInfo = authResult.exceptionOrNull()?.message ?: "PIN salah pada otentikasi Ruang Kerja"
                    )
                )
            } catch (_: Exception) {}
            return false
        }

        // Play Integrity API (Classic mode) token validation
        val playIntegrity = com.example.security.PlayIntegritySecurityManager.getInstance(context)
        val securityManager = com.example.security.SecurityManager.getInstance(context)
        val integrityResult = playIntegrity.verifyCriticalAction(nip, "RUANG_KERJA_OFFICER_SESSION")

        if (!integrityResult.isSecure || integrityResult.token.isNullOrBlank()) {
            // Log failed validation attempt to local security audit log & Play Integrity activity stream
            try {
                database.auditLogDao().insertAuditLog(
                    com.example.data.local.PersonnelAuditLogEntity(
                        nip = nip,
                        name = name,
                        role = role,
                        shift = shift,
                        action = "PLAY_INTEGRITY_TOKEN_FAILED",
                        deviceInfo = "Validasi token Classic gagal: ${integrityResult.verdict} / ${integrityResult.deviceVerdict}"
                    )
                )
                securityManager.recordLoginActivityEvent(
                    officerNip = nip,
                    officerName = name,
                    officerRole = role,
                    loginMethod = "PIN_CLOUD",
                    loginStatus = "FAILED",
                    action = "PLAY_INTEGRITY_TOKEN_FAILED",
                    detail = "Validasi token Classic gagal: ${integrityResult.verdict} / ${integrityResult.deviceVerdict}",
                    accessGranted = false,
                    verdict = integrityResult.verdict
                )
            } catch (_: Exception) {}
            officerAuthManager.logoutOfficer()
            _isAuthenticated.value = false
            return false
        }

        _isAuthenticated.value = true
        try {
            securityManager.verifyDeviceAuthenticityDuringLogin(
                officerNip = nip,
                officerName = name,
                officerRole = role,
                loginMethod = "PIN_CLOUD",
                loginAction = "LOGIN_PLAY_INTEGRITY_VERIFIED",
                detail = "Classic Token: ${integrityResult.verdict} (${integrityResult.deviceVerdict})"
            )
            database.auditLogDao().insertAuditLog(
                com.example.data.local.PersonnelAuditLogEntity(
                    nip = nip,
                    name = name,
                    role = role,
                    shift = shift,
                    action = "LOGIN_PLAY_INTEGRITY_VERIFIED",
                    deviceInfo = "Classic Token: ${integrityResult.verdict}"
                )
            )
        } catch (_: Exception) {}
        return true
    }

    /**
     * Validates an active Ruang Kerja user session against Play Integrity Classic mode.
     * Logs any failed validation attempts to the local security audit log.
     */
    suspend fun validateRuangKerjaSession(nip: String): Boolean {
        val playIntegrity = com.example.security.PlayIntegritySecurityManager.getInstance(context)
        val result = playIntegrity.verifyCriticalAction(nip, "RUANG_KERJA_SESSION_ACTIVE_CHECK")
        if (!result.isSecure || result.token.isNullOrBlank()) {
            try {
                database.auditLogDao().insertAuditLog(
                    com.example.data.local.PersonnelAuditLogEntity(
                        nip = nip,
                        name = getDisplayName(),
                        role = officerAuthManager.getOfficerRole(),
                        shift = officerAuthManager.getOfficerShift(),
                        action = "PLAY_INTEGRITY_PERIODIC_CHECK_FAILED",
                        deviceInfo = "Sesi ditolak: ${result.verdict}"
                    )
                )
            } catch (_: Exception) {}
            return false
        }
        return true
    }

    init {
        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            _currentUserEmail.value = user?.email
            _isAuthenticated.value = officerAuthManager.isOfficerLoggedIn()
        }
    }

    /**
     * Sign in to Firebase using Google via Jetpack Credential Manager (GetSignInWithGoogleOption)
     * as the primary path, with serialized request execution and automatic fallback to
     * GetGoogleIdOption (all accounts) and Firebase Google OAuth Browser/Custom-Tab flow if
     * Play Services Credential Manager rejects/cancels prematurely on physical devices.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        val hostActivity = DisplayScaleLockHelper.findActivity(activityContext)
            ?: return Result.failure(
                IllegalStateException("Konteks Activity tidak tersedia untuk membuka login Google.")
            )

        return credentialMutex.withLock {
            auth.currentUser?.let { existing ->
                _currentUserEmail.value = existing.email
                _isAuthenticated.value = officerAuthManager.isOfficerLoggedIn()
                return@withLock Result.success(existing)
            }

            val webClientId = runCatching {
                hostActivity.getString(com.example.R.string.default_web_client_id).trim()
            }.getOrDefault("")
            if (webClientId.isBlank()) {
                Log.e(TAG, "default_web_client_id resource is blank; falling back to OAuth browser flow")
                return@withLock signInWithGoogleOAuthBrowserInternal(hostActivity)
            }

            val credentialManager = CredentialManager.create(hostActivity)

            // 1. Primary path: GetSignInWithGoogleOption (single option per request for API 36 responsiveness)
            val startedAtMs = SystemClock.elapsedRealtime()
            val primaryAttempt = runCatching {
                val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(signInWithGoogleOption)
                    .build()
                val result = credentialManager.getCredential(
                    request = request,
                    context = hostActivity
                )
                exchangeCredentialWithFirebase(result.credential)
            }

            primaryAttempt.onSuccess { user ->
                return@withLock Result.success(user)
            }

            val primaryError = primaryAttempt.exceptionOrNull()
            if (primaryError is CancellationException) throw primaryError

            val elapsedMs = (SystemClock.elapsedRealtime() - startedAtMs).coerceAtLeast(0L)
            if (primaryError is GetCredentialCancellationException) {
                val rawMessage = primaryError.errorMessage?.toString() ?: primaryError.message.orEmpty()
                Log.w(
                    TAG,
                    "Google Sign-In Credential Manager cancelled after ${elapsedMs}ms: $rawMessage",
                    primaryError
                )
                if (!shouldFallbackAfterCancellation(elapsedMs = elapsedMs, rawMessage = rawMessage)) {
                    return@withLock Result.failure(
                        Exception(
                            "Login Google dibatalkan. Pilih akun Google Petugas atau gunakan tombol Alternatif Login via Browser di bawah.",
                            primaryError
                        )
                    )
                }
                Log.w(
                    TAG,
                    "Premature/Play-Services Credential Manager cancellation detected (${elapsedMs}ms); trying fallback flows"
                )
            } else {
                Log.w(
                    TAG,
                    "Primary GetSignInWithGoogleOption failed (${primaryError?.javaClass?.simpleName}: ${primaryError?.message}); trying fallback flows",
                    primaryError
                )
            }

            // 2. Secondary path: Separate GetGoogleIdOption (all Google accounts on device)
            val secondaryAttempt = runCatching {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                val result = credentialManager.getCredential(
                    request = request,
                    context = hostActivity
                )
                exchangeCredentialWithFirebase(result.credential)
            }
            secondaryAttempt.onSuccess { user ->
                return@withLock Result.success(user)
            }
            val secondaryError = secondaryAttempt.exceptionOrNull()
            if (secondaryError is CancellationException) throw secondaryError
            Log.w(
                TAG,
                "Secondary GetGoogleIdOption failed (${secondaryError?.javaClass?.simpleName}: ${secondaryError?.message}); launching Firebase Google OAuth browser flow",
                secondaryError
            )

            // 3. Universal fallback: Firebase Google OAuth Custom Tab / Browser flow
            // Bypasses APK SHA-1 / OEM Credential Manager / Play Services cooldown restrictions.
            signInWithGoogleOAuthBrowserInternal(hostActivity)
        }
    }

    /**
     * Explicit Google Sign-In via Firebase Federated OAuth Browser/Custom Tab flow.
     * Useful when Play Services Credential Manager is disabled, outdated, in cooldown,
     * or when testing builds signed with an unregistered certificate.
     */
    suspend fun signInWithGoogleOAuthBrowser(activityContext: Context): Result<FirebaseUser> {
        val hostActivity = DisplayScaleLockHelper.findActivity(activityContext)
            ?: return Result.failure(
                IllegalStateException("Konteks Activity tidak tersedia untuk membuka login Google via Browser.")
            )
        return credentialMutex.withLock {
            signInWithGoogleOAuthBrowserInternal(hostActivity)
        }
    }

    private suspend fun signInWithGoogleOAuthBrowserInternal(hostActivity: Activity): Result<FirebaseUser> {
        auth.currentUser?.let { existing ->
            _currentUserEmail.value = existing.email
            _isAuthenticated.value = officerAuthManager.isOfficerLoggedIn()
            return Result.success(existing)
        }
        return try {
            val pendingTask = auth.pendingAuthResult
            val authResult = if (pendingTask != null) {
                pendingTask.await()
            } else {
                val provider = OAuthProvider.newBuilder("google.com")
                    .addCustomParameter("prompt", "select_account")
                    .build()
                auth.startActivityForSignInWithProvider(hostActivity, provider).await()
            }
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Akun Google tidak mengembalikan sesi pengguna."))
            _isAuthenticated.value = officerAuthManager.isOfficerLoggedIn()
            _currentUserEmail.value = user.email
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google OAuth browser sign-in failed", e)
            Result.failure(Exception(formatGoogleSignInError(e), e))
        }
    }

    private suspend fun exchangeCredentialWithFirebase(
        credential: androidx.credentials.Credential
    ): FirebaseUser {
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            Log.e(TAG, "Unexpected credential type returned: ${credential.type}")
            throw IllegalStateException("Tipe kredensial Google tidak valid.")
        }
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCredential = GoogleAuthProvider.getCredential(
            googleIdTokenCredential.idToken,
            null
        )
        val authResult = auth.signInWithCredential(firebaseCredential).await()
        val user = authResult.user
            ?: throw IllegalStateException("Akun Google tidak mengembalikan sesi pengguna.")
        _isAuthenticated.value = officerAuthManager.isOfficerLoggedIn()
        _currentUserEmail.value = user.email
        return user
    }

    /**
     * Silent auto sign-in for previously authorized Google accounts via separate GetGoogleIdOption request.
     * Guarded by cooldown and [Mutex.tryLock] so screen transitions never spam Play Services
     * or collide with an interactive sign-in tap.
     */
    suspend fun attemptAutoSignIn(activityContext: Context): Result<FirebaseUser> {
        auth.currentUser?.let { existing ->
            _currentUserEmail.value = existing.email
            return Result.success(existing)
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!canAttemptAutoSignIn(nowElapsed, lastAutoSignInAttemptElapsedMs)) {
            return Result.failure(IllegalStateException("Auto sign-in ditunda sementara (cooldown sesi)."))
        }
        if (!credentialMutex.tryLock()) {
            return Result.failure(IllegalStateException("Proses autentikasi Google lain sedang berlangsung."))
        }
        return try {
            auth.currentUser?.let { existing ->
                _currentUserEmail.value = existing.email
                return Result.success(existing)
            }
            lastAutoSignInAttemptElapsedMs = SystemClock.elapsedRealtime()

            val hostActivity = DisplayScaleLockHelper.findActivity(activityContext) ?: activityContext
            val webClientId = runCatching {
                hostActivity.getString(com.example.R.string.default_web_client_id).trim()
            }.getOrDefault("")
            if (webClientId.isBlank()) {
                return Result.failure(IllegalStateException("Web Client ID kosong."))
            }
            val credentialManager = CredentialManager.create(hostActivity)
            val autoOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(autoOption)
                .build()

            val result = withTimeout(AUTO_SIGN_IN_TIMEOUT_MS) {
                credentialManager.getCredential(
                    request = request,
                    context = hostActivity
                )
            }
            val user = exchangeCredentialWithFirebase(result.credential)
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            Result.failure(Exception("Belum ada akun Google terotorisasi sebelumnya."))
        } catch (e: GetCredentialCancellationException) {
            Log.d(TAG, "Silent auto sign-in cancelled: ${e.errorMessage ?: e.message}")
            Result.failure(Exception("Auto sign-in Google dibatalkan."))
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in skipped: ${e.message}")
            Result.failure(e)
        } finally {
            credentialMutex.unlock()
        }
    }

    /**
     * Sign in to Firebase using Google ID Token from Credential Manager.
     */
    fun signInWithGoogleToken(idToken: String, onComplete: (Boolean, String?) -> Unit) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnSuccessListener { result ->
                val user = result.user
                _isAuthenticated.value = officerAuthManager.isOfficerLoggedIn()
                _currentUserEmail.value = user?.email
                onComplete(true, null)
            }
            .addOnFailureListener { e ->
                onComplete(false, e.localizedMessage ?: "Gagal autentikasi Google Firebase.")
            }
    }

    /**
     * Terminate both Firebase Auth and duty officer sessions, clearing Credential Manager cache
     * inside [NonCancellable] so another ASN account can log in cleanly on shared devices.
     */
    fun signOut() {
        try {
            auth.signOut()
        } catch (_: Exception) {}
        officerAuthManager.logoutOfficer()
        _isAuthenticated.value = false
        _currentUserEmail.value = null
        lastAutoSignInAttemptElapsedMs = -AUTO_SIGN_IN_COOLDOWN_MS
        cleanupScope.launch {
            withContext(NonCancellable) {
                try {
                    CredentialManager.create(context.applicationContext)
                        .clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state on signOut: ${e.message}")
                }
            }
        }
    }

    internal fun resetAutoSignInCooldownForTesting() {
        lastAutoSignInAttemptElapsedMs = -AUTO_SIGN_IN_COOLDOWN_MS
    }

    companion object {
        private const val TAG = "Auth"
        internal const val AUTO_SIGN_IN_COOLDOWN_MS = 60_000L
        internal const val AUTO_SIGN_IN_TIMEOUT_MS = 6_000L
        internal const val FAST_PLAY_SERVICES_CANCEL_THRESHOLD_MS = 1_500L

        internal fun canAttemptAutoSignIn(
            nowElapsedMs: Long,
            lastAttemptElapsedMs: Long
        ): Boolean = (nowElapsedMs - lastAttemptElapsedMs) >= AUTO_SIGN_IN_COOLDOWN_MS

        @Volatile
        private var INSTANCE: AuthManager? = null

        fun getInstance(context: Context): AuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        /**
         * Determines whether a [GetCredentialCancellationException] likely reflects an automatic
         * Play Services / OEM Credential Provider / SHA-1 / cooldown rejection rather than an explicit
         * manual dismissal by the user after interacting with the account picker bottom sheet.
         */
        internal fun shouldFallbackAfterCancellation(elapsedMs: Long, rawMessage: String?): Boolean {
            if (elapsedMs < FAST_PLAY_SERVICES_CANCEL_THRESHOLD_MS) return true
            val normalized = rawMessage?.lowercase().orEmpty()
            if (normalized.isBlank()) return false
            val rejectionIndicators = listOf(
                "blocked",
                "cooldown",
                "developer",
                "configuration",
                "config",
                "reauth",
                "provider",
                "unsupported",
                "no credential",
                "28436",
                "28444",
                "error",
                "failed"
            )
            return rejectionIndicators.any { normalized.contains(it) }
        }

        internal fun formatGoogleSignInError(error: Throwable): String {
            val raw = error.message.orEmpty()
            val normalized = raw.lowercase()
            val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
            return when {
                code == "ERROR_WEB_CONTEXT_CANCELED" ||
                    normalized.contains("web_context_canceled") ||
                    normalized.contains("user canceled") ||
                    normalized.contains("user cancelled") ||
                    normalized.contains("canceled by the user") ->
                    "Login Google dibatalkan. Silakan pilih akun Google Petugas Anda untuk melanjutkan."

                code == "ERROR_NETWORK_REQUEST_FAILED" ||
                    normalized.contains("network error") ||
                    normalized.contains("unable to resolve host") ||
                    normalized.contains("timeout") ->
                    "Gagal login Google: koneksi internet tidak stabil. Periksa jaringan/Wi-Fi lalu coba lagi."

                normalized.contains("access_denied") ||
                    normalized.contains("org_internal") ||
                    normalized.contains("403") ||
                    normalized.contains("disallowed_useragent") ->
                    "Login Google ditolak oleh konfigurasi OAuth (kode: ${code.ifBlank { "ACCESS_DENIED" }}). Pastikan OAuth Consent Screen project Firebase sudah berstatus Production dan akun Gmail aktif."

                normalized.contains("no activity found") ||
                    normalized.contains("activitynotfoundexception") ||
                    normalized.contains("custom tabs") ->
                    "Perangkat tidak memiliki browser aktif (Chrome) untuk menyelesaikan login Google."

                code == "ERROR_OPERATION_NOT_ALLOWED" ||
                    normalized.contains("operation_not_allowed") ->
                    "Penyedia login Google belum aktif pada project Firebase (${code})."

                else -> {
                    val detail = raw.take(120).ifBlank { error.javaClass.simpleName }
                    "Gagal autentikasi Google Firebase: $detail"
                }
            }
        }
    }
}

