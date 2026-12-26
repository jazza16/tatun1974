package com.example.data.fcm

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.training.SandboxTrainingManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pengelola offline-first registrasi & sinkronisasi token FCM petugas ke Room (`fcm_tokens`)
 * dan Firestore (`fcm_tokens/{tokenId}`), lengkap dengan error flag `fcm_registration_failed`
 * serta auto-retry saat koneksi internet kembali tersedia.
 */
object FcmTokenManager {
    private const val TAG = "FcmTokenManager"
    private const val PREFS_FCM = "sipagar_fcm_prefs"
    const val KEY_REG_FAILED = "fcm_registration_failed"
    const val KEY_FCM_REGISTERED = "fcm_registered"
    const val KEY_LAST_TOKEN = "fcm_last_token"
    const val COL_FCM_TOKENS = "fcm_tokens"
    const val SYNC_PENDING = "PENDING_RELAY"
    const val SYNC_SYNCED = "SENT_CLOUD"

    private val ioExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Unhandled FCM coroutine error: ${throwable.message}")
    }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + ioExceptionHandler)
    private val networkRetryRegistered = AtomicBoolean(false)

    fun isRegistrationFailed(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        return appCtx.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
            .getBoolean(KEY_REG_FAILED, false)
    }

    fun getLastRegisteredToken(context: Context): String? {
        val appCtx = context.applicationContext ?: context
        return appCtx.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
            .getString(KEY_LAST_TOKEN, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun isFcmActive(context: Context): Boolean {
        return !isRegistrationFailed(context) && !getLastRegisteredToken(context).isNullOrBlank()
    }

    fun getFcmStatusLabel(context: Context): String {
        return if (isFcmActive(context)) "FCM: Aktif" else "FCM: Nonaktif"
    }

    private fun markRegistrationState(context: Context, failed: Boolean, token: String? = null) {
        val appCtx = context.applicationContext ?: context
        val editor = appCtx.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_REG_FAILED, failed)
            .putBoolean(KEY_FCM_REGISTERED, !failed && !token.isNullOrBlank())
        if (!token.isNullOrBlank()) {
            editor.putString(KEY_LAST_TOKEN, token.trim())
        }
        editor.apply()
    }

    fun ensureRetryNetworkCallback(context: Context) {
        val appCtx = context.applicationContext ?: context
        if (!networkRetryRegistered.compareAndSet(false, true)) return
        runCatching {
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        ioScope.launch {
                            try {
                                if (isRegistrationFailed(appCtx)) {
                                    Log.d("FCM", "Koneksi kembali tersedia; mencoba ulang registrasi FCM.")
                                    bootstrapOnAppStart(appCtx)
                                } else {
                                    syncPendingTokens(appCtx)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                Log.w(TAG, "Retry registrasi FCM gagal: ${t.message}")
                            }
                        }
                    }
                }
            )
        }.onFailure { e ->
            networkRetryRegistered.set(false)
            Log.w(TAG, "Gagal mendaftarkan NetworkCallback retry FCM: ${e.message}")
        }
    }

    fun bootstrapOnAppStart(context: Context) {
        val appCtx = context.applicationContext ?: context
        ensureRetryNetworkCallback(appCtx)
        ioScope.launch {
            try {
                FcmNotificationChannels.initAllChannels(appCtx)
                val auth = OfficerAuthManager(appCtx)
                val session = com.example.util.SessionManager(appCtx)
                val isLoggedIn = auth.isOfficerLoggedIn() || session.isPetugasLoggedIn()
                if (isLoggedIn) {
                    val nip = auth.getOfficerBadgeId().ifBlank { session.getNipPetugas() }
                    val name = auth.getOfficerName().ifBlank { session.getNamaPetugas() }
                    val role = auth.getOfficerRole().ifBlank { session.getJabatanPetugas() }
                    if (nip.isNotBlank()) {
                        registerCurrentToken(appCtx, nip, name, role)
                    }
                }
                syncPendingTokens(appCtx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                markRegistrationState(appCtx, failed = true)
                Log.w(TAG, "Bootstrap FCM token dilewati: ${e.message}")
            }
        }
    }

    fun registerCurrentTokenAsync(
        context: Context,
        officerNip: String,
        officerName: String,
        officerRole: String
    ) {
        val appCtx = context.applicationContext ?: context
        if (officerNip.isBlank()) return
        ioScope.launch {
            try {
                registerCurrentToken(appCtx, officerNip, officerName, officerRole)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Registrasi token FCM asinkron gagal: ${t.message}")
            }
        }
    }

    fun deactivateTokensForLogoutAsync(context: Context, officerNip: String) {
        val appCtx = context.applicationContext ?: context
        if (officerNip.isBlank()) return
        ioScope.launch {
            try {
                deactivateTokensForLogout(appCtx, officerNip)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Nonaktifkan token FCM saat logout gagal: ${t.message}")
            }
        }
    }

    fun onNewTokenReceivedAsync(context: Context, token: String) {
        val appCtx = context.applicationContext ?: context
        if (token.isBlank()) return
        ioScope.launch {
            try {
                onNewTokenReceived(appCtx, token)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Penanganan token FCM baru gagal: ${t.message}")
            }
        }
    }

    fun subscribeShiftTopic(shiftType: String) {
        val clean = shiftType.trim().lowercase(java.util.Locale.ROOT)
        if (clean.isEmpty()) return
        val topic = "shift_active_$clean"
        runCatching {
            FirebaseMessaging.getInstance().subscribeToTopic(topic)
                .addOnSuccessListener { Log.i(TAG, "Subscribed topik FCM: $topic") }
                .addOnFailureListener { e -> Log.w(TAG, "Gagal subscribe $topic: ${e.message}") }
        }.onFailure { e -> Log.w(TAG, "FirebaseMessaging tidak tersedia ($topic): ${e.message}") }
    }

    fun unsubscribeShiftTopic(shiftType: String) {
        val clean = shiftType.trim().lowercase(java.util.Locale.ROOT)
        if (clean.isEmpty()) return
        val topic = "shift_active_$clean"
        runCatching {
            FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
                .addOnSuccessListener { Log.i(TAG, "Unsubscribed topik FCM: $topic") }
                .addOnFailureListener { e -> Log.w(TAG, "Gagal unsubscribe $topic: ${e.message}") }
        }.onFailure { e -> Log.w(TAG, "FirebaseMessaging tidak tersedia ($topic): ${e.message}") }
    }

    suspend fun registerCurrentToken(
        context: Context,
        officerNip: String,
        officerName: String,
        officerRole: String
    ): FcmTokenEntity? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext ?: context
        val cleanNip = officerNip.trim()
        if (cleanNip.isEmpty()) return@withContext null

        val fcmToken = try {
            FirebaseMessaging.getInstance().token.await().trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            markRegistrationState(appCtx, failed = true)
            ensureRetryNetworkCallback(appCtx)
            Log.w(TAG, "Gagal mengambil FCM token: ${e.message}")
            return@withContext null
        }

        if (fcmToken.isEmpty()) {
            markRegistrationState(appCtx, failed = true)
            return@withContext null
        }
        markRegistrationState(appCtx, failed = false, token = fcmToken)
        upsertAndRelayToken(
            context = appCtx,
            fcmToken = fcmToken,
            officerNip = cleanNip,
            officerName = officerName.trim().ifEmpty { "Petugas Pusdalops" },
            officerRole = officerRole.trim().ifEmpty { "Operator" }
        )
    }

    suspend fun onNewTokenReceived(context: Context, token: String): FcmTokenEntity? =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext ?: context
            val cleanToken = token.trim()
            if (cleanToken.isEmpty()) return@withContext null

            val auth = OfficerAuthManager(appCtx)
            val session = com.example.util.SessionManager(appCtx)
            val isLoggedIn = auth.isOfficerLoggedIn() || session.isPetugasLoggedIn()
            if (!isLoggedIn) {
                Log.d(TAG, "Token FCM baru diterima saat belum login; menunggu sesi petugas.")
                return@withContext null
            }

            val nip = auth.getOfficerBadgeId().ifBlank { session.getNipPetugas() }.trim()
            if (nip.isEmpty()) return@withContext null
            val name = auth.getOfficerName().ifBlank { session.getNamaPetugas() }.trim()
            val role = auth.getOfficerRole().ifBlank { session.getJabatanPetugas() }.trim()

            markRegistrationState(appCtx, failed = false, token = cleanToken)
            upsertAndRelayToken(
                context = appCtx,
                fcmToken = cleanToken,
                officerNip = nip,
                officerName = name.ifEmpty { "Petugas Pusdalops" },
                officerRole = role.ifEmpty { "Operator" }
            )
        }

    suspend fun deactivateTokensForLogout(context: Context, officerNip: String) =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext ?: context
            val cleanNip = officerNip.trim()
            if (cleanNip.isEmpty()) return@withContext

            val dao = AppDatabase.getDatabase(appCtx).fcmTokenDao()
            val activeTokens = try {
                dao.getActiveTokensForNip(cleanNip)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal membaca token aktif lokal untuk logout: ${e.message}")
                emptyList()
            }

            try {
                dao.deactivateAllTokensForNip(cleanNip)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menonaktifkan token lokal saat logout: ${e.message}")
            }

            val deviceId = resolveDeviceId(appCtx)
            appCtx.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_FCM_REGISTERED, false)
                .apply()

            val auth = OfficerAuthManager(appCtx)
            FcmAuditLogger.logTokenDeactivate(
                context = appCtx,
                nip = cleanNip,
                name = auth.getOfficerName(),
                role = auth.getOfficerRole(),
                deviceId = deviceId
            )

            if (shouldSkipCloud(appCtx)) return@withContext

            val db = FirestoreHelper.getFirestoreOrThrow().getOrNull() ?: return@withContext
            val now = System.currentTimeMillis()
            for (row in activeTokens) {
                try {
                    db.collection(COL_FCM_TOKENS)
                        .document(row.tokenId)
                        .set(
                            mapOf(
                                "isActive" to false,
                                "lastSeenAt" to now,
                                "officerNip" to row.officerNip,
                                "officerRole" to row.officerRole,
                                "fcmToken" to row.fcmToken
                            ),
                            SetOptions.merge()
                        )
                        .await()
                    dao.updateTokenSync(row.tokenId, SYNC_SYNCED)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal menonaktifkan token ${row.tokenId} di Firestore: ${e.message}")
                }
            }
        }

    suspend fun syncPendingTokens(context: Context) {
        FcmSyncManager.syncPendingToFirestore(context)
    }

    private suspend fun upsertAndRelayToken(
        context: Context,
        fcmToken: String,
        officerNip: String,
        officerName: String,
        officerRole: String
    ): FcmTokenEntity {
        val dao = AppDatabase.getDatabase(context).fcmTokenDao()
        val now = System.currentTimeMillis()
        val tokenId = hashTokenId(fcmToken)
        val existing = runCatching { dao.getTokenByValue(fcmToken) }.getOrNull()

        val entity = FcmTokenEntity(
            tokenId = tokenId,
            officerNip = officerNip,
            officerName = officerName,
            officerRole = officerRole,
            fcmToken = fcmToken,
            deviceId = resolveDeviceId(context),
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            osVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            isActive = true,
            lastSeenAt = now,
            createdAt = existing?.createdAt ?: now,
            syncStatus = SYNC_PENDING
        )

        // 1. Offline-first: simpan ke Room dan nonaktifkan token lama milik NIP yang sama
        dao.deactivateOldTokensForNip(officerNip, fcmToken)
        dao.upsertToken(entity)
        FcmAuditLogger.logTokenRegister(
            context = context,
            nip = officerNip,
            name = officerName,
            role = officerRole,
            deviceId = entity.deviceId,
            timestamp = now
        )

        // 2. Relay non-blocking ke Firestore saat di luar Demo/Sandbox dan user terautentikasi
        if (shouldSkipCloud(context)) {
            return entity
        }

        return try {
            val db = FirestoreHelper.getFirestoreOrThrow().getOrNull() ?: return entity
            db.collection(COL_FCM_TOKENS)
                .document(entity.tokenId)
                .set(entity.toFirestoreMap(), SetOptions.merge())
                .await()
            dao.updateTokenSync(entity.tokenId, SYNC_SYNCED)

            // Nonaktifkan token lama untuk NIP yang sama di Firestore (best-effort)
            val staleDocs = db.collection(COL_FCM_TOKENS)
                .whereEqualTo("officerNip", officerNip)
                .whereEqualTo("isActive", true)
                .get()
                .await()
            for (doc in staleDocs.documents) {
                if (doc.id != entity.tokenId) {
                    val staleToken = doc.getString("fcmToken").orEmpty()
                    val staleRole = doc.getString("officerRole").orEmpty().ifBlank { officerRole }
                    doc.reference.set(
                        mapOf(
                            "isActive" to false,
                            "lastSeenAt" to now,
                            "officerNip" to officerNip,
                            "officerRole" to staleRole,
                            "fcmToken" to staleToken
                        ),
                        SetOptions.merge()
                    ).await()
                }
            }

            entity.copy(syncStatus = SYNC_SYNCED)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Relay token FCM ke Firestore tertunda (${e.message}); tetap tersimpan offline.")
            entity
        }
    }

    internal fun shouldSkipCloud(context: Context): Boolean {
        if (SandboxTrainingManager.isSandboxModeActive() ||
            OfficerAuthManager.isDemoSessionActive(context)
        ) {
            return true
        }
        return runCatching { FirebaseAuth.getInstance().currentUser == null }.getOrDefault(true)
    }

    internal fun entityToFirestoreMap(entity: FcmTokenEntity): Map<String, Any> = entity.toFirestoreMap()

    private fun FcmTokenEntity.toFirestoreMap(): Map<String, Any> = mapOf(
        "tokenId" to tokenId,
        "officerNip" to officerNip,
        "officerName" to officerName,
        "officerRole" to officerRole,
        "fcmToken" to fcmToken,
        "deviceId" to deviceId,
        "deviceModel" to deviceModel,
        "osVersion" to osVersion,
        "isActive" to isActive,
        "lastSeenAt" to lastSeenAt,
        "createdAt" to createdAt
    )

    private fun hashTokenId(fcmToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(fcmToken.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    @SuppressLint("HardwareIds")
    private fun resolveDeviceId(context: Context): String {
        return runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?.takeIf { it.isNotBlank() }
                ?: "unknown_device"
        }.getOrDefault("unknown_device")
    }
}
