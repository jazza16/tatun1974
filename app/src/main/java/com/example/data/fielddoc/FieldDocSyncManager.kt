package com.example.data.fielddoc

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.util.Log
import com.example.data.api.SupabaseClient
import com.example.data.local.OfficerAuthManager
import com.example.security.AppCheckHelper
import com.example.training.SandboxTrainingManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ringkasan hasil sinkronisasi Dokumentasi Lapangan agar UI dapat menampilkan
 * penyebab kegagalan nyata (bukan pesan generik offline/server sibuk).
 */
data class FieldDocSyncResult(
    val allSucceeded: Boolean,
    val syncedCount: Int = 0,
    val failedCount: Int = 0,
    val lastErrorSummary: String? = null,
    val authMissing: Boolean = false
)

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
    suspend fun syncPendingToFirestore(): Boolean = syncPendingWithResult().allSucceeded

    /**
     * Versi terperinci dari [syncPendingToFirestore] yang mengembalikan jumlah item
     * berhasil/gagal beserta ringkasan error yang dapat ditampilkan ke UI/log.
     */
    suspend fun syncPendingWithResult(): FieldDocSyncResult = syncMutex.withLock {
        if (isDemoOrSandboxActive()) {
            Log.d(TAG, "Mode Demo/Sandbox aktif; sinkronisasi Dokumentasi Lapangan tetap lokal.")
            return@withLock FieldDocSyncResult(
                allSucceeded = false,
                lastErrorSummary = "Mode Demo/Sandbox aktif — data disimpan lokal."
            )
        }

        val pendingDocs = try {
            dao.getPendingRelay()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca antrean field_documentations: ${e.message}")
            return@withLock FieldDocSyncResult(
                allSucceeded = false,
                lastErrorSummary = "Gagal membaca antrean lokal."
            )
        }

        if (pendingDocs.isEmpty()) {
            return@withLock FieldDocSyncResult(allSucceeded = true)
        }

        // Pastikan App Check dipanaskan secara aman (dengan backoff otomatis saat 403/rate limit)
        AppCheckHelper.warmUpTokenAsync(TAG)

        // Pastikan sesi Firebase Auth tersedia karena storage.rules & firestore.rules mewajibkan request.auth != null
        val authUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (authUser == null) {
            val msg = "Sesi Firebase Auth belum aktif. Silakan login ulang petugas untuk sinkronisasi."
            Log.w(TAG, "Sinkronisasi ditunda: $msg (pending=${pendingDocs.size})")
            return@withLock FieldDocSyncResult(
                allSucceeded = false,
                failedCount = pendingDocs.size,
                lastErrorSummary = msg,
                authMissing = true
            )
        }

        var syncedCount = 0
        var failedCount = 0
        var lastError: String? = null

        val jpegMetadata = com.example.util.CleanSlateVersionStamp.run {
            StorageMetadata.Builder()
                .setContentType(CONTENT_TYPE_JPEG)
                .withAppVersionCode()
                .build()
        }

        for (doc in pendingDocs) {
            try {
                // Lewati upload ulang jika URL download HTTPS sudah pernah tersimpan (mis. Storage sukses, Firestore sempat gagal)
                val existingHttpsUrl = doc.fotoUri?.takeIf {
                    it.startsWith("https://", ignoreCase = true)
                }

                val downloadUrl = if (existingHttpsUrl != null) {
                    existingHttpsUrl
                } else {
                    val localFile = File(doc.fotoPath)
                    if (!localFile.exists() || !localFile.isFile || localFile.length() <= 0L) {
                        failedCount++
                        lastError = "Berkas foto lokal tidak ditemukan (${doc.docId.take(6)})."
                        Log.w(TAG, "File lokal tidak ditemukan/kosong untuk docId=${doc.docId}: ${doc.fotoPath}")
                        continue
                    }

                    val storagePath = "$STORAGE_ROOT/${doc.incidentId}/${doc.docId}.jpg"
                    val supabaseReady = SupabaseClient.isConfigured() ||
                        SupabaseClient.ensureCloudConfigLoaded(appContext)

                    val url = if (supabaseReady) {
                        val bytes = localFile.readBytes()
                        val sbResult = SupabaseClient.uploadRawJpegBytes(
                            bucket = SupabaseClient.BUCKET_REPORTS,
                            filePath = storagePath,
                            imageBytes = bytes
                        )
                        sbResult.getOrElse { sbErr ->
                            Log.w(
                                TAG,
                                "Upload Supabase Storage gagal untuk ${doc.docId} (${sbErr.message}); mencoba fallback Firebase Storage..."
                            )
                            uploadViaFirebaseWithShortTimeout(localFile, storagePath, jpegMetadata, sbErr)
                        }
                    } else {
                        uploadViaFirebaseWithShortTimeout(localFile, storagePath, jpegMetadata, null)
                    }

                    // Simpan URL HTTPS lebih awal agar jika tulis Firestore gagal, retry berikutnya tidak mengunggah ulang foto
                    runCatching { dao.updateSyncAndUri(doc.docId, SYNC_PENDING_RELAY, url) }
                    url
                }

                firestore.collection(COL_FIELD_DOCUMENTATIONS)
                    .document(doc.docId)
                    .setMergeWithVersion(doc.toFirestoreMap(downloadUrl))
                    .await()

                dao.updateSyncAndUri(doc.docId, SYNC_SENT_CLOUD, downloadUrl)
                syncedCount++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failedCount++
                val summary = formatSyncError(e)
                lastError = summary
                Log.w(
                    TAG,
                    "Sinkronisasi dokumentasi ${doc.docId} gagal (tetap PENDING_RELAY): $summary | raw=${e.message}"
                )
            }
        }

        val allSucceeded = failedCount == 0
        if (!allSucceeded) {
            FieldDocSyncWorker.enqueueWhenConnected(appContext)
        }

        FieldDocSyncResult(
            allSucceeded = allSucceeded,
            syncedCount = syncedCount,
            failedCount = failedCount,
            lastErrorSummary = lastError
        )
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

        val authUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (authUser == null) {
            Log.w(TAG, "Sinkronisasi tautan ditunda: sesi Firebase Auth belum aktif.")
            return@withLock false
        }

        AppCheckHelper.warmUpTokenAsync(TAG)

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
                    .setMergeWithVersion(link.toFirestoreMap())
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSucceeded = false
                Log.w(TAG, "Sinkronisasi tautan ${link.linkId} gagal: ${formatSyncError(e)}")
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
            put(
                "storageProvider",
                if (downloadUrl.contains("supabase", ignoreCase = true) ||
                    downloadUrl.contains("/storage/v1/object/", ignoreCase = true)
                ) "supabase" else "firebase"
            )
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

    private suspend fun uploadViaFirebaseWithShortTimeout(
        localFile: File,
        storagePath: String,
        jpegMetadata: StorageMetadata,
        previousSupabaseError: Throwable?
    ): String {
        return try {
            storage.maxUploadRetryTimeMillis = FIREBASE_STORAGE_SHORT_TIMEOUT_MS
            storage.maxOperationRetryTimeMillis = FIREBASE_STORAGE_SHORT_TIMEOUT_MS
            val storageRef = storage.reference.child(storagePath)
            withTimeout(FIREBASE_STORAGE_CALL_TIMEOUT_MS) {
                storageRef.putFile(Uri.fromFile(localFile), jpegMetadata).await()
                storageRef.downloadUrl.await().toString()
            }
        } catch (firebaseErr: Exception) {
            if (firebaseErr is CancellationException) throw firebaseErr
            val fbSummary = formatSyncError(firebaseErr)
            if (previousSupabaseError != null) {
                throw IllegalStateException(
                    "Supabase: ${previousSupabaseError.message ?: "gagal"} | $fbSummary",
                    firebaseErr
                )
            }
            throw firebaseErr
        }
    }

    /**
     * Menarik (pull) seluruh dokumentasi lapangan dari Cloud Firestore (`field_documentations`)
     * ke database Room lokal, sehingga operator Pusdalops piket dapat mengakses
     * dan menyajikan foto-foto yang diunggah oleh petugas lapangan.
     */
    suspend fun pullRemoteFieldDocs(): Int = withContext(Dispatchers.IO) {
        if (isDemoOrSandboxActive()) return@withContext 0
        try {
            val snapshot = firestore.collection(COL_FIELD_DOCUMENTATIONS)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(200)
                .get()
                .await()

            var count = 0
            for (doc in snapshot.documents) {
                val docId = doc.getString("docId") ?: doc.id
                val incidentId = doc.getString("incidentId") ?: continue
                val poskoId = doc.getString("poskoId")
                val kegiatan = doc.getString("kegiatan") ?: "UMUM"
                val judul = doc.getString("judul") ?: "Dokumentasi"
                val deskripsi = doc.getString("deskripsi")
                val fotoUri = doc.getString("fotoUri")
                val fotoHash = doc.getString("fotoHash") ?: ""
                val fotoSize = doc.getLong("fotoSize") ?: 0L
                val latitude = doc.getDouble("latitude")
                val longitude = doc.getDouble("longitude")
                val akurasiGps = doc.getDouble("akurasiGps")?.toFloat()
                val watermarkText = doc.getString("watermarkText")
                val petugasNip = doc.getString("petugasNip") ?: ""
                val petugasName = doc.getString("petugasName") ?: ""
                val petugasRole = doc.getString("petugasRole") ?: ""
                val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                val deviceId = doc.getString("deviceId")
                val attachedToReportId = doc.getString("attachedToReportId")

                val existing = dao.getById(docId)
                if (existing == null || existing.fotoUri.isNullOrBlank() || existing.fotoUri.startsWith("content://")) {
                    val entity = FieldDocumentationEntity(
                        docId = docId,
                        incidentId = incidentId,
                        poskoId = poskoId,
                        kegiatan = kegiatan,
                        judul = judul,
                        deskripsi = deskripsi,
                        fotoPath = existing?.fotoPath.orEmpty(),
                        fotoUri = fotoUri,
                        fotoHash = fotoHash,
                        fotoSize = fotoSize,
                        latitude = latitude,
                        longitude = longitude,
                        akurasiGps = akurasiGps,
                        watermarkText = watermarkText,
                        petugasNip = petugasNip,
                        petugasName = petugasName,
                        petugasRole = petugasRole,
                        timestamp = timestamp,
                        deviceId = deviceId,
                        syncStatus = SYNC_SENT_CLOUD,
                        attachedToReportId = attachedToReportId
                    )
                    dao.upsertDoc(entity)
                    count++
                }
            }
            Log.d(TAG, "Berhasil menarik $count dokumentasi lapangan dari Cloud Firestore ke Room lokal.")
            count
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menarik dokumentasi lapangan dari Firestore: ${e.message}")
            0
        }
    }

    private fun formatSyncError(error: Exception): String {
        return when (error) {
            is StorageException -> {
                val http = error.httpResultCode
                val code = error.errorCode
                when {
                    code == StorageException.ERROR_OBJECT_NOT_FOUND || http == 404 ->
                        "Storage 404 (-13010) — cek bucket/rules Firebase Storage."
                    code == StorageException.ERROR_NOT_AUTHORIZED || http == 403 ->
                        "Storage 403 — ditolak rules/App Check/contentType."
                    code == StorageException.ERROR_NOT_AUTHENTICATED || http == 401 ->
                        "Storage 401 — sesi login petugas belum aktif."
                    code == StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                        "Batas waktu upload Storage habis (jaringan lambat)."
                    else ->
                        "Gagal upload Storage (kode=$code, HTTP=$http)."
                }
            }
            is FirebaseFirestoreException -> {
                when (error.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "Firestore PERMISSION_DENIED — cek sesi/rules petugas."
                    FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                        "Firestore UNAUTHENTICATED — login ulang petugas."
                    FirebaseFirestoreException.Code.UNAVAILABLE,
                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                        "Jaringan/server Firestore sibuk."
                    else ->
                        "Gagal tulis Firestore (${error.code.name})."
                }
            }
            else -> {
                val msg = error.message.orEmpty()
                when {
                    msg.contains("App Check", ignoreCase = true) || msg.contains("403", ignoreCase = true) ->
                        "Ditolak App Check / HTTP 403."
                    msg.contains("Unable to resolve host", ignoreCase = true) ||
                        msg.contains("timeout", ignoreCase = true) ||
                        msg.contains("network", ignoreCase = true) ->
                        "Perangkat offline / sinyal lemah."
                    else ->
                        msg.take(80).ifBlank { "Kesalahan tidak diketahui." }
                }
            }
        }
    }

    companion object {
        private const val TAG = "FieldDocSyncManager"
        private const val STORAGE_ROOT = "field_docs"
        private const val CONTENT_TYPE_JPEG = "image/jpeg"
        private const val FIREBASE_STORAGE_SHORT_TIMEOUT_MS = 3_500L
        private const val FIREBASE_STORAGE_CALL_TIMEOUT_MS = 5_000L
        const val COL_FIELD_DOCUMENTATIONS = "field_documentations"
        const val COL_FIELD_DOC_REPORT_LINKS = "field_doc_report_links"
        const val SYNC_PENDING_RELAY = "PENDING_RELAY"
        const val SYNC_SENT_CLOUD = "SENT_CLOUD"
    }
}
