package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.SipagarFirestore
import com.example.util.CleanSlateManager
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

data class CleanSlateEpochState(
    val serverEpoch: Long = 0L,
    val localEpoch: Long = 0L,
    val reason: String = "",
    val requiresReloginAfterPurge: Boolean = false
)

/**
 * Listener real-time additive untuk dokumen `app_settings/clean_slate_epoch` pada
 * database bernama [SipagarFirestore] (BUKAN `(default)`).
 *
 * Tujuan: memungkinkan reset massal perangkat di masa depan cukup dengan menaikkan nilai
 * `epoch` di server tanpa harus merilis APK baru. Bersifat read-only (anti-loop) dan idempoten.
 */
class CleanSlateEpochRepository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext ?: context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(
        CleanSlateEpochState(localEpoch = CleanSlateManager.getLastAppliedEpoch(appContext))
    )
    val state: StateFlow<CleanSlateEpochState> = _state.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null
    private val isListening = AtomicBoolean(false)
    private val isPurging = AtomicBoolean(false)

    fun startListener() {
        if (!isListening.compareAndSet(false, true)) return

        runCatching {
            listenerRegistration = SipagarFirestore.get()
                .collection(COLLECTION_APP_SETTINGS)
                .document(DOC_CLEAN_SLATE_EPOCH)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Listener clean_slate_epoch error: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot == null || !snapshot.exists()) return@addSnapshotListener

                    val serverEpoch = snapshot.getLong(FIELD_EPOCH) ?: return@addSnapshotListener
                    val reason = snapshot.getString(FIELD_REASON).orEmpty()
                    val localEpoch = CleanSlateManager.getLastAppliedEpoch(appContext)

                    if (serverEpoch <= localEpoch) {
                        _state.value = _state.value.copy(
                            serverEpoch = serverEpoch,
                            localEpoch = localEpoch,
                            reason = reason
                        )
                        return@addSnapshotListener
                    }

                    if (!isPurging.compareAndSet(false, true)) return@addSnapshotListener
                    scope.launch {
                        try {
                            val purged = CleanSlateManager.executeRemoteEpochPurge(appContext, serverEpoch)
                            val updatedLocal = CleanSlateManager.getLastAppliedEpoch(appContext)
                            _state.value = CleanSlateEpochState(
                                serverEpoch = serverEpoch,
                                localEpoch = updatedLocal,
                                reason = reason,
                                requiresReloginAfterPurge = purged
                            )
                        } catch (t: Throwable) {
                            Log.w(TAG, "Purge remote clean_slate_epoch gagal: ${t.message}")
                        } finally {
                            isPurging.set(false)
                        }
                    }
                }
        }.onFailure { err ->
            isListening.set(false)
            Log.w(TAG, "Gagal memasang listener clean_slate_epoch: ${err.message}")
        }
    }

    fun stopListener() {
        listenerRegistration?.remove()
        listenerRegistration = null
        isListening.set(false)
    }

    companion object {
        private const val TAG = "CleanSlateEpochRepo"
        const val COLLECTION_APP_SETTINGS = "app_settings"
        const val DOC_CLEAN_SLATE_EPOCH = "clean_slate_epoch"
        const val FIELD_EPOCH = "epoch"
        const val FIELD_REASON = "reason"

        @Volatile
        private var INSTANCE: CleanSlateEpochRepository? = null

        fun getInstance(context: Context): CleanSlateEpochRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CleanSlateEpochRepository(context).also { INSTANCE = it }
            }
        }
    }
}
