package com.example.ui.fielddoc

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.data.fielddoc.FieldDocKegiatan
import com.example.data.fielddoc.FieldDocManager
import com.example.data.fielddoc.FieldDocSyncManager
import com.example.data.fielddoc.FieldDocSyncWorker
import com.example.data.fielddoc.FieldDocumentationEntity
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.LaporanHarian
import com.example.util.ReportExporter
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/**
 * ViewModel modul Dokumentasi Lapangan:
 * - Menyimpan `photoUri`, pending camera URI/path, dan metadata form di `SavedStateHandle`
 * - Menjalankan semua pembuatan file kamera, salin galeri, decode bitmap `inSampleSize`,
 *   watermarking, enkripsi hash, & sinkronisasi di `Dispatchers.IO`
 * - Melindungi proses latar belakang dengan `CoroutineExceptionHandler` agar bebas Force Close
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FieldDocViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext ?: application

    private val db: AppDatabase by lazy { AppDatabase.getDatabase(appContext) }
    private val fieldDocDao by lazy { db.fieldDocDao() }
    private val laporanHarianDao by lazy { db.laporanHarianDao() }
    private val firestore: FirebaseFirestore by lazy {
        FirestoreHelper.getFirestoreOrThrow().getOrElse { com.example.data.local.SipagarFirestore.get() }
    }
    private val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }

    val manager: FieldDocManager by lazy {
        FieldDocManager(
            dao = fieldDocDao,
            firestore = firestore,
            storage = storage,
            appContext = appContext
        )
    }

    val syncManager: FieldDocSyncManager by lazy {
        FieldDocSyncManager(
            dao = fieldDocDao,
            firestore = firestore,
            storage = storage,
            context = appContext
        )
    }

    private val cameraPrefs by lazy {
        appContext.getSharedPreferences(FIELD_DOC_CAMERA_PREFS, Context.MODE_PRIVATE)
    }

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Unhandled coroutine error di FieldDocViewModel", throwable)
        _isDecodingImage.value = false
        _saving.value = false
        _isSyncing.value = false
        _isLaunchingCamera.value = false
        emitSnackbar("Terjadi kendala memproses dokumentasi: ${throwable.message ?: "Silakan coba ulang."}")
    }

    private val incidentIdFlow = MutableStateFlow("INCIDENT_AKTIF")

    val docs: StateFlow<List<FieldDocumentationEntity>> = incidentIdFlow
        .flatMapLatest { id -> manager.getDocsByIncidentFlow(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyReports: StateFlow<List<LaporanHarian>> = laporanHarianDao
        .getAllLaporanHarian()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // photoUri disimpan di SavedStateHandle (ViewModel) agar selamat dari recomposition & recreate Activity
    val photoUri: StateFlow<String?> = savedStateHandle.getStateFlow(KEY_PHOTO_URI, null)
    val selectedKegiatan: StateFlow<String> = savedStateHandle.getStateFlow(KEY_KEGIATAN, FieldDocKegiatan.EVAKUASI)
    val judul: StateFlow<String> = savedStateHandle.getStateFlow(KEY_JUDUL, "")
    val deskripsi: StateFlow<String> = savedStateHandle.getStateFlow(KEY_DESKRIPSI, "")
    val gpsLat: StateFlow<Double?> = savedStateHandle.getStateFlow(KEY_GPS_LAT, null)
    val gpsLon: StateFlow<Double?> = savedStateHandle.getStateFlow(KEY_GPS_LON, null)
    val gpsAccuracy: StateFlow<Float?> = savedStateHandle.getStateFlow(KEY_GPS_ACC, null)

    private val _capturedBitmap = MutableStateFlow<Bitmap?>(null)
    val capturedBitmap: StateFlow<Bitmap?> = _capturedBitmap.asStateFlow()

    private val _bpbdLogo = MutableStateFlow<Bitmap?>(null)
    val bpbdLogo: StateFlow<Bitmap?> = _bpbdLogo.asStateFlow()

    private val _judulError = MutableStateFlow<String?>(null)
    val judulError: StateFlow<String?> = _judulError.asStateFlow()

    private val _isLaunchingCamera = MutableStateFlow(false)
    val isLaunchingCamera: StateFlow<Boolean> = _isLaunchingCamera.asStateFlow()

    private val _isDecodingImage = MutableStateFlow(false)
    val isDecodingImage: StateFlow<Boolean> = _isDecodingImage.asStateFlow()

    private val _isFetchingGps = MutableStateFlow(false)
    val isFetchingGps: StateFlow<Boolean> = _isFetchingGps.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private val isHandlingCameraResult = AtomicBoolean(false)
    private var pendingRecoveryJob: Job? = null

    init {
        viewModelScope.launch(exceptionHandler) {
            val logo = withContext(Dispatchers.IO) {
                runCatching {
                    ReportExporter.getCleanTransparentLogo(appContext, isMukomukoShield = false)
                }.getOrNull()
            }
            _bpbdLogo.value = logo
        }
        restoreBitmapIfNeeded(photoUri.value)
        recoverPendingCameraIfNeeded(hasLocationPerm = false)
        viewModelScope.launch(Dispatchers.IO + exceptionHandler) {
            runCatching { syncManager.pullRemoteFieldDocs() }
        }
    }

    fun setIncidentId(incidentId: String) {
        val clean = incidentId.trim().ifEmpty { "INCIDENT_AKTIF" }
        if (incidentIdFlow.value != clean) {
            incidentIdFlow.value = clean
        }
    }

    fun setSelectedKegiatan(value: String) {
        savedStateHandle[KEY_KEGIATAN] = value
    }

    fun setJudul(value: String) {
        savedStateHandle[KEY_JUDUL] = value
        if (_judulError.value != null && value.isNotBlank()) {
            _judulError.value = null
        }
    }

    fun setDeskripsi(value: String) {
        savedStateHandle[KEY_DESKRIPSI] = value
    }

    fun restorePhotoUriFromSaveable(savedUri: String?) {
        if (!savedUri.isNullOrBlank() && savedStateHandle.get<String?>(KEY_PHOTO_URI).isNullOrBlank()) {
            savedStateHandle[KEY_PHOTO_URI] = savedUri
            restoreBitmapIfNeeded(savedUri)
        }
    }

    fun restoreBitmapIfNeeded(uriString: String?) {
        if (uriString.isNullOrBlank() || _capturedBitmap.value != null) return
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        loadBitmapAsync(sourceUri = parsed, fallbackPath = parsed.takeIf { it.scheme == "file" }?.path)
    }

    fun clearCapturedForm() {
        val oldTempUri = savedStateHandle.get<String?>(KEY_PHOTO_URI)
        _capturedBitmap.value = null
        savedStateHandle[KEY_PHOTO_URI] = null
        savedStateHandle[KEY_JUDUL] = ""
        savedStateHandle[KEY_DESKRIPSI] = ""
        savedStateHandle[KEY_KEGIATAN] = FieldDocKegiatan.EVAKUASI
        _judulError.value = null
        cleanupTempFileFromUriAsync(oldTempUri)
    }

    /**
     * Menyiapkan berkas sementara kamera dan FileProvider URI pada `Dispatchers.IO`,
     * lalu memanggil `onReady(uri)` di Main Thread untuk meluncurkan ActivityResultContract.
     */
    fun prepareAndLaunchCamera(onReady: (Uri) -> Unit) {
        if (_isLaunchingCamera.value || _saving.value) return
        _isLaunchingCamera.value = true
        viewModelScope.launch(exceptionHandler) {
            try {
                val target = withContext(Dispatchers.IO) {
                    createCameraTempFileAndUri(appContext)
                }
                if (target == null) {
                    emitToast("Gagal menyiapkan berkas kamera sementara.")
                    return@launch
                }
                val (file, uri) = target
                savedStateHandle[KEY_PENDING_CAMERA_PATH] = file.absolutePath
                savedStateHandle[KEY_PENDING_CAMERA_URI] = uri.toString()
                withContext(Dispatchers.IO) {
                    cameraPrefs.edit()
                        .putString(KEY_PENDING_CAMERA_PATH, file.absolutePath)
                        .putString(KEY_PENDING_CAMERA_URI, uri.toString())
                        .commit()
                }
                onReady(uri)
            } finally {
                _isLaunchingCamera.value = false
            }
        }
    }

    fun onCameraLaunchFailed(error: Throwable) {
        val pendingPath = savedStateHandle.get<String?>(KEY_PENDING_CAMERA_PATH)
        clearPendingCameraStateAsync(deleteEmptyOrFailedPath = pendingPath)
        emitToast("Tidak dapat membuka kamera: ${error.message ?: "Kamera tidak tersedia"}")
    }

    /**
     * Dipanggil saat `ON_RESUME` dan `init` untuk memulihkan foto yang sudah ditulis kamera
     * ke `field_docs_temp/` apabila callback `ActivityResult` terputus akibat rekreasi Activity
     * pada HP RAM terbatas.
     */
    fun recoverPendingCameraIfNeeded(hasLocationPerm: Boolean) {
        if (_capturedBitmap.value != null || _isLaunchingCamera.value || _isDecodingImage.value) return
        if (isHandlingCameraResult.get() || pendingRecoveryJob?.isActive == true) return
        pendingRecoveryJob = viewModelScope.launch(exceptionHandler) {
            // Beri waktu agar callback ActivityResult resmi berjalan lebih dulu bila tersedia
            delay(500L)
            if (_capturedBitmap.value != null || _isLaunchingCamera.value || _isDecodingImage.value) return@launch
            if (!isHandlingCameraResult.compareAndSet(false, true)) return@launch
            try {
                val pending = withContext(Dispatchers.IO) {
                    val path = savedStateHandle.get<String?>(KEY_PENDING_CAMERA_PATH)
                        ?: cameraPrefs.getString(KEY_PENDING_CAMERA_PATH, null)
                    val uriStr = savedStateHandle.get<String?>(KEY_PENDING_CAMERA_URI)
                        ?: cameraPrefs.getString(KEY_PENDING_CAMERA_URI, null)
                    path to uriStr
                }
                val (savedPath, savedUriStr) = pending
                if (savedPath.isNullOrBlank() && savedUriStr.isNullOrBlank()) return@launch

                val validFile = withContext(Dispatchers.IO) {
                    awaitValidImageFile(savedPath, maxAttempts = 2, delayMs = 200L)
                }
                if (validFile == null) return@launch

                val loaded = loadBitmapInternal(
                    sourceUri = Uri.fromFile(validFile),
                    fallbackPath = validFile.absolutePath,
                    copyContentToLocal = false
                )
                if (loaded) {
                    revokeCameraUriIfPresent(savedUriStr)
                    clearPendingCameraStateAsync(deleteEmptyOrFailedPath = null)
                    emitToast("Foto kamera berhasil dipulihkan.")
                    if (gpsLat.value == null && hasLocationPerm) {
                        triggerGpsFetch()
                    }
                }
            } finally {
                isHandlingCameraResult.set(false)
            }
        }
    }

    fun onCameraCaptureResult(success: Boolean, hasLocationPerm: Boolean) {
        pendingRecoveryJob?.cancel()
        pendingRecoveryJob = null
        if (!isHandlingCameraResult.compareAndSet(false, true)) return
        viewModelScope.launch(exceptionHandler) {
            try {
                val savedUriStr = savedStateHandle.get<String?>(KEY_PENDING_CAMERA_URI)
                    ?: withContext(Dispatchers.IO) { cameraPrefs.getString(KEY_PENDING_CAMERA_URI, null) }
                val savedPath = savedStateHandle.get<String?>(KEY_PENDING_CAMERA_PATH)
                    ?: withContext(Dispatchers.IO) { cameraPrefs.getString(KEY_PENDING_CAMERA_PATH, null) }

                // Beri jeda singkat untuk kamera OEM yang masih mem-flush berkas JPEG saat kembali
                val validLocalFile = withContext(Dispatchers.IO) {
                    awaitValidImageFile(
                        savedPath,
                        maxAttempts = if (success) 5 else 3,
                        delayMs = 220L
                    )
                }

                // Prioritaskan berkas lokal langsung agar bebas kendala flush/lock FileProvider
                val resolvedUri = when {
                    validLocalFile != null -> Uri.fromFile(validLocalFile)
                    success -> savedUriStr?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    else -> null
                }

                if (resolvedUri == null) {
                    val fileExistedNonEmpty = withContext(Dispatchers.IO) {
                        savedPath?.takeIf { it.isNotBlank() }?.let { p ->
                            val f = File(p)
                            f.exists() && f.length() > 0L
                        } == true
                    }
                    revokeCameraUriIfPresent(savedUriStr)
                    clearPendingCameraStateAsync(deleteEmptyOrFailedPath = savedPath)
                    if (!success && !fileExistedNonEmpty) {
                        emitToast("Pemotretan dibatalkan. Silakan ulangi bila perlu.")
                    } else {
                        emitSnackbar("Foto belum terbaca dari kamera. Silakan ulangi pemotretan.")
                    }
                    return@launch
                }

                val loaded = loadBitmapInternal(
                    sourceUri = resolvedUri,
                    fallbackPath = validLocalFile?.absolutePath ?: savedPath,
                    copyContentToLocal = false
                )

                revokeCameraUriIfPresent(savedUriStr)
                if (loaded) {
                    clearPendingCameraStateAsync(deleteEmptyOrFailedPath = null)
                    // Picu GPS setelah decode selesai agar tekanan memori saat kembali dari kamera tetap rendah
                    if (gpsLat.value == null && hasLocationPerm) {
                        triggerGpsFetch()
                    }
                } else {
                    clearPendingCameraStateAsync(deleteEmptyOrFailedPath = null)
                }
            } finally {
                isHandlingCameraResult.set(false)
            }
        }
    }

    fun onGalleryImageSelected(uri: Uri?, hasLocationPerm: Boolean) {
        if (uri == null) return
        viewModelScope.launch(exceptionHandler) {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            loadBitmapInternal(sourceUri = uri, fallbackPath = null, copyContentToLocal = true)
            if (gpsLat.value == null && hasLocationPerm) {
                triggerGpsFetch()
            }
        }
    }

    private fun loadBitmapAsync(sourceUri: Uri, fallbackPath: String?) {
        viewModelScope.launch(exceptionHandler) {
            loadBitmapInternal(sourceUri = sourceUri, fallbackPath = fallbackPath, copyContentToLocal = false)
        }
    }

    private suspend fun loadBitmapInternal(
        sourceUri: Uri,
        fallbackPath: String?,
        copyContentToLocal: Boolean
    ): Boolean {
        _isDecodingImage.value = true
        return try {
            val result = withContext(Dispatchers.IO) {
                var effectiveUri = sourceUri
                var persistedLocalPath: String? = fallbackPath
                    ?.takeIf { it.isNotBlank() }
                    ?.let { path -> File(path).takeIf { it.exists() && it.length() > 0L }?.absolutePath }

                if (copyContentToLocal && sourceUri.scheme != "file") {
                    val copied = copyUriToTempFile(appContext, sourceUri)
                    if (copied != null && copied.exists() && copied.length() > 0L) {
                        persistedLocalPath = copied.absolutePath
                        effectiveUri = Uri.fromFile(copied)
                    }
                }

                // Prioritaskan decode langsung dari file lokal jika tersedia
                val directFileUri = persistedLocalPath?.let { Uri.fromFile(File(it)) }
                val decoded = directFileUri?.let {
                    decodeSampledAndRotatedBitmap(appContext, it, MAX_PREVIEW_SIDE_PX)
                } ?: decodeSampledAndRotatedBitmap(appContext, effectiveUri, MAX_PREVIEW_SIDE_PX)

                val stableUriString = persistedLocalPath?.let { Uri.fromFile(File(it)).toString() }
                    ?: effectiveUri.toString()

                decoded to stableUriString
            }

            val (decoded, stableUri) = result
            if (decoded != null && !decoded.isRecycled) {
                savedStateHandle[KEY_PHOTO_URI] = stableUri
                _capturedBitmap.value = decoded
                _judulError.value = null
                true
            } else {
                emitSnackbar("Gagal memuat foto. Format berkas tidak didukung atau memori penuh.")
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Gagal decode foto dokumentasi lapangan", t)
            emitSnackbar("Gagal memproses foto: ${t.message ?: "Silakan coba ulang."}")
            false
        } finally {
            _isDecodingImage.value = false
        }
    }

    fun triggerGpsFetch() {
        _isFetchingGps.value = true
        fetchCurrentLocationSafely(
            context = appContext,
            onResult = { lat, lon, acc ->
                savedStateHandle[KEY_GPS_LAT] = lat
                savedStateHandle[KEY_GPS_LON] = lon
                savedStateHandle[KEY_GPS_ACC] = acc
                _isFetchingGps.value = false
            },
            onError = { message ->
                _isFetchingGps.value = false
                emitToast(message)
            }
        )
    }

    fun saveDocumentation(
        incidentId: String,
        poskoId: String?,
        officerNip: String,
        officerName: String,
        officerRole: String
    ) {
        val cleanJudul = judul.value.trim()
        if (cleanJudul.isEmpty()) {
            _judulError.value = "Judul dokumentasi wajib diisi."
            return
        }
        val bmp = _capturedBitmap.value
        if (bmp == null || bmp.isRecycled) {
            emitSnackbar("Foto dokumentasi belum siap. Silakan ambil ulang foto.")
            return
        }
        if (_saving.value) return

        viewModelScope.launch(exceptionHandler) {
            _saving.value = true
            try {
                manager.buatDokumentasi(
                    incidentId = incidentId,
                    poskoId = poskoId,
                    kegiatan = selectedKegiatan.value,
                    judul = cleanJudul,
                    deskripsi = deskripsi.value.takeIf { it.isNotBlank() },
                    bitmap = bmp,
                    latitude = gpsLat.value,
                    longitude = gpsLon.value,
                    akurasiGps = gpsAccuracy.value,
                    petugasNip = officerNip,
                    petugasName = officerName.ifBlank { "Petugas Lapangan" },
                    petugasRole = officerRole
                )
                clearCapturedForm()
                // Jadwalkan WorkManager agar antrean tetap terkirim walau panel segera ditutup
                FieldDocSyncWorker.enqueueWhenConnected(appContext)
                emitSnackbar("Dokumentasi tersimpan, menyinkronkan ke cloud...")

                _isSyncing.value = true
                try {
                    val syncResult = withContext(Dispatchers.IO) {
                        syncManager.syncPendingWithResult()
                    }
                    if (syncResult.allSucceeded) {
                        emitSnackbar("Dokumentasi berhasil disinkronkan")
                    } else if (!syncResult.lastErrorSummary.isNullOrBlank()) {
                        emitSnackbar("Tertunda: ${syncResult.lastErrorSummary}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.w(TAG, "Background relay gagal: ${t.message}")
                } finally {
                    _isSyncing.value = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                emitSnackbar("Gagal menyimpan dokumentasi: ${t.message ?: "Error tidak diketahui"}")
            } finally {
                _saving.value = false
            }
        }
    }

    fun triggerManualSync(hasPending: Boolean) {
        if (_isSyncing.value) return
        viewModelScope.launch(exceptionHandler) {
            _isSyncing.value = true
            try {
                val (docResult, okLinks, pulledCount) = withContext(Dispatchers.IO) {
                    val d = syncManager.syncPendingWithResult()
                    val l = syncManager.syncLinksToFirestore()
                    val p = syncManager.pullRemoteFieldDocs()
                    Triple(d, l, p)
                }
                if (docResult.allSucceeded && okLinks) {
                    if (pulledCount > 0) {
                        emitSnackbar("Sinkronisasi sukses ($pulledCount foto baru ditarik dari cloud)")
                    } else if (hasPending) {
                        emitSnackbar("Dokumentasi berhasil disinkronkan")
                    } else {
                        emitSnackbar("Semua foto lapangan sudah tersinkron.")
                    }
                } else if (!docResult.allSucceeded) {
                    FieldDocSyncWorker.enqueueWhenConnected(appContext)
                    val detail = docResult.lastErrorSummary
                        ?: "perangkat sedang offline atau server sibuk"
                    emitSnackbar("Sinkronisasi tertunda: $detail")
                } else if (hasPending && !okLinks) {
                    emitSnackbar("Foto tersinkron, namun tautan laporan tertunda.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                emitSnackbar("Sinkronisasi gagal: ${t.message ?: "Server sibuk"}")
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun linkToDailyReport(docId: String, reportKey: String, officerNip: String) {
        viewModelScope.launch(exceptionHandler) {
            try {
                manager.linkToDailyReport(
                    docId = docId,
                    reportId = reportKey,
                    linkedByNip = officerNip
                )
                emitSnackbar("Ditautkan ke Laporan Harian #$reportKey")
                withContext(Dispatchers.IO) {
                    runCatching { syncManager.syncLinksToFirestore() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                emitSnackbar("Gagal menautkan laporan: ${t.message ?: "Error"}")
            }
        }
    }

    fun deleteDocumentation(docId: String) {
        viewModelScope.launch(exceptionHandler) {
            try {
                val result = manager.hapusDokumentasiDenganStatus(docId)
                when {
                    result.cloudDeleted ->
                        emitSnackbar("Dokumentasi dihapus dari perangkat & cloud.")
                    !result.cloudNote.isNullOrBlank() ->
                        emitSnackbar("Dihapus lokal; cloud tertunda (${result.cloudNote})")
                    else ->
                        emitSnackbar("Dokumentasi berhasil dihapus.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                emitSnackbar("Gagal menghapus: ${t.message ?: "Error"}")
            }
        }
    }

    private fun revokeCameraUriIfPresent(uriString: String?) {
        val parsed = uriString?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: return
        runCatching {
            appContext.revokeUriPermission(
                parsed,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    private fun cleanupTempFileFromUriAsync(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        if (parsed.scheme != "file") return
        val path = parsed.path ?: return
        if (!path.contains("field_docs_temp")) return
        viewModelScope.launch(Dispatchers.IO + exceptionHandler) {
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
    }

    private suspend fun awaitValidImageFile(
        path: String?,
        maxAttempts: Int,
        delayMs: Long
    ): File? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        for (attempt in 0 until maxAttempts) {
            if (file.exists() && file.length() > 1024L && isValidImageFile(file)) {
                return file
            }
            if (attempt < maxAttempts - 1) {
                delay(delayMs)
            }
        }
        return null
    }

    private fun clearPendingCameraStateAsync(deleteEmptyOrFailedPath: String?) {
        savedStateHandle[KEY_PENDING_CAMERA_URI] = null
        savedStateHandle[KEY_PENDING_CAMERA_PATH] = null
        viewModelScope.launch(Dispatchers.IO + exceptionHandler) {
            cameraPrefs.edit()
                .remove(KEY_PENDING_CAMERA_URI)
                .remove(KEY_PENDING_CAMERA_PATH)
                .apply()
            if (!deleteEmptyOrFailedPath.isNullOrBlank()) {
                runCatching { File(deleteEmptyOrFailedPath).takeIf { it.exists() }?.delete() }
            }
        }
    }

    private fun emitSnackbar(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    companion object {
        private const val TAG = "FieldDocViewModel"
        private const val MAX_PREVIEW_SIDE_PX = 1600
        private const val FIELD_DOC_CAMERA_PREFS = "sipagar_field_doc_camera_state"
        private const val KEY_PHOTO_URI = "field_doc_photo_uri"
        private const val KEY_PENDING_CAMERA_URI = "pending_field_doc_camera_uri"
        private const val KEY_PENDING_CAMERA_PATH = "pending_field_doc_camera_path"
        private const val KEY_KEGIATAN = "field_doc_kegiatan"
        private const val KEY_JUDUL = "field_doc_judul"
        private const val KEY_DESKRIPSI = "field_doc_deskripsi"
        private const val KEY_GPS_LAT = "field_doc_gps_lat"
        private const val KEY_GPS_LON = "field_doc_gps_lon"
        private const val KEY_GPS_ACC = "field_doc_gps_acc"

        internal fun createCameraTempFileAndUri(context: Context): Pair<File, Uri>? = runCatching {
            val safeCtx = context.applicationContext ?: context
            val dir = File(safeCtx.filesDir, "field_docs_temp").apply { if (!exists()) mkdirs() }
            val file = File(dir, "capture_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
            if (!file.exists()) {
                file.createNewFile()
            }
            val authority = "${safeCtx.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(safeCtx, authority, file)
            file to uri
        }.onFailure { t ->
            Log.e(TAG, "Gagal membuat FileProvider URI untuk kamera: ${t.message}", t)
        }.getOrNull()

        internal fun copyUriToTempFile(context: Context, uri: Uri): File? = runCatching {
            val safeCtx = context.applicationContext ?: context
            val dir = File(safeCtx.filesDir, "field_docs_temp").apply { if (!exists()) mkdirs() }
            val dest = File(dir, "gallery_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
            safeCtx.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: return null
            if (dest.exists() && dest.length() > 0L) dest else null
        }.onFailure { t ->
            Log.w(TAG, "Gagal menyalin URI galeri ke cache lokal: ${t.message}")
        }.getOrNull()

        internal fun isValidImageFile(file: File): Boolean = runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0
        }.getOrDefault(false)

        internal fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxSidePx: Int): Int {
            if (rawWidth <= 0 || rawHeight <= 0 || maxSidePx <= 0) return 1
            var sampleSize = 1
            val longest = max(rawWidth, rawHeight)
            while (longest / sampleSize > maxSidePx) {
                sampleSize *= 2
            }
            return sampleSize.coerceAtLeast(1)
        }

        internal fun decodeSampledAndRotatedBitmap(
            context: Context,
            uri: Uri,
            maxSidePx: Int
        ): Bitmap? {
            val safeCtx = context.applicationContext ?: context
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsReadOk = runCatching {
                openInputStreamSafely(safeCtx, uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0
            }.getOrDefault(false)
            if (!boundsReadOk) return null

            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            val rotationDegrees = readExifRotationDegrees(safeCtx, uri)

            val attempts = listOf(
                maxSidePx to Bitmap.Config.ARGB_8888,
                1024 to Bitmap.Config.ARGB_8888,
                768 to Bitmap.Config.RGB_565,
                512 to Bitmap.Config.RGB_565
            )

            for ((targetMax, config) in attempts) {
                try {
                    val sampleSize = calculateInSampleSize(rawW, rawH, targetMax)
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = config
                    }
                    val decoded = openInputStreamSafely(safeCtx, uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOpts)
                    }
                    if (decoded == null) continue

                    if (rotationDegrees == 0f) return decoded

                    val matrix = Matrix().apply { postRotate(rotationDegrees) }
                    val rotated = Bitmap.createBitmap(
                        decoded,
                        0,
                        0,
                        decoded.width,
                        decoded.height,
                        matrix,
                        true
                    )
                    if (rotated !== decoded && !decoded.isRecycled) {
                        decoded.recycle()
                    }
                    return rotated
                } catch (_: OutOfMemoryError) {
                    System.gc()
                } catch (t: Throwable) {
                    Log.w(TAG, "Percobaan decode inSampleSize (${targetMax}px) gagal: ${t.message}")
                }
            }
            return null
        }

        private fun openInputStreamSafely(context: Context, uri: Uri) =
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                File(uri.path!!).takeIf { it.exists() }?.inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            }

        private fun readExifRotationDegrees(context: Context, uri: Uri): Float = runCatching {
            val exif = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                ExifInterface(uri.path!!)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream)
                }
            } else {
                null
            }
            when (exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)

        @SuppressLint("MissingPermission")
        private fun fetchCurrentLocationSafely(
            context: Context,
            onResult: (lat: Double, lon: Double, accuracy: Float?) -> Unit,
            onError: (String) -> Unit
        ) {
            try {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val cancellationToken = CancellationTokenSource()
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellationToken.token)
                    .addOnSuccessListener { location ->
                        if (location != null) {
                            onResult(
                                location.latitude,
                                location.longitude,
                                if (location.hasAccuracy()) location.accuracy else null
                            )
                        } else {
                            client.lastLocation
                                .addOnSuccessListener { fallback ->
                                    if (fallback != null) {
                                        onResult(
                                            fallback.latitude,
                                            fallback.longitude,
                                            if (fallback.hasAccuracy()) fallback.accuracy else null
                                        )
                                    } else {
                                        onError("Sinyal GPS belum tersedia.")
                                    }
                                }
                                .addOnFailureListener { e ->
                                    onError("Gagal membaca GPS: ${e.message}")
                                }
                        }
                    }
                    .addOnFailureListener { e ->
                        onError("Gagal membaca GPS: ${e.message}")
                    }
            } catch (t: Throwable) {
                onError("Gagal membaca GPS: ${t.message ?: "GPS tidak tersedia"}")
            }
        }
    }
}
