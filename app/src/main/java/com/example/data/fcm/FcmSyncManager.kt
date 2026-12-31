package com.example.data.fcm

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Sync manager offline-first untuk merelay antrean `fcm_tokens` (`PENDING_RELAY` -> `SENT_CLOUD`)
 * ke Firestore secara otomatis ketika jaringan internet kembali tersedia.
 */
object FcmSyncManager {
    private const val TAG = "FcmSyncManager"
    const val SYNC_SENT_CLOUD = "SENT_CLOUD"

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observerRegistered = AtomicBoolean(false)

    suspend fun syncPendingToFirestore(context: Context): Int = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext ?: context
        if (FcmTokenManager.shouldSkipCloud(appCtx)) return@withContext 0

        val db = FirestoreHelper.getFirestoreOrThrow().getOrNull() ?: return@withContext 0
        val dao = AppDatabase.getDatabase(appCtx).fcmTokenDao()
        val pending = try {
            dao.getPendingTokens()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca token pending lokal: ${e.message}")
            return@withContext 0
        }

        var syncedCount = 0
        for (entity in pending) {
            try {
                db.collection(FcmTokenManager.COL_FCM_TOKENS)
                    .document(entity.tokenId)
                    .setMergeWithVersion(FcmTokenManager.entityToFirestoreMap(entity))
                    .await()
                dao.updateTokenSync(entity.tokenId, SYNC_SENT_CLOUD)
                syncedCount += 1
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal relay token pending ${entity.tokenId}: ${e.message}")
            }
        }
        syncedCount
    }

    fun observeConnectivityAndSync(context: Context) {
        val appCtx = context.applicationContext ?: context
        if (!observerRegistered.compareAndSet(false, true)) return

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
                                if (FcmTokenManager.isRegistrationFailed(appCtx)) {
                                    val auth = OfficerAuthManager(appCtx)
                                    val session = com.example.util.SessionManager(appCtx)
                                    if (auth.isOfficerLoggedIn() || session.isPetugasLoggedIn()) {
                                        val nip = auth.getOfficerBadgeId().ifBlank { session.getNipPetugas() }
                                        val name = auth.getOfficerName().ifBlank { session.getNamaPetugas() }
                                        val role = auth.getOfficerRole().ifBlank { session.getJabatanPetugas() }
                                        if (nip.isNotBlank()) {
                                            FcmTokenManager.registerCurrentToken(appCtx, nip, name, role)
                                        }
                                    }
                                }
                                syncPendingToFirestore(appCtx)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w(TAG, "Sync FCM saat online gagal: ${e.message}")
                            }
                        }
                    }
                }
            )
        }.onFailure { e ->
            observerRegistered.set(false)
            Log.w(TAG, "Gagal mendaftarkan ConnectivityManager callback FCM: ${e.message}")
        }
    }
}
