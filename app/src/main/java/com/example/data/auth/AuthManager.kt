package com.example.data.auth

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficerRoles
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Central Authentication Manager for BPBD Kabupaten Mukomuko (SIPAGAR KITA).
 * Manages Firebase Authentication sessions and links authenticated sessions
 * with the Pusdalops & TRC Personnel database to secure the 'Ruang Kerja' module.
 */
class AuthManager(private val context: Context) {

    private val auth: FirebaseAuth by lazy { Firebase.auth }
    private val officerAuthManager = OfficerAuthManager(context)
    private val database = AppDatabase.getInstance(context)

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
     * Sign in to Firebase using Google via Jetpack Credential Manager (GetSignInWithGoogleOption).
     * Uses a single credential option per request for responsive bottom sheet behavior on API 36.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        return try {
            val credentialManager = androidx.credentials.CredentialManager.create(activityContext)
            val webClientId = activityContext.getString(com.example.R.string.default_web_client_id)
            if (webClientId.isBlank()) {
                android.util.Log.e("Auth", "default_web_client_id resource is blank; check google-services.json")
                return Result.failure(IllegalStateException("Konfigurasi Web Client ID Firebase belum tersedia."))
            }
            val googleIdOption = com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption.Builder(webClientId)
                .build()
            val request = androidx.credentials.GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val credential = result.credential
            if (credential !is androidx.credentials.CustomCredential ||
                credential.type != com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                android.util.Log.e("Auth", "Unexpected credential type returned: ${credential.type}")
                return Result.failure(IllegalStateException("Tipe kredensial Google tidak valid."))
            }
            val googleIdTokenCredential = com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(
                credential.data
            )
            val firebaseCredential = com.google.firebase.auth.GoogleAuthProvider.getCredential(
                googleIdTokenCredential.idToken,
                null
            )
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Akun Google tidak mengembalikan sesi pengguna."))
            _isAuthenticated.value = officerAuthManager.isOfficerLoggedIn()
            _currentUserEmail.value = user.email
            Result.success(user)
        } catch (e: androidx.credentials.exceptions.GetCredentialCancellationException) {
            android.util.Log.w("Auth", "Google sign-in cancelled (or SHA-1/config rejected by Play Services)", e)
            Result.failure(Exception("Login Google dibatalkan. Silakan pilih akun Google Petugas untuk melanjutkan.", e))
        } catch (e: androidx.credentials.exceptions.NoCredentialException) {
            android.util.Log.w("Auth", "No Google account available on device", e)
            Result.failure(Exception("Tidak ada akun Google yang tersedia di perangkat ini.", e))
        } catch (e: Exception) {
            android.util.Log.e("Auth", "Google sign-in failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Gagal autentikasi Google Firebase.", e))
        }
    }

    /**
     * Silent auto sign-in for previously authorized Google accounts via separate GetGoogleIdOption request.
     */
    suspend fun attemptAutoSignIn(activityContext: Context): Result<FirebaseUser> {
        auth.currentUser?.let { existing ->
            _currentUserEmail.value = existing.email
            return Result.success(existing)
        }
        return try {
            val webClientId = activityContext.getString(com.example.R.string.default_web_client_id)
            if (webClientId.isBlank()) {
                return Result.failure(IllegalStateException("Web Client ID kosong."))
            }
            val credentialManager = androidx.credentials.CredentialManager.create(activityContext)
            val autoOption = com.google.android.libraries.identity.googleid.GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = androidx.credentials.GetCredentialRequest.Builder()
                .addCredentialOption(autoOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val credential = result.credential
            if (credential !is androidx.credentials.CustomCredential ||
                credential.type != com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return Result.failure(IllegalStateException("Tipe kredensial otomatis tidak valid."))
            }
            val googleIdTokenCredential = com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(
                credential.data
            )
            val firebaseCredential = com.google.firebase.auth.GoogleAuthProvider.getCredential(
                googleIdTokenCredential.idToken,
                null
            )
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sesi Google tidak tersedia."))
            _isAuthenticated.value = officerAuthManager.isOfficerLoggedIn()
            _currentUserEmail.value = user.email
            Result.success(user)
        } catch (_: androidx.credentials.exceptions.NoCredentialException) {
            Result.failure(Exception("Belum ada akun Google terotorisasi sebelumnya."))
        } catch (_: androidx.credentials.exceptions.GetCredentialCancellationException) {
            Result.failure(Exception("Auto sign-in Google dibatalkan."))
        } catch (e: Exception) {
            android.util.Log.d("Auth", "Silent auto sign-in skipped: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Sign in to Firebase using Google ID Token from Credential Manager.
     */
    fun signInWithGoogleToken(idToken: String, onComplete: (Boolean, String?) -> Unit) {
        val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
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
     * Terminate both Firebase Auth and duty officer sessions.
     */
    fun signOut() {
        try {
            auth.signOut()
        } catch (_: Exception) {}
        officerAuthManager.logoutOfficer()
        _isAuthenticated.value = false
        _currentUserEmail.value = null
    }

    companion object {
        @Volatile
        private var INSTANCE: AuthManager? = null

        fun getInstance(context: Context): AuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
