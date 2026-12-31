package com.example.data.repository

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.fcm.FcmNotificationChannels
import com.example.data.local.OfficerAuthManager
import com.example.data.local.SipagarFirestore
import com.example.training.SandboxTrainingManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Representasi state sinkronisasi real-time Mode Darurat lintas perangkat
 * dari dokumen pusat Firestore `app_settings/emergency_mode`.
 */
data class EmergencyModeState(
    val mode: String = EmergencyModeSyncRepository.MODE_KONDUSIF,
    val updatedAt: Long = 0L,
    val updatedBy: String = "",
    val updatedByName: String = "",
    val updatedByNip: String = "",
    val version: Int = 0,
    val isFromCache: Boolean = true,
    val isSyncing: Boolean = false,
    val lastError: String? = null
) {
    val isDarurat: Boolean
        get() = mode.equals(EmergencyModeSyncRepository.MODE_DARURAT, ignoreCase = true)

    val isKondusif: Boolean
        get() = !isDarurat
}

/**
 * Repository additive untuk sinkronisasi real-time Mode Darurat (`kondusif` <-> `darurat`)
 * antarperangkat SIPAGAR KITA melalui database Firestore bernama `SipagarFirestore`.
 *
 * Prinsip arsitektur:
 * - Dokumen pusat: `app_settings/emergency_mode` (`mode`, `updatedAt`, `updatedBy`, `updatedByName`, `version`).
 * - Offline-first: membaca cache SharedPreferences lokal saat startup/offline.
 * - Anti-loop: listener penerima HANYA membaca dan memperbarui state lokal — TIDAK pernah menulis balik ke Firestore.
 * - Idempoten: mengabaikan snapshot duplikat dengan `(mode, version)` yang sama dan mencegah notifikasi ganda.
 * - RBAC ketat: hanya sesi Admin (`isAdministratorSessionActive()` / peran Admin/Manajer/Kalaksa/SuperAdmin)
 *   yang dapat menulis perubahan mode; perangkat non-admin bersifat read-only.
 */
class EmergencyModeSyncRepository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext ?: context
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadCachedState())
    val state: StateFlow<EmergencyModeState> = _state.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null
    private val isListenerRegistered = AtomicBoolean(false)

    @Volatile
    private var hasSeenInitialSnapshot: Boolean = false

    @Volatile
    private var lastAppliedMode: String = _state.value.mode

    @Volatile
    private var lastAppliedVersion: Int = _state.value.version

    @Volatile
    private var lastSelfWrittenVersion: Int = -1

    /**
     * Memasang listener real-time ke `app_settings/emergency_mode` menggunakan [SipagarFirestore].
     * Aman dipanggil berulang kali (idempoten). Tidak pernah menulis balik ke Firestore.
     */
    fun startRealtimeListener() {
        if (!isListenerRegistered.compareAndSet(false, true)) return

        runCatching {
            val db = SipagarFirestore.get()
            listenerRegistration = db
                .collection(COLLECTION_APP_SETTINGS)
                .document(DOC_EMERGENCY_MODE)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Listener emergency_mode error: ${error.message}")
                        _state.value = _state.value.copy(
                            isFromCache = true,
                            lastError = null
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val fromCache = snapshot.metadata.isFromCache

                    if (!snapshot.exists()) {
                        // Dokumen belum dibuat di server: pertahankan state Kondusif default (anti-loop: jangan tulis!).
                        hasSeenInitialSnapshot = true
                        val current = _state.value
                        if (current.isFromCache != fromCache) {
                            _state.value = current.copy(isFromCache = fromCache)
                        }
                        return@addSnapshotListener
                    }

                    val rawMode = snapshot.getString(FIELD_MODE)?.trim()?.lowercase().orEmpty()
                    val normalizedMode = when (rawMode) {
                        MODE_DARURAT -> MODE_DARURAT
                        MODE_KONDUSIF -> MODE_KONDUSIF
                        else -> {
                            Log.w(TAG, "Nilai mode tidak dikenal pada app_settings/emergency_mode: '$rawMode'")
                            return@addSnapshotListener
                        }
                    }

                    val updatedAt = snapshot.getLong(FIELD_UPDATED_AT)
                        ?: snapshot.getTimestamp(FIELD_UPDATED_AT)?.toDate()?.time
                        ?: 0L
                    val updatedBy = snapshot.getString(FIELD_UPDATED_BY).orEmpty()
                    val updatedByName = snapshot.getString(FIELD_UPDATED_BY_NAME).orEmpty()
                    val updatedByNip = snapshot.getString(FIELD_UPDATED_BY_NIP).orEmpty()
                    val version = (snapshot.getLong(FIELD_VERSION) ?: 0L).toInt().coerceAtLeast(0)

                    val previousMode = lastAppliedMode
                    val isDuplicateEvent = hasSeenInitialSnapshot &&
                        version == lastAppliedVersion &&
                        normalizedMode == previousMode

                    val updatedState = EmergencyModeState(
                        mode = normalizedMode,
                        updatedAt = updatedAt,
                        updatedBy = updatedBy,
                        updatedByName = updatedByName,
                        updatedByNip = updatedByNip,
                        version = version,
                        isFromCache = fromCache,
                        isSyncing = false,
                        lastError = null
                    )

                    if (isDuplicateEvent) {
                        if (_state.value.isFromCache != fromCache) {
                            _state.value = _state.value.copy(isFromCache = fromCache)
                        }
                        return@addSnapshotListener
                    }

                    // Abaikan snapshot cache lebih lama jika kita sudah menerima versi lebih baru dari server
                    if (lastAppliedVersion > 0 && version < lastAppliedVersion) {
                        return@addSnapshotListener
                    }

                    val wasInitialSnapshot = !hasSeenInitialSnapshot
                    hasSeenInitialSnapshot = true
                    lastAppliedMode = normalizedMode
                    lastAppliedVersion = version

                    persistCachedState(updatedState)
                    _state.value = updatedState

                    // Notifikasi lokal additive saat transisi kondusif -> darurat dari perangkat Admin lain
                    val lastNotifiedVersion = prefs.getInt(KEY_LAST_NOTIFIED_DARURAT_VERSION, 0)
                    val isSelfWrite = version > 0 && version == lastSelfWrittenVersion
                    val shouldNotifyDarurat = !wasInitialSnapshot &&
                        !isSelfWrite &&
                        previousMode == MODE_KONDUSIF &&
                        normalizedMode == MODE_DARURAT &&
                        version > lastNotifiedVersion

                    if (shouldNotifyDarurat) {
                        prefs.edit().putInt(KEY_LAST_NOTIFIED_DARURAT_VERSION, version).apply()
                        postEmergencyModeChangedNotification(updatedByName)
                    }
                }
        }.onFailure { err ->
            isListenerRegistered.set(false)
            Log.w(TAG, "Gagal memasang listener emergency_mode: ${err.message}")
        }
    }

    /**
     * Menghentikan listener (opsional, misalnya pada cleanup test).
     */
    fun stopRealtimeListener() {
        listenerRegistration?.remove()
        listenerRegistration = null
        isListenerRegistered.set(false)
    }

    /**
     * Penulisan Mode Darurat khusus oleh Admin.
     * - Tidak mengubah state lokal permanen sebelum transaksi server mengonfirmasi.
     * - Jika gagal jaringan/RBAC, mengembalikan [Result.failure] dengan pesan yang jelas.
     */
    suspend fun setEmergencyModeByAdmin(
        targetMode: String,
        updatedByName: String,
        isAdminSessionActive: Boolean,
        officerRole: String,
        updatedByNip: String = ""
    ): Result<EmergencyModeState> {
        if (OfficerAuthManager.isDemoSessionActive(appContext) || SandboxTrainingManager.isSandboxModeActive()) {
            return Result.failure(
                SecurityException("Mode Demo/Sandbox tidak diizinkan mengubah status Darurat pusat.")
            )
        }
        if (!isAdminAuthorizedForToggle(isAdminSessionActive, officerRole)) {
            return Result.failure(
                SecurityException("Akses ditolak: Hanya Admin/SuperAdmin atau Manajer Pusdalops-PB yang dapat mengubah Mode Darurat.")
            )
        }

        val normalizedMode = when (targetMode.trim().lowercase()) {
            MODE_DARURAT -> MODE_DARURAT
            MODE_KONDUSIF -> MODE_KONDUSIF
            else -> return Result.failure(IllegalArgumentException("Mode tidak valid: $targetMode"))
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid?.trim().orEmpty()
        if (uid.isBlank()) {
            val msg = "Sesi autentikasi server belum siap. Silakan masuk ulang lalu coba kembali."
            _state.value = _state.value.copy(isSyncing = false, lastError = msg)
            return Result.failure(IllegalStateException(msg))
        }

        val actorName = updatedByName.trim().ifBlank { "Administrator BPBD" }.take(150)
        val cleanNip = normalizeNip(updatedByNip)
        _state.value = _state.value.copy(isSyncing = true, lastError = null)

        return try {
            val db = SipagarFirestore.get()
            val docRef = db.collection(COLLECTION_APP_SETTINGS).document(DOC_EMERGENCY_MODE)
            val nowMs = System.currentTimeMillis()

            val committedState = db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val serverVersion = if (snapshot.exists()) {
                    (snapshot.getLong(FIELD_VERSION) ?: 0L).toInt().coerceAtLeast(0)
                } else {
                    0
                }
                val nextVersion = serverVersion + 1
                val payload = hashMapOf<String, Any>(
                    FIELD_MODE to normalizedMode,
                    FIELD_UPDATED_AT to nowMs,
                    FIELD_UPDATED_BY to uid,
                    FIELD_UPDATED_BY_NAME to actorName,
                    FIELD_VERSION to nextVersion
                )
                if (cleanNip.isNotBlank()) {
                    payload[FIELD_UPDATED_BY_NIP] = cleanNip
                }
                transaction.set(docRef, payload)
                EmergencyModeState(
                    mode = normalizedMode,
                    updatedAt = nowMs,
                    updatedBy = uid,
                    updatedByName = actorName,
                    updatedByNip = cleanNip,
                    version = nextVersion,
                    isFromCache = false,
                    isSyncing = false,
                    lastError = null
                )
            }.await()

            // Server telah mengonfirmasi penulisan — tandai sebagai self-write agar HP Admin tidak spam notifikasi
            lastSelfWrittenVersion = committedState.version
            lastAppliedMode = committedState.mode
            lastAppliedVersion = committedState.version
            hasSeenInitialSnapshot = true
            persistCachedState(committedState)
            _state.value = committedState

            Result.success(committedState)
        } catch (e: CancellationException) {
            _state.value = _state.value.copy(isSyncing = false)
            throw e
        } catch (e: Exception) {
            val rawMessage = e.message.orEmpty()
            val friendlyMessage = when {
                rawMessage.contains("PERMISSION_DENIED", ignoreCase = true) ->
                    "Ditolak server (RBAC): Akun ini belum memiliki hak Admin/Manajer Pusdalops-PB pada officers/{nip}, officers/{uid}, atau klaim token."
                rawMessage.contains("UNAVAILABLE", ignoreCase = true) ||
                    rawMessage.contains("offline", ignoreCase = true) ||
                    rawMessage.contains("network", ignoreCase = true) ->
                    "Gagal terhubung ke server. Status lokal tidak diubah — periksa koneksi internet lalu coba lagi."
                else -> "Gagal memperbarui Mode Darurat: ${rawMessage.ifBlank { "Kesalahan jaringan/server." }}"
            }
            Log.w(TAG, "setEmergencyModeByAdmin gagal: $friendlyMessage")
            // Pertahankan mode sebelumnya (tidak memaksa state lokal berubah sebelum server mengonfirmasi)
            _state.value = _state.value.copy(
                isSyncing = false,
                lastError = friendlyMessage
            )
            Result.failure(IllegalStateException(friendlyMessage, e))
        }
    }

    /**
     * Hook Reset Data Pra-Launching:
     * TIDAK pernah menghapus dokumen `app_settings/emergency_mode`, melainkan menyetel kembali ke `mode = "kondusif"`.
     */
    suspend fun resetToKondusifForPreLaunch(
        updatedByName: String = "Reset Pra-Launching",
        updatedByNip: String = ""
    ): Result<EmergencyModeState> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid?.trim().orEmpty()
        if (uid.isBlank()) {
            return Result.failure(IllegalStateException("User belum terautentikasi untuk reset Mode Darurat."))
        }
        return try {
            val db = SipagarFirestore.get()
            val docRef = db.collection(COLLECTION_APP_SETTINGS).document(DOC_EMERGENCY_MODE)
            val nowMs = System.currentTimeMillis()
            val actorName = updatedByName.trim().ifBlank { "Reset Pra-Launching" }.take(150)
            val cleanNip = normalizeNip(updatedByNip)

            val resetState = db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val serverVersion = if (snapshot.exists()) {
                    (snapshot.getLong(FIELD_VERSION) ?: 0L).toInt().coerceAtLeast(0)
                } else {
                    0
                }
                val nextVersion = serverVersion + 1
                val payload = hashMapOf<String, Any>(
                    FIELD_MODE to MODE_KONDUSIF,
                    FIELD_UPDATED_AT to nowMs,
                    FIELD_UPDATED_BY to uid,
                    FIELD_UPDATED_BY_NAME to actorName,
                    FIELD_VERSION to nextVersion
                )
                if (cleanNip.isNotBlank()) {
                    payload[FIELD_UPDATED_BY_NIP] = cleanNip
                }
                transaction.set(docRef, payload)
                EmergencyModeState(
                    mode = MODE_KONDUSIF,
                    updatedAt = nowMs,
                    updatedBy = uid,
                    updatedByName = actorName,
                    updatedByNip = cleanNip,
                    version = nextVersion,
                    isFromCache = false,
                    isSyncing = false,
                    lastError = null
                )
            }.await()

            lastSelfWrittenVersion = resetState.version
            lastAppliedMode = resetState.mode
            lastAppliedVersion = resetState.version
            hasSeenInitialSnapshot = true
            persistCachedState(resetState)
            _state.value = resetState
            Result.success(resetState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "resetToKondusifForPreLaunch dilewati: ${e.message}")
            Result.failure(e)
        }
    }

    private fun postEmergencyModeChangedNotification(updatedByName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        runCatching {
            FcmNotificationChannels.initAllChannels(appContext)
            val actor = updatedByName.ifBlank { "Admin BPBD" }
            val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("EXTRA_NAVIGATE_TAB", 1)
            }
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID_EMERGENCY_MODE,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(appContext, FcmNotificationChannels.CH_PERINGATAN_DINI)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setColor(0xFFDC2626.toInt())
                .setContentTitle("MODE DARURAT DIAKTIFKAN")
                .setContentText("Status Pusdalops berubah ke DARURAT oleh $actor.")
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("Status operasional SIPAGAR KITA telah diubah menjadi TANGGAP DARURAT oleh $actor. Seluruh petugas siaga.")
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID_EMERGENCY_MODE, notification)
        }.onFailure { err ->
            Log.w(TAG, "Notifikasi lokal mode darurat dilewati: ${err.message}")
        }
    }

    private fun loadCachedState(): EmergencyModeState {
        return try {
            val cachedMode = prefs.getString(KEY_MODE, MODE_KONDUSIF)
                ?.trim()
                ?.lowercase()
                ?.takeIf { it == MODE_DARURAT || it == MODE_KONDUSIF }
                ?: MODE_KONDUSIF
            EmergencyModeState(
                mode = cachedMode,
                updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L),
                updatedBy = prefs.getString(KEY_UPDATED_BY, "").orEmpty(),
                updatedByName = prefs.getString(KEY_UPDATED_BY_NAME, "").orEmpty(),
                updatedByNip = prefs.getString(KEY_UPDATED_BY_NIP, "").orEmpty(),
                version = prefs.getInt(KEY_VERSION, 0),
                isFromCache = true,
                isSyncing = false,
                lastError = null
            )
        } catch (_: Exception) {
            EmergencyModeState()
        }
    }

    private fun persistCachedState(state: EmergencyModeState) {
        try {
            prefs.edit()
                .putString(KEY_MODE, state.mode)
                .putLong(KEY_UPDATED_AT, state.updatedAt)
                .putString(KEY_UPDATED_BY, state.updatedBy)
                .putString(KEY_UPDATED_BY_NAME, state.updatedByName)
                .putString(KEY_UPDATED_BY_NIP, state.updatedByNip)
                .putInt(KEY_VERSION, state.version)
                .apply()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "EmergencyModeSync"

        const val COLLECTION_APP_SETTINGS = "app_settings"
        const val DOC_EMERGENCY_MODE = "emergency_mode"

        const val FIELD_MODE = "mode"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val FIELD_UPDATED_BY = "updatedBy"
        const val FIELD_UPDATED_BY_NAME = "updatedByName"
        const val FIELD_UPDATED_BY_NIP = "updatedByNip"
        const val FIELD_VERSION = "version"

        const val MODE_KONDUSIF = "kondusif"
        const val MODE_DARURAT = "darurat"

        private const val PREFS_NAME = "sipagar_emergency_mode_prefs"
        private const val KEY_MODE = "mode"
        private const val KEY_UPDATED_AT = "updated_at"
        private const val KEY_UPDATED_BY = "updated_by"
        private const val KEY_UPDATED_BY_NAME = "updated_by_name"
        private const val KEY_UPDATED_BY_NIP = "updated_by_nip"
        private const val KEY_VERSION = "version"
        private const val KEY_LAST_NOTIFIED_DARURAT_VERSION = "last_notified_darurat_version"

        private const val NOTIFICATION_ID_EMERGENCY_MODE = 4401

        @Volatile
        private var INSTANCE: EmergencyModeSyncRepository? = null

        fun getInstance(context: Context): EmergencyModeSyncRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: EmergencyModeSyncRepository(context).also { INSTANCE = it }
            }
        }

        /**
         * Memastikan pemeriksaan RBAC UI ketat khusus Admin murni dan pengecualian resmi
         * `Manajer Pusdalops-PB`, selaras dengan `firestore.rules`
         * (`hasStrictEmergencyModeAdminAccess()` / `isStrictEmergencyModeAdminRole`).
         *
         * Secara eksplisit MENOLAK:
         * - `Operator` / `Operator Pusdalops`
         * - `Koord. Administrasi` atau peran lain yang mengandung kata `"administrasi"`
         * - `Supervisor`, `Pengawas`, `Kabid`, `Sekretaris`, `Kalaksa`, `TRC`, `Logistik`
         */
        fun isAdminAuthorizedForToggle(
            isAdminSessionActive: Boolean,
            officerRole: String?
        ): Boolean {
            if (isAdminSessionActive) return true
            return isStrictAdminRole(officerRole) || isManajerPusdalopsRole(officerRole)
        }

        fun isManajerPusdalopsRole(rawRole: String?): Boolean {
            val clean = rawRole?.trim().orEmpty()
            if (clean.isBlank()) return false
            if (clean.contains("administrasi", ignoreCase = true)) return false
            return MANAJER_PUSDALOPS_ROLE_REGEX.matches(clean)
        }

        fun isStrictAdminRole(rawRole: String?): Boolean {
            val clean = rawRole?.trim().orEmpty()
            if (clean.isBlank()) return false
            if (clean.contains("administrasi", ignoreCase = true)) return false
            val compact = clean.lowercase().replace(" ", "").replace("_", "").replace("-", "")
            if (compact == "superadmin" ||
                compact == "admin" ||
                compact == "administrator" ||
                compact == "adminit" ||
                compact == "adminsistem" ||
                compact == "adminsystem"
            ) {
                return true
            }
            return STRICT_ADMIN_ROLE_REGEX.matches(clean)
        }

        private fun normalizeNip(rawNip: String?): String {
            return rawNip?.trim()?.replace(Regex("[\\s\\-]+"), "").orEmpty().take(64)
        }

        private val STRICT_ADMIN_ROLE_REGEX = Regex(
            "(?i)^\\s*(super[\\s_-]*admin|administrator|admin([\\s_-]+(it|sistem|system|utama|pusat))?)\\s*$"
        )

        private val MANAJER_PUSDALOPS_ROLE_REGEX = Regex(
            "(?i)^\\s*manajer\\s+pusdalops.*$"
        )
    }
}
