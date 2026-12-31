package com.example.data.sync

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.DonationEntity
import com.example.data.local.DonationEntityDao
import com.example.data.local.DonationSyncStatus
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DonationManager
import com.example.training.SandboxTrainingManager
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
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
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DonationSyncReport(
    val uploadedCount: Int = 0,
    val pulledCount: Int = 0,
    val allSucceeded: Boolean = true,
    val message: String = ""
)

/**
 * Manajer sinkronisasi offline-first untuk modul Donasi & CSR (`donations`).
 * Mengunggah antrean berstatus `PENDING_RELAY` dari Room ke koleksi Cloud Firestore `donations`
 * menggunakan `SetOptions.merge()`, lalu memperbarui `syncStatus` lokal menjadi `SENT_CLOUD`.
 * Juga memantau perubahan konektivitas untuk auto-relay dan mendukung pull data lintas perangkat petugas.
 */
class DonationSyncManager(
    private val dao: DonationEntityDao,
    private val firestore: FirebaseFirestore
) {

    suspend fun syncPendingToFirestore(
        officerRole: String
    ): DonationSyncReport {
        return Companion.syncPendingToFirestore(
            dao = dao,
            firestore = firestore,
            officerRole = officerRole
        )
    }

    companion object {
        private const val TAG = "DonationSyncManager"
        const val COLLECTION_DONATIONS = "donations"

        private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val syncMutex = Mutex()
        private val isCallbackRegistered = AtomicBoolean(false)

        @Volatile
        private var networkCallback: ConnectivityManager.NetworkCallback? = null

        suspend fun syncPendingToFirestore(context: Context): DonationSyncReport {
            val appCtx = context.applicationContext
            if (SandboxTrainingManager.isSandboxModeActive()) {
                return DonationSyncReport(
                    allSucceeded = false,
                    message = "Mode Sandbox Demo aktif — sinkronisasi Cloud produksi diblokir."
                )
            }
            val authManager = OfficerAuthManager(appCtx)
            if (!authManager.isOfficerLoggedIn()) {
                return DonationSyncReport(
                    allSucceeded = false,
                    message = "Sesi petugas BPBD diperlukan untuk sinkronisasi Donasi & CSR."
                )
            }
            val officerRole = authManager.getOfficerRole().trim()
            if (!DonationManager.hasDonationRbacAccess(officerRole)) {
                return DonationSyncReport(
                    allSucceeded = false,
                    message = "Role '$officerRole' tidak memiliki izin sinkronisasi Donasi & CSR."
                )
            }
            val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            if (currentUser == null) {
                return DonationSyncReport(
                    allSucceeded = false,
                    message = "Firebase Auth belum aktif; data tersimpan aman di antrean PENDING_RELAY."
                )
            }
            val dao = AppDatabase.getDatabase(appCtx).donationEntityDao()
            val firestore = FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull()
                ?: return DonationSyncReport(
                    allSucceeded = false,
                    message = "Firestore belum tersedia; data tersimpan di Room (PENDING_RELAY)."
                )
            return syncPendingToFirestore(
                dao = dao,
                firestore = firestore,
                officerRole = officerRole
            )
        }

        suspend fun syncPendingToFirestore(
            dao: DonationEntityDao,
            firestore: FirebaseFirestore,
            officerRole: String
        ): DonationSyncReport = syncMutex.withLock {
            if (!DonationManager.hasDonationRbacAccess(officerRole)) {
                return@withLock DonationSyncReport(
                    allSucceeded = false,
                    message = "Role tidak berwenang melakukan sinkronisasi donasi."
                )
            }

            var uploaded = 0
            var allSucceeded = true
            val pendingList = dao.getPendingRelayDonations()

            for (item in pendingList) {
                try {
                    awaitTask(
                        firestore.collection(COLLECTION_DONATIONS)
                            .document(item.donationId)
                            .setMergeWithVersion(item.toFirestoreMap(officerRole))
                    )
                    dao.updateSyncStatus(item.donationId, DonationSyncStatus.SENT_CLOUD)
                    uploaded++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Log.w(TAG, "Gagal menyinkronkan donasi ${item.donationId}: ${e.message}")
                }
            }

            val pulled = pullFromFirestoreInternal(dao, firestore)
            val msg = when {
                pendingList.isEmpty() && pulled == 0 -> "Semua data donasi sudah sinkron."
                allSucceeded -> "Sinkronisasi selesai: $uploaded diunggah, $pulled diperbarui dari Cloud."
                else -> "Sebagian tertunda ($uploaded diunggah); sisa antrean tetap PENDING_RELAY."
            }
            DonationSyncReport(
                uploadedCount = uploaded,
                pulledCount = pulled,
                allSucceeded = allSucceeded,
                message = msg
            )
        }

        private suspend fun pullFromFirestoreInternal(
            dao: DonationEntityDao,
            firestore: FirebaseFirestore
        ): Int {
            return try {
                val snapshot = awaitTask(firestore.collection(COLLECTION_DONATIONS).get())
                var count = 0
                val toUpsert = mutableListOf<DonationEntity>()
                for (doc in snapshot.documents) {
                    val donationId = doc.getString("donationId")?.takeIf { it.isNotBlank() } ?: doc.id
                    val existing = dao.getDonationById(donationId)
                    if (existing?.syncStatus == DonationSyncStatus.PENDING_RELAY) {
                        continue
                    }
                    val donorName = doc.getString("donorName")?.takeIf { it.isNotBlank() } ?: continue
                    val donorOrg = doc.getString("donorOrg") ?: "Donatur"
                    val type = doc.getString("type") ?: continue
                    val amountOrQty = doc.getDouble("amountOrQty")
                        ?: doc.getLong("amountOrQty")?.toDouble()
                        ?: continue
                    val unit = doc.getString("unit") ?: "Paket"
                    val receivedAt = doc.getLong("receivedAt") ?: continue
                    val receivedByNip = doc.getString("receivedByNip") ?: continue
                    val targetIncidentId = doc.getString("targetIncidentId") ?: "UMUM"
                    val receiptNo = doc.getString("receiptNo") ?: continue
                    val notes = doc.getString("notes") ?: ""

                    toUpsert.add(
                        DonationEntity(
                            donationId = donationId,
                            donorName = donorName,
                            donorOrg = donorOrg,
                            type = type,
                            amountOrQty = amountOrQty,
                            unit = unit,
                            receivedAt = receivedAt,
                            receivedByNip = receivedByNip,
                            targetIncidentId = targetIncidentId,
                            receiptNo = receiptNo,
                            notes = notes,
                            syncStatus = DonationSyncStatus.SENT_CLOUD
                        )
                    )
                    count++
                }
                if (toUpsert.isNotEmpty()) {
                    dao.upsertDonations(toUpsert)
                }
                count
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menarik daftar donasi dari Firestore: ${e.message}")
                0
            }
        }

        fun observeConnectivityAndSync(context: Context) {
            val appCtx = context.applicationContext
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return

            if (isInternetAvailable(cm)) {
                triggerImmediateSync(appCtx)
            }

            if (!isCallbackRegistered.compareAndSet(false, true)) return

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (isInternetAvailable(cm)) {
                        triggerImmediateSync(appCtx)
                    }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    if (online) {
                        triggerImmediateSync(appCtx)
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
                Log.w(TAG, "Gagal mendaftarkan observer konektivitas donasi: ${e.message}")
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

        private fun triggerImmediateSync(appCtx: Context) {
            syncScope.launch {
                runCatching { syncPendingToFirestore(appCtx) }
                    .onFailure { Log.w(TAG, "Auto-sync donasi gagal: ${it.message}") }
            }
        }

        private fun isInternetAvailable(cm: ConnectivityManager): Boolean {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }

        fun DonationEntity.toFirestoreMap(receivedByRole: String): Map<String, Any> = buildMap {
            put("donationId", donationId)
            put("donorName", donorName)
            put("donorOrg", donorOrg)
            put("type", type)
            put("amountOrQty", amountOrQty)
            put("unit", unit)
            put("receivedAt", receivedAt)
            put("receivedByNip", receivedByNip)
            put("receivedByRole", receivedByRole.trim().ifBlank { "Operator" })
            put("targetIncidentId", targetIncidentId)
            put("receiptNo", receiptNo)
            put("notes", notes)
            put("syncStatus", DonationSyncStatus.SENT_CLOUD)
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
