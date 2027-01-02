package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.PlayIntegritySecurityManager
import com.example.security.SecurityManager
import com.example.security.SecurityAccessResult
import com.example.security.UserRole
import kotlinx.coroutines.launch
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import coil.compose.AsyncImage
import com.example.data.local.AppDatabase
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficerRoles
import com.example.data.local.OfficerCredentialEntity
import com.example.data.local.FirestoreHelper
import com.example.data.repository.PersonnelRepository
import com.example.data.repository.SmartOfficerAuthRepository
import com.example.model.CitizenDisasterReport
import com.example.model.District
import com.example.model.MukomukoDistricts
import com.example.ui.theme.OrangePrimary
import com.example.util.GoogleMapsHelper
import com.example.util.LocationHelper
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val DISASTER_TYPES = listOf(
    "Banjir / Genangan Luapan Air",
    "Gempa Bumi",
    "Gelombang Pasang & Abrasi Pantai",
    "Angin Puting Beliung & Badai",
    "Tanah Longsor",
    "Pohon Tumbang",
    "Kebakaran Hutan & Lahan (Karhutla)",
    "Kekeringan / Krisis Air Bersih",
    "Lainnya"
)

private val DISTRICT_NAMES = listOf(
    "Kota Mukomuko",
    "Ipuh",
    "Teramang Jaya",
    "Penarik",
    "Lubuk Pinang",
    "Pondok Suguh",
    "Air Dikit",
    "Selagan Raya",
    "XIV Koto",
    "Malin Deman",
    "V Koto",
    "Teras Terunjam",
    "Sungai Rumbai",
    "Air Rami",
    "Air Manjunto"
)

private val VILLAGES_MAP = mapOf(
    "Kota Mukomuko" to listOf("Kelurahan Bandar Ratu", "Kelurahan Koto Jaya", "Kelurahan Pasar Mukomuko", "Kelurahan Ujung Padang", "Desa Pondok Batu", "Desa Selagan Jaya", "Desa Tanah Rekah", "Desa Pasar Sebelah"),
    "Ipuh" to listOf("Desa Medan Jaya", "Desa Pasar Ipuh", "Desa Tanjung Harapan", "Desa Pulai Payung", "Desa Pulau Baru", "Desa Sibak", "Desa Tanjung Medan"),
    "Teramang Jaya" to listOf("Desa Pasar Teramang", "Desa Teramang", "Desa Bunga Tanjung", "Desa Nelan Indah", "Desa Batu Ejung", "Desa Mandi Angin"),
    "Penarik" to listOf("Desa Penarik", "Desa Lubuk Mukti", "Desa Maju Makmur", "Desa Mekar Mulya", "Desa Marga Mukti", "Desa Sidodadi"),
    "Lubuk Pinang" to listOf("Desa Lubuk Pinang", "Desa Lubuk Gedang", "Desa Aie Manjunto", "Desa Ranah Karya", "Desa Suka Pindah"),
    "Pondok Suguh" to listOf("Desa Pondok Suguh", "Desa Tunggang", "Desa Teluk Bakung", "Desa Air Bikuk", "Desa Karya Mulya"),
    "Air Dikit" to listOf("Desa Sari Bulan", "Desa Dusun Baru V Koto", "Desa Air Dikit", "Desa Air Kasai", "Desa Pondok Lunang"),
    "Selagan Raya" to listOf("Desa Sungai Jerinjing", "Desa Surian Bungkal", "Desa Lubuk Sahung", "Desa Pondok Baru", "Desa Sungai Ipuh"),
    "XIV Koto" to listOf("Desa Lubuk Sanai", "Desa Rawa Bangun", "Desa Rawa Mulya", "Desa Pauh Terenja", "Desa Tanjung Mulya"),
    "Malin Deman" to listOf("Desa Talang Baru", "Desa Serami Baru", "Desa Talang Arah", "Desa Air Merah"),
    "V Koto" to listOf("Desa Lalang Luas", "Desa Pondok Tengah", "Desa Lubuk Cabau", "Desa Sungai Rengas"),
    "Teras Terunjam" to listOf("Desa Teras Terunjam", "Desa Karang Jaya", "Desa Karang Anyar", "Desa Mekar Jaya"),
    "Sungai Rumbai" to listOf("Desa Retak Mudik", "Desa Gajah Mati", "Desa Retak Hilir", "Desa Padang Gading"),
    "Air Rami" to listOf("Desa Air Rami", "Desa Bukit Harapan", "Desa Rami Mulya", "Desa Talang Rio"),
    "Air Manjunto" to listOf("Desa Manjunto Jaya", "Desa Tirta Makmur", "Desa Agung Jaya", "Desa Sinar Jaya")
)

/**
 * Memasking 6 digit terakhir NIP untuk menjaga privasi pada tampilan UI Login Petugas.
 * Menampilkan 12 digit pertama dan mengganti 6 digit terakhir dengan "******".
 * Contoh: "197401282006041006" -> "197401282006******"
 */
fun maskNipLast6(nip: String): String {
    val trimmed = nip.trim()
    if (trimmed.isEmpty()) return "-"
    return when {
        trimmed.length >= 12 -> trimmed.take(12) + "******"
        trimmed.length > 6 -> trimmed.dropLast(6) + "******"
        else -> "******"
    }
}

private const val TAB_FORMULIR = 0
private const val TAB_RIWAYAT_LACAK = 1
private const val TAB_KONTAK_PENTING = 2
private const val TAB_RUANG_KERJA = 3
private const val TAB_PETA_SEBARAN = 4
private const val TAB_TREN_BULANAN = 5

/**
 * Tab 9: Layanan Terpadu Laporan Warga Bencana Kabupaten Mukomuko
 * Reproduces the official incident reporting form + GIS Spatial Map + Status Tracking + Emergency Contacts
 */
@Composable
fun CitizenReportScreen(
    reports: List<CitizenDisasterReport>,
    currentDistrict: District,
    onSubmitReport: (CitizenDisasterReport) -> Unit,
    onUpdateReportStatus: (String, String) -> Unit,
    onBackClick: () -> Unit,
    onSyncReports: (((Int) -> Unit) -> Unit)? = null,
    onUpdateReportStatusAndNotes: ((String, String, String) -> Unit)? = null,
    onSubmitReportWithResult: ((CitizenDisasterReport, (com.example.data.repository.WeatherRepository.CitizenReportSubmitResult) -> Unit) -> Unit)? = null,
    onDeleteReport: ((String) -> Unit)? = null,
    initialShowOfficerLogin: Boolean = false,
    initialOpenRuangKerja: Boolean = false,
    officerLoginRequestId: Int = 0,
    openRuangKerjaRequestId: Int = 0,
    onOfficerLoginDismissed: (() -> Unit)? = null,
    onOfficerLogoutToLanding: (() -> Unit)? = null,
    onOpenKrbRtrwTab: (() -> Unit)? = null,
    openTteInboxRequestId: Int = 0,
    initialTteRequestId: String? = null,
    onTteInboxRouteConsumed: (() -> Unit)? = null,
    openTrcCommandRequestId: Int = 0,
    initialTrcSubTab: Int = 0,
    initialIcInstructionId: String? = null,
    onTrcCommandRouteConsumed: (() -> Unit)? = null,
    openPoskoLogisticsRequestId: Int = 0,
    onPoskoLogisticsRouteConsumed: (() -> Unit)? = null,
    openReportIdRequestId: Int = 0,
    initialReportId: String? = null,
    onReportRouteConsumed: (() -> Unit)? = null,
    openEOfficeMailRequestId: Int = 0,
    initialEOfficeMailId: String? = null,
    onEOfficeMailRouteConsumed: (() -> Unit)? = null,
    openJarvisPreviewRequestId: Int = 0,
    openJarvisNlsSettingsRequestId: Int = 0,
    pendingJarvisSharedText: String? = null,
    onJarvisRouteConsumed: (() -> Unit)? = null,
    onJarvisSharedTextConsumed: (() -> Unit)? = null,
    hasSpecialAssignment: Boolean = false,
    capSyncResult: com.example.data.api.BmkgNowcastingCapSyncResult? = null,
    hydroAnomalySnapshot: com.example.data.api.HydrometeorologyAnomalySnapshot? = null,
    tmaObservations: List<com.example.data.repository.TmaObservationRecord> = emptyList(),
    latestEarthquake: com.example.model.BmkgEarthquake? = null,
    pendingHotspotFollowUpDraft: HotspotFollowUpDraft? = null,
    onHotspotFollowUpConsumed: (() -> Unit)? = null,
    onLoadMoreReports: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Officer & Firebase Authentication Manager (SIPAGAR KITA)
    val authManager = remember { com.example.data.auth.AuthManager.getInstance(context) }
    val officerAuthManager = remember { OfficerAuthManager(context) }
    val securityManager = remember { SecurityManager.getInstance(context) }

    // Strict source of truth: Ruang Kerja access ONLY when OfficerAuthManager has an active verified session.
    // Never use rememberSaveable for isOfficerLoggedIn so stale cache/state after logout or Mode Warga can never bypass PIN.
    var isOfficerLoggedIn by remember { mutableStateOf(officerAuthManager.isOfficerLoggedIn()) }
    var selectedTab by rememberSaveable {
        mutableIntStateOf(
            if ((
                    initialOpenRuangKerja ||
                        openRuangKerjaRequestId > 0 ||
                        openTrcCommandRequestId > 0 ||
                        openPoskoLogisticsRequestId > 0 ||
                        openJarvisPreviewRequestId > 0 ||
                        openJarvisNlsSettingsRequestId > 0
                    ) &&
                officerAuthManager.isOfficerLoggedIn()
            ) TAB_RUANG_KERJA else TAB_FORMULIR
        )
    } // 0 = Formulir, 1 = Riwayat & Lacak, 2 = Kontak Penting, 3 = Ruang Kerja, 4 = Peta Sebaran, 5 = Tren Bulanan
    var officerName by remember { mutableStateOf(officerAuthManager.getOfficerName()) }
    var officerBadgeId by remember { mutableStateOf(officerAuthManager.getOfficerBadgeId()) }
    var officerShift by remember { mutableStateOf(officerAuthManager.getOfficerShift()) }
    var officerRole by remember { mutableStateOf(officerAuthManager.getOfficerRole()) }
    var historyReportPendingDeletion by remember { mutableStateOf<CitizenDisasterReport?>(null) }

    // RBAC Multi-Tier: Tier 3 (Operator/Logistik/TRC/null) hanya akses menu operasional (tanpa Statistik)
    val canShowStatisticsTab = !isOfficerLoggedIn || UserRole.canViewStatistics(officerRole)
    LaunchedEffect(canShowStatisticsTab, selectedTab) {
        if (!canShowStatisticsTab && selectedTab == TAB_TREN_BULANAN) {
            selectedTab = TAB_FORMULIR
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val database = remember { AppDatabase.getInstance(context) }
    val personnelRepository = remember { PersonnelRepository(database.personnelDao()) }

    // Firestore Session Management (officer_sessions)
    var securityAccessResult by remember { mutableStateOf<SecurityAccessResult?>(null) }
    var isVerifyingSecurity by remember { mutableStateOf(false) }

    // Officer Login & Status Gating Modal State
    var showOfficerLoginDialog by remember { mutableStateOf(initialShowOfficerLogin || officerLoginRequestId > 0) }
    var showVolunteerCoordinationDialog by remember { mutableStateOf(false) }
    var showDailyReportFormDialog by remember { mutableStateOf(false) }
    var activeDailyFormHotspotDraft by remember { mutableStateOf<HotspotFollowUpDraft?>(null) }
    var pendingStatusReportId by remember { mutableStateOf<String?>(null) }
    var pendingStatusTarget by remember { mutableStateOf<String?>(null) }

    // Unified, atomic full logout helper for every exit / revocation path
    val performFullOfficerLogout: (Boolean, String) -> Unit = { returnToLanding, toastMessage ->
        securityManager.clearLocalSession()
        authManager.signOut()
        officerAuthManager.logoutOfficer()
        runCatching {
            com.example.data.sync.SyncController.getInstance(context, database).syncModeWithOfficerSession()
        }
        runCatching {
            com.example.data.repository.VolunteerRepository.getInstance(context).syncModeWithOfficerSession()
        }
        isOfficerLoggedIn = false
        officerName = officerAuthManager.getOfficerName()
        officerBadgeId = officerAuthManager.getOfficerBadgeId()
        officerShift = officerAuthManager.getOfficerShift()
        officerRole = officerAuthManager.getOfficerRole()
        securityAccessResult = null
        isVerifyingSecurity = false
        showOfficerLoginDialog = false
        showDailyReportFormDialog = false
        pendingStatusReportId = null
        pendingStatusTarget = null
        selectedTab = TAB_FORMULIR
        onOfficerLoginDismissed?.invoke()
        if (toastMessage.isNotBlank()) {
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
        if (returnToLanding) {
            onOfficerLogoutToLanding?.invoke()
        }
    }

    // Strict sync on screen entry so stale rememberSaveable Ruang Kerja tab can never open after logout/Mode Warga
    LaunchedEffect(Unit) {
        val actualLoggedIn = officerAuthManager.isOfficerLoggedIn()
        isOfficerLoggedIn = actualLoggedIn
        if (actualLoggedIn) {
            officerName = officerAuthManager.getOfficerName()
            officerBadgeId = officerAuthManager.getOfficerBadgeId()
            officerShift = officerAuthManager.getOfficerShift()
            officerRole = officerAuthManager.getOfficerRole()
        } else {
            securityAccessResult = null
            if (selectedTab == TAB_RUANG_KERJA && !showOfficerLoginDialog && officerLoginRequestId == 0 && !initialShowOfficerLogin) {
                selectedTab = TAB_FORMULIR
            }
        }
    }

    DisposableEffect(isOfficerLoggedIn, officerBadgeId) {
        val activeNip = officerBadgeId.trim()
        val isDemo = officerAuthManager.isDemoSession()
        val registration = if (isOfficerLoggedIn && officerAuthManager.isOfficerLoggedIn() && !isDemo && activeNip.isNotBlank()) {
            securityManager.listenSecuritySessionsRealtime(
                officerNipFilter = activeNip,
                onActiveSessionRevoked = {
                    if (!SecurityManager.isPinResetSuppressed(activeNip)) {
                        performFullOfficerLogout(
                            true,
                            "Akses sesi perangkat Anda telah dicabut dari server. Logout paksa dijalankan."
                        )
                    }
                },
                onUpdate = { _ -> }
            )
        } else {
            null
        }
        onDispose {
            registration?.remove()
        }
    }

    LaunchedEffect(selectedTab, isOfficerLoggedIn, officerBadgeId) {
        if (selectedTab == TAB_RUANG_KERJA && isOfficerLoggedIn && officerAuthManager.isOfficerLoggedIn()) {
            if (officerAuthManager.isDemoSession()) {
                com.example.training.SandboxTrainingManager.setDemoGuestMode(context.applicationContext, true)
                securityAccessResult = SecurityAccessResult(
                    isAuthorized = true,
                    message = "Mode Demo BPBD (Sandbox Terisolasi) aktif."
                )
                isVerifyingSecurity = false
                return@LaunchedEffect
            }
            val targetNip = officerBadgeId.ifBlank { officerAuthManager.getOfficerBadgeId() }.trim()
            if (targetNip.isNotBlank()) {
                val localTs = securityManager.getLocalVerifiedSessionTimestamp(targetNip)
                val isFreshlyVerifiedLogin = securityAccessResult?.isAuthorized == true &&
                    securityManager.hasActiveVerifiedLocalSession(targetNip) &&
                    localTs > 0L &&
                    (System.currentTimeMillis() - localTs) in 0L..10_000L
                if (!isFreshlyVerifiedLogin) {
                    isVerifyingSecurity = true
                    try {
                        val result = kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                            securityManager.verifySessionBeforeGrantingRuangKerja(targetNip)
                        } ?: if (securityManager.hasActiveVerifiedLocalSession(targetNip)) {
                            SecurityAccessResult(
                                isAuthorized = true,
                                message = "Sesi lokal perangkat terverifikasi aktif."
                            )
                        } else {
                            SecurityAccessResult(
                                isAuthorized = false,
                                message = "Waktu verifikasi keamanan ke server habis. Ketuk Cek Ulang atau Login Ulang."
                            )
                        }
                        securityAccessResult = result
                        if (!result.isAuthorized &&
                            result.session != null &&
                            !result.session.accessGranted &&
                            result.session.loginStatus.equals("REVOKED", ignoreCase = true) &&
                            !SecurityManager.isPinResetSuppressed(targetNip)
                        ) {
                            performFullOfficerLogout(
                                true,
                                "Akses sesi perangkat Anda telah dicabut dari server. Silakan login kembali."
                            )
                        }
                    } finally {
                        isVerifyingSecurity = false
                    }
                }
            }
        } else {
            isVerifyingSecurity = false
        }
    }

    DisposableEffect(isOfficerLoggedIn) {
        val isDemo = officerAuthManager.isDemoSession()
        val activeOfficer = isOfficerLoggedIn && officerAuthManager.isOfficerLoggedIn() && !isDemo
        runCatching {
            com.example.data.sync.SyncController.getInstance(context, database).syncModeWithOfficerSession()
        }
        runCatching {
            com.example.data.repository.VolunteerRepository.getInstance(context).syncModeWithOfficerSession()
        }
        val officersRegistration = if (activeOfficer) {
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                personnelRepository.seedDefaultAsnPersonnelIfNeeded(context)
            }
            personnelRepository.startAutoSyncFromCloud(coroutineScope, context)
        } else {
            null
        }
        onDispose {
            officersRegistration?.remove()
        }
    }

    LaunchedEffect(officerLoginRequestId, initialShowOfficerLogin) {
        if (officerLoginRequestId > 0 || initialShowOfficerLogin) {
            val actualLoggedIn = officerAuthManager.isOfficerLoggedIn()
            isOfficerLoggedIn = actualLoggedIn
            if (actualLoggedIn) {
                officerName = officerAuthManager.getOfficerName()
                officerBadgeId = officerAuthManager.getOfficerBadgeId()
                officerShift = officerAuthManager.getOfficerShift()
                officerRole = officerAuthManager.getOfficerRole()
                selectedTab = TAB_RUANG_KERJA
                showOfficerLoginDialog = false
            } else {
                securityAccessResult = null
                showOfficerLoginDialog = true
            }
            onOfficerLoginDismissed?.invoke()
        }
    }

    LaunchedEffect(
        openRuangKerjaRequestId,
        initialOpenRuangKerja,
        openTrcCommandRequestId,
        openPoskoLogisticsRequestId,
        openJarvisPreviewRequestId,
        openJarvisNlsSettingsRequestId
    ) {
        if (openRuangKerjaRequestId > 0 ||
            initialOpenRuangKerja ||
            openTrcCommandRequestId > 0 ||
            openPoskoLogisticsRequestId > 0 ||
            openJarvisPreviewRequestId > 0 ||
            openJarvisNlsSettingsRequestId > 0
        ) {
            val actualLoggedIn = officerAuthManager.isOfficerLoggedIn()
            if (actualLoggedIn) {
                val resolvedNip = officerAuthManager.getOfficerBadgeId().trim()
                isOfficerLoggedIn = true
                officerName = officerAuthManager.getOfficerName()
                officerBadgeId = resolvedNip
                officerShift = officerAuthManager.getOfficerShift()
                officerRole = officerAuthManager.getOfficerRole()
                if (resolvedNip.isNotBlank() && securityManager.hasActiveVerifiedLocalSession(resolvedNip)) {
                    securityAccessResult = SecurityAccessResult(
                        isAuthorized = true,
                        message = "Sesi Biometrik & perangkat terverifikasi aktif."
                    )
                }
                showOfficerLoginDialog = false
                selectedTab = TAB_RUANG_KERJA
            } else {
                isOfficerLoggedIn = false
                securityAccessResult = null
                selectedTab = TAB_FORMULIR
                showOfficerLoginDialog = true
            }
            onOfficerLoginDismissed?.invoke()
        }
    }

    // Photo Fullscreen Zoom Dialog State
    var previewPhotoUri by remember { mutableStateOf<String?>(null) }
    var previewPhotoReport by remember { mutableStateOf<CitizenDisasterReport?>(null) }

    // Cloud Online Sync & Zero-Friction Offline Persistence State
    var isSyncingOnline by remember { mutableStateOf(false) }
    var lastSyncStatusMessage by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val isDeviceOnline by com.example.data.sync.OfflineReportConnectivityMonitor.isOnlineFlow.collectAsStateWithLifecycle()

    LaunchedEffect(context) {
        FirestoreHelper.ensureOfflinePersistenceEnabled(context)
        com.example.data.sync.OfflineReportConnectivityMonitor.ensureRegistered(context)
        com.example.data.sync.OfflineReportConnectivityMonitor.refreshConnectivityState(context)
    }

    // Trigger auto-sync on screen open and sub-tab / officer login state changes
    LaunchedEffect(selectedTab, isOfficerLoggedIn) {
        onSyncReports?.invoke { count ->
            if (count > 0) {
                lastSyncStatusMessage = "$count laporan baru disinkronkan"
            }
        }
    }

    // Form inputs state
    var selectedDisasterType by rememberSaveable { mutableStateOf(DISASTER_TYPES[0]) }
    var isDisasterDropdownExpanded by remember { mutableStateOf(false) }

    val initialTime = remember {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.format(Date())
    }
    var incidentTime by rememberSaveable { mutableStateOf(initialTime) }
    var incidentLocation by rememberSaveable { mutableStateOf("") }

    var selectedDistrict by rememberSaveable { mutableStateOf(currentDistrict.name) }
    var isDistrictDropdownExpanded by remember { mutableStateOf(false) }

    var selectedVillage by rememberSaveable {
        mutableStateOf(VILLAGES_MAP[currentDistrict.name]?.firstOrNull() ?: "Desa Pasar")
    }
    var isVillageDropdownExpanded by remember { mutableStateOf(false) }

    // Coordinates & GPS Verification
    var latitude by rememberSaveable { mutableDoubleStateOf(currentDistrict.latitude) }
    var longitude by rememberSaveable { mutableDoubleStateOf(currentDistrict.longitude) }
    var gpsAccuracy by rememberSaveable { mutableStateOf<Float?>(null) }
    var isGpsLocked by rememberSaveable { mutableStateOf(false) }
    var isInsideMukomukoCoverage by rememberSaveable { mutableStateOf(true) }
    var geofenceRejectionMessage by rememberSaveable { mutableStateOf("") }
    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsStatusMessage by rememberSaveable { mutableStateOf("Sentuh pin GPS untuk mengunci koordinat ponsel") }

    // Casualties data
    var deadCount by rememberSaveable { mutableIntStateOf(0) }
    var injuredCount by rememberSaveable { mutableIntStateOf(0) }
    var missingCount by rememberSaveable { mutableIntStateOf(0) }

    // Photo & Geotag Verification (Anti-Hoax: Live camera only, gallery upload disabled)
    var photoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var rawCameraBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraCapturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var decodedPhotoUriKey by remember { mutableStateOf<String?>(null) }
    val pendingCameraPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("sipagar_citizen_camera_state", Context.MODE_PRIVATE)
    }

    LaunchedEffect(photoUriString) {
        val uri = photoUriString
        if (!uri.isNullOrBlank() && (cameraCapturedBitmap == null || decodedPhotoUriKey != uri)) {
            val decoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.example.util.ImageUtils.decodePhotoSourceToBitmap(uri, context)
            }
            if (decoded != null) {
                cameraCapturedBitmap = decoded
                decodedPhotoUriKey = uri
            }
        }
    }

    var reporterName by rememberSaveable { mutableStateOf("") }
    var reporterPhone by rememberSaveable { mutableStateOf("") }
    var additionalNotes by rememberSaveable { mutableStateOf("") }

    // Lampiran Surat / Proposal (Opsional — laporan institusional & warga)
    var jenisPelapor by rememberSaveable { mutableStateOf(com.example.model.CitizenReporterTypes.WARGA) }
    var asalInstansi by rememberSaveable { mutableStateOf("") }
    var nomorSurat by rememberSaveable { mutableStateOf("") }
    var tanggalSurat by rememberSaveable { mutableStateOf<Long?>(null) }
    var perihalSurat by rememberSaveable { mutableStateOf("") }
    var selectedSuratAttachment by remember {
        mutableStateOf<com.example.data.api.CitizenSuratStorageHelper.LocalSuratAttachment?>(null)
    }

    // Autofill otomatis saat tombol "Tindak Lanjuti" diklik dari Rilis Resmi Hotspot BMKG / Sipongi
    LaunchedEffect(pendingHotspotFollowUpDraft?.requestId) {
        val draft = pendingHotspotFollowUpDraft ?: return@LaunchedEffect
        val matchedDist = MukomukoDistricts.list.firstOrNull {
            it.name.equals(draft.primaryDistrictName, ignoreCase = true)
        } ?: currentDistrict

        selectedDisasterType = draft.disasterTypeCitizen
        selectedDistrict = matchedDist.name
        selectedVillage = VILLAGES_MAP[matchedDist.name]?.firstOrNull() ?: selectedVillage
        incidentLocation = "Kec. ${draft.dominantSubDistrictsText}, Kab. Mukomuko"
        latitude = matchedDist.latitude
        longitude = matchedDist.longitude
        incidentTime = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())
        additionalNotes = draft.descriptionText
        selectedTab = TAB_FORMULIR

        if (officerAuthManager.isOfficerLoggedIn()) {
            isOfficerLoggedIn = true
            activeDailyFormHotspotDraft = draft
            showDailyReportFormDialog = true
            Toast.makeText(
                context,
                "Tindak lanjut Karhutla (Kec. ${matchedDist.name}) otomatis terisi di Form Laporan Harian & Log BPBD.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            Toast.makeText(
                context,
                "Formulir Laporan Warga Karhutla (Kec. ${matchedDist.name}) otomatis terisi dari Rilis Sipongi BMKG.",
                Toast.LENGTH_LONG
            ).show()
        }
        onHotspotFollowUpConsumed?.invoke()
    }

    // Submit progress & Dialog state (WAJIB menunggu upload foto selesai 100%)
    var isSubmittingReport by remember { mutableStateOf(false) }
    var submitStatusLabel by remember { mutableStateOf("") }
    var lastSubmitResult by remember {
        mutableStateOf<com.example.data.repository.WeatherRepository.CitizenReportSubmitResult?>(null)
    }
    var showSuccessDialog by rememberSaveable { mutableStateOf(false) }
    var submittedReportId by rememberSaveable { mutableStateOf("") }
    var trackingReportIdQuery by rememberSaveable { mutableStateOf("") }

    // Table Filter by Status: "Semua", "Diproses", "Divalidasi", "Selesai"
    var tableStatusFilter by rememberSaveable { mutableStateOf("Semua") }

    // Permission Rationale / Guidance Dialog state
    var permissionDeniedDialogMessage by remember { mutableStateOf<String?>(null) }
    var permissionDeniedDialogTitle by remember { mutableStateOf<String?>(null) }

    // Fallback Camera launcher (TakePicturePreview) jika perangkat tidak mendukung FileProvider URI
    val cameraPreviewFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val captureTime = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())
            incidentTime = captureTime
            val snapLat = latitude
            val snapLon = longitude
            val snapAcc = gpsAccuracy
            val snapLocLabel = "$selectedVillage, Kec. $selectedDistrict"
            coroutineScope.launch {
                val processed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val optimizedBitmap = com.example.util.ImageUtils.optimizeReportBitmap(bitmap)
                    val watermarkedBitmap = com.example.util.ImageUtils.renderGpsWatermarkOnBitmap(
                        source = optimizedBitmap,
                        latitude = snapLat,
                        longitude = snapLon,
                        incidentTime = captureTime,
                        locationLabel = snapLocLabel,
                        accuracyMeters = snapAcc
                    )
                    val savedUri = com.example.util.ImageUtils.saveBitmapToPersistentReportFile(context, watermarkedBitmap)
                        ?: com.example.util.ImageUtils.encodeBitmapToCloudDataUri(watermarkedBitmap)
                    Triple(optimizedBitmap, watermarkedBitmap, savedUri)
                }
                rawCameraBitmap = processed.first
                cameraCapturedBitmap = processed.second
                decodedPhotoUriKey = processed.third
                photoUriString = processed.third
                Toast.makeText(context, "Foto bukti kamera + watermark GPS tersimpan siap unggah ke Pusdalops!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Primary Full-Resolution Camera launcher (TakePicture via FileProvider -> persistent filesDir)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val capturedPath = pendingCameraFilePath
            ?: pendingCameraPrefs.getString("pending_camera_file_path", null)
        pendingCameraFilePath = null
        pendingCameraPrefs.edit().remove("pending_camera_file_path").apply()

        if (success && !capturedPath.isNullOrBlank()) {
            val captureTime = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())
            incidentTime = captureTime
            val snapLat = latitude
            val snapLon = longitude
            val snapAcc = gpsAccuracy
            val snapLocLabel = "$selectedVillage, Kec. $selectedDistrict"
            coroutineScope.launch {
                val processed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val optimizedBitmap = com.example.util.ImageUtils.decodeCapturedFileSafely(capturedPath)
                        ?: return@withContext null
                    val watermarkedBitmap = com.example.util.ImageUtils.renderGpsWatermarkOnBitmap(
                        source = optimizedBitmap,
                        latitude = snapLat,
                        longitude = snapLon,
                        incidentTime = captureTime,
                        locationLabel = snapLocLabel,
                        accuracyMeters = snapAcc
                    )
                    val savedUri = try {
                        val file = File(capturedPath)
                        FileOutputStream(file).use { out ->
                            watermarkedBitmap.compress(
                                Bitmap.CompressFormat.JPEG,
                                com.example.util.ImageUtils.OPTIMAL_JPEG_QUALITY,
                                out
                            )
                        }
                        if (file.exists() && file.length() > 0L) Uri.fromFile(file).toString() else null
                    } catch (_: Exception) {
                        com.example.util.ImageUtils.saveBitmapToPersistentReportFile(context, watermarkedBitmap)
                    } ?: com.example.util.ImageUtils.encodeBitmapToCloudDataUri(watermarkedBitmap)
                    Triple(optimizedBitmap, watermarkedBitmap, savedUri)
                }
                if (processed != null) {
                    rawCameraBitmap = processed.first
                    cameraCapturedBitmap = processed.second
                    decodedPhotoUriKey = processed.third
                    photoUriString = processed.third
                    Toast.makeText(context, "Foto bukti + watermark GPS tersimpan siap unggah ke Pusdalops!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Gagal membaca hasil foto kamera, silakan ulangi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val launchLiveCamera: () -> Unit = {
        try {
            val photoFile = com.example.util.ImageUtils.createPersistentReportPhotoFile(context)
            val contentUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraFilePath = photoFile.absolutePath
            pendingCameraPrefs.edit().putString("pending_camera_file_path", photoFile.absolutePath).commit()
            cameraLauncher.launch(contentUri)
        } catch (_: Exception) {
            pendingCameraFilePath = null
            pendingCameraPrefs.edit().remove("pending_camera_file_path").apply()
            cameraPreviewFallbackLauncher.launch(null)
        }
    }

    // Camera Runtime Permission Launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            launchLiveCamera()
        } else {
            permissionDeniedDialogTitle = "Izin Kamera Diperlukan"
            permissionDeniedDialogMessage = "Izin kamera diperlukan untuk mengambil foto bukti langsung kejadian bencana di lapangan dengan stempel digital anti-hoax Pusdalops BPBD."
            Toast.makeText(context, "Izin kamera diperlukan untuk mengambil foto bukti", Toast.LENGTH_SHORT).show()
        }
    }

    // Location fetcher internal helper
    val fetchGpsLocationInternal: () -> Unit = {
        isFetchingGps = true
        gpsStatusMessage = "Mencari sinyal GPS satelit ponsel..."
        LocationHelper.fetchCurrentLocation(
            context = context,
            onSuccess = { lat, lon, nearestDistrict, _, accuracy ->
                latitude = lat
                longitude = lon
                gpsAccuracy = accuracy
                isGpsLocked = true
                isFetchingGps = false
                val geofence = com.example.util.MukomukoGeofenceValidator.evaluate(lat, lon)
                val isSandboxBypass = com.example.training.SandboxTrainingManager.isSandboxModeActive()
                isInsideMukomukoCoverage = geofence.isInsideMukomuko || isSandboxBypass
                geofenceRejectionMessage = if (isSandboxBypass) "" else geofence.rejectionMessage
                if (geofence.isInsideMukomuko) {
                    selectedDistrict = nearestDistrict.name
                    val villageList = VILLAGES_MAP[nearestDistrict.name]
                    if (villageList != null && villageList.isNotEmpty()) {
                        selectedVillage = villageList.first()
                    }
                    gpsStatusMessage = String.format(
                        Locale.US,
                        "Koordinat GPS Terkunci: %.5f, %.5f (Akurasi: ±%.0fm • Kab. Mukomuko)",
                        lat,
                        lon,
                        accuracy ?: 5f
                    )
                    Toast.makeText(
                        context,
                        "Titik GPS terkunci di wilayah Kab. Mukomuko (${nearestDistrict.name})!",
                        Toast.LENGTH_SHORT
                    ).show()
                } else if (isSandboxBypass) {
                    gpsStatusMessage = String.format(
                        Locale.US,
                        "GPS Terkunci: %.5f, %.5f (Mode Demo Sandbox • Geofence dibuka khusus simulasi lokal)",
                        lat,
                        lon
                    )
                    Toast.makeText(
                        context,
                        "Titik GPS terkunci di Mode Demo Sandbox (Geofence dibuka khusus simulasi lokal).",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    gpsStatusMessage = String.format(
                        Locale.US,
                        "Di luar Wilayah Administrasi Kab. Mukomuko (~%.1f km dari Kec. %s)",
                        geofence.distanceToNearestDistrictKm,
                        geofence.nearestDistrictName
                    )
                    Toast.makeText(context, geofence.rejectionMessage, Toast.LENGTH_LONG).show()
                }

                // Sinkronkan ulang watermark foto kamera jika foto sudah diambil sebelum kunci GPS selesai
                val existingRaw = rawCameraBitmap
                if (existingRaw != null) {
                    val updatedLocLabel = "$selectedVillage, Kec. $selectedDistrict"
                    val updatedTime = incidentTime
                    coroutineScope.launch {
                        val updatedResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            val reWatermarked = com.example.util.ImageUtils.renderGpsWatermarkOnBitmap(
                                source = existingRaw,
                                latitude = lat,
                                longitude = lon,
                                incidentTime = updatedTime,
                                locationLabel = updatedLocLabel,
                                accuracyMeters = accuracy
                            )
                            val updatedUri = com.example.util.ImageUtils.saveBitmapToPersistentReportFile(context, reWatermarked)
                                ?: com.example.util.ImageUtils.encodeBitmapToCloudDataUri(reWatermarked)
                            reWatermarked to updatedUri
                        }
                        cameraCapturedBitmap = updatedResult.first
                        decodedPhotoUriKey = updatedResult.second
                        photoUriString = updatedResult.second
                    }
                }
            },
            onError = { err ->
                isFetchingGps = false
                gpsStatusMessage = "GPS belum aktif: $err"
                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            }
        )
    }

    // Location Runtime Permission Launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            fetchGpsLocationInternal()
        } else {
            isFetchingGps = false
            gpsStatusMessage = "Izin GPS ditolak. Sentuh tombol pin untuk mencoba lagi."
            permissionDeniedDialogTitle = "Izin Lokasi GPS Diperlukan"
            permissionDeniedDialogMessage = "Izin lokasi presisi (GPS) diperlukan untuk memvalidasi posisi akurat bencana warga dan mengarahkan armada penyelamat TRC BPBD."
            Toast.makeText(context, "Izin lokasi diperlukan untuk mengunci koordinat bencana", Toast.LENGTH_SHORT).show()
        }
    }

    // Function to trigger GPS with runtime permission check
    val fetchGpsLocation = {
        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            fetchGpsLocationInternal()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Function to trigger Camera with runtime permission check & auto-geotag
    val launchCameraWithPermission = {
        // Selalu sinkronkan/segarkan kunci GPS secara otomatis saat kamera dibuka
        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            fetchGpsLocationInternal()
        }

        val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (cameraGranted) {
            launchLiveCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val isWarRoomTab = selectedTab == TAB_RUANG_KERJA
    val headerSurfaceColor = if (isWarRoomTab) Color(0xFF14181F) else Color(0xFF15803D)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(headerSurfaceColor)
            .testTag("citizen_report_screen")
    ) {
        // 1. Top Bar Header (Tactical Dark on Ruang Kerja, Signature Mukomuko Green on Citizen tabs)
        Surface(
            color = headerSurfaceColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("citizen_report_header")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = if (selectedTab == TAB_RUANG_KERJA) "Ruang Kerja • Konsol Pusdalops" else "Laporan Warga",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )

                // Menu Titik Tiga (Opsi Tambahan: Dokumen Teknis PDF, Keynote Launching PDF, Dokumen SOP PDF, Ekspor PDF, Ekspor CSV, Mode Latihan) di pojok kanan atas AppBar
                if (selectedTab == TAB_RUANG_KERJA && isOfficerLoggedIn) {
                    var showAppBarOverflow by remember { mutableStateOf(false) }
                    var showAppBarTechnicalDocDialog by remember { mutableStateOf(false) }
                    var showAppBarKeynoteDocDialog by remember { mutableStateOf(false) }
                    var showAppBarSopDocDialog by remember { mutableStateOf(false) }
                    var showAppBarRegionalNoteDialog by remember { mutableStateOf(false) }
                    var showAppBarExecutiveSummaryDialog by remember { mutableStateOf(false) }
                    var showAppBarShareJpgDialog by remember { mutableStateOf(false) }
                    val isSandboxActive by com.example.training.SandboxTrainingManager.isSandboxEnabled.collectAsStateWithLifecycle()
                    val canExportFromAppBar = isSandboxActive || com.example.security.UserRole.canExportReports(officerRole)
                    val canShareJpgFromAppBar = com.example.security.UserRole.canShareReportAsJpg(officerRole)
                    val canAccessTechnicalDoc = com.example.security.UserRole.canAccessTechnicalArchitectureDoc(officerRole)
                    val isAdminSessionForSop = isOfficerLoggedIn && officerAuthManager.isAdministratorSessionActive()

                    if (showAppBarTechnicalDocDialog && canAccessTechnicalDoc) {
                        com.example.util.TechnicalArchitecturePdfExporter.TechnicalArchitecturePreviewDialog(
                            officerName = officerName.ifBlank { authManager.getDisplayName() },
                            officerNip = officerBadgeId.ifBlank { authManager.getBadgeOrUid() },
                            onDismiss = { showAppBarTechnicalDocDialog = false }
                        )
                    }

                    if (showAppBarKeynoteDocDialog && canAccessTechnicalDoc) {
                        com.example.util.TechnicalArchitecturePdfExporter.KeynoteLaunchingPreviewDialog(
                            onDismiss = { showAppBarKeynoteDocDialog = false }
                        )
                    }

                    if (showAppBarSopDocDialog && isAdminSessionForSop) {
                        com.example.util.SopOperasionalSipagarPdfExporter.SopOperasionalPreviewDialog(
                            officerName = officerName.ifBlank { authManager.getDisplayName() },
                            officerNip = officerBadgeId.ifBlank { authManager.getBadgeOrUid() },
                            onDismiss = { showAppBarSopDocDialog = false }
                        )
                    }

                    if (showAppBarRegionalNoteDialog && isAdminSessionForSop) {
                        com.example.util.RegionalReplicationNotePdfExporter.RegionalReplicationPreviewDialog(
                            officerName = officerName.ifBlank { authManager.getDisplayName() },
                            officerNip = officerBadgeId.ifBlank { authManager.getBadgeOrUid() },
                            onDismiss = { showAppBarRegionalNoteDialog = false }
                        )
                    }

                    if (showAppBarExecutiveSummaryDialog && isAdminSessionForSop) {
                        com.example.util.ExecutiveSummaryPresentationPdfExporter.ExecutiveSummaryPreviewDialog(
                            officerName = officerName.ifBlank { authManager.getDisplayName() },
                            officerNip = officerBadgeId.ifBlank { authManager.getBadgeOrUid() },
                            onDismiss = { showAppBarExecutiveSummaryDialog = false }
                        )
                    }

                    if (showAppBarShareJpgDialog && canShareJpgFromAppBar) {
                        ShareReportAsJpgDialog(
                            reports = reports,
                            officerName = officerName.ifBlank { authManager.getDisplayName() },
                            officerNip = officerBadgeId.ifBlank { authManager.getBadgeOrUid() },
                            onDismiss = { showAppBarShareJpgDialog = false }
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showAppBarOverflow = true },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("btn_appbar_ruang_kerja_overflow")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Opsi Tambahan Ruang Kerja",
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showAppBarOverflow,
                            onDismissRequest = { showAppBarOverflow = false },
                            modifier = Modifier.background(Color(0xFF1E293B))
                        ) {
                            if (canAccessTechnicalDoc) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "1. Dokumen Teknis & Alur (PDF • Dev)",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF00E676)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.PictureAsPdf,
                                            contentDescription = "1. Dokumen Teknis & Alur (PDF Developer)",
                                            tint = Color(0xFF00E676),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showAppBarOverflow = false
                                        showAppBarTechnicalDocDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "2. Keynote Launching (PDF • Dev)",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF38BDF8)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.PictureAsPdf,
                                            contentDescription = "2. Keynote Launching & Keunggulan (PDF Developer)",
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showAppBarOverflow = false
                                        showAppBarKeynoteDocDialog = true
                                    }
                                )
                                if (isAdminSessionForSop) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "3. Referensi SOP Sistem (Bab 1–5 Dev)",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFFBBF24)
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = "3. Referensi SOP Sistem SIPAGAR KITA (Dokumen Developer)",
                                                tint = Color(0xFFFBBF24),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showAppBarOverflow = false
                                            showAppBarSopDocDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "4. Proposal Kerja Sama & Replika (Dev)",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF5EEAD4)
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = "4. Proposal Penawaran Kerja Sama Mandiri & Replika (Dokumen Developer)",
                                                tint = Color(0xFF5EEAD4),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showAppBarOverflow = false
                                            showAppBarRegionalNoteDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "5. Naskah Ringkas Presentasi (Dev)",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFC4B5FD)
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = "5. Naskah Ringkas Presentasi Pimpinan (Dokumen Developer)",
                                                tint = Color(0xFFC4B5FD),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showAppBarOverflow = false
                                            showAppBarExecutiveSummaryDialog = true
                                        }
                                    )
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                            }
                            if (canExportFromAppBar) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isSandboxActive) "Ekspor PDF (Latihan)" else "Ekspor PDF",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.PictureAsPdf,
                                            contentDescription = "Ekspor PDF",
                                            tint = Color(0xFFF87171),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showAppBarOverflow = false
                                        val exportList = reports.filter {
                                            it.status.equals("Divalidasi", ignoreCase = true) ||
                                                it.status.equals("Selesai", ignoreCase = true)
                                        }
                                        val finalExport = if (exportList.isNotEmpty()) exportList else reports
                                        com.example.util.ReportExporter.exportToPdf(
                                            context,
                                            finalExport,
                                            officerName.ifBlank { authManager.getDisplayName() },
                                            officerBadgeId.ifBlank { authManager.getBadgeOrUid() }
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isSandboxActive) "Ekspor CSV (Latihan)" else "Ekspor CSV",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.TableChart,
                                            contentDescription = "Ekspor CSV",
                                            tint = Color(0xFF4ADE80),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showAppBarOverflow = false
                                        com.example.util.ReportExporter.exportToCsv(
                                            context,
                                            reports,
                                            officerName.ifBlank { authManager.getDisplayName() },
                                            officerBadgeId.ifBlank { authManager.getBadgeOrUid() }
                                        )
                                    }
                                )
                            }
                            if (canShareJpgFromAppBar) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isSandboxActive) "Bagikan ke WA (JPG • Latihan)" else "Bagikan ke WA (JPG)",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Bagikan Laporan sebagai Gambar (JPG) ke WhatsApp",
                                            tint = Color(0xFF22C55E),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showAppBarOverflow = false
                                        showAppBarShareJpgDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_item_appbar_share_wa_jpg")
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isSandboxActive) "Mode Latihan (AKTIF)" else "Mode Latihan",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSandboxActive) Color(0xFFFBBF24) else Color.White
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = "Mode Latihan",
                                        tint = if (isSandboxActive) Color(0xFFFBBF24) else Color(0xFF38BDF8),
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showAppBarOverflow = false
                                    com.example.training.SandboxTrainingManager.setSandboxModeEnabled(context, !isSandboxActive)
                                }
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Ubah PIN",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFBBF24)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Ubah PIN",
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showAppBarOverflow = false
                                    showOfficerLoginDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Keluar",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFCA5A5)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.LockOpen,
                                        contentDescription = "Keluar Sesi",
                                        tint = Color(0xFFFCA5A5),
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showAppBarOverflow = false
                                    performFullOfficerLogout(true, "Sesi Petugas Ruang Kerja diakhiri")
                                }
                            )
                        }
                    }
                }

                ContextualSopInfoButton(
                    moduleKey = com.example.model.SopModuleKey.LAPORAN_WARGA,
                    iconTint = Color.White,
                    buttonSize = 36.dp,
                    iconSize = 21.dp,
                    isDark = isWarRoomTab
                )
            }
        }

        // Sub Navigation Tabs: 0: Formulir, 1: Riwayat & Lacak, 2: Kontak Penting, 3: Ruang Kerja, 4: Peta Sebaran, 5: Tren Bulanan
        Surface(
            color = headerSurfaceColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            val effectiveTabIndex = if (canShowStatisticsTab) selectedTab else selectedTab.coerceAtMost(TAB_PETA_SEBARAN)
            ScrollableTabRow(
                selectedTabIndex = effectiveTabIndex,
                containerColor = headerSurfaceColor,
                contentColor = Color.White,
                edgePadding = 8.dp,
                indicator = { tabPositions ->
                    if (effectiveTabIndex < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[effectiveTabIndex]),
                            height = 3.dp,
                            color = if (isWarRoomTab) Color(0xFF00E676) else Color(0xFFFBBF24)
                        )
                    }
                },
                divider = {}
            ) {
                // Tab 0: Formulir
                Tab(
                    selected = selectedTab == TAB_FORMULIR,
                    onClick = { selectedTab = TAB_FORMULIR },
                    text = {
                        Text(
                            text = "Formulir Laporan",
                            fontWeight = if (selectedTab == TAB_FORMULIR) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp,
                            color = if (selectedTab == TAB_FORMULIR) Color.White else Color.White.copy(alpha = 0.7f)
                        )
                    }
                )

                // Tab 1: Tabel Riwayat & Lacak Status
                Tab(
                    selected = selectedTab == TAB_RIWAYAT_LACAK,
                    onClick = { selectedTab = TAB_RIWAYAT_LACAK },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Riwayat & Lacak",
                                fontWeight = if (selectedTab == TAB_RIWAYAT_LACAK) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                color = if (selectedTab == TAB_RIWAYAT_LACAK) Color.White else Color.White.copy(alpha = 0.7f)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFBBF24)
                            ) {
                                Text(
                                    text = "${reports.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                )

                // Tab 2: Kontak Penting
                Tab(
                    selected = selectedTab == TAB_KONTAK_PENTING,
                    onClick = { selectedTab = TAB_KONTAK_PENTING },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = null,
                                tint = if (selectedTab == TAB_KONTAK_PENTING) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Kontak Penting",
                                fontWeight = if (selectedTab == TAB_KONTAK_PENTING) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                color = if (selectedTab == TAB_KONTAK_PENTING) Color.White else Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                )

                // Tab 3: Modul Khusus Petugas (Ruang Kerja Pusdalops & TRC)
                Tab(
                    selected = selectedTab == TAB_RUANG_KERJA,
                    onClick = {
                        if (officerAuthManager.isOfficerLoggedIn()) {
                            isOfficerLoggedIn = true
                            officerName = officerAuthManager.getOfficerName()
                            officerBadgeId = officerAuthManager.getOfficerBadgeId()
                            officerShift = officerAuthManager.getOfficerShift()
                            officerRole = officerAuthManager.getOfficerRole()
                            selectedTab = TAB_RUANG_KERJA
                        } else {
                            isOfficerLoggedIn = false
                            securityAccessResult = null
                            selectedTab = TAB_RUANG_KERJA
                            showOfficerLoginDialog = true
                        }
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isOfficerLoggedIn) Icons.Default.Shield else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (selectedTab == TAB_RUANG_KERJA) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Ruang Kerja",
                                fontWeight = if (selectedTab == TAB_RUANG_KERJA) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                color = if (selectedTab == TAB_RUANG_KERJA) Color.White else Color.White.copy(alpha = 0.7f)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = CircleShape,
                                color = if (isOfficerLoggedIn) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (isOfficerLoggedIn) "AKTIF" else "KHUSUS",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOfficerLoggedIn) Color.Black else Color.White,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                )

                // Tab 4: Peta Sebaran (digeser di sebelah Ruang Kerja berdampingan dengan Tren Bulanan)
                Tab(
                    selected = selectedTab == TAB_PETA_SEBARAN,
                    onClick = { selectedTab = TAB_PETA_SEBARAN },
                    modifier = Modifier.testTag("tab_peta_sebaran"),
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                tint = if (selectedTab == TAB_PETA_SEBARAN) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Peta Sebaran",
                                fontWeight = if (selectedTab == TAB_PETA_SEBARAN) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                color = if (selectedTab == TAB_PETA_SEBARAN) Color.White else Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                )

                // Tab 5: Statistik & Tren Bulanan (RBAC: Disembunyikan untuk petugas Tier 3 Operator/Logistik/TRC)
                if (canShowStatisticsTab) {
                    Tab(
                        selected = selectedTab == TAB_TREN_BULANAN,
                        onClick = { selectedTab = TAB_TREN_BULANAN },
                        modifier = Modifier.testTag("tab_tren_bulanan_statistik"),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Analytics,
                                    contentDescription = null,
                                    tint = if (selectedTab == TAB_TREN_BULANAN) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Tren Bulanan",
                                    fontWeight = if (selectedTab == TAB_TREN_BULANAN) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    color = if (selectedTab == TAB_TREN_BULANAN) Color.White else Color.White.copy(alpha = 0.7f)
                                )
                            }
                        }
                    )
                }
            }
        }

        if (selectedTab != TAB_RUANG_KERJA) {
            SandboxTrainingCompactNoticeBanner(
                screenContextLabel = "Mode Warga / Simulasi",
                onInjectDrillClick = {
                    com.example.training.SandboxTrainingManager.injectSimulatedCitizenReport(
                        context = context,
                        triggerRealtimeAlertBanner = true
                    )
                    Toast.makeText(
                        context,
                        "Laporan simulasi warga disuntikkan ke Sandbox! Buka tab Ruang Kerja untuk menindaklanjuti.",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // Main Rounded Card Body (Dark Tactical HUD on Ruang Kerja, White on Citizen Tabs)
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = if (isWarRoomTab) Color(0xFF0B0E14) else Color.White,
            contentColor = if (isWarRoomTab) Color(0xFFF8FAFC) else Color(0xFF0F172A),
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 600.dp
                Box(
                    modifier = if (isWideScreen) {
                        Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                            .align(Alignment.TopCenter)
                    } else {
                        Modifier.fillMaxSize()
                    }
                ) {
                    when (selectedTab) {
                TAB_FORMULIR -> {
                    // TAB 0: FORMULIR INPUT (Matches Screenshot)
                    val citizenFormKeyboardActions = rememberFormKeyboardActions()
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                            .padding(horizontal = 20.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            KrbRtrwModuleContextBanner(
                                currentDistrict = currentDistrict,
                                moduleTag = "laporan_warga",
                                moduleTitle = "Layanan Laporan Warga & Verifikasi TRC",
                                krbAlignmentNote = "Verifikasi laporan kejadian warga mengacu pada 12 ancaman KRB 2026–2030 (8 bahaya Prioritas 1 risiko tinggi, 2 Prioritas 2, dan 2 Prioritas 3) di 15 Kecamatan & 151 Desa/Kelurahan.",
                                rpbAlignmentNote = "Strategi 2.6, 2.8 & 2.11 RPB 2025–2029: Mempercepat SPM Respons Cepat Darurat ≤1×24 jam (dari 36,14%), pengerahan TRC PB (20→200 personel), serta prioritas kelompok rentan GEDSI.",
                                rtrwRegulationNote = "Validasi titik koordinat kejadian diselaraskan dengan ketentuan Kawasan Rawan Bencana (Pasal 92) dan Sempadan Pantai/Sungai (Pasal 93) Perda RTRW No. 12 Tahun 2025.",
                                isDark = false,
                                onOpenKrbRtrwTab = { onOpenKrbRtrwTab?.invoke() }
                            )
                        }

                        if (isOfficerLoggedIn) {
                            // Mode Petugas Aktif: Sembunyikan form laporan warga, tampilkan Kartu Pengarah Besar ke Form Laporan Harian Pusdalops
                            item {
                                Card(
                                    onClick = {
                                        if (officerAuthManager.isOfficerLoggedIn()) {
                                            showDailyReportFormDialog = true
                                        } else {
                                            isOfficerLoggedIn = false
                                            showOfficerLoginDialog = true
                                        }
                                    },
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                                    shape = RoundedCornerShape(18.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF93C5FD)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cardBuatLaporan")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0xFF1976D2),
                                            modifier = Modifier.size(56.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.Assignment,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Surface(
                                            color = Color(0xFFDBEAFE),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "MODE PETUGAS PUSDALOPS AKTIF",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF1E40AF),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Form Laporan Harian Pusdalops",
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF1E3A8A),
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Saat sesi Petugas aktif ($officerName), formulir aduan warga dinonaktifkan agar data pelaporan masyarakat dan laporan resmi petugas tetap terpisah.",
                                            fontSize = 12.sp,
                                            color = Color(0xFF334155),
                                            textAlign = TextAlign.Center,
                                            lineHeight = 18.sp
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(
                                            onClick = {
                                                if (officerAuthManager.isOfficerLoggedIn()) {
                                                    showDailyReportFormDialog = true
                                                } else {
                                                    isOfficerLoggedIn = false
                                                    showOfficerLoginDialog = true
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Assignment,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "BUKA FORM LAPORAN HARIAN (MULTI-TAB)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = { selectedTab = TAB_RUANG_KERJA },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Shield,
                                                contentDescription = null,
                                                tint = Color(0xFF15803D),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Ke Ruang Kerja & Konsol Petugas",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF15803D)
                                            )
                                        }
                                    }
                                }
                            }

                            // Kartu Form Kop Resmi BPBD: Rilis & Laporan Berjenjang Pimpinan
                            // Ditempatkan satu halaman bersama Form Laporan Harian Pusdalops dan menerapkan
                            // aturan akses RBAC identik dengan tombol Bagikan ke WA (JPG):
                            // Tier 1 (Manajer), Tier 2 (Pengawas/Pimpinan/Koord. Admin), dan Tier 3 KHUSUS Operator Pusdalops.
                            val activeRawOfficerRole = officerAuthManager.getRawStoredRoleFromPrefs().ifBlank { officerRole }
                            if (UserRole.canAccessOfficialReleaseAndLeadershipReport(activeRawOfficerRole)) {
                                item(key = "official_bpbd_release_card_in_daily_report_tab") {
                                    val resolvedCapSync = remember(capSyncResult) {
                                        capSyncResult ?: runCatching {
                                            com.example.data.api.BmkgNowcastingCapService.getCachedResult(context)
                                        }.getOrNull()
                                    }
                                    val resolvedHydroSnapshot = remember(hydroAnomalySnapshot, currentDistrict) {
                                        hydroAnomalySnapshot ?: runCatching {
                                            com.example.data.api.HydrometeorologyAnomalyService.getCachedSnapshot(context, currentDistrict)
                                        }.getOrNull()
                                    }
                                    val resolvedTmaObservations = remember(tmaObservations) {
                                        if (tmaObservations.isNotEmpty()) {
                                            tmaObservations
                                        } else {
                                            runCatching {
                                                com.example.data.repository.TmaMonitoringRepository.getObservations(context)
                                            }.getOrDefault(emptyList())
                                        }
                                    }
                                    OfficialBpbdReleaseAccessCard(
                                        currentDistrict = currentDistrict,
                                        capSyncResult = resolvedCapSync,
                                        hydroAnomalySnapshot = resolvedHydroSnapshot,
                                        tmaObservations = resolvedTmaObservations,
                                        latestEarthquake = latestEarthquake,
                                        onRequestOfficerLogin = { showOfficerLoginDialog = true },
                                        onOpenEOfficeWorkspace = { selectedTab = TAB_RUANG_KERJA }
                                    )
                                }
                            }
                        } else {
                        // QUICK ACCESS: PELACAKAN STATUS LAPORAN (TRACKING ID)
                        item {
                            Surface(
                                color = Color(0xFFF0FDF4),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF86EFAC)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedTab = TAB_RIWAYAT_LACAK }
                                    .testTag("banner_open_status_tracker")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = Color(0xFF15803D),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Sudah Mengirim Laporan? Lacak Status Penanganan",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF14532D)
                                        )
                                        Text(
                                            text = "Cek ID Laporan Anda (Pending / Proses / Selesai) secara real-time",
                                            fontSize = 10.sp,
                                            color = Color(0xFF166534)
                                        )
                                    }
                                    Surface(
                                        color = Color(0xFF15803D),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "LACAK ID",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // SECTION 1: DATA BENCANA (as in screenshot)
                        item {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "DATA BENCANA",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF4B5563),
                                    letterSpacing = 1.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }

                        // Field 1: Jenis Bencana (Dropdown)
                        item {
                            ReportDropdownField(
                                label = "Jenis Bencana",
                                value = selectedDisasterType,
                                isExpanded = isDisasterDropdownExpanded,
                                onToggleExpand = { isDisasterDropdownExpanded = !isDisasterDropdownExpanded },
                                onDismiss = { isDisasterDropdownExpanded = false }
                            ) {
                                DISASTER_TYPES.forEach { disaster ->
                                    DropdownMenuItem(
                                        text = { Text(disaster, fontSize = 13.sp) },
                                        onClick = {
                                            selectedDisasterType = disaster
                                            isDisasterDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
                        }

                        // Field 2: Waktu Kejadian
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Waktu Kejadian",
                                            fontSize = 11.sp,
                                            color = Color(0xFF6B7280)
                                        )
                                        Text(
                                            text = incidentTime,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF111827)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF3F4F6),
                                        modifier = Modifier.clickable {
                                            val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
                                            incidentTime = sdf.format(Date())
                                            Toast.makeText(context, "Waktu disinkronkan ke jam sekarang", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Text(
                                            text = "Set Sekarang",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF15803D),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
                        }

                        // Field 3: Lokasi Kejadian (Input Text)
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Lokasi Kejadian",
                                    fontSize = 11.sp,
                                    color = Color(0xFF6B7280)
                                )
                                OutlinedTextField(
                                    value = incidentLocation,
                                    onValueChange = { incidentLocation = it },
                                    placeholder = { Text("Nama jalan, dusun, atau patokan lokasi...", fontSize = 13.sp, color = Color(0xFF6B7280)) },
                                    keyboardOptions = formNextKeyboardOptions(),
                                    keyboardActions = citizenFormKeyboardActions,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .formScrollPadding(),
                                    singleLine = true,
                                    colors = TextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFF0F172A),
                                        unfocusedTextColor = Color(0xFF0F172A),
                                        cursorColor = Color(0xFF15803D),
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color(0xFF15803D),
                                        unfocusedIndicatorColor = Color.Transparent
                                    )
                                )
                            }
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 2.dp))
                        }

                        // Field 4: Kecamatan (Dropdown 15 Kecamatan)
                        item {
                            ReportDropdownField(
                                label = "Kecamatan",
                                value = selectedDistrict,
                                isExpanded = isDistrictDropdownExpanded,
                                onToggleExpand = { isDistrictDropdownExpanded = !isDistrictDropdownExpanded },
                                onDismiss = { isDistrictDropdownExpanded = false }
                            ) {
                                DISTRICT_NAMES.forEach { district ->
                                    DropdownMenuItem(
                                        text = { Text(district, fontSize = 13.sp) },
                                        onClick = {
                                            selectedDistrict = district
                                            isDistrictDropdownExpanded = false
                                            val villages = VILLAGES_MAP[district]
                                            if (villages != null && villages.isNotEmpty()) {
                                                selectedVillage = villages.first()
                                            }
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
                        }

                        // Field 5: Desa/Kelurahan (Dropdown)
                        item {
                            val villages = VILLAGES_MAP[selectedDistrict] ?: listOf("Desa Pasar", "Desa Pusat")
                            ReportDropdownField(
                                label = "Desa/Kelurahan",
                                value = selectedVillage,
                                isExpanded = isVillageDropdownExpanded,
                                onToggleExpand = { isVillageDropdownExpanded = !isVillageDropdownExpanded },
                                onDismiss = { isVillageDropdownExpanded = false }
                            ) {
                                villages.forEach { village ->
                                    DropdownMenuItem(
                                        text = { Text(village, fontSize = 13.sp) },
                                        onClick = {
                                            selectedVillage = village
                                            isVillageDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
                        }

                        // Field 6: Titik Lokasi with circular blue GPS pin button (matches screenshot exactly!)
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Titik Lokasi",
                                        fontSize = 11.sp,
                                        color = Color(0xFF6B7280)
                                    )
                                    Text(
                                        text = if (isGpsLocked) String.format(Locale.US, "%.5f, %.5f", latitude, longitude) else "Belum terkunci (Sentuh tombol biru)",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            !isGpsLocked -> Color(0xFF374151)
                                            isInsideMukomukoCoverage -> Color(0xFF15803D)
                                            else -> Color(0xFFDC2626)
                                        }
                                    )
                                    if (isGpsLocked && isInsideMukomukoCoverage) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF16A34A),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = String.format(Locale.US, "Akurasi: ±%.0fm • Wilayah Kab. Mukomuko", gpsAccuracy ?: 5f),
                                                fontSize = 11.sp,
                                                color = Color(0xFF16A34A),
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    } else if (isGpsLocked && !isInsideMukomukoCoverage) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = Color(0xFFDC2626),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = gpsStatusMessage.ifBlank { "Di luar Wilayah Administrasi Kab. Mukomuko (Laporan ditolak)" },
                                                fontSize = 11.sp,
                                                color = Color(0xFFDC2626),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = gpsStatusMessage,
                                            fontSize = 11.sp,
                                            color = Color(0xFF9CA3AF)
                                        )
                                    }
                                }

                                // Circular Blue GPS Button matching the screenshot
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF2563EB),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable { fetchGpsLocation() }
                                        .testTag("btn_get_gps_coordinates")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        if (isFetchingGps) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                color = Color.White,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = "Ambil Titik Lokasi GPS",
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
                        }

                        // SECTION 2: DATA KORBAN JIWA (as in screenshot)
                        item {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) {
                                Text(
                                    text = "DATA KORBAN JIWA",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF4B5563),
                                    letterSpacing = 1.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Counter 1: Meninggal Dunia
                        item {
                            CasualtyCounterRow(
                                label = "Meninggal Dunia",
                                count = deadCount,
                                onIncrement = { deadCount++ },
                                onDecrement = { if (deadCount > 0) deadCount-- }
                            )
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
                        }

                        // Counter 2: Luka
                        item {
                            CasualtyCounterRow(
                                label = "Luka",
                                count = injuredCount,
                                onIncrement = { injuredCount++ },
                                onDecrement = { if (injuredCount > 0) injuredCount-- }
                            )
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
                        }

                        // Counter 3: Hilang
                        item {
                            CasualtyCounterRow(
                                label = "Hilang",
                                count = missingCount,
                                onIncrement = { missingCount++ },
                                onDecrement = { if (missingCount > 0) missingCount-- }
                            )
                            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
                        }

                        // SECTION 3: FOTO KEJADIAN DENGAN KAMERA & GEOTAG ANTI-PALSU
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isGpsLocked) Color(0xFFF0FDF4) else Color(0xFFFFFBEB)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isGpsLocked) Color(0xFF86EFAC) else Color(0xFFFCD34D)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_photo_geotag_verification")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (isGpsLocked) Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = if (isGpsLocked) Color(0xFF16A34A) else Color(0xFFD97706),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Kamera Langsung & Geotag Anti-Palsu",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isGpsLocked) Color(0xFF15803D) else Color(0xFF92400E)
                                        )
                                    }

                                    Text(
                                        text = "Ambil foto langsung melalui kamera ponsel di lokasi kejadian. Koordinat GPS dan waktu saat ini akan dicap secara digital untuk memverifikasi keabsahan laporan.",
                                        fontSize = 11.sp,
                                        color = Color(0xFF4B5563),
                                        lineHeight = 15.sp,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )

                                    // Photo Preview with Geotag Watermark
                                    if (cameraCapturedBitmap != null || photoUriString != null) {
                                        val previewModel = remember(cameraCapturedBitmap, photoUriString) {
                                            cameraCapturedBitmap ?: decodeCitizenPhotoModel(photoUriString)
                                        }
                                        val fallbackPainter = rememberVectorPainter(Icons.Default.BrokenImage)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(180.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(12.dp))
                                                .clickable {
                                                    val targetUri = photoUriString?.takeIf { it.isNotBlank() }
                                                        ?: cameraCapturedBitmap?.let {
                                                            com.example.util.ImageUtils.encodeBitmapToCloudDataUri(it)
                                                        }
                                                    if (!targetUri.isNullOrBlank()) {
                                                        previewPhotoUri = targetUri
                                                        previewPhotoReport = CitizenDisasterReport(
                                                            id = "PRATINJAU",
                                                            disasterType = selectedDisasterType,
                                                            incidentTime = incidentTime,
                                                            incidentLocation = incidentLocation.ifBlank { selectedVillage },
                                                            district = selectedDistrict,
                                                            village = selectedVillage,
                                                            latitude = latitude,
                                                            longitude = longitude,
                                                            gpsAccuracyMeters = gpsAccuracy,
                                                            isGpsVerified = isGpsLocked,
                                                            photoUri = targetUri,
                                                            reporterName = reporterName.ifBlank { "Pelapor Warga" },
                                                            reporterPhone = reporterPhone
                                                        )
                                                    }
                                                }
                                        ) {
                                            if (previewModel is Bitmap) {
                                                Image(
                                                    bitmap = previewModel.asImageBitmap(),
                                                    contentDescription = "Foto Bukti Kejadian",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                AsyncImage(
                                                    model = previewModel,
                                                    contentDescription = "Foto Bukti Kejadian",
                                                    placeholder = fallbackPainter,
                                                    error = fallbackPainter,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }

                                            // Digital Geotag Watermark Overlay
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.75f),
                                                shape = RoundedCornerShape(topStart = 8.dp),
                                                modifier = Modifier.align(Alignment.BottomEnd)
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                                    Text(
                                                        text = "📍 %.5f, %.5f".format(latitude, longitude),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFFBBF24)
                                                    )
                                                    Text(
                                                        text = "🕒 $incidentTime",
                                                        fontSize = 11.sp,
                                                        color = Color.White
                                                    )
                                                    Text(
                                                        text = "🛡️ KAMERA & GPS TERVERIFIKASI BPBD",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color(0xFF86EFAC)
                                                    )
                                                }
                                            }

                                            // Close/Remove photo button
                                            IconButton(
                                                onClick = {
                                                    rawCameraBitmap = null
                                                    cameraCapturedBitmap = null
                                                    decodedPhotoUriKey = null
                                                    photoUriString = null
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(28.dp)
                                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Hapus Foto",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Action Button: Buka Kamera Langsung Saja (Pilihan galeri dinonaktifkan demi integritas anti-palsu)
                                    Button(
                                        onClick = { launchCameraWithPermission() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("btn_launch_camera"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Buka Kamera Langsung (Geotag Anti-Palsu)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Surface(
                                        color = Color(0xFFFEF2F2),
                                        shape = RoundedCornerShape(8.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Shield,
                                                contentDescription = null,
                                                tint = Color(0xFFDC2626),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Foto hanya dari kamera langsung (galeri dinonaktifkan). Hindari memotret wajah korban atau pelat kendaraan—arahkan ke kondisi lokasi. Jika GPS/kamera terkendala, hubungi 117.",
                                                fontSize = 11.sp,
                                                color = Color(0xFF991B1B),
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Blok Lampiran Surat / Proposal (Opsional) untuk laporan institusional & warga
                        item {
                            CitizenSuratFormSection(
                                jenisPelapor = jenisPelapor,
                                onJenisPelaporChange = { jenisPelapor = it },
                                asalInstansi = asalInstansi,
                                onAsalInstansiChange = { asalInstansi = it },
                                nomorSurat = nomorSurat,
                                onNomorSuratChange = { nomorSurat = it },
                                tanggalSurat = tanggalSurat,
                                onTanggalSuratChange = { tanggalSurat = it },
                                perihalSurat = perihalSurat,
                                onPerihalSuratChange = { perihalSurat = it },
                                selectedAttachment = selectedSuratAttachment,
                                onAttachmentSelected = { selectedSuratAttachment = it },
                                onValidationError = { errorMsg ->
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(message = errorMsg)
                                    }
                                }
                            )
                        }

                        // Dedicated Card: Deskripsi Kejadian / Jenis Bencana Lainnya (Wajib Diisi)
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFFFFFBEB)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.2.dp,
                                    if (additionalNotes.isBlank()) Color(0xFFF59E0B) else Color(0xFF10B981)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_deskripsi_kejadian_lainnya")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = null,
                                                tint = Color(0xFFD97706),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Deskripsi Kejadian / Bencana Lainnya",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF92400E)
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (additionalNotes.isBlank()) Color(0xFFDC2626) else Color(0xFF15803D)
                                        ) {
                                            Text(
                                                text = if (additionalNotes.isBlank()) "Wajib Diisi *" else "Terisi ✓",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "Wajib diisi: Jelaskan kronologi, dampak kerusakan, dan kebutuhan mendesak. Mohon tidak menuliskan nama, NIK, atau nomor telepon korban maupun orang lain.",
                                        fontSize = 11.sp,
                                        color = Color(0xFF78350F),
                                        lineHeight = 14.sp
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    OutlinedTextField(
                                        value = additionalNotes,
                                        onValueChange = { additionalNotes = it },
                                        placeholder = {
                                            Text(
                                                "Tuliskan rincian kejadian, kondisi terkini, atau jenis bencana lainnya di sini...",
                                                fontSize = 12.sp,
                                                color = Color(0xFF6B7280)
                                            )
                                        },
                                        keyboardOptions = formNextKeyboardOptions(),
                                        keyboardActions = citizenFormKeyboardActions,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .formScrollPadding()
                                            .testTag("input_deskripsi_kejadian_lainnya"),
                                        minLines = 3,
                                        maxLines = 6,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = TextFieldDefaults.colors(
                                            focusedTextColor = Color(0xFF0F172A),
                                            unfocusedTextColor = Color(0xFF0F172A),
                                            cursorColor = Color(0xFFD97706),
                                            focusedContainerColor = Color.White,
                                            unfocusedContainerColor = Color.White,
                                            focusedIndicatorColor = Color(0xFFD97706),
                                            unfocusedIndicatorColor = Color(0xFFE5E7EB)
                                        )
                                    )
                                }
                            }
                        }

                        // Optional Pelapor Info (Name & Notes)
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Nama Pelapor (Opsional — boleh inisial/sebutan; tidak dibagikan ke desa/kecamatan)",
                                    fontSize = 11.sp,
                                    color = Color(0xFF6B7280)
                                )
                                OutlinedTextField(
                                    value = reporterName,
                                    onValueChange = { reporterName = it },
                                    placeholder = { Text("Contoh: Budi (Warga RT 02)", fontSize = 13.sp, color = Color(0xFF6B7280)) },
                                    keyboardOptions = formDoneKeyboardOptions(),
                                    keyboardActions = citizenFormKeyboardActions,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .formScrollPadding(),
                                    singleLine = true,
                                    colors = TextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFF0F172A),
                                        unfocusedTextColor = Color(0xFF0F172A),
                                        cursorColor = Color(0xFF15803D),
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White,
                                        focusedIndicatorColor = Color(0xFF15803D),
                                        unfocusedIndicatorColor = Color(0xFFD1D5DB)
                                    )
                                )
                            }
                        }

                        // Pemberitahuan Singkat Privasi & Peringatan Darurat 117 (Bagian D)
                        item {
                            var showReportPrivacyModal by remember { mutableStateOf(false) }
                            Surface(
                                color = Color(0xFFF0FDFA),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF99F6E4)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Dengan menekan Kirim Laporan, Anda menyatakan isian benar dan menyetujui pengolahan koordinat GPS, foto lokasi, dan isian laporan untuk verifikasi serta penanganan bencana sesuai Kebijakan Privasi. Tombol ini bukan layanan penyelamatan seketika—jika nyawa terancam, segera hubungi Call Center 117 atau 112.",
                                        fontSize = 11.sp,
                                        color = Color(0xFF134E4A),
                                        lineHeight = 15.sp
                                    )
                                    Text(
                                        text = "Baca Kebijakan Privasi & Disklaimer Lengkap →",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F766E),
                                        modifier = Modifier
                                            .clickable { showReportPrivacyModal = true }
                                            .padding(vertical = 2.dp)
                                            .testTag("link_report_form_privacy_policy")
                                    )
                                }
                            }
                            if (showReportPrivacyModal) {
                                SipagarLegalDocumentsDialog(
                                    initialTab = 1,
                                    consentDateLabel = com.example.data.local.DisclaimerConsentManager(context).getFormattedAcceptedDate(),
                                    onDismiss = { showReportPrivacyModal = false },
                                    onCallEmergency = { number ->
                                        EmergencyDialer.dial(context, number)
                                    }
                                )
                            }
                        }

                        // Submit Button
                        item {
                            Button(
                                onClick = {
                                    if (incidentLocation.isBlank()) {
                                        Toast.makeText(context, "Mohon isi rincian Lokasi Kejadian", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    if (additionalNotes.isBlank()) {
                                        Toast.makeText(context, "Kolom deskripsi kejadian / jenis bencana lainnya wajib diisi!", Toast.LENGTH_LONG).show()
                                        return@Button
                                    }
                                    if (!isGpsLocked) {
                                        Toast.makeText(context, "Mohon sentuh tombol biru untuk mengunci koordinat GPS ponsel agar aduan terverifikasi anti-hoax", Toast.LENGTH_LONG).show()
                                        fetchGpsLocation()
                                        return@Button
                                    }

                                    val coordValidation = com.example.util.CoordinateValidator.validate(latitude, longitude)
                                    if (coordValidation.isFailure) {
                                        val errMsg = coordValidation.exceptionOrNull()?.message
                                            ?: com.example.util.CoordinateValidator.ERROR_INVALID_RANGE
                                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                        return@Button
                                    }

                                    // Anti-Spam Geofence: Laporan warga hanya boleh dikirim jika perangkat berada di dalam Wilayah Administrasi Kab. Mukomuko
                                    val isSandboxActive = com.example.training.SandboxTrainingManager.isSandboxModeActive()
                                    if (!isSandboxActive) {
                                        val geofenceCheck = com.example.util.MukomukoGeofenceValidator.evaluate(latitude, longitude)
                                        isInsideMukomukoCoverage = geofenceCheck.isInsideMukomuko
                                        geofenceRejectionMessage = geofenceCheck.rejectionMessage
                                        if (!geofenceCheck.isInsideMukomuko) {
                                            val rejectMsg = geofenceCheck.rejectionMessage.ifBlank {
                                                com.example.util.MukomukoGeofenceValidator.DEFAULT_REJECTION_TOAST
                                            }
                                            Toast.makeText(context, rejectMsg, Toast.LENGTH_LONG).show()
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(message = rejectMsg)
                                            }
                                            return@Button
                                        }
                                    }

                                    if (isSubmittingReport) return@Button
                                    val nowMs = System.currentTimeMillis()
                                    val reportId = "LAP-MMK-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(nowMs)) + "-R" + (100..999).random()
                                     val pendingSurat = selectedSuratAttachment
                                     val isOnlineNow = com.example.data.sync.OfflineReportConnectivityMonitor.refreshConnectivityState(context)
                                     isSubmittingReport = true
                                     submitStatusLabel = if (!isOnlineNow) {
                                         FirestoreHelper.OFFLINE_REPORT_SAVED_MESSAGE
                                     } else if (pendingSurat != null) {
                                         "Mengunggah surat..."
                                     } else if (!photoUriString.isNullOrBlank() || rawCameraBitmap != null || cameraCapturedBitmap != null) {
                                         "Mengunggah foto bukti GPS ke server (0-100%)..."
                                     } else {
                                         "Mengirim laporan resmi ke PUSDALOPS BPBD..."
                                     }

                                     coroutineScope.launch {
                                         var uploadedSuratUrl: String? = null
                                         var uploadedSuratNama: String? = null
                                         var uploadedSuratSize: Long? = null
                                         var uploadedSuratMime: String? = null

                                         if (pendingSurat != null) {
                                             if (isOnlineNow) {
                                                 submitStatusLabel = "Mengunggah surat..."
                                             }
                                             when (
                                                 val suratOutcome = com.example.data.api.CitizenSuratStorageHelper.uploadDokumenSurat(
                                                     context = context,
                                                     reportId = reportId,
                                                     uri = android.net.Uri.parse(pendingSurat.uriString),
                                                     overrideMime = pendingSurat.mimeType,
                                                     overrideName = pendingSurat.fileName
                                                 )
                                             ) {
                                                 is com.example.data.api.CitizenSuratStorageHelper.UploadOutcome.Success -> {
                                                     uploadedSuratUrl = suratOutcome.uploaded.url
                                                     uploadedSuratNama = suratOutcome.uploaded.nama
                                                     uploadedSuratSize = suratOutcome.uploaded.size
                                                     uploadedSuratMime = suratOutcome.uploaded.mime
                                                 }
                                                 is com.example.data.api.CitizenSuratStorageHelper.UploadOutcome.DeferredOffline -> {
                                                     uploadedSuratUrl = null
                                                     uploadedSuratNama = suratOutcome.fileName
                                                     uploadedSuratSize = suratOutcome.sizeBytes
                                                     uploadedSuratMime = suratOutcome.mimeType
                                                 }
                                                 is com.example.data.api.CitizenSuratStorageHelper.UploadOutcome.ValidationFailed -> {
                                                     isSubmittingReport = false
                                                     submitStatusLabel = ""
                                                     snackbarHostState.showSnackbar(message = suratOutcome.message)
                                                     return@launch
                                                 }
                                             }
                                             if (isOnlineNow && (!photoUriString.isNullOrBlank() || rawCameraBitmap != null || cameraCapturedBitmap != null)) {
                                                 submitStatusLabel = "Mengunggah foto bukti GPS ke server (0-100%)..."
                                             } else if (isOnlineNow) {
                                                 submitStatusLabel = "Mengirim laporan resmi ke PUSDALOPS BPBD..."
                                             }
                                         }

                                         // Pastikan jika ada foto kamera, gambar yang di-upload adalah hasil render watermark GPS final
                                         val finalWatermarkedPhotoUri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                             val sourceRaw = rawCameraBitmap
                                             if (sourceRaw != null) {
                                                 val finalStamped = com.example.util.ImageUtils.renderGpsWatermarkOnBitmap(
                                                     source = sourceRaw,
                                                     latitude = latitude,
                                                     longitude = longitude,
                                                     incidentTime = incidentTime,
                                                     locationLabel = "$selectedVillage, Kec. $selectedDistrict",
                                                     accuracyMeters = gpsAccuracy
                                                 )
                                                 cameraCapturedBitmap = finalStamped
                                                 com.example.util.ImageUtils.saveBitmapToPersistentReportFile(context, finalStamped)
                                                     ?: com.example.util.ImageUtils.encodeBitmapToCloudDataUri(finalStamped)
                                             } else {
                                                 photoUriString?.trim()?.takeIf { it.isNotBlank() }
                                                     ?: cameraCapturedBitmap?.let {
                                                         com.example.util.ImageUtils.saveBitmapToPersistentReportFile(context, it)
                                                             ?: com.example.util.ImageUtils.encodeBitmapToCloudDataUri(it)
                                                     }
                                             }
                                         }

                                         val normalizedJenisPelapor = com.example.model.CitizenReporterTypes.normalize(jenisPelapor)
                                         val isInstitutional = com.example.model.CitizenReporterTypes.isInstitutional(normalizedJenisPelapor)

                                         val report = CitizenDisasterReport(
                                             id = reportId,
                                             disasterType = selectedDisasterType,
                                             incidentTime = incidentTime,
                                             incidentLocation = incidentLocation,
                                             district = selectedDistrict,
                                             village = selectedVillage,
                                             latitude = latitude,
                                             longitude = longitude,
                                             gpsAccuracyMeters = gpsAccuracy,
                                             isGpsVerified = isGpsLocked,
                                             casualtiesDead = deadCount,
                                             casualtiesInjured = injuredCount,
                                             casualtiesMissing = missingCount,
                                             photoUri = finalWatermarkedPhotoUri,
                                             reporterName = reporterName.ifBlank { "Warga $selectedDistrict" },
                                             reporterPhone = reporterPhone,
                                             reporterDeviceId = com.example.security.CitizenHoaxBlockManager.resolveDeviceBindingHash(context),
                                             additionalNotes = additionalNotes,
                                             timestamp = nowMs,
                                             status = com.example.model.CitizenReportStatusHelper.STATUS_DIPROSES,
                                             updatedAt = nowMs,
                                             isSyncedToCloud = false,
                                             jenisPelapor = normalizedJenisPelapor,
                                             asalInstansi = if (isInstitutional) asalInstansi.trim().ifBlank { null } else null,
                                             nomorSurat = if (isInstitutional) nomorSurat.trim().ifBlank { null } else null,
                                             tanggalSurat = if (isInstitutional) tanggalSurat else null,
                                             perihalSurat = if (isInstitutional) perihalSurat.trim().ifBlank { null } else null,
                                             dokumenSuratUrl = uploadedSuratUrl,
                                             dokumenSuratNama = uploadedSuratNama,
                                             dokumenSuratSize = uploadedSuratSize,
                                             dokumenSuratMime = uploadedSuratMime
                                         )

                                         val resetSuratForm = {
                                             jenisPelapor = com.example.model.CitizenReporterTypes.WARGA
                                             asalInstansi = ""
                                             nomorSurat = ""
                                             tanggalSurat = null
                                             perihalSurat = ""
                                             selectedSuratAttachment = null
                                         }

                                         if (onSubmitReportWithResult != null) {
                                             onSubmitReportWithResult(report) { result ->
                                                 isSubmittingReport = false
                                                 submitStatusLabel = ""
                                                 lastSubmitResult = result
                                                 if (result.rejectedOutsideCoverage) {
                                                     val rejectMsg = result.message.ifBlank {
                                                         com.example.util.MukomukoGeofenceValidator.DEFAULT_REJECTION_TOAST
                                                     }
                                                     Toast.makeText(context, rejectMsg, Toast.LENGTH_LONG).show()
                                                     coroutineScope.launch {
                                                         snackbarHostState.showSnackbar(message = rejectMsg)
                                                     }
                                                     return@onSubmitReportWithResult
                                                 }
                                                 resetSuratForm()
                                                 submittedReportId = reportId
                                                 trackingReportIdQuery = reportId
                                                 if (result.deferredOffline || !result.syncedToCloud || !isOnlineNow) {
                                                     Toast.makeText(
                                                         context,
                                                         FirestoreHelper.OFFLINE_REPORT_SAVED_MESSAGE,
                                                         Toast.LENGTH_LONG
                                                     ).show()
                                                     coroutineScope.launch {
                                                         snackbarHostState.showSnackbar(
                                                             message = FirestoreHelper.OFFLINE_REPORT_SAVED_MESSAGE
                                                         )
                                                     }
                                                 }
                                                 showSuccessDialog = true
                                             }
                                         } else {
                                             onSubmitReport(report)
                                             resetSuratForm()
                                             isSubmittingReport = false
                                             submitStatusLabel = ""
                                             lastSubmitResult = null
                                             submittedReportId = reportId
                                             trackingReportIdQuery = reportId
                                             if (!isOnlineNow) {
                                                 Toast.makeText(
                                                     context,
                                                     FirestoreHelper.OFFLINE_REPORT_SAVED_MESSAGE,
                                                     Toast.LENGTH_LONG
                                                 ).show()
                                                 coroutineScope.launch {
                                                     snackbarHostState.showSnackbar(
                                                         message = FirestoreHelper.OFFLINE_REPORT_SAVED_MESSAGE
                                                     )
                                                 }
                                             }
                                             showSuccessDialog = true
                                         }
                                     }
                                 },
                                 enabled = !isSubmittingReport,
                                 colors = ButtonDefaults.buttonColors(
                                     containerColor = Color(0xFFDC2626),
                                     contentColor = Color.White,
                                     disabledContainerColor = Color(0xFFEA580C).copy(alpha = 0.75f),
                                     disabledContentColor = Color.White
                                 ),
                                 border = androidx.compose.foundation.BorderStroke(2.5.dp, Color(0xFFFED7AA)),
                                 elevation = ButtonDefaults.buttonElevation(
                                     defaultElevation = 10.dp,
                                     pressedElevation = 4.dp
                                 ),
                                 shape = RoundedCornerShape(18.dp),
                                 contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                                 modifier = Modifier
                                     .fillMaxWidth()
                                     .heightIn(min = 82.dp)
                                     .testTag("btn_submit_citizen_report")
                             ) {
                                 if (isSubmittingReport) {
                                     CircularProgressIndicator(
                                         color = Color.White,
                                         strokeWidth = 3.dp,
                                         modifier = Modifier.size(26.dp)
                                     )
                                     Spacer(modifier = Modifier.width(12.dp))
                                     Column {
                                         Text(
                                             text = if (!isDeviceOnline) {
                                                 "MENYIMPAN LAPORAN DI PERANGKAT..."
                                             } else {
                                                 "MENGIRIM LAPORAN DARURAT..."
                                             },
                                             fontSize = 14.sp,
                                             fontWeight = FontWeight.ExtraBold,
                                             color = Color.White
                                         )
                                         Text(
                                             text = submitStatusLabel.ifBlank {
                                                 if (!isDeviceOnline) {
                                                     FirestoreHelper.OFFLINE_REPORT_SAVED_MESSAGE
                                                 } else {
                                                     "Mengunggah foto GPS & menyimpan..."
                                                 }
                                             },
                                             fontSize = 11.sp,
                                             fontWeight = FontWeight.Medium,
                                             color = Color(0xFFFFEDD5)
                                         )
                                     }
                                 } else {
                                     Surface(
                                         shape = CircleShape,
                                         color = Color(0xFFEA580C),
                                         border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White),
                                         modifier = Modifier.size(44.dp)
                                     ) {
                                         Box(contentAlignment = Alignment.Center) {
                                             Icon(
                                                 imageVector = Icons.AutoMirrored.Filled.Send,
                                                 contentDescription = "Kirim Laporan Darurat",
                                                 tint = Color.White,
                                                 modifier = Modifier.size(24.dp)
                                             )
                                         }
                                     }
                                     Spacer(modifier = Modifier.width(14.dp))
                                     Column(
                                         horizontalAlignment = Alignment.Start,
                                         modifier = Modifier.weight(1f)
                                     ) {
                                         Text(
                                             text = if (isDeviceOnline) {
                                                 "🚨 KIRIM LAPORAN"
                                             } else {
                                                 "🚨 KIRIM LAPORAN (SIMPAN OFFLINE)"
                                             },
                                             fontSize = 17.sp,
                                             fontWeight = FontWeight.Black,
                                             letterSpacing = 0.5.sp,
                                             color = Color.White
                                         )
                                         Text(
                                             text = if (isDeviceOnline) {
                                                 "TOMBOL DARURAT • Kirim Lokasi GPS & Foto Bukti ke Pusdalops BPBD"
                                             } else {
                                                 FirestoreHelper.OFFLINE_REPORT_SAVED_MESSAGE
                                             },
                                             fontSize = 11.sp,
                                             fontWeight = FontWeight.Bold,
                                             color = Color(0xFFFFEDD5),
                                             lineHeight = 14.sp
                                         )
                                     }
                                 }
                             }
                         }
                         }
                     }
                 }

                TAB_PETA_SEBARAN -> {
                    // TAB 4: PETA SEBARAN LAPORAN (Google Maps / GIS Spatial Map — di sebelah Ruang Kerja berdampingan dengan Tren Bulanan)
                    CitizenReportMapView(
                        reports = reports,
                        onUpdateReportStatus = onUpdateReportStatus
                    )
                }

                TAB_RIWAYAT_LACAK -> {
                    // TAB 1: TABEL RIWAYAT LAPORAN WARGA (With Status Filters, Cloud Sync, Pagination & Officer Role-Gating)
                    val historyListState = rememberLazyListState()
                    val displayedReportsForScroll = remember(reports, tableStatusFilter) {
                        reports.filter {
                            com.example.model.CitizenReportStatusHelper.matchesFilter(it.status, tableStatusFilter)
                        }
                    }
                    LaunchedEffect(historyListState, displayedReportsForScroll.size, onLoadMoreReports) {
                        if (onLoadMoreReports == null || displayedReportsForScroll.size < 18) return@LaunchedEffect
                        snapshotFlow {
                            historyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                        }.collect { lastVisible ->
                            val totalCount = historyListState.layoutInfo.totalItemsCount
                            if (totalCount > 0 && lastVisible >= (totalCount - 3).coerceAtLeast(17)) {
                                onLoadMoreReports.invoke()
                            }
                        }
                    }

                    LazyColumn(
                        state = historyListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Officer Role & Authentication Status Card
                        item {
                            Surface(
                                color = if (isOfficerLoggedIn) Color(0xFFF0FDF4) else Color(0xFFEFF6FF),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isOfficerLoggedIn) Color(0xFFBBF7D0) else Color(0xFFBFDBFE)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!isOfficerLoggedIn) {
                                            Toast.makeText(context, "Login dengan ID petugas untuk akses ini", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    // Dua Tampilan Berbeda: Sesi Petugas Resmi vs Mode Warga/Tamu
                                    if (isOfficerLoggedIn) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Badge,
                                                contentDescription = null,
                                                tint = Color(0xFF15803D),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Petugas Jaga Aktif: $officerName",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF14532D),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = Color(0xFF2563EB),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Mode Warga / Tamu",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1E40AF),
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Tombol Konsol Petugas dan Tombol Keluar / PIN
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (isOfficerLoggedIn) {
                                                    selectedTab = TAB_RUANG_KERJA
                                                } else {
                                                    showOfficerLoginDialog = true
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isOfficerLoggedIn) Color(0xFF15803D) else Color(0xFF475569)
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isOfficerLoggedIn) Icons.Default.Shield else Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Konsol Petugas",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                        }

                                        Button(
                                            onClick = {
                                                if (isOfficerLoggedIn && officerAuthManager.isOfficerLoggedIn()) {
                                                    performFullOfficerLogout(
                                                        false,
                                                        "Sesi Petugas Jaga diakhiri (Mode Warga Aktif)"
                                                    )
                                                } else {
                                                    isOfficerLoggedIn = false
                                                    showOfficerLoginDialog = true
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isOfficerLoggedIn) Color(0xFFDC2626) else Color(0xFF2563EB)
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isOfficerLoggedIn) Icons.Default.LockOpen else Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isOfficerLoggedIn) "Keluar" else "PIN",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Tulisan Akses Respon : Khusus Petugas BPBD berada di bawah tombol
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Akses Respon : Khusus Petugas BPBD",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF64748B),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Pelacakan Status Laporan (Tracking ID Laporan — Pending / Proses / Selesai)
                        // Sesuai Pasal 3B Kebijakan Privasi (UU PDP): Lacak ID publik hanya menampilkan status,
                        // jenis kejadian, & wilayah tanpa foto bukti (foto tetap dapat dilihat Petugas BPBD login).
                        item {
                            CitizenReportStatusTrackerCard(
                                reports = reports,
                                initialTrackingId = trackingReportIdQuery,
                                onTrackingIdChange = { trackingReportIdQuery = it },
                                onViewPhoto = if (isOfficerLoggedIn) {
                                    { photoUri, rep ->
                                        previewPhotoUri = photoUri
                                        previewPhotoReport = rep
                                    }
                                } else {
                                    null
                                }
                            )
                        }

                        // 3. Filter by status chips
                        item {
                            Surface(
                                color = Color(0xFFF3F4F6),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = Color(0xFF15803D),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Filter Riwayat Laporan Bencana",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF111827)
                                        )
                                    }
                                    Text(
                                        text = "Indikator status: 'Diproses' (kuning), 'Divalidasi' (hijau), 'Selesai' (biru). Terkoneksi langsung dengan Google Maps & GPS Kamera.",
                                        fontSize = 11.sp,
                                        color = Color(0xFF4B5563),
                                        modifier = Modifier.padding(top = 2.dp)
                                    )

                                    // Filter by status chips
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("Semua", "Diproses", "Divalidasi", "Selesai").forEach { st ->
                                            val isSel = tableStatusFilter == st
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isSel) Color(0xFF15803D) else Color.White,
                                                border = androidx.compose.foundation.BorderStroke(
                                                    1.dp,
                                                    if (isSel) Color(0xFF15803D) else Color(0xFFD1D5DB)
                                                ),
                                                modifier = Modifier.clickable { tableStatusFilter = st }
                                            ) {
                                                Text(
                                                    text = st,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSel) Color.White else Color(0xFF4B5563),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val displayedReports = reports.filter {
                            com.example.model.CitizenReportStatusHelper.matchesFilter(it.status, tableStatusFilter)
                        }

                        if (displayedReports.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Tidak ada laporan dengan status '$tableStatusFilter'.",
                                        fontSize = 13.sp,
                                        color = Color(0xFF6B7280)
                                    )
                                }
                            }
                        } else {
                            items(displayedReports, key = { it.id }) { report ->
                                CitizenReportItemCard(
                                    report = report,
                                    isOfficerLoggedIn = isOfficerLoggedIn,
                                    officerRole = officerRole,
                                    onUpdateStatus = { newStatus ->
                                        if (isOfficerLoggedIn) {
                                            if (newStatus.equals("Divalidasi", ignoreCase = true)) {
                                                if (!UserRole.canValidateReports(officerRole)) {
                                                    Toast.makeText(
                                                        context,
                                                        "Akses Ditolak (RBAC): Tombol Validasi Laporan hanya untuk Manajer, Pengawas, Supervisor, atau Koord. Administrasi.",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                } else {
                                                    onUpdateReportStatus(report.id, newStatus)
                                                    Toast.makeText(
                                                        context,
                                                        "Status laporan #${report.id.takeLast(7)} divalidasi oleh $officerName ($officerRole)",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            } else if (newStatus.equals("Selesai", ignoreCase = true)) {
                                                if (!UserRole.canCompleteReports(officerRole)) {
                                                    Toast.makeText(
                                                        context,
                                                        "Akses Ditolak (RBAC): Status Selesai hanya dapat dieksekusi oleh Tier 1 (Manajer) atau Tier 2 (Pengawas/Supervisor/Koord. Administrasi).",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                } else {
                                                    onUpdateReportStatus(report.id, newStatus)
                                                    Toast.makeText(
                                                        context,
                                                        "Status laporan #${report.id.takeLast(7)} diubah menjadi '$newStatus' oleh $officerName",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            } else {
                                                onUpdateReportStatus(report.id, newStatus)
                                                Toast.makeText(
                                                    context,
                                                    "Status laporan #${report.id.takeLast(7)} diubah menjadi '$newStatus' oleh Petugas $officerName",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "Login dengan ID petugas untuk akses ini",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    onViewPhoto = { photoUri ->
                                        previewPhotoUri = photoUri
                                        previewPhotoReport = report
                                    },
                                    onDeleteReport = if (isOfficerLoggedIn && UserRole.canDeleteReports(officerRole) && onDeleteReport != null) {
                                        { historyReportPendingDeletion = report }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                }

                TAB_KONTAK_PENTING -> {
                    // TAB 2: KONTAK PENTING DARURAT MUKOMUKO
                    CitizenEmergencyContactsView(
                        onOpenVolunteerRegistration = { showVolunteerCoordinationDialog = true }
                    )
                }

                TAB_RUANG_KERJA -> {
                    // TAB 3: RUANG KERJA PETUGAS PUSDALOPS BPBD & TIM TRC
                    val hasActiveSession = isOfficerLoggedIn && officerAuthManager.isOfficerLoggedIn()
                    if (hasActiveSession) {
                        if (isVerifyingSecurity) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = Color(0xFF15803D), modifier = Modifier.size(44.dp))
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Memverifikasi Keamanan Perangkat & Sesi",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color(0xFF0F172A)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Memeriksa token Play Integrity Classic dan otorisasi Cloud Firestore backend...",
                                    fontSize = 12.sp,
                                    color = Color(0xFF64748B),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else if (securityAccessResult != null && !securityAccessResult!!.isAuthorized) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFFEF2F2),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = "Akses Dibatasi",
                                            tint = Color(0xFFDC2626),
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Otorisasi Ruang Kerja Ditolak",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color(0xFF991B1B)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = securityAccessResult?.message ?: "Perangkat atau sesi tidak memenuhi standar Play Integrity Classic.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF475569),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                val targetNip = officerBadgeId.ifBlank { officerAuthManager.getOfficerBadgeId() }
                                                isVerifyingSecurity = true
                                                try {
                                                    securityAccessResult = kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                                                        securityManager.verifySessionBeforeGrantingRuangKerja(targetNip)
                                                    } ?: SecurityAccessResult(
                                                        isAuthorized = false,
                                                        message = "Waktu verifikasi keamanan habis. Periksa koneksi internet lalu coba lagi."
                                                    )
                                                } finally {
                                                    isVerifyingSecurity = false
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Cek Ulang")
                                    }
                                    Button(
                                        onClick = {
                                            showOfficerLoginDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D))
                                    ) {
                                        Icon(imageVector = Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Login Ulang")
                                    }
                                }
                            }
                        } else {
                            OfficerDashboardConsoleView(
                                uiState = OfficerDashboardUiState(
                                    reports = reports,
                                    currentDistrict = currentDistrict,
                                    isOfficerLoggedIn = true,
                                    officerName = officerName.ifBlank { authManager.getDisplayName() },
                                    officerBadgeId = officerBadgeId.ifBlank { authManager.getBadgeOrUid() },
                                    officerShift = officerShift,
                                    officerRole = officerRole,
                                    openTteInboxRequestId = openTteInboxRequestId,
                                    initialTteRequestId = initialTteRequestId,
                                    openTrcCommandRequestId = openTrcCommandRequestId,
                                    initialTrcSubTab = initialTrcSubTab,
                                    initialIcInstructionId = initialIcInstructionId,
                                    openPoskoLogisticsRequestId = openPoskoLogisticsRequestId,
                                    openReportIdRequestId = openReportIdRequestId,
                                    initialReportId = initialReportId,
                                    openEOfficeMailRequestId = openEOfficeMailRequestId,
                                    initialEOfficeMailId = initialEOfficeMailId,
                                    openJarvisPreviewRequestId = openJarvisPreviewRequestId,
                                    openJarvisNlsSettingsRequestId = openJarvisNlsSettingsRequestId,
                                    pendingJarvisSharedText = pendingJarvisSharedText,
                                    capSyncResult = capSyncResult,
                                    hydroAnomalySnapshot = hydroAnomalySnapshot,
                                    tmaObservations = tmaObservations,
                                    latestEarthquake = latestEarthquake
                                ),
                                callbacks = OfficerDashboardCallbacks(
                                    onLoginClick = { showOfficerLoginDialog = true },
                                    onLogoutClick = {
                                        performFullOfficerLogout(
                                            true,
                                            "Sesi Petugas Ruang Kerja diakhiri"
                                        )
                                    },
                                    onUpdateReportStatus = onUpdateReportStatus,
                                    onUpdateReportStatusAndNotes = onUpdateReportStatusAndNotes,
                                    onDeleteReport = onDeleteReport,
                                    onViewPhoto = { photoUri, rep ->
                                        previewPhotoUri = photoUri
                                        previewPhotoReport = rep
                                    },
                                    onSyncReports = onSyncReports,
                                    onOpenKrbRtrwTab = onOpenKrbRtrwTab,
                                    onTteInboxRouteConsumed = onTteInboxRouteConsumed,
                                    onTrcCommandRouteConsumed = onTrcCommandRouteConsumed,
                                    onPoskoLogisticsRouteConsumed = onPoskoLogisticsRouteConsumed,
                                    onReportRouteConsumed = onReportRouteConsumed,
                                    onEOfficeMailRouteConsumed = onEOfficeMailRouteConsumed,
                                    onJarvisRouteConsumed = onJarvisRouteConsumed,
                                    onJarvisSharedTextConsumed = onJarvisSharedTextConsumed,
                                    onLoadMoreReports = onLoadMoreReports
                                )
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable {
                                    Toast.makeText(context, "Login dengan ID petugas untuk akses ini", Toast.LENGTH_SHORT).show()
                                }
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFEF2F2),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Terkunci",
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Ruang Kerja Petugas Pusdalops",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Konsol validasi status dan penanganan bencana hanya dapat diakses oleh petugas resmi yang terautentikasi.",
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    showOfficerLoginDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D))
                            ) {
                                Icon(imageVector = Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Masuk Ruang Kerja")
                            }
                        }
                    }
                }
                TAB_TREN_BULANAN -> {
                    // TAB 5: TREN & STATISTIK BENCANA BULANAN (RBAC: Tier 1 & Tier 2, atau publik non-petugas)
                    if (canShowStatisticsTab) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                MonthlyDisasterAnalyticsSection(
                                    reports = reports,
                                    currentDistrict = currentDistrict,
                                    isDark = false
                                )
                            }
                        }
                    }
                }
            }
            androidx.compose.material3.SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
            )
        }
    }
}

    // Konfirmasi Hapus Laporan (RBAC Tier 1: HANYA untuk Manajer)
    val reportToDelete = historyReportPendingDeletion
    if (reportToDelete != null && isOfficerLoggedIn && UserRole.canDeleteReports(officerRole)) {
        AlertDialog(
            onDismissRequest = { historyReportPendingDeletion = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Hapus Laporan",
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(34.dp)
                )
            },
            title = {
                Text(
                    text = "Hapus Laporan Warga?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "Laporan #${reportToDelete.id} (${reportToDelete.disasterType} - ${reportToDelete.village}) akan dihapus permanen dari perangkat dan server Cloud Firestore. Aksi eksklusif Tier 1 Manajer.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = reportToDelete.id
                        historyReportPendingDeletion = null
                        onDeleteReport?.invoke(id)
                        Toast.makeText(context, "Laporan #$id dihapus oleh Manajer $officerName", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("btn_confirm_history_delete_report")
                ) {
                    Text("Ya, Hapus Permanen", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { historyReportPendingDeletion = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // Permission Guidance Dialog for CAMERA & LOCATION
    if (permissionDeniedDialogMessage != null) {
        AlertDialog(
            onDismissRequest = { permissionDeniedDialogMessage = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = permissionDeniedDialogTitle ?: "Izin Akses Diperlukan",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = permissionDeniedDialogMessage.orEmpty(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val isCamera = permissionDeniedDialogTitle?.contains("Kamera") == true
                        permissionDeniedDialogMessage = null
                        if (isCamera) {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White
                    )
                ) {
                    Text("Beri Izin Sekarang", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { permissionDeniedDialogMessage = null }) {
                    Text("Nanti Saja")
                }
            }
        )
    }

    // Success Confirmation Dialog (Zero-Friction Offline Persistence & Cloud status)
    if (showSuccessDialog) {
        val isDeferredOffline = lastSubmitResult?.deferredOffline == true || lastSubmitResult?.syncedToCloud == false
        val hasUploadedPhoto = lastSubmitResult?.hasPhoto == true && lastSubmitResult?.syncedToCloud == true
        AlertDialog(
            onDismissRequest = { showSuccessDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF16A34A),
                    modifier = Modifier.size(44.dp)
                )
            },
            title = {
                Text(
                    text = if (isDeferredOffline) "Laporan Tersimpan di Perangkat" else "Laporan Bencana Terkirim!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isDeferredOffline) {
                            FirestoreHelper.OFFLINE_REPORT_SAVED_MESSAGE
                        } else {
                            lastSubmitResult?.message?.takeIf { it.isNotBlank() }
                                ?: "Laporan Anda telah berhasil dicatat oleh sistem PUSDALOPS BPBD Kabupaten Mukomuko."
                        },
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Nomor Aduan: $submittedReportId",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Jenis: $selectedDisasterType",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Kecamatan: $selectedDistrict",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    isDeferredOffline -> "Status: 🟢 Tersimpan di Perangkat (Dikirim Otomatis Saat Sinyal Tersedia)"
                                    hasUploadedPhoto -> "Status Kirim: 🟢 Foto GPS & Laporan Tersinkron 100%"
                                    else -> "Status: 🟡 Diproses (Menunggu Verifikasi Lapangan)"
                                },
                                fontSize = 11.sp,
                                color = Color(0xFF16A34A),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isOfficerLoggedIn && officerAuthManager.isOfficerLoggedIn()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                showSuccessDialog = false
                                onSyncReports?.invoke { _ -> }
                                selectedTab = TAB_RUANG_KERJA
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_followup_in_officer_console")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tindak Lanjuti di Ruang Kerja Petugas",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Untuk situasi darurat penyelamatan jiwa mendesak, segera hubungi Call Center 117.",
                        fontSize = 11.sp,
                        color = Color(0xFFDC2626),
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSuccessDialog = false
                        trackingReportIdQuery = submittedReportId
                        selectedTab = TAB_RIWAYAT_LACAK // Switch to tracking & history view
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D))
                ) {
                    Text("Lacak Status & Riwayat")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showSuccessDialog = false
                        EmergencyDialer.dial(context, "117")
                    }
                ) {
                    Text("Panggil 117")
                }
            }
        )
    }

    // Officer Login & PIN Verification Dialog ("Sekali Input NIP, Seterusnya Cukup PIN")
    if (showOfficerLoginDialog) {
        val smartAuthRepo = remember { SmartOfficerAuthRepository.getInstance(context) }

        // 1. Cek Penyimpanan (Secure Storage via Android Keystore AES-256-GCM)
        var savedNip by remember { mutableStateOf(officerAuthManager.getSavedNip()) }
        var savedName by remember { mutableStateOf(officerAuthManager.getOfficerName().trim()) }
        val hasSavedNip = savedNip.isNotBlank()

        var inputNipOrName by remember { mutableStateOf("") }
        var inputPin by remember { mutableStateOf("") }
        var isPinVisible by remember { mutableStateOf(false) }
        var isSubmitting by remember { mutableStateOf(false) }
        var isSyncingCloud by remember { mutableStateOf(false) }
        var isBiometricScanning by remember { mutableStateOf(false) }
        var pendingBiometricNip by remember { mutableStateOf("") }
        var pendingBiometricLabel by remember { mutableStateOf("") }
        var isError by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf("") }
        var syncStatusMessage by remember { mutableStateOf("") }

        val biometricStatus = remember(context) {
            com.example.security.checkBiometricAvailability(context)
        }
        val isBiometricAvailable = biometricStatus == BiometricManager.BIOMETRIC_SUCCESS
        val isBiometricNotEnrolled = biometricStatus == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED

        val savedOfficerDisplay = remember(savedNip, savedName) {
            when {
                savedName.isNotBlank() && savedNip.isNotBlank() -> "$savedName ($savedNip)"
                savedNip.isNotBlank() -> savedNip
                else -> ""
            }
        }

        val handleBiometricAuthSuccess: (String) -> Unit = { targetIdentity ->
            isBiometricScanning = false
            triggerBiometricVibration(context, "SUCCESS")
            coroutineScope.launch {
                isSubmitting = true
                isError = false
                errorMessage = ""
                try {
                    val bioResult = smartAuthRepo.authenticateWithBiometric(targetIdentity)
                    if (bioResult.isSuccess) {
                        val cred = bioResult.getOrThrow()
                        val verifiedSession = if (securityManager.hasActiveVerifiedLocalSession(cred.nip)) {
                            securityManager.getLocalCachedSessions().firstOrNull {
                                it.officerNip.equals(cred.nip, ignoreCase = true)
                            }
                        } else {
                            val sessionRes = securityManager.verifyDeviceAuthenticityDuringLogin(
                                officerNip = cred.nip,
                                officerName = cred.fullName,
                                officerRole = cred.role,
                                loginMethod = "BIOMETRIK",
                                loginAction = "LOGIN_SUCCESSFUL_BIOMETRIC_AUTH"
                            )
                            val candidate = sessionRes.getOrNull()
                            if (!sessionRes.isSuccess || candidate?.accessGranted != true) {
                                val denyReason = sessionRes.exceptionOrNull()?.message
                                    ?: "Integritas perangkat tidak memenuhi syarat keamanan untuk mengakses Ruang Kerja."
                                securityAccessResult = SecurityAccessResult(
                                    isAuthorized = false,
                                    message = denyReason,
                                    session = candidate
                                )
                                officerAuthManager.logoutOfficer()
                                isOfficerLoggedIn = false
                                isError = true
                                errorMessage = denyReason
                                Toast.makeText(context, denyReason, Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            candidate
                        }

                        securityAccessResult = SecurityAccessResult(
                            isAuthorized = true,
                            message = "Perangkat & Biometrik terverifikasi valid.",
                            session = verifiedSession
                        )

                        officerAuthManager.saveNipToSecureStorage(
                            nip = cred.nip,
                            fullName = cred.fullName,
                            role = cred.role,
                            shift = cred.shift
                        )
                        officerAuthManager.loginOfficerDirectly(
                            name = cred.fullName,
                            badgeId = cred.nip,
                            shift = cred.shift,
                            role = cred.role
                        )
                        savedNip = cred.nip
                        savedName = cred.fullName
                        isOfficerLoggedIn = true
                        officerName = cred.fullName
                        officerBadgeId = cred.nip
                        officerShift = cred.shift
                        officerRole = cred.role
                        showOfficerLoginDialog = false
                        onOfficerLoginDismissed?.invoke()
                        selectedTab = TAB_RUANG_KERJA // Masuk langsung ke Ruang Kerja Petugas

                        val targetId = pendingStatusReportId
                        val targetStatus = pendingStatusTarget
                        if (targetId != null && targetStatus != null) {
                            onUpdateReportStatus(targetId, targetStatus)
                            Toast.makeText(
                                context,
                                "Terverifikasi Biometrik sebagai ${cred.fullName}. Status diperbarui.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(
                                context,
                                "Selamat bertugas, ${cred.fullName}! (Biometrik Terverifikasi)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        pendingStatusReportId = null
                        pendingStatusTarget = null
                    } else {
                        triggerBiometricVibration(context, "ERROR")
                        isError = true
                        errorMessage = bioResult.exceptionOrNull()?.message
                            ?: "Verifikasi kredensial biometrik gagal."
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    triggerBiometricVibration(context, "ERROR")
                    isError = true
                    errorMessage = e.localizedMessage
                        ?: "Terjadi kendala saat autentikasi biometrik. Silakan coba lagi."
                } finally {
                    isSubmitting = false
                }
            }
        }

        val invokeNativeBiometricPrompt: (String, String) -> Unit = { resolvedNip, displaySubtitle ->
            pendingBiometricNip = resolvedNip
            pendingBiometricLabel = displaySubtitle
            isBiometricScanning = true
            triggerBiometricVibration(context, "SCAN_START")
            com.example.security.launchOfficerBiometricPrompt(
                context = context,
                title = "Login Biometrik Petugas Pusdalops",
                subtitle = displaySubtitle,
                negativeButtonText = "Gunakan PIN",
                onSuccess = {
                    handleBiometricAuthSuccess(resolvedNip)
                },
                onUsePinFallback = {
                    isBiometricScanning = false
                    isError = false
                    errorMessage = ""
                },
                onCancelled = {
                    isBiometricScanning = false
                },
                onError = { errMsg ->
                    isBiometricScanning = false
                    triggerBiometricVibration(context, "ERROR")
                    isError = true
                    errorMessage = "Autentikasi biometrik gagal: $errMsg"
                }
            )
        }

        val launchBiometricLogin: () -> Unit = triggerBio@{
            if (!isBiometricAvailable) {
                isError = true
                errorMessage = if (isBiometricNotEnrolled) {
                    "Sidik jari / pengenalan wajah belum didaftarkan di Pengaturan perangkat Anda."
                } else {
                    "Perangkat ini tidak mendukung autentikasi biometrik."
                }
                return@triggerBio
            }

            isError = false
            errorMessage = ""
            syncStatusMessage = ""

            if (hasSavedNip) {
                invokeNativeBiometricPrompt(
                    savedNip,
                    savedOfficerDisplay.ifBlank { savedNip }
                )
            } else {
                val typedIdentity = inputNipOrName.trim()
                if (typedIdentity.isBlank()) {
                    isError = true
                    errorMessage = "Masukkan Nama/NIP terlebih dahulu atau login dengan PIN sekali untuk mengaktifkan Login Biometrik."
                    return@triggerBio
                }
                coroutineScope.launch {
                    isSubmitting = true
                    try {
                        val resolvedNip = smartAuthRepo.resolveNipFromDirectoryOrInput(typedIdentity)
                        if (resolvedNip.isNullOrBlank()) {
                            isError = true
                            errorMessage = "NIP atau Nama '$typedIdentity' tidak dikenali. Periksa kembali Nama/NIP Anda."
                            return@launch
                        }
                        invokeNativeBiometricPrompt(resolvedNip, "$typedIdentity ($resolvedNip)")
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        isError = true
                        errorMessage = e.message ?: "Gagal memverifikasi identitas biometrik."
                        isBiometricScanning = false
                    } finally {
                        isSubmitting = false
                    }
                }
            }
        }

        val launchDemoSandboxLogin: () -> Unit = {
            officerAuthManager.loginDemoSandboxOfficer()
            securityAccessResult = SecurityAccessResult(
                isAuthorized = true,
                message = "Mode Demo BPBD (Sandbox Terisolasi) aktif."
            )
            isOfficerLoggedIn = true
            officerName = OfficerAuthManager.DEMO_OFFICER_NAME
            officerBadgeId = OfficerAuthManager.DEMO_OFFICER_NIP
            officerShift = OfficerAuthManager.DEMO_OFFICER_SHIFT
            officerRole = OfficerAuthManager.DEMO_OFFICER_ROLE
            showOfficerLoginDialog = false
            onOfficerLoginDismissed?.invoke()
            selectedTab = TAB_RUANG_KERJA
            pendingStatusReportId = null
            pendingStatusTarget = null
            Toast.makeText(
                context,
                "Masuk Mode Demo BPBD (Sandbox). Data simulasi lokal — server BPBD Mukomuko terlindungi.",
                Toast.LENGTH_LONG
            ).show()
        }

        val submitOfficerLogin: () -> Unit = submitLogin@{
            val trimmedPin = inputPin.trim()
            if (hasSavedNip) {
                // Skenario B: saved_nip ADA -> Hanya validasi PIN yang diketik + saved_nip dari Secure Storage
                if (trimmedPin.isEmpty()) {
                    isError = true
                    errorMessage = "Silakan masukkan PIN Anda"
                    return@submitLogin
                }
            } else {
                // Skenario A: saved_nip KOSONG -> Validasi Kolom 1 (NIP/Nama) & Kolom 2 (PIN)
                if (inputNipOrName.trim().isEmpty()) {
                    isError = true
                    errorMessage = "Silakan masukkan NIP atau Nama"
                    return@submitLogin
                }
                if (trimmedPin.isEmpty()) {
                    isError = true
                    errorMessage = "Silakan masukkan PIN Anda"
                    return@submitLogin
                }
                // Akses Akun Demo Bersama BPBD (Mode Sandbox Terisolasi, tanpa menyentuh server produksi)
                if (OfficerAuthManager.isDemoCredentials(inputNipOrName, trimmedPin)) {
                    isError = false
                    errorMessage = ""
                    syncStatusMessage = ""
                    launchDemoSandboxLogin()
                    return@submitLogin
                }
            }

            isError = false
            errorMessage = ""
            syncStatusMessage = ""

            coroutineScope.launch {
                isSubmitting = true
                try {
                    val authResult = kotlinx.coroutines.withTimeout(22_000L) {
                        if (hasSavedNip) {
                            // Skenario B: Ambil saved_nip dari Secure Storage, gabungkan dengan PIN, verifikasi ke API/Repo
                            smartAuthRepo.authenticateOfficer(
                                nip = savedNip,
                                inputPin = trimmedPin
                            )
                        } else {
                            // Skenario A: Verifikasi NIP atau Nama beserta PIN ke API/Repo
                            smartAuthRepo.authenticateByNipOrNameAndPin(
                                nipOrName = inputNipOrName.trim(),
                                inputPin = trimmedPin
                            )
                        }
                    }

                    if (authResult.isSuccess) {
                        val profile = authResult.getOrThrow()
                        val sessionRes = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                            securityManager.verifyDeviceAuthenticityDuringLogin(
                                officerNip = profile.nip,
                                officerName = profile.fullName,
                                officerRole = profile.role,
                                loginMethod = "PIN_CLOUD",
                                loginAction = "LOGIN_SUCCESSFUL_CLOUD_VERIFIED"
                            )
                        }
                        val verifiedSession = sessionRes?.getOrNull()
                        val isDeviceAuthorized = (sessionRes?.isSuccess == true && verifiedSession?.accessGranted == true) ||
                            securityManager.hasActiveVerifiedLocalSession(profile.nip)
                        if (!isDeviceAuthorized) {
                            val denyReason = sessionRes?.exceptionOrNull()?.message
                                ?: "Integritas perangkat tidak memenuhi syarat keamanan (${verifiedSession?.verdict ?: "UNVERIFIED"}) untuk mengakses Ruang Kerja."
                            securityAccessResult = SecurityAccessResult(
                                isAuthorized = false,
                                message = denyReason,
                                session = verifiedSession
                            )
                            officerAuthManager.logoutOfficer()
                            isOfficerLoggedIn = false
                            isError = true
                            errorMessage = denyReason
                            Toast.makeText(context, denyReason, Toast.LENGTH_LONG).show()
                            return@launch
                        }

                        SecurityManager.clearPinResetInProgress(profile.nip)
                        securityAccessResult = SecurityAccessResult(
                            isAuthorized = true,
                            message = "Perangkat terverifikasi valid.",
                            session = verifiedSession
                        )

                        // Simpan NIP & identitas petugas ke Secure Storage (AES-256-GCM)
                        officerAuthManager.saveNipToSecureStorage(
                            nip = profile.nip,
                            fullName = profile.fullName,
                            role = profile.role,
                            shift = profile.shift
                        )
                        officerAuthManager.loginOfficerDirectly(
                            name = profile.fullName,
                            badgeId = profile.nip,
                            shift = profile.shift,
                            role = profile.role
                        )
                        savedNip = profile.nip
                        savedName = profile.fullName
                        isOfficerLoggedIn = true
                        officerName = profile.fullName
                        officerBadgeId = profile.nip
                        officerShift = profile.shift
                        officerRole = profile.role
                        showOfficerLoginDialog = false
                        onOfficerLoginDismissed?.invoke()
                        selectedTab = TAB_RUANG_KERJA // Arahkan ke halaman utama Ruang Kerja Petugas

                        val targetId = pendingStatusReportId
                        val targetStatus = pendingStatusTarget
                        if (targetId != null && targetStatus != null) {
                            onUpdateReportStatus(targetId, targetStatus)
                            Toast.makeText(
                                context,
                                "Terverifikasi sebagai ${profile.fullName}. Status laporan diperbarui menjadi '$targetStatus'",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(
                                context,
                                "Selamat bertugas, ${profile.fullName}!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        pendingStatusReportId = null
                        pendingStatusTarget = null
                    } else {
                        isError = true
                        val errMsg = authResult.exceptionOrNull()?.message
                            ?: if (hasSavedNip) "PIN tidak sesuai." else "NIP/Nama atau PIN tidak sesuai."
                        errorMessage = errMsg
                    }
                } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                    isError = true
                    errorMessage = "Waktu verifikasi ke server Firebase habis. Periksa koneksi internet Anda lalu coba login kembali."
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    isError = true
                    errorMessage = e.localizedMessage
                        ?: "Terjadi kesalahan saat memproses login. Silakan coba lagi."
                } finally {
                    isSubmitting = false
                }
            }
        }

        BalancedModalDialog(
            onDismissRequest = {
                if (!isSubmitting && !isSyncingCloud) {
                    showOfficerLoginDialog = false
                    onOfficerLoginDismissed?.invoke()
                    onTteInboxRouteConsumed?.invoke()
                    pendingStatusReportId = null
                    pendingStatusTarget = null
                }
            },
            horizontalMargin = 18.dp,
            extraVerticalMargin = 14.dp
        ) {
            val loginKeyboardActions = rememberFormKeyboardActions(
                onDoneCallback = {
                    if (!isSubmitting) {
                        submitOfficerLogin()
                    }
                }
            )
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                        .testTag("officer_login_scroll_container"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 1. Logo
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFDCFCE7),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = "Logo Pusdalops",
                                tint = Color(0xFF15803D),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 2. Judul
                    Text(
                        text = "Login Kredensial Petugas Pusdalops",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF0F172A)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Skenario B: Tampilkan info "Masuk sebagai: [Nama Petugas/NIP]" di atas kolom PIN
                    AnimatedVisibility(visible = hasSavedNip) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF0FDF4),
                            border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = Color(0xFF15803D),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Masuk sebagai: $savedOfficerDisplay",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF166534),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Skenario A: Jika saved_nip KOSONG -> Tampilkan Kolom 1 (Masukkan NIP atau Nama)
                    AnimatedVisibility(visible = !hasSavedNip) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = inputNipOrName,
                                onValueChange = {
                                    inputNipOrName = it
                                    isError = false
                                    errorMessage = ""
                                },
                                placeholder = {
                                    Text(
                                        text = "Masukkan Nama, NIP, atau Nama/NIP",
                                        fontSize = 14.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                },
                                singleLine = true,
                                isError = isError && inputNipOrName.isBlank(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = loginKeyboardActions,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "NIP atau Nama",
                                        tint = Color(0xFF15803D)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFF0F172A),
                                    unfocusedTextColor = Color(0xFF0F172A),
                                    errorTextColor = Color(0xFF0F172A),
                                    cursorColor = Color(0xFF15803D),
                                    focusedBorderColor = Color(0xFF15803D),
                                    unfocusedBorderColor = Color(0xFFCBD5E1),
                                    focusedContainerColor = Color(0xFFF8FAFC),
                                    unfocusedContainerColor = Color(0xFFF8FAFC),
                                    errorContainerColor = Color(0xFFFEF2F2)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("officer_nip_input")
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }

                    // Kolom PIN (Selalu tampil di Skenario A sebagai Kolom 2, dan satu-satunya kolom di Skenario B)
                    OutlinedTextField(
                        value = inputPin,
                        onValueChange = {
                            if (it.length <= 20) {
                                inputPin = it
                                isError = false
                                errorMessage = ""
                            }
                        },
                        placeholder = {
                            Text(
                                text = "Masukkan PIN",
                                fontSize = 14.sp,
                                color = Color(0xFF94A3B8)
                            )
                        },
                        singleLine = true,
                        isError = isError,
                        visualTransformation = if (isPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = loginKeyboardActions,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Ikon PIN",
                                tint = Color(0xFF15803D)
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = { isPinVisible = !isPinVisible }) {
                                Icon(
                                    imageVector = if (isPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isPinVisible) "Sembunyikan PIN" else "Tampilkan PIN",
                                    tint = Color(0xFF64748B)
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF0F172A),
                            unfocusedTextColor = Color(0xFF0F172A),
                            errorTextColor = Color(0xFF0F172A),
                            cursorColor = Color(0xFF15803D),
                            focusedBorderColor = Color(0xFF15803D),
                            unfocusedBorderColor = Color(0xFFCBD5E1),
                            focusedContainerColor = Color(0xFFF8FAFC),
                            unfocusedContainerColor = Color(0xFFF8FAFC),
                            errorContainerColor = Color(0xFFFEF2F2)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .formScrollPadding()
                            .testTag("officer_pin_input")
                    )

                    if (isError && errorMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMessage,
                            color = Color(0xFFDC2626),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (syncStatusMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = syncStatusMessage,
                            color = Color(0xFF15803D),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Animated Biometric Scanner Banner saat sensor aktif memindai
                    AnimatedVisibility(
                        visible = isBiometricScanning,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            BiometricScanningVisualBanner(
                                officerName = pendingBiometricLabel.ifBlank {
                                    savedOfficerDisplay.ifBlank {
                                        inputNipOrName.trim().ifBlank { "Petugas Pusdalops" }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            )
                        }
                    }

                    // Tombol "MASUK" berwarna solid
                    Button(
                        onClick = { submitOfficerLogin() },
                        enabled = !isSubmitting && !isSyncingCloud && !isBiometricScanning,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF15803D),
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF15803D).copy(alpha = 0.72f),
                            disabledContentColor = Color.White.copy(alpha = 0.90f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("officer_login_submit_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "MEMVERIFIKASI...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        } else {
                            Text(
                                text = "MASUK",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }

                    // Fitur Login Biometrik (Sidik Jari / Pengenalan Wajah)
                    if (isBiometricAvailable) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { launchBiometricLogin() },
                            enabled = !isSubmitting && !isSyncingCloud && !isBiometricScanning,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF15803D)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color(0xFFF0FDF4),
                                contentColor = Color(0xFF15803D)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("officer_biometric_login_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "Login Biometrik",
                                tint = Color(0xFF15803D),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBiometricScanning) "MEMINDAI BIOMETRIK..." else "Masuk dengan Biometrik",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    } else if (isBiometricNotEnrolled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Daftarkan sidik jari/wajah di Pengaturan HP untuk Login Biometrik",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // 4. Opsi Ganti Akun (Penting): Muncul pada Skenario B untuk menghapus saved_nip dari Secure Storage
                    // dan kembali ke tampilan Dua Kolom Input (Skenario A) secara seamless tanpa restart aplikasi.
                    AnimatedVisibility(visible = hasSavedNip) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Bukan Anda? Ganti Akun",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFDC2626),
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .testTag("officer_switch_account_button")
                                    .clickable(enabled = !isSubmitting && !isSyncingCloud) {
                                        officerAuthManager.clearSavedNipFromSecureStorage()
                                        savedNip = ""
                                        savedName = ""
                                        inputNipOrName = ""
                                        inputPin = ""
                                        isError = false
                                        errorMessage = ""
                                        syncStatusMessage = ""
                                    }
                                    .padding(vertical = 6.dp, horizontal = 12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // ADDITIVE: Opsi Akun Demo Bersama BPBD (Mode Sandbox Terisolasi untuk Rekan BPBD Se-Indonesia)
                    OutlinedButton(
                        onClick = { launchDemoSandboxLogin() },
                        enabled = !isSubmitting && !isSyncingCloud && !isBiometricScanning,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, Color(0xFF0284C7)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFFF0F9FF),
                            contentColor = Color(0xFF0369A1)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("officer_demo_sandbox_login_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Masuk Akun Demo BPBD Sandbox",
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Masuk Akun Demo BPBD (Sandbox)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Kredensial Demo Bersama: ${OfficerAuthManager.DEMO_OFFICER_NIP} • PIN: ${OfficerAuthManager.DEMO_OFFICER_PIN} (Simulasi Lokal Aman)",
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Tautan teks kecil "Sinkronisasi Cloud" di paling bawah layar
                    Text(
                        text = if (isSyncingCloud) "Menyinkronkan Cloud..." else "Sinkronisasi Cloud",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF64748B),
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clickable(enabled = !isSyncingCloud && !isSubmitting) {
                                isError = false
                                errorMessage = ""
                                syncStatusMessage = ""
                                coroutineScope.launch {
                                    isSyncingCloud = true
                                    try {
                                        val syncedTotal = smartAuthRepo.harvestAndSyncAllOfficers()
                                        smartAuthRepo.pullCredentialsFromCloud { success, count ->
                                            isSyncingCloud = false
                                            val totalUpdated = maxOf(syncedTotal, count)
                                            syncStatusMessage = if (success || totalUpdated > 0) {
                                                "Sinkronisasi berhasil ($totalUpdated data petugas diperbarui)"
                                            } else {
                                                "Direktori & kredensial petugas sudah mutakhir"
                                            }
                                            Toast.makeText(
                                                context,
                                                syncStatusMessage,
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    } catch (e: Exception) {
                                        isSyncingCloud = false
                                        isError = true
                                        errorMessage = "Gagal sinkronisasi: ${e.message ?: "Periksa koneksi internet"}"
                                    }
                                }
                            }
                            .padding(vertical = 6.dp, horizontal = 12.dp)
                    )
                }
            }
        }
    }

    // Full-Screen Dialog Modul Pendataan & Koordinasi Relawan
    if (showVolunteerCoordinationDialog) {
        Dialog(
            onDismissRequest = { showVolunteerCoordinationDialog = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            VolunteerCoordinationScreen(
                isOfficerLoggedIn = isOfficerLoggedIn,
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                onClose = { showVolunteerCoordinationDialog = false },
                onRequestOfficerLogin = {
                    showVolunteerCoordinationDialog = false
                    selectedTab = TAB_RUANG_KERJA
                    showOfficerLoginDialog = true
                }
            )
        }
    }

    // Full-Screen Dialog Form Laporan Harian Pusdalops (Multi-Tab + Sumber Data Resmi + Mode Rilis & Laporan Pimpinan)
    if (isOfficerLoggedIn && showDailyReportFormDialog) {
        Dialog(
            onDismissRequest = {
                showDailyReportFormDialog = false
                activeDailyFormHotspotDraft = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            FormLaporanHarianScreen(
                database = database,
                onClose = {
                    showDailyReportFormDialog = false
                    activeDailyFormHotspotDraft = null
                },
                onSavedSuccess = {
                    showDailyReportFormDialog = false
                    activeDailyFormHotspotDraft = null
                },
                currentDistrict = currentDistrict,
                capSyncResult = capSyncResult,
                hydroAnomalySnapshot = hydroAnomalySnapshot,
                tmaObservations = tmaObservations,
                latestEarthquake = latestEarthquake,
                initialHotspotDraft = activeDailyFormHotspotDraft,
                onOpenEOfficeWorkspace = {
                    showDailyReportFormDialog = false
                    activeDailyFormHotspotDraft = null
                    selectedTab = TAB_RUANG_KERJA
                }
            )
        }
    }

    // Enlarged Fullscreen Photo Dialog (with interactive pinch-to-zoom & +/- zoom controls)
    if (previewPhotoUri != null && previewPhotoReport != null) {
        val activeRep = previewPhotoReport!!
        val isViewingTrcProofPhoto = !activeRep.proofPhotoUri.isNullOrBlank() &&
            previewPhotoUri == activeRep.proofPhotoUri &&
            previewPhotoUri != activeRep.photoUri
        val hasBothPhotos = !activeRep.photoUri.isNullOrBlank() && !activeRep.proofPhotoUri.isNullOrBlank()
        var zoomScale by remember(previewPhotoUri) { mutableStateOf(1f) }
        var panOffset by remember(previewPhotoUri) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        Dialog(
            onDismissRequest = {
                previewPhotoUri = null
                previewPhotoReport = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.let { win ->
                    WindowCompat.setDecorFitsSystemWindows(win, false)
                    win.setLayout(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        win.attributes = win.attributes.apply {
                            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                            } else {
                                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                            }
                        }
                    }
                    @Suppress("DEPRECATION")
                    run {
                        win.statusBarColor = android.graphics.Color.TRANSPARENT
                        win.navigationBarColor = android.graphics.Color.TRANSPARENT
                    }
                    win.setDimAmount(0f)
                }
            }

            com.example.util.ProvideStandardDisplayDensity {
                val photoAdaptiveInsets = rememberAdaptiveSystemBarInsets()
                val safeBottomPadding = maxOf(photoAdaptiveInsets.effectiveBottomInset, 40.dp) + 12.dp

                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("fullscreen_photo_dialog"),
                    color = Color.Black.copy(alpha = 0.96f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = photoAdaptiveInsets.topBarInset + 4.dp,
                                bottom = safeBottomPadding,
                                start = 12.dp + photoAdaptiveInsets.leftSafeInset,
                                end = 12.dp + photoAdaptiveInsets.rightSafeInset
                            )
                    ) {
                        // Top Bar with Zoom Controls & Close Button (48dp touch target)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (isViewingTrcProofPhoto) {
                                        "2. Foto Bukti Tindak Lanjut TRC (Work of Proof)"
                                    } else {
                                        "1. Foto Bukti Kejadian dari Warga (GPS)"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "ID: ${activeRep.id} • ${activeRep.village}, ${activeRep.district}",
                                    color = Color(0xFFD1D5DB),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        zoomScale = if (zoomScale > 1.05f) 1f else 2.2f
                                        panOffset = androidx.compose.ui.geometry.Offset.Zero
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("btn_fullscreen_toggle_zoom")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(Color.White.copy(alpha = 0.18f), CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ZoomIn,
                                            contentDescription = "Perbesar atau Reset Zoom",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        previewPhotoUri = null
                                        previewPhotoReport = null
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("btn_close_fullscreen_photo")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(Color.White.copy(alpha = 0.22f), CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Tutup Layar Penuh",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (hasBothPhotos) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (!isViewingTrcProofPhoto) Color(0xFF15803D) else Color(0xFF1E293B),
                                    border = BorderStroke(
                                        1.dp,
                                        if (!isViewingTrcProofPhoto) Color(0xFF4ADE80) else Color(0xFF475569)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { previewPhotoUri = activeRep.photoUri }
                                ) {
                                    Text(
                                        text = "1. Foto Laporan Warga",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isViewingTrcProofPhoto) Color(0xFF047857) else Color(0xFF1E293B),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isViewingTrcProofPhoto) Color(0xFF34D399) else Color(0xFF475569)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { previewPhotoUri = activeRep.proofPhotoUri }
                                ) {
                                    Text(
                                        text = "2. Foto Bukti TRC",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Full Photo Container — tampil utuh tanpa terhalang kotak kosong atas maupun overlay bawah
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clipToBounds()
                                .pointerInput(previewPhotoUri) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                                        zoomScale = newScale
                                        panOffset = if (newScale > 1f) {
                                            panOffset + pan
                                        } else {
                                            Offset.Zero
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val zoomContext = LocalContext.current
                            val fullPhotoModel = remember(previewPhotoUri) {
                                decodeCitizenPhotoModel(previewPhotoUri)
                            }
                            val cacheKeyForZoom = if (isViewingTrcProofPhoto) "${activeRep.id}_TRC_PROOF" else activeRep.id
                            val fallbackFullBitmap = rememberCitizenReportPhotoBitmap(previewPhotoUri, cacheKeyForZoom)
                            var isZoomPhotoError by remember(previewPhotoUri) {
                                mutableStateOf(fullPhotoModel == null && fallbackFullBitmap == null)
                            }
                            if (fallbackFullBitmap != null && isZoomPhotoError) {
                                isZoomPhotoError = false
                            }
                            val zoomModifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoomScale,
                                    scaleY = zoomScale,
                                    translationX = panOffset.x,
                                    translationY = panOffset.y
                                )

                            if (fallbackFullBitmap != null) {
                                Image(
                                    bitmap = fallbackFullBitmap.asImageBitmap(),
                                    contentDescription = "Foto Bencana Resolusi Penuh",
                                    contentScale = ContentScale.Fit,
                                    modifier = zoomModifier
                                )
                            } else if (isZoomPhotoError || fullPhotoModel == null) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFFE5E7EB))
                                        .testTag("fullscreen_photo_error_placeholder")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BrokenImage,
                                        contentDescription = "Foto tidak dapat dimuat",
                                        tint = Color(0xFF6B7280),
                                        modifier = Modifier.size(56.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Foto tidak dapat dimuat",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF374151)
                                    )
                                }
                            } else if (fullPhotoModel is Bitmap) {
                                Image(
                                    bitmap = fullPhotoModel.asImageBitmap(),
                                    contentDescription = "Foto Bencana Resolusi Penuh",
                                    contentScale = ContentScale.Fit,
                                    modifier = zoomModifier
                                )
                            } else {
                                AsyncImage(
                                    model = coil.request.ImageRequest.Builder(zoomContext)
                                        .data(fullPhotoModel)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Foto Bencana Resolusi Penuh",
                                    onSuccess = { isZoomPhotoError = false },
                                    onError = {
                                        if (fallbackFullBitmap == null) {
                                            isZoomPhotoError = true
                                        }
                                    },
                                    contentScale = ContentScale.Fit,
                                    modifier = zoomModifier
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // GPS Satellite Geotag Metadata Card (di bawah foto agar foto & watermark terlihat penuh)
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E293B)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = Color(0xFF22C55E),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isViewingTrcProofPhoto) {
                                            "FOTO 2 • BUKTI TINDAK LANJUT TRC BPBD MUKOMUKO (WORK OF PROOF)"
                                        } else {
                                            "FOTO 1 • BUKTI KEJADIAN WARGA (KAMERA SATELLITE GPS)"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF86EFAC)
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "📍 Koordinat: %.5f, %.5f (Akurasi: ${activeRep.gpsAccuracyMeters?.let { "%.1f m".format(it) } ?: "Terkunci Satelit"})".format(activeRep.latitude, activeRep.longitude),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFBBF24)
                                )
                                Text(
                                    text = if (isViewingTrcProofPhoto && activeRep.handledByOfficerName.isNotBlank()) {
                                        "🛡️ Petugas Penangan: ${activeRep.handledByOfficerName} • Pelapor: ${activeRep.reporterName}"
                                    } else {
                                        "🕒 Waktu Kejadian: ${activeRep.incidentTime} • Pelapor: ${activeRep.reporterName}"
                                    },
                                    fontSize = 11.sp,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Bottom Navigation Button: Open route in Google Maps (di atas bilah gestur & nav 3-tombol)
                        Button(
                            onClick = {
                                GoogleMapsHelper.openNavigationRoute(
                                    context = context,
                                    destLat = activeRep.latitude,
                                    destLon = activeRep.longitude,
                                    destName = "${activeRep.disasterType} - ${activeRep.village}"
                                )
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Navigation,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Buka Rute Evakuasi di Google Maps",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
}








