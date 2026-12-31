package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.DapurUmumLogEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.local.PoskoKitchenWashDao
import com.example.data.local.WashPoskoDailyEntity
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
 * Manajer sinkronisasi offline-first untuk modul Dapur Umum & WASH Posko.
 * Mengunggah antrean berstatus `PENDING_RELAY` ke Cloud Firestore dan
 * memperbarui status lokal menjadi `SENT_CLOUD` setelah sukses.
 */
class PoskoKitchenWashSyncManager(
    private val dao: PoskoKitchenWashDao,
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

    suspend fun syncAllNow(): Boolean = syncPendingToFirestore()

    suspend fun syncPendingToFirestore(): Boolean = syncMutex.withLock {
        if (isDemoOrSandboxActive()) {
            Log.d(TAG, "Mode Demo/Sandbox aktif; sinkronisasi Dapur & WASH tetap lokal.")
            return@withLock false
        }
        var allSucceeded = true

        val pendingDapur = try {
            dao.getPendingDapur()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca antrean dapur_umum_logs: ${e.message}")
            return@withLock false
        }

        for (log in pendingDapur) {
            try {
                firestore.collection(COLLECTION_DAPUR_UMUM)
                    .document(log.logId)
                    .setMergeWithVersion(log.toFirestoreMap())
                    .await()
                dao.updateDapurSync(log.logId, STATUS_SENT_CLOUD)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi dapur ${log.logId} gagal (tetap PENDING_RELAY): ${e.message}")
            }
        }

        val pendingWash = try {
            dao.getPendingWash()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca antrean wash_posko_daily: ${e.message}")
            return@withLock false
        }

        for (wash in pendingWash) {
            try {
                firestore.collection(COLLECTION_WASH_POSKO)
                    .document(wash.washId)
                    .setMergeWithVersion(wash.toFirestoreMap())
                    .await()
                dao.updateWashSync(wash.washId, STATUS_SENT_CLOUD)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi WASH ${wash.washId} gagal (tetap PENDING_RELAY): ${e.message}")
            }
        }

        allSucceeded
    }

    fun observeConnectivityAndSync(context: Context, scope: CoroutineScope) {
        val appCtx = context.applicationContext ?: context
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
            Log.w(TAG, "Gagal mendaftarkan NetworkCallback Dapur & WASH: ${e.message}")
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
                Log.w(TAG, "Auto-sync Dapur Umum & WASH gagal: ${e.message}")
            }
        }
    }

    private fun isNetworkOnline(cm: ConnectivityManager): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun DapurUmumLogEntity.toFirestoreMap(): Map<String, Any> = buildMap {
        put("logId", logId)
        put("poskoId", poskoId)
        put("tanggal", tanggal)
        put("porsiPagi", porsiPagi)
        put("porsiSiang", porsiSiang)
        put("porsiMalam", porsiMalam)
        put("porsiBayiMpasi", porsiBayiMpasi)
        put("porsiIbuMenyusui", porsiIbuMenyusui)
        put("porsiLansia", porsiLansia)
        bahanBakuHarian?.let { put("bahanBakuHarian", it) }
        kebutuhanBahanKurang?.let { put("kebutuhanBahanKurang", it) }
        put("petugasNip", petugasNip)
        put("petugasName", petugasName)
        catatan?.let { put("catatan", it) }
        put("timestamp", timestamp)
        put("syncStatus", STATUS_SENT_CLOUD)
    }

    private fun WashPoskoDailyEntity.toFirestoreMap(): Map<String, Any> = buildMap {
        put("washId", washId)
        put("poskoId", poskoId)
        put("tanggal", tanggal)
        put("totalPengungsi", totalPengungsi)
        put("jumlahJamban", jumlahJamban)
        put("jambanBerfungsi", jambanBerfungsi)
        put("airBersihLiterPerHari", airBersihLiterPerHari)
        put("bilikAmanPerempuan", bilikAmanPerempuan)
        put("bilikAmanAnak", bilikAmanAnak)
        put("tempatSampahTerpisah", tempatSampahTerpisah)
        put("pengelolaanLimbahMedis", pengelolaanLimbahMedis)
        kondisiMck?.let { put("kondisiMck", it) }
        put("petugasNip", petugasNip)
        put("petugasName", petugasName)
        catatan?.let { put("catatan", it) }
        put("timestamp", timestamp)
        put("syncStatus", STATUS_SENT_CLOUD)
    }

    companion object {
        private const val TAG = "PoskoKitchenWashSync"
        const val COLLECTION_DAPUR_UMUM = "dapur_umum_logs"
        const val COLLECTION_WASH_POSKO = "wash_posko_daily"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"
    }
}
