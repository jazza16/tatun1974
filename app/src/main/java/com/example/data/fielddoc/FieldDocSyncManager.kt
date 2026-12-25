package com.example.data.fielddoc

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.util.Log
import com.example.data.local.OfficerAuthManager
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manajer sinkronisasi offline-first untuk modul Dokumentasi Lapangan Real-Time.
 *
 * Mengunggah foto JPEG ter-watermark dari cache lokal ke Firebase Storage,
 * menyimpan metadata beserta hash SHA-256 ke Cloud Firestore (`field_documentations`),
 * memperbarui status Room menjadi `SENT_CLOUD`, dan menyinkronkan audit trail
 * tautan ke Laporan Harian (`field_doc_report_links`).
 */
class FieldDocSyncManager(
    private val dao: FieldDocDao,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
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

    /**
     * Mengunggah seluruh antrean `field_documentations` berstatus `PENDING_RELAY`
     * ke Firebase Storage & Cloud Firestore secara idempoten.
     */
    suspend fun syncPendingToFirestore(): Boolean = syncMutex.withLock {
        if (isDemoOrSandboxActive()) {
            Log.d(TAG, "Mode Demo/Sandbox aktif; sinkronisasi Dokumentasi Lapangan tetap lokal.")
            return@withLock false
        }

        val pendingDocs = try {
            dao.getPendingRelay()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca antrean field_documentations: ${e.message}")
            return@withLock false
        }

        if (pendingDocs.isEmpty()) return@withLock true

        var allSucceeded = true

        for (doc in pendingDocs) {
            try {
                val localFile = File(doc.fotoPath)
                if (!localFile.exists() || !localFile.isFile) {
                    allSucceeded = false
                    Log.w(TAG, "File lokal tidak ditemukan untuk docId=${doc.docId}: ${doc.fotoPath}")
                    continue
                }

                val storageRef = storage.reference
                    .child("$STORAGE_ROOT/${doc.incidentId}/${doc.docId}.jpg")

                storageRef.putFile(Uri.fromFile(localFile)).await()
                val downloadUrl = storageRef.downloadUrl.await().toString()

                firestore.collection(COL_FIELD_DOCUMENTATIONS)
                    .document(doc.docId)
                    .set(doc.toFirestoreMap(downloadUrl), SetOptions.merge())
                    .await()

                dao.updateSyncAndUri(doc.docId, SYNC_SENT_CLOUD, downloadUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi dokumentasi ${doc.docId} gagal (tetap PENDING_RELAY): ${e.message}")
            }
        }

        allSucceeded
    }

    /**
     * Menyinkronkan relasi tautan dokumentasi ke Laporan Harian (`field_doc_report_links`)
     * ke Firestore untuk keperluan audit trail.
     */
    suspend fun syncLinksToFirestore(): Boolean = syncMutex.withLock {
        if (isDemoOrSandboxActive()) {
            Log.d(TAG, "Mode Demo/Sandbox aktif; sinkronisasi field_doc_report_links tetap lokal.")
            return@withLock false
        }

        val links = try {
            dao.getAllLinks()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca field_doc_report_links: ${e.message}")
            return@withLock false
        }

        var allSucceeded = true

        for (link in links) {
            try {
                firestore.collection(COL_FIELD_DOC_REPORT_LINKS)
                    .document(link.linkId)
                    .set(link.toFirestoreMap(), SetOptions.merge())
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi tautan ${link.linkId} gagal: ${e.message}")
            }
        }

        allSucceeded
    }

    /**
     * Memantau konektivitas jaringan menggunakan `ConnectivityManager.NetworkCallback`
     * dan otomatis memicu sinkronisasi dokumentasi & tautan saat perangkat kembali online.
     */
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
            Log.w(TAG, "Gagal mendaftarkan NetworkCallback Dokumentasi Lapangan: ${e.message}")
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
                syncLinksToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auto-sync Dokumentasi Lapangan gagal: ${e.message}")
            }
        }
    }

    private fun isNetworkOnline(cm: ConnectivityManager): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun FieldDocumentationEntity.toFirestoreMap(downloadUrl: String): Map<String, Any> =
        buildMap {
            put("docId", docId)
            put("incidentId", incidentId)
            poskoId?.let { put("poskoId", it) }
            put("kegiatan", kegiatan)
            put("judul", judul)
            deskripsi?.let { put("deskripsi", it) }
            put("fotoUri", downloadUrl)
            put("fotoHash", fotoHash)
            put("fotoSize", fotoSize)
            latitude?.let { put("latitude", it) }
            longitude?.let { put("longitude", it) }
            akurasiGps?.let { put("akurasiGps", it) }
            watermarkText?.let { put("watermarkText", it) }
            put("petugasNip", petugasNip)
            put("petugasName", petugasName)
            put("petugasRole", petugasRole)
            put("timestamp", timestamp)
            deviceId?.let { put("deviceId", it) }
            put("syncStatus", SYNC_SENT_CLOUD)
            attachedToReportId?.let { put("attachedToReportId", it) }
        }

    private fun FieldDocDailyReportLinkEntity.toFirestoreMap(): Map<String, Any> =
        mapOf(
            "linkId" to linkId,
            "docId" to docId,
            "reportId" to reportId,
            "linkedAt" to linkedAt,
            "linkedByNip" to linkedByNip
        )

    companion object {
        private const val TAG = "FieldDocSyncManager"
        private const val STORAGE_ROOT = "field_docs"
        const val COL_FIELD_DOCUMENTATIONS = "field_documentations"
        const val COL_FIELD_DOC_REPORT_LINKS = "field_doc_report_links"
        const val SYNC_PENDING_RELAY = "PENDING_RELAY"
        const val SYNC_SENT_CLOUD = "SENT_CLOUD"
    }
}
