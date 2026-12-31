package com.example.data.sync

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.PatientReferralEntity
import com.example.data.local.PoskoHealthDao
import com.example.data.local.PoskoHealthSyncStatus
import com.example.data.local.PsychosocialLogEntity
import com.example.data.local.ShelterHealthDailyEntity
import com.example.data.local.ShelterMedicineStockEntity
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
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Manajer sinkronisasi offline-first untuk modul "Surveilans Kesehatan & Psikososial Posko".
 *
 * Mengunggah antrean berstatus `PENDING_RELAY` dari Room ke 4 koleksi Cloud Firestore:
 * - `shelter_health_daily`
 * - `shelter_medicine_stock`
 * - `patient_referrals`
 * - `psychosocial_logs`
 * menggunakan `SetOptions.merge()`, lalu memperbarui status lokal menjadi `SENT_CLOUD`.
 * Juga memantau konektivitas via [ConnectivityManager] untuk auto-relay otomatis saat online.
 */
class PoskoHealthSyncManager(
    private val dao: PoskoHealthDao,
    private val firestore: FirebaseFirestore
) {

    suspend fun syncPendingToFirestore(): Boolean {
        return Companion.syncPendingToFirestore(dao = dao, firestore = firestore)
    }

    fun observeConnectivityAndSync(context: Context) {
        Companion.observeConnectivityAndSync(context = context, dao = dao)
    }

    companion object {
        private const val TAG = "PoskoHealthSyncManager"

        const val COLLECTION_HEALTH_DAILY = "shelter_health_daily"
        const val COLLECTION_MEDICINE_STOCK = "shelter_medicine_stock"
        const val COLLECTION_PATIENT_REFERRALS = "patient_referrals"
        const val COLLECTION_PSYCHOSOCIAL_LOGS = "psychosocial_logs"

        private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val syncMutex = Mutex()
        private val isCallbackRegistered = AtomicBoolean(false)

        @Volatile
        private var networkCallback: ConnectivityManager.NetworkCallback? = null

        suspend fun syncPendingToFirestore(context: Context): Boolean {
            val appCtx = context.applicationContext
            val dao = AppDatabase.getDatabase(appCtx).poskoHealthDao()
            val firestore = FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() ?: return false
            return syncPendingToFirestore(dao = dao, firestore = firestore)
        }

        suspend fun syncPendingToFirestore(
            dao: PoskoHealthDao,
            firestore: FirebaseFirestore
        ): Boolean = syncMutex.withLock {
            var allSucceeded = true

            // 1. Laporan harian surveilans kesehatan posko
            val pendingDaily = dao.getPendingHealthDaily()
            for (entry in pendingDaily) {
                try {
                    awaitTask(
                        firestore.collection(COLLECTION_HEALTH_DAILY)
                            .document(entry.healthDailyId)
                            .setMergeWithVersion(entry.toFirestoreMap())
                    )
                    dao.updateHealthDailySyncStatus(entry.healthDailyId, PoskoHealthSyncStatus.SENT_CLOUD)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Log.w(TAG, "Sinkronisasi laporan harian ${entry.healthDailyId} gagal: ${e.message}")
                }
            }

            // 2. Stok obat posko
            val pendingMedicines = dao.getPendingMedicineStocks()
            for (stock in pendingMedicines) {
                try {
                    awaitTask(
                        firestore.collection(COLLECTION_MEDICINE_STOCK)
                            .document(stock.medicineId)
                            .setMergeWithVersion(stock.toFirestoreMap())
                    )
                    dao.updateMedicineStockSyncStatus(stock.medicineId, PoskoHealthSyncStatus.SENT_CLOUD)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Log.w(TAG, "Sinkronisasi stok obat ${stock.medicineId} gagal: ${e.message}")
                }
            }

            // 3. Rujukan pasien IGD
            val pendingReferrals = dao.getPendingPatientReferrals()
            for (referral in pendingReferrals) {
                try {
                    awaitTask(
                        firestore.collection(COLLECTION_PATIENT_REFERRALS)
                            .document(referral.referralId)
                            .setMergeWithVersion(referral.toFirestoreMap())
                    )
                    dao.updatePatientReferralSyncStatus(referral.referralId, PoskoHealthSyncStatus.SENT_CLOUD)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Log.w(TAG, "Sinkronisasi rujukan ${referral.referralId} gagal: ${e.message}")
                }
            }

            // 4. Log dukungan psikososial
            val pendingPsychosocial = dao.getPendingPsychosocialLogs()
            for (log in pendingPsychosocial) {
                try {
                    awaitTask(
                        firestore.collection(COLLECTION_PSYCHOSOCIAL_LOGS)
                            .document(log.sessionId)
                            .setMergeWithVersion(log.toFirestoreMap())
                    )
                    dao.updatePsychosocialLogSyncStatus(log.sessionId, PoskoHealthSyncStatus.SENT_CLOUD)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Log.w(TAG, "Sinkronisasi log psikososial ${log.sessionId} gagal: ${e.message}")
                }
            }

            allSucceeded
        }

        fun observeConnectivityAndSync(
            context: Context,
            dao: PoskoHealthDao = AppDatabase.getDatabase(context.applicationContext).poskoHealthDao()
        ) {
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
                Log.w(TAG, "Gagal mendaftarkan ConnectivityManager NetworkCallback kesehatan posko: ${e.message}")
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

        private fun triggerImmediateSync(appCtx: Context, dao: PoskoHealthDao) {
            syncScope.launch {
                try {
                    val firestore = FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() ?: return@launch
                    syncPendingToFirestore(dao = dao, firestore = firestore)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Auto-sync kesehatan posko gagal: ${e.message}")
                }
            }
        }

        private fun isInternetAvailable(cm: ConnectivityManager): Boolean {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }

        private fun ShelterHealthDailyEntity.toFirestoreMap(): Map<String, Any> = buildMap {
            put("healthDailyId", healthDailyId)
            put("poskoId", poskoId)
            put("tanggal", tanggal)
            put("totalPengungsi", totalPengungsi)
            put("balita", balita)
            put("ibuHamil", ibuHamil)
            put("lansia", lansia)
            put("disabilitas", disabilitas)
            put("kasusDiare", kasusDiare)
            put("kasusDemam", kasusDemam)
            put("kasusIspa", kasusIspa)
            put("kasusLain", kasusLain)
            keluhanUtama?.let { put("keluhanUtama", it) }
            catatan?.let { put("catatan", it) }
            put("petugasNip", petugasNip)
            put("petugasName", petugasName)
            put("timestamp", timestamp)
            put("syncStatus", PoskoHealthSyncStatus.SENT_CLOUD)
        }

        private fun ShelterMedicineStockEntity.toFirestoreMap(): Map<String, Any> = buildMap {
            put("medicineId", medicineId)
            put("poskoId", poskoId)
            put("namaObat", namaObat)
            put("kategori", kategori)
            put("stok", stok)
            put("satuan", satuan)
            expiredAt?.let { put("expiredAt", it) }
            put("stokKritisMin", stokKritisMin)
            put("updatedAt", updatedAt)
            put("syncStatus", PoskoHealthSyncStatus.SENT_CLOUD)
        }

        private fun PatientReferralEntity.toFirestoreMap(): Map<String, Any> = buildMap {
            put("referralId", referralId)
            put("poskoId", poskoId)
            put("patientLabel", patientLabel)
            put("nikMasked", nikMasked)
            put("keluhan", keluhan)
            put("triase", triase)
            put("tujuanRs", tujuanRs)
            put("statusAmbulans", statusAmbulans)
            put("petugasNip", petugasNip)
            put("timestamp", timestamp)
            put("syncStatus", PoskoHealthSyncStatus.SENT_CLOUD)
        }

        private fun PsychosocialLogEntity.toFirestoreMap(): Map<String, Any> = buildMap {
            put("sessionId", sessionId)
            put("poskoId", poskoId)
            put("kelompokSasaran", kelompokSasaran)
            put("metode", metode)
            put("jumlahPeserta", jumlahPeserta)
            put("fasilitator", fasilitator)
            catatan?.let { put("catatan", it) }
            put("butuhRujukanPsikolog", butuhRujukanPsikolog)
            put("timestamp", timestamp)
            put("syncStatus", PoskoHealthSyncStatus.SENT_CLOUD)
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
