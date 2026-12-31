package com.example.data.sync

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.FirestoreHelper
import com.example.data.local.TrcAssetDao
import com.example.data.local.TrcAssetDatabase
import com.example.data.local.TrcAssetEntity
import com.example.data.local.TrcAssetLogEntity
import com.example.data.local.TrcAssetSyncStatus
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Worker & Auto-Relay Sinkronisasi Inventaris Aset TRC:
 * - Mengunggah aset (`trc_assets`) dan log perawatan/pemakaian (`trc_asset_logs`)
 *   yang masih berstatus `PENDING_RELAY` ke Cloud Firestore dengan `SetOptions.merge()`.
 * - Memperbarui status lokal menjadi `SENT_CLOUD` setelah sukses, atau mempertahankan
 *   `PENDING_RELAY` secara aman jika jaringan gagal.
 * - Mendukung WorkManager (`NetworkType.CONNECTED`) dan pantauan real-time
 *   via `ConnectivityManager.NetworkCallback`.
 */
class TrcAssetSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val dao = TrcAssetDatabase.getInstance(applicationContext).trcAssetDao()
            val firestore = FirestoreHelper.getFirestoreOrThrow(applicationContext).getOrNull()
            if (firestore == null) {
                Log.w(TAG, "Firestore belum tersedia saat worker berjalan; menjadwalkan ulang.")
                return if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
            }

            syncPendingToFirestore(dao, firestore)

            val remainingAssets = dao.getPendingAssets()
            val remainingLogs = dao.getPendingLogs()
            if (remainingAssets.isEmpty() && remainingLogs.isEmpty()) {
                Result.success()
            } else if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menjalankan TrcAssetSyncWorker: ${e.message}", e)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "TrcAssetSyncWorker"
        const val COLLECTION_ASSETS = "trc_assets"
        const val COLLECTION_ASSET_LOGS = "trc_asset_logs"
        const val UNIQUE_WORK_NAME = "trc_asset_background_sync"
        private const val MAX_RETRY_ATTEMPTS = 8

        private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val syncMutex = Mutex()
        private val isCallbackRegistered = AtomicBoolean(false)

        @Volatile
        private var networkCallback: ConnectivityManager.NetworkCallback? = null

        suspend fun syncPendingToFirestore(
            dao: TrcAssetDao,
            firestore: FirebaseFirestore
        ): Boolean = syncMutex.withLock {
            var allSucceeded = true

            val pendingAssets = dao.getPendingAssets()
            for (asset in pendingAssets) {
                try {
                    awaitTask(
                        firestore.collection(COLLECTION_ASSETS)
                            .document(asset.assetId)
                            .setMergeWithVersion(asset.toFirestoreMap())
                    )
                    dao.updateAssetSyncStatus(asset.assetId, TrcAssetSyncStatus.SENT_CLOUD)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Log.w(TAG, "Sinkronisasi aset ${asset.assetId} gagal, tetap PENDING_RELAY: ${e.message}")
                }
            }

            val pendingLogs = dao.getPendingLogs()
            for (log in pendingLogs) {
                try {
                    awaitTask(
                        firestore.collection(COLLECTION_ASSET_LOGS)
                            .document(log.logId)
                            .setMergeWithVersion(log.toFirestoreMap())
                    )
                    dao.updateLogSyncStatus(log.logId, TrcAssetSyncStatus.SENT_CLOUD)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Log.w(TAG, "Sinkronisasi log aset ${log.logId} gagal, tetap PENDING_RELAY: ${e.message}")
                }
            }

            allSucceeded
        }

        fun observeConnectivityAndSync(context: Context, dao: TrcAssetDao) {
            val appCtx = context.applicationContext
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return

            if (isInternetAvailable(cm)) {
                triggerImmediateSync(appCtx, dao)
            }

            if (!isCallbackRegistered.compareAndSet(false, true)) return

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (isInternetAvailable(cm)) {
                        triggerImmediateSync(appCtx, dao)
                    }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    if (online) {
                        triggerImmediateSync(appCtx, dao)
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
                Log.w(TAG, "Gagal mendaftarkan ConnectivityManager NetworkCallback aset TRC: ${e.message}")
                enqueueWhenConnected(appCtx)
            }
        }

        fun unregisterConnectivityObserver(context: Context) {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            val cb = networkCallback ?: return
            runCatching { cm.unregisterNetworkCallback(cb) }
            networkCallback = null
            isCallbackRegistered.set(false)
        }

        fun enqueueWhenConnected(context: Context): Boolean {
            return try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = OneTimeWorkRequestBuilder<TrcAssetSyncWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    request
                )
                true
            } catch (e: Exception) {
                Log.w(TAG, "WorkManager aset TRC belum tersedia: ${e.message}")
                false
            }
        }

        private fun triggerImmediateSync(appCtx: Context, dao: TrcAssetDao) {
            syncScope.launch {
                try {
                    val firestore = FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() ?: return@launch
                    val ok = syncPendingToFirestore(dao, firestore)
                    if (!ok) {
                        enqueueWhenConnected(appCtx)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal menjalankan sinkronisasi otomatis aset TRC: ${e.message}")
                    enqueueWhenConnected(appCtx)
                }
            }
        }

        private fun isInternetAvailable(cm: ConnectivityManager): Boolean {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }

        private fun TrcAssetEntity.toFirestoreMap(): Map<String, Any> = buildMap {
            put("assetId", assetId)
            put("name", name)
            put("category", category)
            put("brandType", brandType)
            put("serialOrPlate", serialOrPlate)
            yearAcquired?.let { put("yearAcquired", it) }
            put("storageLocation", storageLocation)
            put("status", status)
            lastServiceDate?.let { put("lastServiceDate", it) }
            nextServiceDate?.let { put("nextServiceDate", it) }
            engineHours?.let { put("engineHours", it) }
            assignedIncidentId?.let { put("assignedIncidentId", it) }
            assignedToNip?.let { put("assignedToNip", it) }
            notes?.let { put("notes", it) }
            put("updatedAt", updatedAt)
            put("syncStatus", TrcAssetSyncStatus.SENT_CLOUD)
        }

        private fun TrcAssetLogEntity.toFirestoreMap(): Map<String, Any> = buildMap {
            put("logId", logId)
            put("assetId", assetId)
            put("type", type)
            put("timestamp", timestamp)
            put("officerNip", officerNip)
            put("officerName", officerName)
            conditionBefore?.let { put("conditionBefore", it) }
            conditionAfter?.let { put("conditionAfter", it) }
            cost?.let { put("cost", it) }
            vendor?.let { put("vendor", it) }
            notes?.let { put("notes", it) }
            photoUri?.let { put("photoUri", it) }
            latitude?.let { put("latitude", it) }
            longitude?.let { put("longitude", it) }
            put("syncStatus", TrcAssetSyncStatus.SENT_CLOUD)
        }

        private suspend fun <T> awaitTask(task: Task<T>): T = suspendCancellableCoroutine { cont ->
            task.addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }.addOnFailureListener { err ->
                if (cont.isActive) cont.resumeWithException(err)
            }
        }
    }
}
