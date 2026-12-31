package com.example.data.shift

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.OfficerAuthManager
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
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
 * Manajer sinkronisasi offline-first untuk modul Manajemen Shift & Checklist Kesiapan Harian.
 * Mengirim record Room berstatus `PENDING_RELAY` ke koleksi Firestore `pusdalops_shifts`
 * dan `shift_checklists` dengan merge, serta memantau konektivitas jaringan otomatis.
 */
class ShiftSyncManager(
    private val dao: ShiftDao,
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
            Log.d(TAG, "Mode Demo/Sandbox aktif; sinkronisasi shift tetap lokal.")
            return@withLock false
        }

        var allSucceeded = true

        // 1. Relay pusdalops_shifts
        val pendingShifts = try {
            dao.getPendingShifts()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca antrean pusdalops_shifts: ${e.message}")
            allSucceeded = false
            emptyList()
        }

        for (shift in pendingShifts) {
            try {
                firestore.collection(COL_SHIFTS)
                    .document(shift.shiftId)
                    .setMergeWithVersion(shift.toFirestoreMap())
                    .await()
                dao.updateShiftSync(shift.shiftId, SYNC_SENT_CLOUD)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi shift ${shift.shiftId} gagal (tetap PENDING_RELAY): ${e.message}")
            }
        }

        // 2. Relay shift_checklists
        val pendingChecklists = try {
            dao.getPendingChecklists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca antrean shift_checklists: ${e.message}")
            allSucceeded = false
            emptyList()
        }

        for (checklist in pendingChecklists) {
            try {
                firestore.collection(COL_CHECKLISTS)
                    .document(checklist.checklistId)
                    .setMergeWithVersion(checklist.toFirestoreMap())
                    .await()
                dao.updateChecklistSync(checklist.checklistId, SYNC_SENT_CLOUD)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi checklist ${checklist.checklistId} gagal (tetap PENDING_RELAY): ${e.message}")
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
            Log.w(TAG, "Gagal mendaftarkan NetworkCallback Shift: ${e.message}")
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

    fun observeTodayShiftsFromFirestore(
        startOfDay: Long,
        endOfDay: Long,
        scope: CoroutineScope
    ): ListenerRegistration? {
        if (isDemoOrSandboxActive()) return null
        return runCatching {
            firestore.collection(COL_SHIFTS)
                .whereGreaterThanOrEqualTo("tanggal", startOfDay)
                .whereLessThan("tanggal", endOfDay)
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.w(TAG, "Listener pusdalops_shifts gagal: ${error.message}")
                        return@addSnapshotListener
                    }
                    val docs = snapshots?.documents ?: return@addSnapshotListener
                    scope.launch(Dispatchers.IO) {
                        syncMutex.withLock {
                            for (doc in docs) {
                                val remote = parseShiftDocument(doc) ?: continue
                                val local = runCatching { dao.getShiftById(remote.shiftId) }.getOrNull()
                                val shouldApply = local == null ||
                                    (local.syncStatus != SYNC_PENDING_RELAY && remote.timestamp >= local.timestamp)
                                if (shouldApply) {
                                    runCatching { dao.upsertShift(remote) }
                                }
                            }
                        }
                    }
                }
        }.onFailure { e ->
            Log.w(TAG, "Gagal memasang listener pusdalops_shifts: ${e.message}")
        }.getOrNull()
    }

    private fun parseShiftDocument(doc: DocumentSnapshot): PUSShiftsEntity? {
        val shiftId = doc.getString("shiftId")?.trim().orEmpty().ifEmpty { doc.id }
        val shiftType = doc.getString("shiftType")?.trim().orEmpty()
        val petugasNip = doc.getString("petugasNip")?.trim().orEmpty()
        val petugasName = doc.getString("petugasName")?.trim().orEmpty()
        val jamMulai = doc.getLong("jamMulai") ?: return null
        val jamSelesai = doc.getLong("jamSelesai") ?: return null
        val tanggal = doc.getLong("tanggal") ?: return null
        if (shiftId.isEmpty() || shiftType.isEmpty() || petugasNip.isEmpty() || petugasName.isEmpty()) {
            return null
        }
        return PUSShiftsEntity(
            shiftId = shiftId,
            shiftType = shiftType,
            tanggal = tanggal,
            jamMulai = jamMulai,
            jamSelesai = jamSelesai,
            petugasNip = petugasNip,
            petugasName = petugasName,
            petugasRole = doc.getString("petugasRole")?.trim().orEmpty().ifEmpty { "Operator" },
            status = doc.getString("status")?.trim().orEmpty().ifEmpty { ShiftStatus.AKTIF },
            catatanShift = doc.getString("catatanShift")?.trim()?.takeIf { it.isNotEmpty() },
            jumlahLaporanDitangani = (doc.getLong("jumlahLaporanDitangani") ?: 0L).toInt(),
            jumlahSOSDitangani = (doc.getLong("jumlahSOSDitangani") ?: 0L).toInt(),
            isSerahTerimaDone = doc.getBoolean("isSerahTerimaDone") ?: false,
            serahTerimaKeNip = doc.getString("serahTerimaKeNip")?.trim()?.takeIf { it.isNotEmpty() },
            serahTerimaKeName = doc.getString("serahTerimaKeName")?.trim()?.takeIf { it.isNotEmpty() },
            serahTerimaAt = doc.getLong("serahTerimaAt"),
            catatanSerahTerima = doc.getString("catatanSerahTerima")?.trim()?.takeIf { it.isNotEmpty() },
            petugasMasukBerikutnya = doc.getString("petugasMasukBerikutnya")?.trim()?.takeIf { it.isNotEmpty() },
            timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis(),
            syncStatus = SYNC_SENT_CLOUD
        )
    }

    private fun triggerSync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auto-sync Shift gagal: ${e.message}")
            }
        }
    }

    private fun isNetworkOnline(cm: ConnectivityManager): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun PUSShiftsEntity.toFirestoreMap(): Map<String, Any> = buildMap {
        put("shiftId", shiftId)
        put("shiftType", shiftType)
        put("tanggal", tanggal)
        put("jamMulai", jamMulai)
        put("jamSelesai", jamSelesai)
        put("petugasNip", petugasNip)
        put("petugasName", petugasName)
        put("petugasRole", petugasRole)
        put("status", status)
        val cleanCatatan = catatanShift?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanCatatan != null) {
            put("catatanShift", cleanCatatan)
        } else {
            put("catatanShift", FieldValue.delete())
        }
        put("jumlahLaporanDitangani", jumlahLaporanDitangani)
        put("jumlahSOSDitangani", jumlahSOSDitangani)
        put("isSerahTerimaDone", isSerahTerimaDone)
        serahTerimaKeNip?.let { put("serahTerimaKeNip", it) }
        serahTerimaKeName?.let { put("serahTerimaKeName", it) }
        serahTerimaAt?.let { put("serahTerimaAt", it) }
        catatanSerahTerima?.let { put("catatanSerahTerima", it) }
        petugasMasukBerikutnya?.let { put("petugasMasukBerikutnya", it) }
        put("timestamp", timestamp)
        put("syncStatus", SYNC_SENT_CLOUD)
    }

    private fun ShiftChecklistEntity.toFirestoreMap(): Map<String, Any> = buildMap {
        put("checklistId", checklistId)
        put("shiftId", shiftId)
        put("petugasNip", petugasNip)
        put("petugasName", petugasName)
        put("tanggal", tanggal)
        put("checklistType", checklistType)
        htBerfungsi?.let { put("htBerfungsi", it) }
        htBateraiPersen?.let { put("htBateraiPersen", it) }
        kendaraanSiap?.let { put("kendaraanSiap", it) }
        kendaraanBbmPersen?.let { put("kendaraanBbmPersen", it) }
        sirineBerfungsi?.let { put("sirineBerfungsi", it) }
        p3kLengkap?.let { put("p3kLengkap", it) }
        logistikStokKritis?.let { put("logistikStokKritis", it) }
        laptopBerfungsi?.let { put("laptopBerfungsi", it) }
        gensetBerfungsi?.let { put("gensetBerfungsi", it) }
        pompaAirBerfungsi?.let { put("pompaAirBerfungsi", it) }
        perahuKaretSiap?.let { put("perahuKaretSiap", it) }
        catatan?.let { put("catatan", it) }
        put("allChecksPassed", allChecksPassed)
        warningList?.let { put("warningList", it) }
        put("timestamp", timestamp)
        put("syncStatus", SYNC_SENT_CLOUD)
    }

    companion object {
        private const val TAG = "ShiftSyncManager"
        const val COL_SHIFTS = "pusdalops_shifts"
        const val COL_CHECKLISTS = "shift_checklists"
        const val SYNC_PENDING_RELAY = "PENDING_RELAY"
        const val SYNC_SENT_CLOUD = "SENT_CLOUD"
    }
}
