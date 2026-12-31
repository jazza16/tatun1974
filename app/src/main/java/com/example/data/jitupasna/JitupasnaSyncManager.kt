package com.example.data.jitupasna

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.OfficerAuthManager
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manajer sinkronisasi offline-first untuk modul JITUPASNA 5 Sektor (`jitupasna_damage` & `jitupasna_loss`).
 * Mengunggah antrean Room berstatus `PENDING_RELAY` ke Cloud Firestore menggunakan merge
 * dan memperbarui status lokal menjadi `SENT_CLOUD` setelah sukses.
 */
class JitupasnaSyncManager(
    private val dao: JitupasnaDao,
    private val firestore: FirebaseFirestore,
    context: Context? = null
) {
    private val appContext: Context? = context?.applicationContext ?: context
    private val syncMutex = Mutex()
    private val isCallbackRegistered = AtomicBoolean(false)

    @Volatile
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private fun isDemoOrSandboxActive(): Boolean {
        val ctx = appContext
        return SandboxTrainingManager.isSandboxModeActive() ||
            (ctx != null && OfficerAuthManager.isDemoSessionActive(ctx))
    }

    suspend fun syncPendingToFirestore(): Boolean = syncMutex.withLock {
        if (isDemoOrSandboxActive()) {
            Log.d(TAG, "Mode Demo/Sandbox aktif; sinkronisasi JITUPASNA 5 Sektor tetap lokal.")
            return@withLock false
        }

        var allSucceeded = true

        val pendingDamage = try {
            dao.getPendingDamage()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca antrean jitupasna_damage: ${e.message}")
            return@withLock false
        }

        for (item in pendingDamage) {
            try {
                firestore.collection(COL_JITUPASNA_DAMAGE)
                    .document(item.damageId)
                    .setMergeWithVersion(item.toFirestoreMap())
                    .await()
                dao.updateDamageSync(item.damageId, SYNC_SENT)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi damage ${item.damageId} gagal (tetap PENDING_RELAY): ${e.message}")
            }
        }

        val pendingLoss = try {
            dao.getPendingLoss()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca antrean jitupasna_loss: ${e.message}")
            return@withLock false
        }

        for (item in pendingLoss) {
            try {
                firestore.collection(COL_JITUPASNA_LOSS)
                    .document(item.lossId)
                    .setMergeWithVersion(item.toFirestoreMap())
                    .await()
                dao.updateLossSync(item.lossId, SYNC_SENT)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi loss ${item.lossId} gagal (tetap PENDING_RELAY): ${e.message}")
            }
        }

        allSucceeded
    }

    fun observeConnectivityAndSync(context: Context, scope: CoroutineScope) {
        val appCtx = context.applicationContext ?: context
        if (OfficerAuthManager.isDemoSessionActive(appCtx) ||
            SandboxTrainingManager.isSandboxModeActive()
        ) {
            return
        }

        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return

        if (isNetworkOnline(cm)) {
            triggerSync(scope)
        }

        if (!isCallbackRegistered.compareAndSet(false, true)) return

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (isNetworkOnline(cm)) {
                    triggerSync(scope)
                }
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                val online =
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (online) {
                    triggerSync(scope)
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        try {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        } catch (e: Exception) {
            isCallbackRegistered.set(false)
            Log.w(TAG, "Gagal mendaftarkan NetworkCallback JITUPASNA 5 Sektor: ${e.message}")
        }
    }

    fun unregisterConnectivityObserver(context: Context) {
        val appCtx = context.applicationContext ?: context
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = networkCallback ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
        networkCallback = null
        isCallbackRegistered.set(false)
    }

    private fun triggerSync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auto-sync JITUPASNA 5 Sektor gagal: ${e.message}")
            }
        }
    }

    private fun isNetworkOnline(cm: ConnectivityManager): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun JitupasnaDamageEntity.toFirestoreMap(): Map<String, Any> = buildMap {
        put("damageId", damageId)
        put("incidentId", incidentId)
        put("sektor", sektor)
        put("subSektor", subSektor)
        put("lokasi", lokasi)
        latitude?.let { put("latitude", it) }
        longitude?.let { put("longitude", it) }
        put("volume", volume)
        put("satuan", satuan)
        put("nilaiKerusakan", nilaiKerusakan)
        put("sumberData", sumberData)
        dalaRefId?.let { put("dalaRefId", it) }
        fotoUri?.let { put("fotoUri", it) }
        catatan?.let { put("catatan", it) }
        put("petugasNip", petugasNip)
        put("petugasName", petugasName)
        put("timestamp", timestamp)
        put("syncStatus", SYNC_SENT)
    }

    private fun JitupasnaLossEntity.toFirestoreMap(): Map<String, Any> = buildMap {
        put("lossId", lossId)
        put("incidentId", incidentId)
        put("sektor", sektor)
        put("jenisKerugian", jenisKerugian)
        put("subjekTerdampak", subjekTerdampak)
        put("jumlahTerdampak", jumlahTerdampak)
        put("durasiHari", durasiHari)
        put("nilaiKerugianPerHari", nilaiKerugianPerHari)
        put("nilaiKerugianTotal", nilaiKerugianTotal)
        put("lokasi", lokasi)
        catatan?.let { put("catatan", it) }
        put("petugasNip", petugasNip)
        put("petugasName", petugasName)
        put("timestamp", timestamp)
        put("syncStatus", SYNC_SENT)
    }

    companion object {
        private const val TAG = "JitupasnaSyncManager"
        const val COL_JITUPASNA_DAMAGE = "jitupasna_damage"
        const val COL_JITUPASNA_LOSS = "jitupasna_loss"
        const val SYNC_PENDING = "PENDING_RELAY"
        const val SYNC_SENT = "SENT_CLOUD"
    }
}
