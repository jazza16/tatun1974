package com.example.ui.fielddoc

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.fielddoc.FieldDocKegiatan
import com.example.data.fielddoc.FieldDocManager
import com.example.data.fielddoc.FieldDocSyncManager
import com.example.data.fielddoc.FieldDocumentationEntity
import com.example.data.local.AppDatabase
import com.example.data.local.LaporanHarian
import com.example.util.ReportExporter
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

// Palet Tactical Dark HUD (konsisten dengan modul Komando TRC & JITUPASNA)
private val HudBg = Color(0xFF0B1220)
private val HudCard = Color(0xFF111C2E)
private val HudCardAlt = Color(0xFF16243B)
private val HudBorder = Color(0xFF1F324D)
private val HudCyan = Color(0xFF22D3EE)
private val HudOrange = Color(0xFFFB923C)
private val HudYellow = Color(0xFFFACC15)
private val HudGreen = Color(0xFF22C55E)
private val HudRed = Color(0xFFEF4444)
private val HudSlate = Color(0xFF475569)
private val HudTextPrimary = Color(0xFFF1F5F9)
private val HudTextSecondary = Color(0xFF94A3B8)

private const val MAX_PREVIEW_SIDE_PX = 1600
private const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L

private val KEGIATAN_OPTIONS = listOf(
    FieldDocKegiatan.EVAKUASI,
    FieldDocKegiatan.DISTRIBUSI,
    FieldDocKegiatan.POSKO,
    FieldDocKegiatan.RAPAT,
    FieldDocKegiatan.KUNJUNGAN,
    FieldDocKegiatan.PEMBERSIHAN,
    FieldDocKegiatan.LAINNYA
)

private fun isCitizenOrGuestRole(role: String): Boolean {
    val r = role.trim().lowercase(Locale.ROOT)
    return r.isBlank() || r.contains("warga") || r.contains("tamu") ||
        r.contains("guest") || r.contains("masyarakat") || r.contains("publik")
}

private fun isManagerOrKalaksaRole(role: String): Boolean {
    val r = role.trim().lowercase(Locale.ROOT)
    return r.contains("manajer") || r.contains("manager") || r.contains("kalaksa") ||
        r.contains("kepala") || r.contains("superadmin") || r.contains("admin")
}

private fun canDeleteDoc(
    doc: FieldDocumentationEntity,
    officerNip: String,
    officerRole: String,
    nowMs: Long = System.currentTimeMillis()
): Boolean {
    if (isManagerOrKalaksaRole(officerRole)) return true
    val isOwner = officerNip.isNotBlank() && doc.petugasNip.equals(officerNip.trim(), ignoreCase = true)
    val within24Hours = (nowMs - doc.timestamp) in 0L..TWENTY_FOUR_HOURS_MS
    return isOwner && within24Hours
}

private fun formatTimestampWib(epochMs: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }
    return sdf.format(Date(epochMs))
}

private fun formatGpsPreview(lat: Double?, lon: Double?, accuracy: Float?): String {
    val localeId = Locale.forLanguageTag("id-ID")
    return if (lat != null && lon != null) {
        val latStr = String.format(localeId, "%.5f", lat)
        val lonStr = String.format(localeId, "%.5f", lon)
        val acc = accuracy?.takeIf { it > 0f }?.let { " (±${it.roundToInt()} m)" } ?: ""
        "GPS: $latStr, $lonStr$acc"
    } else {
        "GPS: Tidak tersedia"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldDocPanel(
    officerNip: String,
    officerName: String,
    officerRole: String,
    incidentId: String,
    poskoId: String? = null,
    modifier: Modifier = Modifier
) {
    if (isCitizenOrGuestRole(officerRole)) {
        FieldDocAccessDeniedCard(modifier = modifier)
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedIncidentId = remember(incidentId) { incidentId.trim().ifEmpty { "INCIDENT_AKTIF" } }

    // Dependensi lokal & cloud
    val db = remember(context) { AppDatabase.getDatabase(context) }
    val fieldDocDao = remember(db) { db.fieldDocDao() }
    val laporanHarianDao = remember(db) { db.laporanHarianDao() }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val storage = remember { FirebaseStorage.getInstance() }

    val manager = remember(fieldDocDao, firestore, storage, context) {
        FieldDocManager(
            dao = fieldDocDao,
            firestore = firestore,
            storage = storage,
            appContext = context.applicationContext ?: context
        )
    }
    val syncManager = remember(fieldDocDao, firestore, storage, context) {
        FieldDocSyncManager(
            dao = fieldDocDao,
            firestore = firestore,
            storage = storage,
            context = context.applicationContext ?: context
        )
    }

    // Pantau jaringan & auto-sync saat online
    DisposableEffect(syncManager, context) {
        syncManager.observeConnectivityAndSync(context, scope)
        onDispose { syncManager.unregisterConnectivityObserver(context) }
    }

    val docs by remember(manager, selectedIncidentId) {
        manager.getDocsByIncidentFlow(selectedIncidentId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val dailyReports by remember(laporanHarianDao) {
        laporanHarianDao.getAllLaporanHarian()
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val pendingCount = remember(docs) { docs.count { it.syncStatus != FieldDocSyncManager.SYNC_SENT_CLOUD } }
    val syncedCount = remember(docs) { docs.count { it.syncStatus == FieldDocSyncManager.SYNC_SENT_CLOUD } }

    // State form input & media
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var selectedKegiatan by remember { mutableStateOf(FieldDocKegiatan.EVAKUASI) }
    var kegiatanDropdownExpanded by remember { mutableStateOf(false) }
    var judul by remember { mutableStateOf("") }
    var deskripsi by remember { mutableStateOf("") }
    var judulError by remember { mutableStateOf<String?>(null) }

    // State GPS
    var gpsLat by remember { mutableStateOf<Double?>(null) }
    var gpsLon by remember { mutableStateOf<Double?>(null) }
    var gpsAccuracy by remember { mutableStateOf<Float?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }

    // State operasi & dialog
    var saving by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }
    var detailDoc by remember { mutableStateOf<FieldDocumentationEntity?>(null) }
    var linkTargetDoc by remember { mutableStateOf<FieldDocumentationEntity?>(null) }
    var deleteTargetDoc by remember { mutableStateOf<FieldDocumentationEntity?>(null) }

    val bpbdLogoBitmap = remember(context) {
        runCatching { ReportExporter.getCleanTransparentLogo(context, isMukomukoShield = false) }.getOrNull()
    }

    fun clearCapturedForm() {
        capturedBitmap = null
        capturedUri = null
        judul = ""
        deskripsi = ""
        judulError = null
        selectedKegiatan = FieldDocKegiatan.EVAKUASI
        kegiatanDropdownExpanded = false
    }

    fun triggerGpsFetch() {
        isFetchingGps = true
        fetchCurrentLocationWithAccuracy(
            context = context,
            onResult = { lat, lon, acc ->
                gpsLat = lat
                gpsLon = lon
                gpsAccuracy = acc
                isFetchingGps = false
            },
            onError = { message ->
                isFetchingGps = false
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        )
    }

    fun loadBitmapFromUri(uri: Uri) {
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                decodeSampledAndRotatedBitmap(context, uri, MAX_PREVIEW_SIDE_PX)
            }
            if (decoded != null) {
                capturedUri = uri
                capturedBitmap = decoded
                judulError = null
            } else {
                snackbarHostState.showSnackbar(
                    message = "Gagal memuat foto. Silakan coba ambil ulang.",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    // Launcher izin lokasi
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            triggerGpsFetch()
        } else {
            isFetchingGps = false
            Toast.makeText(
                context,
                "Izin lokasi diperlukan untuk watermark GPS otomatis.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun requestOrFetchGps() {
        if (hasLocationPermission(context)) {
            triggerGpsFetch()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Ambil GPS otomatis saat panel dibuka
    LaunchedEffect(Unit) {
        if (hasLocationPermission(context)) {
            triggerGpsFetch()
        }
    }

    // Launcher kamera (TakePicture)
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            loadBitmapFromUri(uri)
            if (gpsLat == null && hasLocationPermission(context)) {
                triggerGpsFetch()
            }
        }
    }

    fun launchCameraCapture() {
        val uri = createCameraTempUri(context)
        if (uri == null) {
            Toast.makeText(context, "Gagal menyiapkan berkas kamera sementara.", Toast.LENGTH_SHORT).show()
            return
        }
        pendingCameraUri = uri
        runCatching {
            takePictureLauncher.launch(uri)
        }.onFailure { e ->
            pendingCameraUri = null
            Toast.makeText(context, "Tidak dapat membuka kamera: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // Launcher izin kamera
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(
                context,
                "Izin kamera diperlukan untuk mengambil foto dokumentasi.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Launcher galeri berbasis Android Photo Picker (tanpa izin penyimpanan luas / patuh Play Policy)
    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            loadBitmapFromUri(uri)
            if (gpsLat == null && hasLocationPermission(context)) {
                triggerGpsFetch()
            }
        }
    }

    fun triggerManualSync() {
        if (isSyncing) return
        val hadPending = pendingCount > 0
        scope.launch {
            isSyncing = true
            try {
                val okDocs = syncManager.syncPendingToFirestore()
                val okLinks = syncManager.syncLinksToFirestore()
                if (hadPending && okDocs && okLinks) {
                    snackbarHostState.showSnackbar(
                        message = "Dokumentasi berhasil disinkronkan",
                        duration = SnackbarDuration.Short
                    )
                } else if (!okDocs) {
                    snackbarHostState.showSnackbar(
                        message = "Sinkronisasi tertunda — perangkat sedang offline atau server sibuk",
                        duration = SnackbarDuration.Short
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                isSyncing = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(HudBg)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("field_doc_lazy_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. HEADER TACTICAL DARK HUD
            item(key = "header") {
                FieldDocHeaderCard(
                    incidentId = selectedIncidentId,
                    totalCount = docs.size,
                    syncedCount = syncedCount,
                    pendingCount = pendingCount,
                    isSyncing = isSyncing,
                    onSyncClick = { triggerManualSync() }
                )
            }

            // 2. TOMBOL UTAMA KAMERA & ALTERNATIF GALERI
            item(key = "capture_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                launchCameraCapture()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = !saving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("field_doc_capture_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HudOrange,
                            contentColor = Color(0xFF0F172A)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Ambil foto dokumentasi",
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "AMBIL FOTO DOKUMENTASI",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            pickGalleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !saving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("field_doc_gallery_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HudCyan)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Pilih foto dari galeri",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pilih dari Galeri",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 3. FORM INPUT (Muncul setelah foto diambil/dipilih)
            item(key = "input_form") {
                AnimatedVisibility(
                    visible = capturedBitmap != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val bmp = capturedBitmap
                    if (bmp != null) {
                        FieldDocInputFormCard(
                            bitmap = bmp,
                            bpbdLogo = bpbdLogoBitmap,
                            officerName = officerName,
                            officerNip = officerNip,
                            selectedKegiatan = selectedKegiatan,
                            dropdownExpanded = kegiatanDropdownExpanded,
                            onDropdownExpandedChange = { kegiatanDropdownExpanded = it },
                            onKegiatanSelected = {
                                selectedKegiatan = it
                                kegiatanDropdownExpanded = false
                            },
                            judul = judul,
                            onJudulChange = {
                                judul = it
                                if (judulError != null && it.isNotBlank()) judulError = null
                            },
                            judulError = judulError,
                            deskripsi = deskripsi,
                            onDeskripsiChange = { deskripsi = it },
                            gpsLat = gpsLat,
                            gpsLon = gpsLon,
                            gpsAccuracy = gpsAccuracy,
                            isFetchingGps = isFetchingGps,
                            onRefreshGps = { requestOrFetchGps() },
                            saving = saving,
                            onCancel = { clearCapturedForm() },
                            onSave = {
                                val cleanJudul = judul.trim()
                                if (cleanJudul.isEmpty()) {
                                    judulError = "Judul dokumentasi wajib diisi."
                                    return@FieldDocInputFormCard
                                }
                                if (saving) return@FieldDocInputFormCard

                                scope.launch {
                                    saving = true
                                    try {
                                        manager.buatDokumentasi(
                                            incidentId = selectedIncidentId,
                                            poskoId = poskoId,
                                            kegiatan = selectedKegiatan,
                                            judul = cleanJudul,
                                            deskripsi = deskripsi.takeIf { it.isNotBlank() },
                                            bitmap = bmp,
                                            latitude = gpsLat,
                                            longitude = gpsLon,
                                            akurasiGps = gpsAccuracy,
                                            petugasNip = officerNip,
                                            petugasName = officerName.ifBlank { "Petugas Lapangan" },
                                            petugasRole = officerRole
                                        )
                                        clearCapturedForm()
                                        snackbarHostState.showSnackbar(
                                            message = "Dokumentasi tersimpan, akan di-sync saat online",
                                            duration = SnackbarDuration.Short
                                        )

                                        // Coba relay ke Cloud di background
                                        isSyncing = true
                                        try {
                                            val synced = syncManager.syncPendingToFirestore()
                                            if (synced) {
                                                snackbarHostState.showSnackbar(
                                                    message = "Dokumentasi berhasil disinkronkan",
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        } catch (e: CancellationException) {
                                            throw e
                                        } finally {
                                            isSyncing = false
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(
                                            message = "Gagal menyimpan dokumentasi: ${e.message}",
                                            duration = SnackbarDuration.Long
                                        )
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // HEADER DAFTAR DOKUMENTASI
            item(key = "list_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(16.dp)
                                .background(HudCyan, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DAFTAR DOKUMENTASI (${docs.size})",
                            color = HudTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    if (pendingCount > 0) {
                        Text(
                            text = "$pendingCount menunggu sync",
                            color = HudYellow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 4. DAFTAR DOKUMENTASI / EMPTY STATE
            if (docs.isEmpty()) {
                item(key = "empty_state") {
                    FieldDocEmptyStateCard()
                }
            } else {
                items(items = docs, key = { it.docId }) { doc ->
                    val allowDelete = remember(doc.docId, doc.timestamp, doc.petugasNip, officerNip, officerRole) {
                        canDeleteDoc(doc, officerNip, officerRole)
                    }
                    FieldDocListItemCard(
                        doc = doc,
                        canDelete = allowDelete,
                        onCardClick = { detailDoc = doc },
                        onViewFull = { detailDoc = doc },
                        onLinkReport = { linkTargetDoc = doc },
                        onDelete = { deleteTargetDoc = doc }
                    )
                }
            }
        }

        // Snackbar HUD
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = HudCardAlt,
                contentColor = HudTextPrimary,
                shape = RoundedCornerShape(12.dp),
                actionColor = HudCyan
            )
        }
    }

    // DIALOG DETAIL FULL-SCREEN
    detailDoc?.let { selected ->
        FieldDocFullScreenDetailDialog(
            doc = selected,
            onDismiss = { detailDoc = null }
        )
    }

    // DIALOG PILIH LAPORAN HARIAN
    linkTargetDoc?.let { doc ->
        FieldDocSelectDailyReportDialog(
            doc = doc,
            dailyReports = dailyReports,
            onDismiss = { linkTargetDoc = null },
            onSelectReport = { laporan ->
                linkTargetDoc = null
                val reportKey = "LH-${laporan.id}"
                scope.launch {
                    try {
                        manager.linkToDailyReport(
                            docId = doc.docId,
                            reportId = reportKey,
                            linkedByNip = officerNip
                        )
                        snackbarHostState.showSnackbar(
                            message = "Ditautkan ke Laporan Harian #$reportKey",
                            duration = SnackbarDuration.Short
                        )
                        syncManager.syncLinksToFirestore()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar(
                            message = "Gagal menautkan laporan: ${e.message}",
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            }
        )
    }

    // DIALOG KONFIRMASI HAPUS
    deleteTargetDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { deleteTargetDoc = null },
            containerColor = HudCard,
            titleContentColor = HudTextPrimary,
            textContentColor = HudTextSecondary,
            title = {
                Text(
                    text = "Hapus Dokumentasi?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "Foto lokal dan tautan ke laporan harian untuk \"${doc.judul}\" akan dihapus dari perangkat ini.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTargetDoc = null
                        scope.launch {
                            try {
                                manager.hapusDokumentasi(doc.docId)
                                snackbarHostState.showSnackbar(
                                    message = "Dokumentasi berhasil dihapus",
                                    duration = SnackbarDuration.Short
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                snackbarHostState.showSnackbar(
                                    message = "Gagal menghapus: ${e.message}",
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HudRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("field_doc_confirm_delete_button")
                ) {
                    Text("Hapus", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetDoc = null }) {
                    Text("Batal", color = HudTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FieldDocHeaderCard(
    incidentId: String,
    totalCount: Int,
    syncedCount: Int,
    pendingCount: Int,
    isSyncing: Boolean,
    onSyncClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF132238), Color(0xFF0D1729))
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DOKUMENTASI LAPANGAN",
                        color = HudTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Form Cepat — Foto + GPS + Watermark",
                        color = HudCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Insiden: $incidentId",
                        color = HudTextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = onSyncClick,
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSyncing) HudCyan.copy(alpha = 0.18f) else HudGreen.copy(alpha = 0.15f),
                    border = BorderStroke(
                        1.dp,
                        if (isSyncing) HudCyan else HudGreen.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("field_doc_sync_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = HudCyan,
                                strokeWidth = 1.8.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (pendingCount > 0) Icons.Default.Sync else Icons.Default.CloudDone,
                                contentDescription = "Status sinkronisasi",
                                tint = HudGreen,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = if (isSyncing) "SYNCING..." else "OFFLINE-READY",
                            color = if (isSyncing) HudCyan else HudGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
            }

            // Statistik KPI tinggi seragam
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudStatBox(
                    label = "Total Foto",
                    value = totalCount.toString(),
                    accent = HudCyan,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                HudStatBox(
                    label = "Tersinkron",
                    value = syncedCount.toString(),
                    accent = HudGreen,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                HudStatBox(
                    label = "Menunggu Sync",
                    value = pendingCount.toString(),
                    accent = HudYellow,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun HudStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(10.dp),
        color = HudBg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = HudTextSecondary,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                lineHeight = 12.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FieldDocInputFormCard(
    bitmap: Bitmap,
    bpbdLogo: Bitmap?,
    officerName: String,
    officerNip: String,
    selectedKegiatan: String,
    dropdownExpanded: Boolean,
    onDropdownExpandedChange: (Boolean) -> Unit,
    onKegiatanSelected: (String) -> Unit,
    judul: String,
    onJudulChange: (String) -> Unit,
    judulError: String?,
    deskripsi: String,
    onDeskripsiChange: (String) -> Unit,
    gpsLat: Double?,
    gpsLon: Double?,
    gpsAccuracy: Float?,
    isFetchingGps: Boolean,
    onRefreshGps: () -> Unit,
    saving: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    val previewTimestamp = remember(bitmap) { formatTimestampWib(System.currentTimeMillis()) }
    val previewGps = remember(gpsLat, gpsLon, gpsAccuracy) {
        formatGpsPreview(gpsLat, gpsLon, gpsAccuracy)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("field_doc_form_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.2.dp, HudOrange.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = HudOrange,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "PRATINJAU & FORM DOKUMENTASI",
                    color = HudOrange,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
            }

            // PREVIEW FOTO DENGAN OVERLAY WATERMARK
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, HudBorder, RoundedCornerShape(12.dp))
                    .background(Color.Black)
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Pratinjau foto dokumentasi dengan watermark",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Top Watermark Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color(0xB20C121C))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bpbdLogo != null && !bpbdLogo.isRecycled) {
                        Image(
                            bitmap = bpbdLogo.asImageBitmap(),
                            contentDescription = "Logo BPBD",
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = "SIPAGAR KITA — DOKUMENTASI LAPANGAN",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.TopCenter)
                        .padding(top = 0.dp)
                        .background(Color.Transparent)
                )

                // Bottom Watermark Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color(0xB20C121C))
                        .border(width = 0.5.dp, color = HudOrange.copy(alpha = 0.7f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = previewGps,
                        color = Color.White,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.1f)
                    )
                    Text(
                        text = "Petugas: ${officerName.ifBlank { "-" }} ($officerNip)",
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )
                    Text(
                        text = previewTimestamp,
                        color = Color.White,
                        fontSize = 8.sp,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }

            Text(
                text = "Watermark permanen & hash SHA-256 akan diterapkan otomatis saat disimpan.",
                color = HudTextSecondary,
                fontSize = 10.sp
            )

            // DROPDOWN KEGIATAN
            ExposedDropdownMenuBox(
                expanded = dropdownExpanded,
                onExpandedChange = { if (!saving) onDropdownExpandedChange(!dropdownExpanded) }
            ) {
                OutlinedTextField(
                    value = selectedKegiatan,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Jenis Kegiatan") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                    },
                    colors = hudTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("field_doc_kegiatan_dropdown")
                )

                ExposedDropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { onDropdownExpandedChange(false) },
                    modifier = Modifier.background(HudCardAlt)
                ) {
                    KEGIATAN_OPTIONS.forEach { item ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = item,
                                    color = if (item == selectedKegiatan) HudOrange else HudTextPrimary,
                                    fontWeight = if (item == selectedKegiatan) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = { onKegiatanSelected(item) }
                        )
                    }
                }
            }

            // JUDUL (WAJIB)
            OutlinedTextField(
                value = judul,
                onValueChange = onJudulChange,
                label = { Text("Judul Dokumentasi *") },
                placeholder = { Text("Mis. Evakuasi 5 warga di Desa X", color = HudTextSecondary.copy(alpha = 0.7f)) },
                isError = judulError != null,
                supportingText = judulError?.let { msg -> { Text(msg, color = HudRed) } },
                singleLine = true,
                enabled = !saving,
                colors = hudTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("field_doc_judul_input")
            )

            // DESKRIPSI (OPSIONAL)
            OutlinedTextField(
                value = deskripsi,
                onValueChange = onDeskripsiChange,
                label = { Text("Deskripsi (Opsional)") },
                placeholder = { Text("Catatan kondisi lapangan, kendala, atau kebutuhan...", color = HudTextSecondary.copy(alpha = 0.7f)) },
                minLines = 3,
                maxLines = 5,
                enabled = !saving,
                colors = hudTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("field_doc_deskripsi_input")
            )

            // GPS AUTO (READ-ONLY + REFRESH)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = HudBg,
                border = BorderStroke(1.dp, if (gpsLat != null) HudCyan.copy(alpha = 0.5f) else HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Koordinat GPS",
                            tint = if (gpsLat != null) HudCyan else HudYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "KOORDINAT GPS OTOMATIS",
                                color = HudTextSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = if (isFetchingGps) {
                                    "Mencari sinyal GPS..."
                                } else {
                                    formatGpsPreview(gpsLat, gpsLon, gpsAccuracy)
                                },
                                color = HudTextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    TextButton(
                        onClick = onRefreshGps,
                        enabled = !isFetchingGps && !saving,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("field_doc_refresh_gps_button")
                    ) {
                        if (isFetchingGps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = HudCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "Refresh GPS",
                                tint = HudCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Refresh GPS", color = HudCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // TOMBOL SIMPAN & BATAL
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSave,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HudGreen,
                        contentColor = Color(0xFF052E16)
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 50.dp)
                        .testTag("field_doc_save_button")
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF052E16),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("MENYIMPAN...", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Simpan dokumentasi",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SIMPAN DOKUMENTASI", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }

                Button(
                    onClick = onCancel,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HudSlate,
                        contentColor = HudTextPrimary
                    ),
                    modifier = Modifier
                        .weight(0.7f)
                        .heightIn(min = 50.dp)
                        .testTag("field_doc_cancel_button")
                ) {
                    Text("BATAL", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FieldDocListItemCard(
    doc: FieldDocumentationEntity,
    canDelete: Boolean,
    onCardClick: () -> Unit,
    onViewFull: () -> Unit,
    onLinkReport: () -> Unit,
    onDelete: () -> Unit
) {
    val isSynced = doc.syncStatus == FieldDocSyncManager.SYNC_SENT_CLOUD
    val imageModel = remember(doc.fotoPath, doc.fotoUri) {
        val localFile = File(doc.fotoPath)
        if (localFile.exists()) localFile else doc.fotoUri
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .testTag("field_doc_card_${doc.docId}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Thumbnail kiri
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(HudBg)
                        .border(1.dp, HudBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (imageModel != null) {
                        AsyncImage(
                            model = imageModel,
                            contentDescription = "Foto dokumentasi ${doc.judul}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Foto tidak tersedia",
                            tint = HudTextSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Detail kanan
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Badge Kegiatan (oranye)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = HudOrange.copy(alpha = 0.2f),
                            border = BorderStroke(0.8.dp, HudOrange.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = doc.kegiatan,
                                color = HudOrange,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        // Badge Status Sync
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSynced) HudGreen.copy(alpha = 0.16f) else HudYellow.copy(alpha = 0.16f),
                            border = BorderStroke(
                                0.8.dp,
                                if (isSynced) HudGreen.copy(alpha = 0.7f) else HudYellow.copy(alpha = 0.7f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSynced) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                    contentDescription = if (isSynced) "Tersinkron" else "Menunggu Sync",
                                    tint = if (isSynced) HudGreen else HudYellow,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = if (isSynced) "Tersinkron" else "Menunggu Sync",
                                    color = if (isSynced) HudGreen else HudYellow,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text(
                        text = doc.judul,
                        color = HudTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!doc.deskripsi.isNullOrBlank()) {
                        Text(
                            text = doc.deskripsi,
                            color = HudTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = HudTextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${formatTimestampWib(doc.timestamp)} • ${doc.petugasName}",
                            color = HudTextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!doc.attachedToReportId.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = HudCyan.copy(alpha = 0.14f),
                            border = BorderStroke(0.6.dp, HudCyan.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "Tertaut ke ${doc.attachedToReportId}",
                                color = HudCyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = HudBorder.copy(alpha = 0.7f))

            // Baris tombol aksi (memastikan target sentuh >= 48.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onViewFull,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("field_doc_view_full_${doc.docId}"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = "Lihat penuh",
                        tint = HudCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lihat Penuh", color = HudCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }

                TextButton(
                    onClick = onLinkReport,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("field_doc_link_report_${doc.docId}"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddLink,
                        contentDescription = "Tambah ke Laporan Harian",
                        tint = HudOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "Laporan Harian",
                        color = HudOrange,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("field_doc_delete_${doc.docId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus dokumentasi",
                            tint = HudRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Terkunci: hanya Manajer/Kalaksa setelah 24 jam",
                            tint = HudTextSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldDocEmptyStateCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(HudOrange.copy(alpha = 0.14f), CircleShape)
                    .border(1.dp, HudOrange.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = HudOrange,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "Belum Ada Dokumentasi",
                color = HudTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tekan \"AMBIL FOTO DOKUMENTASI\" untuk merekam bukti lapangan ber-watermark GPS dan hash SHA-256.",
                color = HudTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun FieldDocFullScreenDetailDialog(
    doc: FieldDocumentationEntity,
    onDismiss: () -> Unit
) {
    val imageModel = remember(doc.fotoPath, doc.fotoUri) {
        val localFile = File(doc.fotoPath)
        if (localFile.exists()) localFile else doc.fotoUri
    }
    val isSynced = doc.syncStatus == FieldDocSyncManager.SYNC_SENT_CLOUD

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HudBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.kegiatan,
                            color = HudOrange,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = doc.judul,
                            color = HudTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("field_doc_detail_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup tampilan penuh",
                            tint = HudTextPrimary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 260.dp, max = 520.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .border(1.dp, HudBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = "Foto penuh ber-watermark ${doc.judul}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HudCard),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetaRow("Status Sinkronisasi", if (isSynced) "Tersinkron ke Cloud" else "Menunggu Sync (Offline)")
                        DetailMetaRow("Petugas", "${doc.petugasName} (${doc.petugasNip})")
                        DetailMetaRow("Peran", doc.petugasRole)
                        DetailMetaRow("Waktu", formatTimestampWib(doc.timestamp))
                        DetailMetaRow("Koordinat GPS", formatGpsPreview(doc.latitude, doc.longitude, doc.akurasiGps))
                        DetailMetaRow("Insiden", doc.incidentId)
                        if (!doc.poskoId.isNullOrBlank()) {
                            DetailMetaRow("Posko", doc.poskoId)
                        }
                        if (!doc.deskripsi.isNullOrBlank()) {
                            DetailMetaRow("Deskripsi", doc.deskripsi)
                        }
                        if (!doc.attachedToReportId.isNullOrBlank()) {
                            DetailMetaRow("Tautan Laporan Harian", doc.attachedToReportId)
                        }
                        DetailMetaRow("Ukuran File", "${(doc.fotoSize / 1024L).coerceAtLeast(1L)} KB")
                        DetailMetaRow("Hash SHA-256", doc.fotoHash, monospace = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String, monospace: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label.uppercase(Locale.ROOT),
            color = HudTextSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        Text(
            text = value,
            color = HudTextPrimary,
            fontSize = if (monospace) 10.sp else 12.sp,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
        )
    }
}

@Composable
private fun FieldDocSelectDailyReportDialog(
    doc: FieldDocumentationEntity,
    dailyReports: List<LaporanHarian>,
    onDismiss: () -> Unit,
    onSelectReport: (LaporanHarian) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudCard,
        titleContentColor = HudTextPrimary,
        textContentColor = HudTextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = HudOrange,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Pilih Laporan Harian",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            if (dailyReports.isEmpty()) {
                Text(
                    text = "Belum ada data Laporan Harian Pusdalops di perangkat ini. Buat Laporan Harian terlebih dahulu untuk menautkan \"${doc.judul}\".",
                    fontSize = 12.sp,
                    color = HudTextSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = dailyReports, key = { it.id }) { laporan ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectReport(laporan) }
                                .testTag("field_doc_select_report_${laporan.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = HudBg,
                            border = BorderStroke(1.dp, HudBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "#LH-${laporan.id} • ${laporan.jenisBencana.ifBlank { "Laporan Bencana" }}",
                                    color = HudCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${laporan.tanggalLaporan.ifBlank { "-" }} • ${laporan.lokasi.ifBlank { "Mukomuko" }}",
                                    color = HudTextPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Operator: ${laporan.operatorName.ifBlank { "-" }}",
                                    color = HudTextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = HudTextSecondary)
            }
        }
    )
}

@Composable
private fun FieldDocAccessDeniedCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudRed.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Akses terbatas",
                tint = HudRed,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = "Akses Petugas Diperlukan",
                color = HudTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Modul Dokumentasi Lapangan hanya dapat diakses oleh petugas resmi BPBD (TRC, Operator, Relawan, Manajer, Kalaksa).",
                color = HudTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun hudTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = HudTextPrimary,
    unfocusedTextColor = HudTextPrimary,
    focusedBorderColor = HudCyan,
    unfocusedBorderColor = HudBorder,
    focusedLabelColor = HudCyan,
    unfocusedLabelColor = HudTextSecondary,
    cursorColor = HudCyan,
    focusedContainerColor = HudBg,
    unfocusedContainerColor = HudBg
)

// ==================== HELPER KAMERA & BITMAP ====================

private fun createCameraTempUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "field_docs_temp").apply { if (!exists()) mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

private fun decodeSampledAndRotatedBitmap(
    context: Context,
    uri: Uri,
    maxSidePx: Int
): Bitmap? = runCatching {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOpts)
    }

    val rawW = boundsOpts.outWidth
    val rawH = boundsOpts.outHeight
    if (rawW <= 0 || rawH <= 0) return null

    var sampleSize = 1
    val longest = max(rawW, rawH)
    while (longest / sampleSize > maxSidePx) {
        sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: return null

    val rotationDegrees = readExifRotationDegrees(context, uri)
    if (rotationDegrees == 0f) return decoded

    val matrix = Matrix().apply { postRotate(rotationDegrees) }
    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    if (rotated !== decoded && !decoded.isRecycled) {
        decoded.recycle()
    }
    rotated
}.getOrNull()

private fun readExifRotationDegrees(context: Context, uri: Uri): Float = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    } else {
        0f
    }
}.getOrDefault(0f)

// ==================== HELPER GPS FETCH ====================

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@SuppressLint("MissingPermission")
private fun fetchCurrentLocationWithAccuracy(
    context: Context,
    onResult: (lat: Double, lon: Double, accuracy: Float?) -> Unit,
    onError: (String) -> Unit
) {
    if (!hasLocationPermission(context)) {
        onError("Izin lokasi belum diberikan.")
        return
    }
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
}
