package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.example.ui.theme.geminiGradientBorder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Archive
import androidx.compose.ui.graphics.asImageBitmap
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OrangeOnPrimary
import com.example.ui.theme.OrangePrimary
import com.example.data.local.AppDatabase
import com.example.data.local.Personnel
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerCredentialEntity
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficerRoles
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.repository.PersonnelRepository
import com.example.data.repository.SmartOfficerAuthRepository
import com.example.model.CitizenDisasterReport
import com.example.model.District
import com.example.security.DeviceSecuritySession
import com.example.security.OfficerLoginActivity
import com.example.security.PlayIntegritySecurityManager
import com.example.security.SecurityManager
import com.example.security.UserRole
import androidx.compose.material.icons.filled.Settings
import com.example.util.GoogleMapsHelper
import com.example.util.ReportExporter
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Modul Petugas Dashboard Aman (Khusus Staf Pusdalops BPBD & Tim Reaksi Cepat TRC).
 * Fitur:
 * 1. Filter status, kecamatan, dan multi-kategori bencana (Banjir, Cuaca Ekstrem, Keamanan Pesisir, dll.)
 * 2. Auto-Pin lokasi tepat di peta mini interaktif saat meninjau laporan
 * 3. Grafik batang visualisasi statistik tren bulanan kategori bencana
 * 4. Ekspor dokumen resmi ke PDF (arsip digital) dan CSV (analisis Excel)
 * 5. Modul 'Arsip' untuk memisahkan laporan berstatus 'Selesai'
 * 6. Validasi status ('Diproses', 'Divalidasi', 'Selesai') dengan toast notifikasi
 */
@OptIn(ExperimentalLayoutApi::class, FlowPreview::class)
@Composable
fun OfficerDashboardConsoleView(
    reports: List<CitizenDisasterReport>,
    currentDistrict: District,
    isOfficerLoggedIn: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerShift: String,
    officerRole: String = OfficerRoles.PETUGAS_JAGA,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onUpdateReportStatus: (String, String) -> Unit,
    onUpdateReportStatusAndNotes: ((String, String, String) -> Unit)? = null,
    onDeleteReport: ((String) -> Unit)? = null,
    onViewPhoto: (String, CitizenDisasterReport) -> Unit,
    onSyncReports: (((Int) -> Unit) -> Unit)? = null,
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
    capSyncResult: com.example.data.api.BmkgNowcastingCapSyncResult? = null,
    hydroAnomalySnapshot: com.example.data.api.HydrometeorologyAnomalySnapshot? = null,
    tmaObservations: List<com.example.data.repository.TmaObservationRecord> = emptyList(),
    latestEarthquake: com.example.model.BmkgEarthquake? = null,
    onLoadMoreReports: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val officerAuthManager = remember { OfficerAuthManager(context) }
    val hasVerifiedOfficerSession = isOfficerLoggedIn && officerAuthManager.isOfficerLoggedIn()
    val isDemoSessionActive = hasVerifiedOfficerSession && officerAuthManager.isDemoSession()

    // Multi-Tier RBAC BPBD Kabupaten Mukomuko (Tier 1 Manajer, Tier 2 Pengawas/Koordinator, Tier 3 Operator/Lapangan)
    val currentUserRole = remember(officerRole) { UserRole.fromRoleString(officerRole) }
    val isManajerRole = UserRole.isManajer(officerRole)
    val canAccessSystemSettings = UserRole.canAccessSystemSettings(officerRole)
    val canValidateReports = UserRole.canValidateReports(officerRole)
    val canViewStatistics = UserRole.canViewStatistics(officerRole)
    val canDeleteReports = UserRole.canDeleteReports(officerRole)

    // View Mode: 0 = Laporan/Antrean Aktif, 1 = Modul Arsip (Selesai), 2 = Grafik Statistik, 3 = Pengaturan Sistem/Sync, 4 = Catatan
    var dashboardSubTab by remember { mutableStateOf(0) }
    var reportPendingDeletion by remember { mutableStateOf<CitizenDisasterReport?>(null) }
    var reportPendingHoax by remember { mutableStateOf<CitizenDisasterReport?>(null) }
    var isProcessingHoaxAction by remember { mutableStateOf(false) }

    LaunchedEffect(currentUserRole) {
        if (dashboardSubTab == 3 && !canAccessSystemSettings) {
            dashboardSubTab = 0
        } else if ((dashboardSubTab == 1 || dashboardSubTab == 2) && !canViewStatistics) {
            dashboardSubTab = 0
        }
    }

    // Filters State (Search bar input + Coroutine Flow debounce 500ms)
    var searchQuery by remember { mutableStateOf("") }
    var debouncedSearchQuery by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        snapshotFlow { searchQuery }
            .debounce(500L)
            .collectLatest { debouncedSearchQuery = it }
    }
    var selectedStatusFilter by remember { mutableStateOf("Semua") } // "Semua", "Diproses", "Divalidasi", "Selesai"
    var selectedCategoryFilter by remember { mutableStateOf("Semua Kategori") }
    var isCategoryDropdownExpanded by remember { mutableStateOf(false) }
    var selectedDistrictFilter by remember { mutableStateOf("Semua Kecamatan") }
    var isDistrictDropdownExpanded by remember { mutableStateOf(false) }
    var onlyWithCasualties by remember { mutableStateOf(false) }

    // Real-Time Alert (Notifikasi Tanpa Henti) State & Detector untuk Laporan Warga Baru (Pending)
    val realtimeNewReportDetector = remember { OfficerRealtimeNewReportDetector.sharedSessionDetector }
    var unacknowledgedAlertQueue by remember {
        mutableStateOf(realtimeNewReportDetector.getUnacknowledgedAlerts())
    }
    var activeRealtimeAlertReport by remember {
        mutableStateOf(unacknowledgedAlertQueue.firstOrNull())
    }
    var realtimeCloudReports by remember {
        mutableStateOf<List<CitizenDisasterReport>>(emptyList())
    }
    val isSandboxModeActive by com.example.training.SandboxTrainingManager.isSandboxEnabled.collectAsStateWithLifecycle()
    val sandboxReportsList by com.example.training.SandboxTrainingManager.sandboxReports.collectAsStateWithLifecycle()

    val allowedSlaRoles = remember { setOf("kalaksa", "manajer", "manajer pusdalops", "kepala pelaksana", "pengawas bpbd") }
    val isKalaksaOrManajer = remember(hasVerifiedOfficerSession, officerRole) {
        hasVerifiedOfficerSession && officerRole.trim().lowercase() in allowedSlaRoles
    }
    val isStrictKalaksa = remember(hasVerifiedOfficerSession, officerRole) {
        hasVerifiedOfficerSession && com.example.data.repository.SlaDelegationManager.isKalaksaRole(officerRole)
    }
    val slaDelegationDao = remember(context) {
        com.example.data.local.AppDatabase.getInstance(context).slaDelegationDao()
    }
    var slaNowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            slaNowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(30_000L)
        }
    }
    val activeSlaMandate by slaDelegationDao.observeActiveMandate(slaNowMs)
        .collectAsStateWithLifecycle(initialValue = null)
    val isActiveSlaDelegate = remember(hasVerifiedOfficerSession, officerBadgeId, activeSlaMandate) {
        val m = activeSlaMandate ?: return@remember false
        hasVerifiedOfficerSession &&
            officerBadgeId.trim().isNotBlank() &&
            officerBadgeId.trim().equals(m.delegateNip.trim(), ignoreCase = true) &&
            m.scope.contains("SLA_REASON", ignoreCase = true)
    }
    val slaDialogMode = remember(isKalaksaOrManajer, isActiveSlaDelegate) {
        when {
            isKalaksaOrManajer -> "DIRECT"
            isActiveSlaDelegate -> "DELEGATED"
            else -> "NONE"
        }
    }
    val slaDao = remember(context) {
        com.example.data.local.AppDatabase.getInstance(context).weatherDao()
    }
    val overdueSlaEntities by slaDao.observeOverdueSlaReports()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val overdueSlaReports = remember(isSandboxModeActive, sandboxReportsList, overdueSlaEntities) {
        if (isSandboxModeActive) {
            sandboxReportsList.filter {
                it.slaExceededAt != null &&
                    it.kalaksaReason.isNullOrBlank() &&
                    !com.example.model.CitizenReporterTypes.isSlaExempt(it.jenisPelapor)
            }
        } else {
            overdueSlaEntities
                .filterNot { com.example.model.CitizenReporterTypes.isSlaExempt(it.jenisPelapor) }
                .map { e ->
                    CitizenDisasterReport(
                        id = e.id,
                        disasterType = e.disasterType,
                        incidentTime = e.incidentTime,
                        incidentLocation = e.incidentLocation,
                        district = e.district,
                        village = e.village,
                        latitude = e.latitude,
                        longitude = e.longitude,
                        status = e.status,
                        slaExceededAt = e.slaExceededAt,
                        kalaksaReason = e.kalaksaReason,
                        jenisPelapor = e.jenisPelapor
                    )
                }
        }
    }
    var selectedSlaReportId by remember { mutableStateOf<String?>(null) }
    var kalaksaReasonInput by remember { mutableStateOf("") }
    var isSavingKalaksaReason by remember { mutableStateOf(false) }
    val activeSlaReport = remember(overdueSlaReports, selectedSlaReportId) {
        overdueSlaReports.firstOrNull { it.id == selectedSlaReportId } ?: overdueSlaReports.firstOrNull()
    }

    val liveReports = remember(reports, realtimeCloudReports, isSandboxModeActive, sandboxReportsList) {
        if (isSandboxModeActive) {
            sandboxReportsList.sortedByDescending { it.timestamp }
        } else if (realtimeCloudReports.isEmpty()) {
            reports.sortedByDescending { it.timestamp }
        } else {
            val combinedMap = LinkedHashMap<String, CitizenDisasterReport>()
            for (local in reports) {
                combinedMap[local.id] = local
            }
            for (remote in realtimeCloudReports) {
                val existing = combinedMap[remote.id]
                if (existing == null) {
                    combinedMap[remote.id] = remote
                } else {
                    val bestPhoto = com.example.util.ImageUtils.selectBestPhotoUri(remote.photoUri, existing.photoUri)
                    val remoteRank = com.example.model.CitizenReportStatusHelper.statusRank(remote.status)
                    val localRank = com.example.model.CitizenReportStatusHelper.statusRank(existing.status)
                    val winner = if (remote.effectiveUpdatedAt() >= existing.effectiveUpdatedAt() || remoteRank > localRank) {
                        remote
                    } else {
                        existing
                    }
                    combinedMap[remote.id] = winner.copy(
                        photoUri = bestPhoto,
                        isSyncedToCloud = true
                    )
                }
            }
            combinedMap.values.sortedByDescending { it.timestamp }
        }
    }

    val handleIncomingPendingReportsStream: (List<CitizenDisasterReport>) -> Unit = { incomingList ->
        val newlyDetected = realtimeNewReportDetector.onIncomingPendingReports(incomingList)
        val currentQueue = realtimeNewReportDetector.getUnacknowledgedAlerts()
        if (currentQueue.isNotEmpty()) {
            unacknowledgedAlertQueue = currentQueue
            if (activeRealtimeAlertReport == null) {
                activeRealtimeAlertReport = currentQueue.firstOrNull()
            }
        }
        if (newlyDetected != null) {
            activeRealtimeAlertReport = newlyDetected
            if (unacknowledgedAlertQueue.none { it.id == newlyDetected.id }) {
                unacknowledgedAlertQueue = listOf(newlyDetected) + unacknowledgedAlertQueue
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()

    // StreamBuilder equivalent: Real-Time Firestore SnapshotListener on citizen_disaster_reports
    // filtered by status Pending and ordered by timestamp descending, plus full collection stream
    DisposableEffect(hasVerifiedOfficerSession, isDemoSessionActive) {
        if (!hasVerifiedOfficerSession || isDemoSessionActive) {
            realtimeCloudReports = emptyList()
            onDispose {
                OfficerAlarmPlayer.stopActiveRingtone()
            }
        } else {
            val pendingReportsListener = com.example.data.local.FirestoreHelper.listenPendingCitizenReportsRealtime(
                onUpdate = { pendingReports ->
                    if (pendingReports.isNotEmpty()) {
                        val existingById = realtimeCloudReports.associateBy { it.id }.toMutableMap()
                        pendingReports.forEach { r -> existingById[r.id] = r }
                        realtimeCloudReports = existingById.values.sortedByDescending { it.timestamp }
                    }
                    handleIncomingPendingReportsStream(pendingReports)
                }
            )
            onDispose {
                pendingReportsListener?.remove()
                OfficerAlarmPlayer.stopActiveRingtone()
            }
        }
    }

    // Gentle fallback sync (every 180 seconds; real-time Firestore listener already pushes updates instantly)
    LaunchedEffect(isOfficerLoggedIn, isDemoSessionActive) {
        if (isOfficerLoggedIn && !isDemoSessionActive) {
            while (isActive) {
                delay(180_000L)
                onSyncReports?.invoke { _ -> }
            }
        }
    }

    // Auto-Pin Location on Mini Map State & Sinkronisasi Detektor Laporan Baru dari Flow Repository
    var pinnedReportForMap by remember {
        mutableStateOf<CitizenDisasterReport?>(
            liveReports.firstOrNull { !com.example.model.CitizenReportStatusHelper.isResolved(it.status) }
                ?: liveReports.firstOrNull()
        )
    }
    LaunchedEffect(liveReports) {
        handleIncomingPendingReportsStream(liveReports)
        val currentPinnedId = pinnedReportForMap?.id
        pinnedReportForMap = if (currentPinnedId != null) {
            liveReports.find { it.id == currentPinnedId }
                ?: liveReports.firstOrNull { !com.example.model.CitizenReportStatusHelper.isResolved(it.status) }
                ?: liveReports.firstOrNull()
        } else {
            liveReports.firstOrNull { !com.example.model.CitizenReportStatusHelper.isResolved(it.status) }
                ?: liveReports.firstOrNull()
        }
    }

    // Sync State
    var isSyncing by remember { mutableStateOf(false) }

    // Officer Notes Dialog State
    var noteEditingReport by remember { mutableStateOf<CitizenDisasterReport?>(null) }
    var followUpNoteText by remember { mutableStateOf("") }
    var followUpStatusTarget by remember { mutableStateOf("") }

    // Change Officer PIN State (Security Guard against unauthorized ID/NIP usage)
    var showChangePinDialog by remember { mutableStateOf(false) }
    var hasCustomPin by remember { mutableStateOf(officerAuthManager.hasCustomPin()) }

    // Server-Side Admin Auth Dialog & Temporary Access Token State (protects Kelola Personil, Database Explorer, Cabut Akses, & Sync)
    var isAdminAuthDialogVisible by remember { mutableStateOf(false) }
    var adminAuthActionTitle by remember { mutableStateOf("") }
    var pendingAdminAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var activeAdminToken by remember {
        mutableStateOf(com.example.security.AdminAccessSecurityManager.getActiveTokenForOfficer(officerBadgeId))
    }

    // Room Database & Personnel Repository

    val requestAdminProtectedAction: (String, () -> Unit) -> Unit = { title, action ->
        if (!hasVerifiedOfficerSession || !officerAuthManager.isOfficerLoggedIn()) {
            com.example.security.AdminAccessSecurityManager.revokeToken()
            activeAdminToken = null
            Toast.makeText(
                context,
                "Akses ditolak: Sesi login Petugas aktif diperlukan.",
                Toast.LENGTH_SHORT
            ).show()
            onLogoutClick()
        } else {
            val validToken = com.example.security.AdminAccessSecurityManager.getActiveTokenForOfficer(officerBadgeId)
            activeAdminToken = validToken
            if (validToken != null) {
                // Token Akses Sementara (5–15 menit) masih aktif: catat Audit Log pemakaian ulang & langsung buka
                coroutineScope.launch {
                    com.example.security.AdminAccessSecurityManager.recordTokenReuseAttempt(
                        context = context,
                        officerNip = officerBadgeId,
                        officerName = officerName,
                        officerRole = officerRole,
                        actionTitle = title,
                        token = validToken
                    )
                }
                action()
            } else {
                adminAuthActionTitle = title
                pendingAdminAction = action
                isAdminAuthDialogVisible = true
            }
        }
    }
    val database = remember { AppDatabase.getInstance(context) }
    val personnelRepository = remember { PersonnelRepository(database.personnelDao()) }
    val smartOfficerAuthRepo = remember(context) { com.example.data.repository.SmartOfficerAuthRepository(context) }
    val dbPersonnelList by personnelRepository.allPersonnel.collectAsStateWithLifecycle(initialValue = emptyList())

    // Central SyncController across 5 devices
    val syncController = remember { com.example.data.sync.SyncController.getInstance(context, database) }
    val latencyMs by syncController.latencyMs.collectAsStateWithLifecycle()
    val isSlowNetwork by syncController.isSlowNetwork.collectAsStateWithLifecycle()
    val activeDevices by syncController.activeDevices.collectAsStateWithLifecycle()
    val syncState by syncController.syncState.collectAsStateWithLifecycle()
    val conflictLogs by database.syncConflictLogDao().getAllConflictLogs().collectAsStateWithLifecycle(initialValue = emptyList())

    var showDatabaseExplorer by remember { mutableStateOf(false) }
    var showFormLaporanHarian by remember { mutableStateOf(false) }
    var showDalaModule by remember { mutableStateOf(false) }
    var showFieldDocModule by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showShiftModule by remember { mutableStateOf(false) }
    var showVolunteerModule by remember { mutableStateOf(false) }
    var showTrcCommandModule by remember { mutableStateOf(false) }
    var pendingTrcSubTab by remember { mutableStateOf(0) }
    var pendingIcInstructionId by remember { mutableStateOf<String?>(null) }
    var showPoskoLogisticsModule by remember { mutableStateOf(false) }
    var showFourEyesSirenModule by remember { mutableStateOf(false) }
    var showEOfficeModule by remember { mutableStateOf(false) }
    var showTteInboxModule by remember { mutableStateOf(false) }
    var showMonthlyDailyArchiveDialog by remember { mutableStateOf(false) }
    var showShareJpgDialog by remember { mutableStateOf(false) }
    var monthlyArchiveSnapshot by remember {
        mutableStateOf<com.example.util.MonthlyDailyReportArchiveManager.MonthlyArchiveSnapshot?>(null)
    }
    var pendingAutoOpenTteRequestId by remember { mutableStateOf<String?>(null) }
    var dismissedTtePopupSession by remember { mutableStateOf(false) }
    var showDownloadVolunteerArchiveDialog by remember { mutableStateOf(false) }

    val tteApprovalRepo = remember(context) { com.example.data.repository.TteApprovalRepository.getInstance(context) }
    val pendingTteRequests by tteApprovalRepo.pendingForCurrentSignatory.collectAsStateWithLifecycle()
    val isAdminSessionForTteNotification = hasVerifiedOfficerSession &&
        officerAuthManager.isAdminTteNotificationExcludedSession()
    val hostDashboardActivity = remember(context) { com.example.util.DisplayScaleLockHelper.findActivity(context) }
    LaunchedEffect(
        hasVerifiedOfficerSession,
        officerBadgeId,
        openTteInboxRequestId,
        initialTteRequestId,
        openTrcCommandRequestId,
        initialTrcSubTab,
        initialIcInstructionId,
        openPoskoLogisticsRequestId
    ) {
        if (hasVerifiedOfficerSession) {
            com.example.data.repository.EOfficeRepository.getInstance(context).startRealtimeListeners()
            tteApprovalRepo.startRealtimeListener()
            tteApprovalRepo.refreshForActiveOfficer()
            monthlyArchiveSnapshot = runCatching {
                com.example.util.MonthlyDailyReportArchiveManager.runAutoRolloverIfNeeded(context)
            }.getOrNull()
            val hasHostTteExtra = hostDashboardActivity?.intent?.getBooleanExtra("EXTRA_OPEN_TTE_INBOX", false) == true
            val hostTteRequestId = hostDashboardActivity?.intent?.getStringExtra("EXTRA_OPEN_TTE_REQUEST_ID")
                ?.takeIf { it.isNotBlank() }
            if (openTteInboxRequestId > 0 || hasHostTteExtra || !initialTteRequestId.isNullOrBlank()) {
                hostDashboardActivity?.intent?.removeExtra("EXTRA_OPEN_TTE_INBOX")
                hostDashboardActivity?.intent?.removeExtra("EXTRA_OPEN_TTE_REQUEST_ID")
                pendingAutoOpenTteRequestId = initialTteRequestId ?: hostTteRequestId
                dismissedTtePopupSession = true
                showTteInboxModule = true
                onTteInboxRouteConsumed?.invoke()
            }

            val hasHostTrcExtra = hostDashboardActivity?.intent?.getBooleanExtra(
                com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_TRC_COMMAND,
                false
            ) == true
            val hostIcInstructionId = hostDashboardActivity?.intent?.getStringExtra(
                com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_IC_INSTRUCTION_ID
            )?.takeIf { it.isNotBlank() }
            val hostTrcSubTab = hostDashboardActivity?.intent?.getIntExtra(
                com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_TRC_SUB_TAB,
                0
            ) ?: 0
            if (openTrcCommandRequestId > 0 || hasHostTrcExtra || !initialIcInstructionId.isNullOrBlank() || hostIcInstructionId != null) {
                hostDashboardActivity?.intent?.removeExtra(com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_TRC_COMMAND)
                hostDashboardActivity?.intent?.removeExtra(com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_TRC_SUB_TAB)
                hostDashboardActivity?.intent?.removeExtra(com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_IC_INSTRUCTION_ID)
                pendingTrcSubTab = if (openTrcCommandRequestId > 0) initialTrcSubTab else hostTrcSubTab
                pendingIcInstructionId = initialIcInstructionId ?: hostIcInstructionId
                showTrcCommandModule = true
                onTrcCommandRouteConsumed?.invoke()
            }

            val hasHostPoskoExtra = hostDashboardActivity?.intent?.getBooleanExtra(
                com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_POSKO_LOGISTICS,
                false
            ) == true
            if (openPoskoLogisticsRequestId > 0 || hasHostPoskoExtra) {
                hostDashboardActivity?.intent?.removeExtra(com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_POSKO_LOGISTICS)
                showPoskoLogisticsModule = true
                onPoskoLogisticsRouteConsumed?.invoke()
            }
        }
    }
    var showSandboxPanel by remember { mutableStateOf(false) }
    var integrityCheckResult by remember { mutableStateOf<com.example.data.sync.IntegrityCheckResult?>(null) }
    var isCheckingIntegrity by remember { mutableStateOf(false) }
    // State untuk manajemen penghapusan dan edit personil di kelola direktori
    var officerPendingDeletion by remember { mutableStateOf<OfficerProfile?>(null) }
    var showResetRosterConfirm by remember { mutableStateOf(false) }
    var restoringPersonnel by remember { mutableStateOf<com.example.data.local.OfficerProfile?>(null) }

    // Enterprise Play Integrity SecurityManager & Backend Firestore Sessions + Login Activities
    val securityManager = remember { SecurityManager.getInstance(context) }
    var securitySessionsList by remember { mutableStateOf<List<DeviceSecuritySession>>(emptyList()) }
    var loginActivitiesList by remember { mutableStateOf<List<OfficerLoginActivity>>(emptyList()) }
    var isSyncingSecurityActivities by remember { mutableStateOf(false) }
    var showSecuritySessionsDialog by remember { mutableStateOf(false) }
    var revokedNipsInSession by remember { mutableStateOf<Set<String>>(emptySet()) }
    val lastSecuritySyncMs = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    var currentFirebaseUid by remember {
        mutableStateOf(
            try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid } catch (_: Exception) { null }
        )
    }

    val knownOfficialNips = remember {
        OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.map { it.nip.trim() }.filter { it.isNotBlank() }
    }

    suspend fun runFullSecurityActivitySync() {
        if (!hasVerifiedOfficerSession || !officerAuthManager.isOfficerLoggedIn() || isDemoSessionActive) {
            securitySessionsList = emptyList()
            loginActivitiesList = emptyList()
            return
        }
        isSyncingSecurityActivities = true
        try {
            if (isOfficerLoggedIn && officerBadgeId.isNotBlank()) {
                val normalizedNip = officerBadgeId.trim().lowercase()
                if (!revokedNipsInSession.contains(normalizedNip)) {
                    securityManager.syncPendingSessionToFirestore(
                        officerNip = officerBadgeId,
                        officerName = officerName,
                        officerRole = officerRole
                    )
                }
            }
            val auditLogs = try {
                database.auditLogDao().getAllAuditLogsList()
            } catch (_: Exception) {
                emptyList()
            }
            val (sessions, activities) = securityManager.syncAllOfficerLoginActivities(
                auditLogs = auditLogs,
                knownOfficialNips = knownOfficialNips,
                officerNipFilter = "",
                activeDeviceHeartbeats = activeDevices
            )
            securitySessionsList = sessions.filterNot {
                revokedNipsInSession.contains(it.officerNip.trim().lowercase())
            }
            loginActivitiesList = activities
        } finally {
            isSyncingSecurityActivities = false
        }
    }

    DisposableEffect(Unit) {
        val auth = try { com.google.firebase.auth.FirebaseAuth.getInstance() } catch (_: Exception) { null }
        val authListener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentFirebaseUid = firebaseAuth.currentUser?.uid
        }
        auth?.addAuthStateListener(authListener)
        onDispose {
            auth?.removeAuthStateListener(authListener)
        }
    }

    DisposableEffect(currentFirebaseUid, hasVerifiedOfficerSession, officerBadgeId, isDemoSessionActive) {
        if (!hasVerifiedOfficerSession || isDemoSessionActive) {
            securitySessionsList = emptyList()
            loginActivitiesList = emptyList()
            onDispose { }
        } else {
            val sessionListener = securityManager.listenSecuritySessionsRealtime(
                officerNipFilter = "",
                activeOfficerNipForRevocation = officerBadgeId,
                onActiveSessionRevoked = {
                    if (hasVerifiedOfficerSession && !SecurityManager.isPinResetSuppressed(officerBadgeId)) {
                        Toast.makeText(
                            context,
                            "Akses sesi perangkat Anda telah dicabut dari server. Logout paksa dijalankan.",
                            Toast.LENGTH_LONG
                        ).show()
                        securityManager.clearLocalSession()
                        com.example.data.auth.AuthManager.getInstance(context).signOut()
                        officerAuthManager.logoutOfficer()
                        onLogoutClick()
                    }
                }
            ) { list ->
                val currentHeartbeats = activeDevices
                val currentRevoked = revokedNipsInSession
                coroutineScope.launch(kotlinx.coroutines.Dispatchers.Default) {
                    val reconciled = securityManager.reconcileWithActiveHeartbeats(
                        sessions = list,
                        heartbeats = currentHeartbeats,
                        persistToCache = false
                    ).filterNot {
                        currentRevoked.contains(it.officerNip.trim().lowercase())
                    }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        securitySessionsList = reconciled
                    }
                }
            }
            val activityListener = securityManager.listenLoginActivitiesRealtime { activities ->
                loginActivitiesList = activities
            }
            onDispose {
                sessionListener?.remove()
                activityListener?.remove()
            }
        }
    }

    LaunchedEffect(activeDevices, hasVerifiedOfficerSession) {
        if (hasVerifiedOfficerSession && activeDevices.isNotEmpty()) {
            val currentSessions = securitySessionsList
            val currentRevoked = revokedNipsInSession
            val reconciled = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                securityManager.reconcileWithActiveHeartbeats(
                    sessions = currentSessions,
                    heartbeats = activeDevices,
                    persistToCache = false
                ).filterNot {
                    currentRevoked.contains(it.officerNip.trim().lowercase())
                }
            }
            securitySessionsList = reconciled
        }
    }

    // Initial sync on Ruang Kerja entry (does NOT re-run heavy Firestore queries on every sub-tab tap)
    LaunchedEffect(currentFirebaseUid, hasVerifiedOfficerSession, officerBadgeId) {
        if (hasVerifiedOfficerSession && officerBadgeId.isNotBlank()) {
            onSyncReports?.invoke { _ -> }
            syncController.sendHeartbeatNow()
        }
    }

    // Only run full security activity sync when Admin explicitly opens Pengaturan Sistem tab (with 30s cooldown)
    LaunchedEffect(dashboardSubTab, currentFirebaseUid, hasVerifiedOfficerSession) {
        if (dashboardSubTab == 3 && hasVerifiedOfficerSession && canAccessSystemSettings) {
            val now = System.currentTimeMillis()
            if (now - lastSecuritySyncMs.get() >= 30_000L) {
                lastSecuritySyncMs.set(now)
                runFullSecurityActivitySync()
            }
        }
    }

    DisposableEffect(hasVerifiedOfficerSession) {
        val officersReg = if (hasVerifiedOfficerSession) {
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                personnelRepository.seedDefaultAsnPersonnelIfNeeded(context)
            }
            personnelRepository.startAutoSyncFromCloud(coroutineScope, context)
        } else {
            null
        }
        onDispose {
            officersReg?.remove()
        }
    }

    // Pusdalops Officer Roster Management State backed directly by Room Database & Session Manager
    var showRosterDialog by remember { mutableStateOf(false) }
    var rosterList by remember { mutableStateOf<List<OfficerProfile>>(emptyList()) }
    val activeRosterList = remember(dbPersonnelList) {
        dbPersonnelList.map { p ->
            val cleanNip = p.nip.trim().replace(Regex("[\\s\\-]+"), "")
            OfficerProfile(
                id = "officer_$cleanNip",
                fullName = p.name,
                nip = cleanNip.ifBlank { p.nip.trim() },
                role = p.role,
                unit = p.unit,
                shift = p.shift,
                phone = p.phone
            )
        }
    }

    // Sync Room personnel into local cache on Dispatchers.IO WITHOUT writing back to Firestore or resurrecting deleted NIPs
    LaunchedEffect(activeRosterList) {
        val synced = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (activeRosterList.isNotEmpty()) {
                val filteredActive = activeRosterList.filterNot { officerAuthManager.isNipDeleted(it.nip) }
                if (filteredActive.isNotEmpty()) {
                    officerAuthManager.syncRosterLocallyWithoutCloudWrite(filteredActive)
                }
            }
            officerAuthManager.getOfficerRoster()
        }
        rosterList = synced
    }

    // Quick Stats Calculation (Canonical Normalized Status) — memoized to avoid recomputing on every recomposition
    val totalCount = liveReports.size
    val pendingCount = remember(liveReports) {
        liveReports.count { com.example.model.CitizenReportStatusHelper.isPending(it.status) }
    }
    val validatedCount = remember(liveReports) {
        liveReports.count { com.example.model.CitizenReportStatusHelper.isValidated(it.status) }
    }
    val resolvedCount = remember(liveReports) {
        liveReports.count { com.example.model.CitizenReportStatusHelper.isResolved(it.status) }
    }
    val totalDead = remember(liveReports) { liveReports.sumOf { it.casualtiesDead } }
    val totalInjured = remember(liveReports) { liveReports.sumOf { it.casualtiesInjured } }
    val totalMissing = remember(liveReports) { liveReports.sumOf { it.casualtiesMissing } }

    val categoryOptions = remember {
        listOf(
            "Semua Kategori",
            "Banjir",
            "Cuaca Ekstrem",
            "Keamanan Pesisir",
            "Gempa Bumi",
            "Tanah Longsor",
            "Pohon Tumbang",
            "Kebakaran Hutan/Lahan",
            "Lainnya"
        )
    }

    val districtOptions = remember {
        listOf("Semua Kecamatan") + listOf(
            "Kota Mukomuko", "Ipuh", "Teramang Jaya", "Penarik", "Lubuk Pinang",
            "Pondok Suguh", "Air Dikit", "Selagan Raya", "XIV Koto", "Malin Deman",
            "V Koto", "Teras Terunjam", "Sungai Rumbai", "Air Rami", "Air Manjunto"
        )
    }

    // Filtered Reports — memoized by actual filter keys
    val baseReports = remember(liveReports, dashboardSubTab) {
        when (dashboardSubTab) {
            1 -> liveReports.filter {
                com.example.model.CitizenReportStatusHelper.isResolved(it.status) ||
                    com.example.model.CitizenReportStatusHelper.isHoax(it.status)
            } // Modul Arsip (Selesai & HOAX)
            else -> liveReports.filter {
                !com.example.model.CitizenReportStatusHelper.isResolved(it.status) &&
                    !com.example.model.CitizenReportStatusHelper.isHoax(it.status)
            } // Antrean Aktif
        }
    }

    val filteredReports = remember(
        baseReports,
        selectedStatusFilter,
        selectedCategoryFilter,
        selectedDistrictFilter,
        onlyWithCasualties,
        debouncedSearchQuery
    ) {
        baseReports.filter { rep ->
            val matchesStatus = com.example.model.CitizenReportStatusHelper.matchesFilter(rep.status, selectedStatusFilter)

            val matchesCategory = if (selectedCategoryFilter == "Semua Kategori") true else {
                rep.disasterType.contains(selectedCategoryFilter, ignoreCase = true) ||
                (selectedCategoryFilter == "Keamanan Pesisir" && (rep.disasterType.contains("Abrasi", ignoreCase = true) || rep.disasterType.contains("Gelombang", ignoreCase = true))) ||
                (selectedCategoryFilter == "Cuaca Ekstrem" && (rep.disasterType.contains("Angin", ignoreCase = true) || rep.disasterType.contains("Badai", ignoreCase = true)))
            }

            val matchesDistrict = if (selectedDistrictFilter == "Semua Kecamatan") true else rep.district.equals(selectedDistrictFilter, ignoreCase = true)

            val matchesCasualties = if (onlyWithCasualties) {
                (rep.casualtiesDead > 0 || rep.casualtiesInjured > 0 || rep.casualtiesMissing > 0)
            } else true

            val matchesSearch = if (debouncedSearchQuery.isBlank()) true else {
                val q = debouncedSearchQuery.trim().lowercase()
                rep.id.lowercase().contains(q) ||
                rep.disasterType.lowercase().contains(q) ||
                rep.district.lowercase().contains(q) ||
                rep.village.lowercase().contains(q) ||
                rep.incidentLocation.lowercase().contains(q) ||
                rep.reporterName.lowercase().contains(q) ||
                rep.additionalNotes.lowercase().contains(q)
            }

            matchesStatus && matchesCategory && matchesDistrict && matchesCasualties && matchesSearch
        }
    }

    if (!hasVerifiedOfficerSession) {
        InternalModuleLockedScreen(
            moduleTitle = "Ruang Kerja Konsol Pusdalops",
            testTag = "officer_dashboard_locked",
            onClose = onLoginClick,
            modifier = modifier
        )
        return
    }

    val officerListState = rememberLazyListState()
    LaunchedEffect(officerListState, filteredReports.size, onLoadMoreReports) {
        if (onLoadMoreReports == null || filteredReports.size < 18) return@LaunchedEffect
        snapshotFlow {
            officerListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        }.collect { lastVisible ->
            val totalCount = officerListState.layoutInfo.totalItemsCount
            if (totalCount > 0 && lastVisible >= (totalCount - 3).coerceAtLeast(17)) {
                onLoadMoreReports.invoke()
            }
        }
    }

    LazyColumn(
        state = officerListState,
        modifier = modifier
            .fillMaxSize()
            .testTag("officer_dashboard_console_view"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 0-DEMO. BANNER MODE DEMO BPBD (SANDBOX TERISOLASI — ADDITIVE ONLY, HANYA TAMPIL SAAT SESI DEMO AKTIF)
        if (isDemoSessionActive) {
            item(key = "demo_sandbox_mode_banner") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0C4A6E),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF38BDF8)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("banner_demo_sandbox_mode")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF38BDF8).copy(alpha = 0.22f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = "Mode Demo BPBD Sandbox",
                                    tint = Color(0xFF7DD3FC),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MODE DEMO BPBD • SANDBOX TERISOLASI",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFBAE6FD),
                                letterSpacing = 0.3.sp
                            )
                            Text(
                                text = "Data simulasi lokal aman. Database & arsip BPBD Mukomuko 100% terlindungi (tanpa kirim ke server).",
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                        OutlinedButton(
                            onClick = onLogoutClick,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCA5A5)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .testTag("btn_exit_demo_banner")
                        ) {
                            Text(
                                text = "Keluar",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFCA5A5),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 0. REAL-TIME RED ALERT BANNER ("🚨 LAPORAN WARGA BARU! Segera Cek!")
        activeRealtimeAlertReport?.let { alertReport ->
            item(key = "realtime_red_alert_${alertReport.id}") {
                OfficerRealtimeRedAlertBanner(
                    alertReport = alertReport,
                    unacknowledgedCount = unacknowledgedAlertQueue.size.coerceAtLeast(1),
                    onInspectAndAcknowledge = { targetReport ->
                        realtimeNewReportDetector.markReportAsRead(targetReport.id)
                        pinnedReportForMap = targetReport
                        dashboardSubTab = 0
                        selectedStatusFilter = "Semua"
                        selectedCategoryFilter = "Semua Kategori"
                        selectedDistrictFilter = "Semua Kecamatan"
                        onlyWithCasualties = false
                        val remaining = unacknowledgedAlertQueue.filterNot { it.id == targetReport.id }
                        unacknowledgedAlertQueue = remaining
                        activeRealtimeAlertReport = remaining.firstOrNull()
                        Toast.makeText(
                            context,
                            "Membuka & memfokuskan laporan baru ${targetReport.id} di Peta & Antrean Aktif.",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onDismissAlarm = { targetReport ->
                        realtimeNewReportDetector.markReportAsRead(targetReport.id)
                        val remaining = unacknowledgedAlertQueue.filterNot { it.id == targetReport.id }
                        unacknowledgedAlertQueue = remaining
                        activeRealtimeAlertReport = remaining.firstOrNull()
                    }
                )
            }
        }

        // 0b. BANNER REAL-TIME MENUNGGU TTE PEJABAT (Dikecualikan pada sesi login Admin)
        if (!isAdminSessionForTteNotification && pendingTteRequests.isNotEmpty()) {
            item(key = "pending_tte_signatory_banner") {
                val latestTte = pendingTteRequests.first()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF064E3B),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF34D399)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTteInboxModule = true }
                        .testTag("banner_dashboard_pending_tte")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF10B981).copy(alpha = 0.25f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = "Menunggu TTE",
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Anda memiliki ${pendingTteRequests.size} dokumen yang menunggu TTE.",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "${latestTte.docTitle} • Dari ${latestTte.requestedByName}",
                                fontSize = 11.sp,
                                color = Color(0xFFD1FAE5),
                                lineHeight = 15.sp
                            )
                            Text(
                                text = "Ketuk untuk membuka Kotak Masuk TTE & menyetujui dengan Biometrik/PIN.",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF6EE7B7)
                            )
                        }
                    }
                }
            }
        }

        // 1. OFFICER COMMAND BAR ("RUANG PERANG" WAR ROOM LAYOUT)
        item {
            var showOverflowMenu by remember { mutableStateOf(false) }
            var showSirenConfirmDialog by remember { mutableStateOf(false) }
            var showTechnicalDocDialog by remember { mutableStateOf(false) }
            var showKeynoteDocDialog by remember { mutableStateOf(false) }
            var showSopOperasionalDialog by remember { mutableStateOf(false) }
            var showRegionalReplicationDialog by remember { mutableStateOf(false) }
            var showExecutiveSummaryDialog by remember { mutableStateOf(false) }
            var showPreparednessCloudPanel by remember { mutableStateOf(false) }
            val isExportAuthorized = isOfficerLoggedIn && (isSandboxModeActive || UserRole.canExportReports(officerRole))
            val canShareReportJpg = isOfficerLoggedIn && UserRole.canShareReportAsJpg(officerRole)
            val canAccessTechnicalDoc = isOfficerLoggedIn &&
                UserRole.canAccessTechnicalArchitectureDoc(officerRole)
            val isAdminSessionForSop = isOfficerLoggedIn && officerAuthManager.isAdministratorSessionActive()
            val icsRepo = remember(context) {
                com.example.data.repository.IncidentCommandRepository.getInstance(context)
            }
            val commandRecord by icsRepo.incidentCommand.collectAsStateWithLifecycle()
            val trcRepo = remember(context) {
                com.example.data.repository.TrcRapidAssessmentRepository.getInstance(context)
            }
            val trcAssessment by trcRepo.assessment.collectAsStateWithLifecycle()

            if (showTechnicalDocDialog && canAccessTechnicalDoc) {
                com.example.util.TechnicalArchitecturePdfExporter.TechnicalArchitecturePreviewDialog(
                    officerName = officerName,
                    officerNip = officerBadgeId,
                    onDismiss = { showTechnicalDocDialog = false }
                )
            }

            if (showKeynoteDocDialog && canAccessTechnicalDoc) {
                com.example.util.TechnicalArchitecturePdfExporter.KeynoteLaunchingPreviewDialog(
                    onDismiss = { showKeynoteDocDialog = false }
                )
            }

            if (showSopOperasionalDialog && isAdminSessionForSop) {
                com.example.util.SopOperasionalSipagarPdfExporter.SopOperasionalPreviewDialog(
                    officerName = officerName,
                    officerNip = officerBadgeId,
                    onDismiss = { showSopOperasionalDialog = false }
                )
            }

            if (showRegionalReplicationDialog && isAdminSessionForSop) {
                com.example.util.RegionalReplicationNotePdfExporter.RegionalReplicationPreviewDialog(
                    officerName = officerName,
                    officerNip = officerBadgeId,
                    onDismiss = { showRegionalReplicationDialog = false }
                )
            }

            if (showExecutiveSummaryDialog && isAdminSessionForSop) {
                com.example.util.ExecutiveSummaryPresentationPdfExporter.ExecutiveSummaryPreviewDialog(
                    officerName = officerName,
                    officerNip = officerBadgeId,
                    onDismiss = { showExecutiveSummaryDialog = false }
                )
            }

            if (showPreparednessCloudPanel && isOfficerLoggedIn) {
                PusdalopsPreparednessCloudPanelDialog(
                    officerName = officerName,
                    officerNip = officerBadgeId,
                    officerRole = officerRole,
                    onDismiss = { showPreparednessCloudPanel = false }
                )
            }

            // 6. KONFIRMASI SIRENE (AlertDialog pada tombol "Sirene Peringatan Dini")
            if (showSirenConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showSirenConfirmDialog = false },
                    modifier = Modifier.testTag("dialog_confirm_siren_early_warning"),
                    containerColor = Color(0xFF0F172A),
                    titleContentColor = Color.White,
                    textContentColor = Color(0xFFE2E8F0),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = "Konfirmasi Sirene Peringatan Dini",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(30.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "Konfirmasi Sirene Peringatan Dini",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFCA5A5)
                        )
                    },
                    text = {
                        Text(
                            text = "Anda akan mengakses Modul Sirene Peringatan Dini (Otoritas Berlapis Four-Eyes). Aktivasi sirene hanya boleh dilakukan pada kondisi darurat bencana yang terverifikasi. Lanjutkan?",
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFFCBD5E1)
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showSirenConfirmDialog = false
                                showFourEyesSirenModule = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            modifier = Modifier.testTag("btn_confirm_siren_dialog")
                        ) {
                            Text(
                                text = "Ya, Buka Sirene",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showSirenConfirmDialog = false },
                            modifier = Modifier.testTag("btn_cancel_siren_dialog")
                        ) {
                            Text(
                                text = "Batal",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                )
            }

            val commandCardShape = RoundedCornerShape(18.dp)
            Card(
                shape = commandCardShape,
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF12161D)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .geminiGradientBorder(borderWidth = 2.dp, shape = commandCardShape)
                    .testTag("officer_command_bar")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // HEADER COMMAND CENTER: Pastikan teks "RUANG KERJA • RUANG PERANG" tidak terpotong (tanpa titik-titik)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.Start,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = "RUANG KERJA • RUANG PERANG",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF4ADE80),
                                letterSpacing = 0.4.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "COMMAND CENTER PUSDALOPS-PB",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF94A3B8),
                                letterSpacing = 0.3.sp
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isOfficerLoggedIn) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isDemoSessionActive) Color(0xFF0C4A6E) else Color(0xFF14241B),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isDemoSessionActive) Color(0xFF38BDF8) else Color(0xFF22C55E)
                                    ),
                                    modifier = Modifier.heightIn(min = 30.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(
                                                        if (isDemoSessionActive) Color(0xFF38BDF8) else Color(0xFF00E676),
                                                        CircleShape
                                                    )
                                            )
                                            Text(
                                                text = if (isDemoSessionActive) "Mode Demo" else "Sesi Resmi",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDemoSessionActive) Color(0xFFBAE6FD) else Color(0xFF86EFAC),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                // MENU POP-UP TITIK TIGA DI POJOK KANAN ATAS (Ekspor PDF, Ekspor CSV, Mode Latihan, Ubah PIN, Keluar)
                                Box {
                                    IconButton(
                                        onClick = { showOverflowMenu = true },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("btn_ruang_kerja_overflow_menu")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Menu Opsi Ruang Kerja",
                                            tint = Color(0xFFE2E8F0)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false },
                                        modifier = Modifier
                                            .background(Color(0xFF1E293B))
                                            .testTag("menu_ruang_kerja_overflow")
                                    ) {
                                        if (canAccessTechnicalDoc) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "1. Dokumen Teknis & Alur (PDF • Dev)",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color(0xFF4ADE80)
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.PictureAsPdf,
                                                        contentDescription = "1. Buka & Unduh PDF Dokumen Teknis & Alur (Developer)",
                                                        tint = Color(0xFF4ADE80),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showTechnicalDocDialog = true
                                                },
                                                modifier = Modifier.testTag("menu_item_export_technical_pdf")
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
                                                        contentDescription = "2. Buka & Unduh PDF Keynote Launching (Developer)",
                                                        tint = Color(0xFF38BDF8),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showKeynoteDocDialog = true
                                                },
                                                modifier = Modifier.testTag("menu_item_export_keynote_pdf")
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
                                                            contentDescription = "3. Buka & Unduh PDF Referensi SOP Sistem (Dokumen Developer)",
                                                            tint = Color(0xFFFBBF24),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    },
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        showSopOperasionalDialog = true
                                                    },
                                                    modifier = Modifier.testTag("menu_item_export_sop_operasional_pdf")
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
                                                        showOverflowMenu = false
                                                        showRegionalReplicationDialog = true
                                                    },
                                                    modifier = Modifier.testTag("menu_item_export_regional_replication_pdf")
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
                                                        showOverflowMenu = false
                                                        showExecutiveSummaryDialog = true
                                                    },
                                                    modifier = Modifier.testTag("menu_item_export_executive_summary_pdf")
                                                )
                                            }
                                            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                                        }
                                        if (isExportAuthorized) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = if (isSandboxModeActive) "Ekspor PDF (Latihan)" else "Ekspor PDF",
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
                                                    showOverflowMenu = false
                                                    val exportList = liveReports.filter {
                                                        it.status.equals("Divalidasi", ignoreCase = true) ||
                                                            it.status.equals("Selesai", ignoreCase = true)
                                                    }
                                                    val finalExport = if (exportList.isNotEmpty()) exportList else liveReports
                                                    ReportExporter.exportToPdf(context, finalExport, officerName, officerBadgeId)
                                                },
                                                modifier = Modifier.testTag("menu_item_export_pdf")
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = if (isSandboxModeActive) "Ekspor CSV (Latihan)" else "Ekspor CSV",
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
                                                    showOverflowMenu = false
                                                    ReportExporter.exportToCsv(context, liveReports, officerName, officerBadgeId)
                                                },
                                                modifier = Modifier.testTag("menu_item_export_csv")
                                            )
                                        }
                                        if (canShareReportJpg) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = if (isSandboxModeActive) "Bagikan ke WA (JPG • Latihan)" else "Bagikan ke WA (JPG)",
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
                                                    showOverflowMenu = false
                                                    showShareJpgDialog = true
                                                },
                                                modifier = Modifier.testTag("menu_item_share_wa_jpg")
                                            )
                                        }
                                        if (isOfficerLoggedIn) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Edukasi Kesiapsiagaan (Cloud)",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color(0xFF38BDF8)
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.TipsAndUpdates,
                                                        contentDescription = "Kelola Pesan Edukasi Kesiapsiagaan Cloud Pusdalops",
                                                        tint = Color(0xFFFBBF24),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showPreparednessCloudPanel = true
                                                },
                                                modifier = Modifier.testTag("menu_item_pusdalops_preparedness_cloud")
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = when {
                                                        isDemoSessionActive -> "Sandbox Demo (TERKUNCI AKTIF)"
                                                        isSandboxModeActive -> "Mode Latihan (AKTIF)"
                                                        else -> "Mode Latihan"
                                                    },
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSandboxModeActive) Color(0xFFFBBF24) else Color.White
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Shield,
                                                    contentDescription = "Mode Latihan Sandbox",
                                                    tint = if (isSandboxModeActive) Color(0xFFFBBF24) else Color(0xFF38BDF8),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showSandboxPanel = !showSandboxPanel
                                            },
                                            modifier = Modifier.testTag("btn_toggle_sandbox_panel")
                                        )
                                        HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                                        if (!isDemoSessionActive) {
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
                                                    showOverflowMenu = false
                                                    showChangePinDialog = true
                                                },
                                                modifier = Modifier.testTag("menu_item_ubah_pin")
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (isDemoSessionActive) "Keluar Mode Demo" else "Keluar",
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
                                                showOverflowMenu = false
                                                onLogoutClick()
                                            },
                                            modifier = Modifier.testTag("menu_item_keluar")
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF7C2D12).copy(alpha = 0.85f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDC2626)),
                                    modifier = Modifier.heightIn(min = 32.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(Color(0xFFEF4444), CircleShape)
                                            )
                                            Text(
                                                text = "Terkunci",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    OperationalLegalBasisBadge(
                        moduleCode = "MODUL KONSOL",
                        isDark = true
                    )

                    if (isOfficerLoggedIn) {
                        // =========================================================================
                        // URUTAN PRIORITAS (1): INFO PETUGAS JAGA (Tanpa teks terpotong / tanpa ellipsis)
                        // =========================================================================
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF181C24),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3748)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF14241B),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.5f)),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = Color(0xFF4ADE80),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Petugas Jaga:",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF94A3B8),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 6.dp)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFF1E1E1E),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                Color(0xFF4ADE80).copy(alpha = 0.7f)
                                            ),
                                            modifier = Modifier.testTag("badge_rbac_tier")
                                        ) {
                                            Text(
                                                text = currentUserRole.tierCode,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                                color = Color(0xFF4ADE80),
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = officerName,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFF8FAFC)
                                    )
                                    val nipPrefix = if (officerBadgeId.startsWith("TRC", ignoreCase = true)) "Reg TRC" else "NIP"
                                    Text(
                                        text = "$nipPrefix: $officerBadgeId • $officerRole ($officerShift)",
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = "Perka BNPB 15/2012: ${UserRole.describePusdalopsAuthority(officerRole)}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF38BDF8),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("text_officer_perka15_authority")
                                    )
                                    val isFcmAktif = remember(hasVerifiedOfficerSession, officerBadgeId) {
                                        com.example.data.fcm.FcmTokenManager.isFcmActive(context)
                                    }
                                    Text(
                                        text = if (isFcmAktif) "FCM: Aktif" else "FCM: Nonaktif",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isFcmAktif) Color(0xFF4ADE80) else Color(0xFFF59E0B),
                                        maxLines = 1,
                                        modifier = Modifier.testTag("badge_fcm_status")
                                    )
                                }
                            }
                        }

                        // =========================================================================
                        // URUTAN PRIORITAS (2): KOMANDO PUNCAK INSIDEN (ICS) & NOTIFIKASI PRIMER IC
                        // Berkedudukan sebagai puncak di atas metrik & triase reguler
                        // =========================================================================
                        val activePrimaryIcAlert by com.example.util.IcCommandNotificationHelper.activePrimaryAlert.collectAsStateWithLifecycle()
                        val latestIcInstruction = commandRecord.icInstructions.firstOrNull()
                        val hasUnackedPrimaryIc = activePrimaryIcAlert != null ||
                            (latestIcInstruction != null &&
                                !com.example.util.IcCommandNotificationHelper.isSeededDefaultId(latestIcInstruction.id) &&
                                !com.example.util.IcCommandNotificationHelper.isInstructionAcknowledged(context, latestIcInstruction.id))
                        val isKondusif = commandRecord.status.equals(
                            com.example.data.repository.IncidentCommandRecord.STATUS_KONDUSIF,
                            ignoreCase = true
                        )
                        val bannerBgColor = when {
                            hasUnackedPrimaryIc -> Color(0xFF3B0D14)
                            isKondusif -> Color(0xFF11261B)
                            else -> Color(0xFF2D1215)
                        }
                        val bannerBorderColor = when {
                            hasUnackedPrimaryIc -> Color(0xFFFF3B30)
                            isKondusif -> Color(0xFF00E676)
                            else -> Color(0xFFFF5252)
                        }
                        val bannerStatusLabel = if (isKondusif) {
                            "Status: Kondusif"
                        } else {
                            "TANGGAP DARURAT:"
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bannerBgColor,
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (hasUnackedPrimaryIc) 2.dp else 1.5.dp,
                                color = bannerBorderColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_insiden_komando_war_room")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isKondusif && !hasUnackedPrimaryIc) Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = bannerBorderColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (hasUnackedPrimaryIc) {
                                                "⚡ NOTIFIKASI PRIMER IC"
                                            } else {
                                                "INSIDEN KOMANDO (ICS)"
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = bannerBorderColor,
                                            letterSpacing = 0.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val canToggleIcsBannerStatus = remember(officerRole) {
                                        com.example.security.UserRole.canEditIncidentCommanderAndSk(officerRole)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color(0xFF1E1E1E),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (canToggleIcsBannerStatus) bannerBorderColor.copy(alpha = 0.6f) else Color(0xFF475569)
                                        ),
                                        modifier = Modifier
                                            .clickable {
                                                val nextStatus = if (isKondusif) {
                                                    com.example.data.repository.IncidentCommandRecord.STATUS_TANGGAP_DARURAT
                                                } else {
                                                    com.example.data.repository.IncidentCommandRecord.STATUS_KONDUSIF
                                                }
                                                val statusRes = icsRepo.updateIncidentHeaderAndStatus(
                                                    incidentName = commandRecord.incidentName,
                                                    location = commandRecord.location,
                                                    status = nextStatus,
                                                    officerName = officerName,
                                                    officerNip = officerBadgeId,
                                                    officerRole = officerRole
                                                )
                                                statusRes.onSuccess { updated ->
                                                    Toast.makeText(
                                                        context,
                                                        "Status Komando SKPDB diperbarui ke ${updated.status}.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }.onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "Perubahan status ditolak oleh Aturan Mutlak SKPDB.",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }
                                            .testTag("btn_toggle_ics_banner_status")
                                    ) {
                                        Text(
                                            text = when {
                                                !canToggleIcsBannerStatus -> "🔒 Status SKPDB"
                                                isKondusif -> "Ubah ke Darurat ⇄"
                                                else -> "Ubah ke Kondusif ⇄"
                                            },
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (canToggleIcsBannerStatus) Color(0xFFE2E8F0) else Color(0xFF94A3B8),
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = bannerStatusLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isKondusif) Color(0xFF86EFAC) else Color(0xFFFCA5A5),
                                        lineHeight = 16.sp,
                                        modifier = Modifier.testTag("txt_banner_ics_status")
                                    )
                                    if (!isKondusif) {
                                        Text(
                                            text = "${commandRecord.incidentName} - IC: ${commandRecord.icName}",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            lineHeight = 18.sp,
                                            modifier = Modifier.testTag("txt_banner_ics_incident_event")
                                        )
                                    }
                                }

                                Text(
                                    text = if (isKondusif) {
                                        "Wilayah Kab. Mukomuko terpantau aman & kondusif • Posko Pusdalops-PB Siaga 24 Jam"
                                    } else {
                                        "Lokasi: ${commandRecord.location} • SK: ${commandRecord.skNumber}"
                                    },
                                    fontSize = 11.sp,
                                    color = Color(0xFFCBD5E1),
                                    lineHeight = 15.sp
                                )

                                if (latestIcInstruction != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF140C10),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (hasUnackedPrimaryIc) Color(0xFFFF3B30) else Color(0xFFEA580C).copy(alpha = 0.7f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("banner_primary_ic_instruction_box")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            val cleanIcPriority = latestIcInstruction.priority.trim().takeUnless {
                                                it.equals("KOMANDO UTAMA", ignoreCase = true) ||
                                                    it.equals("OTORITAS PUNCAK", ignoreCase = true) ||
                                                    it.equals("MANDAT IC", ignoreCase = true) ||
                                                    it.equals("INSTRUKSI IC", ignoreCase = true)
                                            }.orEmpty()
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = buildString {
                                                        append(
                                                            if (hasUnackedPrimaryIc) {
                                                                "⚡ PERINTAH PRIMER IC SEGERA"
                                                            } else {
                                                                "Mandat Terkini IC"
                                                            }
                                                        )
                                                        if (cleanIcPriority.isNotBlank()) {
                                                            append(" • ")
                                                            append(cleanIcPriority)
                                                        }
                                                    },
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (hasUnackedPrimaryIc) Color(0xFFFCA5A5) else Color(0xFFFBBF24),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp)
                                                )
                                                Text(
                                                    text = latestIcInstruction.timestampWib,
                                                    fontSize = 9.5.sp,
                                                    color = Color(0xFF94A3B8),
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            Text(
                                                text = "\"${latestIcInstruction.instructionText}\"",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                lineHeight = 16.sp
                                            )
                                            if (hasUnackedPrimaryIc) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            com.example.util.IcCommandNotificationHelper.acknowledgePrimaryInstruction(
                                                                context = context,
                                                                instructionId = latestIcInstruction.id
                                                            )
                                                            pendingTrcSubTab = 0
                                                            pendingIcInstructionId = latestIcInstruction.id
                                                            showTrcCommandModule = true
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                                        shape = RoundedCornerShape(8.dp),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 40.dp)
                                                            .testTag("btn_open_primary_ic_instruction")
                                                    ) {
                                                        Text(
                                                            text = "Buka & Tindak Lanjuti IC",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color.White
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        pendingTrcSubTab = 0
                                        pendingIcInstructionId = latestIcInstruction?.id
                                        showTrcCommandModule = true
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF14181A),
                                        contentColor = Color(0xFFE2E8F0)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, bannerBorderColor),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 40.dp)
                                        .testTag("btn_open_trc_command_module")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = "Kelola Insiden Komando",
                                        tint = bannerBorderColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Kelola Insiden & Komando IC",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFF8FAFC)
                                    )
                                }
                            }
                        }

                        // =========================================================================
                        // URUTAN PRIORITAS (3): METRIK TRIAGE (KORBAN & LAPORAN)
                        // Kotak angka latar #1E1E1E, border tipis Neon Amber/Green/Red, teks angka Monospace Neon
                        // =========================================================================
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF14181F),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3748)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("war_room_top_triage_metrics")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Metrik Triage & Validasi Laporan",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFE2E8F0)
                                    )
                                    Text(
                                        text = "$totalCount Aduan Masuk • ${trcAssessment.totalEvacuees} Pengungsi Terdata",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        color = Color(0xFF4ADE80)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    KpiMetricCard(
                                        title = "Diproses",
                                        count = pendingCount,
                                        badgeColor = Color(0xFFFF5252),
                                        bgColor = Color(0xFF1E1E1E),
                                        borderColor = Color(0xFFFF5252),
                                        subtitle = "Butuh Validasi",
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                    KpiMetricCard(
                                        title = "Divalidasi",
                                        count = validatedCount,
                                        badgeColor = Color(0xFFFFC107),
                                        bgColor = Color(0xFF1E1E1E),
                                        borderColor = Color(0xFFFFB300),
                                        subtitle = "TRC Meluncur",
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                    KpiMetricCard(
                                        title = "Selesai",
                                        count = resolvedCount,
                                        badgeColor = Color(0xFF00E676),
                                        bgColor = Color(0xFF1E1E1E),
                                        borderColor = Color(0xFF00E676),
                                        subtitle = "Tuntas / Arsip",
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                }
                            }
                        }

                        // =========================================================================
                        // URUTAN PRIORITAS (4): TOMBOL AKSI OPERASIONAL (GAYA TACTICAL OUTLINED BUTTON)
                        // Latar transparan/hitam (#161A1D), garis tepi tipis, teks & ikon aksen abu-abu terang / hijau militer
                        // =========================================================================
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // BARIS 1 GRID 2x2: Pasca Bencana / DALA & Form Harian (Ringkas 1 Baris)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showDalaModule = true },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF181C20),
                                        contentColor = Color(0xFFE2E8F0)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("btn_open_dala_module")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Assignment,
                                        contentDescription = "Buka Modul Pasca Bencana DALA",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Pasca Bencana / DALA",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFE2E8F0),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = { showFieldDocModule = true },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF181C20),
                                        contentColor = Color(0xFFE2E8F0)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFB923C).copy(alpha = 0.75f)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("btn_open_field_doc_module")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoCamera,
                                        contentDescription = "Buka Dokumentasi Lapangan",
                                        tint = Color(0xFFFB923C),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Dokumentasi",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFE2E8F0),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = { showFormLaporanHarian = true },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF181C20),
                                        contentColor = Color(0xFFE2E8F0)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("btn_open_form_harian")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Buka Form Laporan Harian",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Form Harian",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFE2E8F0),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // BARIS 2 GRID 2x2: Koordinasi Relawan & Unduh Data Relawan (Ringkas 1 Baris)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showVolunteerModule = true },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF181C20),
                                        contentColor = Color(0xFFE2E8F0)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("btn_open_volunteer_module")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Buka Modul Pendataan & Koordinasi Relawan",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Koordinasi Relawan",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFE2E8F0),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = { showDownloadVolunteerArchiveDialog = true },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF181C20),
                                        contentColor = Color(0xFFE2E8F0)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("btn_command_bar_download_all_volunteers")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "Unduh Daftar Data Seluruh Relawan",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Unduh Data Relawan",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFE2E8F0),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // AKSES ADDITIVE: Manajemen Shift Petugas Pusdalops & Checklist Kesiapan
                            OutlinedButton(
                                onClick = { showShiftModule = true },
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color(0xFF111C2E),
                                    contentColor = Color(0xFFF1F5F9)
                                ),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_open_shift_module")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = "Buka Modul Shift Petugas Pusdalops",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Shift Petugas & Checklist Kesiapan",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFF1F5F9),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // BAR LOGISTIK KRITIS: Satu Baris Penuh (Full-Width). Jika ada teks "Stok Kritis", warna latar Merah Menyala.
                            val poskoRepo = remember { com.example.data.repository.PoskoLogisticsRepository.getInstance(context) }
                            val poskoLogisticStocks by poskoRepo.logisticStocks.collectAsStateWithLifecycle()
                            val criticalLogisticCount = remember(poskoLogisticStocks) {
                                poskoLogisticStocks.count { it.isCritical }
                            }
                            val logisticsBarLabel = if (criticalLogisticCount > 0) {
                                "Manajemen Posko & Logistik ($criticalLogisticCount Stok Kritis <10)"
                            } else {
                                "Manajemen Posko & Logistik"
                            }
                            val isCriticalStockGlowing = logisticsBarLabel.contains("Stok Kritis", ignoreCase = true)
                            Button(
                                onClick = { showPoskoLogisticsModule = true },
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isCriticalStockGlowing) Color(0xFFDC2626) else Color(0xFF181C20)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isCriticalStockGlowing) Color(0xFFFF5252) else Color(0xFF4ADE80).copy(alpha = 0.6f)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .testTag("btn_open_posko_logistics_module")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Archive,
                                    contentDescription = "Buka Modul Manajemen Posko & Logistik",
                                    tint = if (isCriticalStockGlowing) Color.White else Color(0xFF4ADE80),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = logisticsBarLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Justify
                                )
                            }

                            // MODUL KESEKRETARIATAN (E-OFFICE): Arsip Digital Surat Masuk, Surat Keluar & Disposisi
                            val eOfficeRepo = remember(context) { com.example.data.repository.EOfficeRepository.getInstance(context) }
                            LaunchedEffect(hasVerifiedOfficerSession, officerBadgeId) {
                                if (hasVerifiedOfficerSession) {
                                    eOfficeRepo.startRealtimeListeners()
                                    eOfficeRepo.refreshAlertsForActiveOfficer()
                                }
                            }
                            val eOfficeIncomingMails by eOfficeRepo.incomingMails.collectAsStateWithLifecycle()
                            val myPendingDispositions by eOfficeRepo.myPendingDispositions.collectAsStateWithLifecycle()
                            val newIncomingMailCount = remember(eOfficeIncomingMails) {
                                eOfficeIncomingMails.count { it.status == com.example.model.EOfficeMailStatus.BARU }
                            }
                            val eOfficeBadgeTotal = myPendingDispositions.size + newIncomingMailCount
                            val eOfficeButtonLabel = when {
                                myPendingDispositions.isNotEmpty() ->
                                    "Kesekretariatan (E-Office) • ${myPendingDispositions.size} Disposisi Saya"
                                newIncomingMailCount > 0 ->
                                    "Kesekretariatan (E-Office) • $newIncomingMailCount Surat Baru"
                                else -> "Kesekretariatan (E-Office) • Surat & Disposisi"
                            }
                            OutlinedButton(
                                onClick = { showEOfficeModule = true },
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (myPendingDispositions.isNotEmpty()) Color(0xFF0F2942) else Color(0xFF181C20),
                                    contentColor = Color(0xFFE0F2FE)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (myPendingDispositions.isNotEmpty()) Color(0xFF38BDF8) else Color(0xFF38BDF8).copy(alpha = 0.65f)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .testTag("btn_open_eoffice_module")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MarkEmailRead,
                                    contentDescription = "Buka Modul Kesekretariatan E-Office",
                                    tint = if (eOfficeBadgeTotal > 0) Color(0xFF38BDF8) else Color(0xFF7DD3FC),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = eOfficeButtonLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Justify
                                )
                            }

                            // TOMBOL KOTAK MASUK TTE (Persetujuan TTE QR Pejabat)
                            val showPendingTteNotice = !isAdminSessionForTteNotification && pendingTteRequests.isNotEmpty()
                            val tteInboxButtonLabel = if (showPendingTteNotice) {
                                "Kotak Masuk TTE • ${pendingTteRequests.size} Dokumen Menunggu"
                            } else {
                                "Kotak Masuk TTE • Persetujuan & Riwayat"
                            }
                            OutlinedButton(
                                onClick = { showTteInboxModule = true },
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (showPendingTteNotice) Color(0xFF064E3B) else Color(0xFF181C20),
                                    contentColor = Color(0xFFD1FAE5)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (showPendingTteNotice) Color(0xFF34D399) else Color(0xFF10B981).copy(alpha = 0.6f)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .testTag("btn_open_tte_inbox")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = "Buka Kotak Masuk TTE",
                                    tint = if (showPendingTteNotice) Color(0xFFFDE68A) else Color(0xFF6EE7B7),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tteInboxButtonLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Justify
                                )
                            }

                            // TOMBOL FOLDER ARSIP BULANAN LAPORAN HARIAN (Pisah Otomatis Tgl 1 + Cover + Cetak Audit)
                            val archivedMonthFolderCount = monthlyArchiveSnapshot?.archivedPreviousMonthFolders?.size ?: 0
                            val archivedTteDocCount = monthlyArchiveSnapshot?.totalArchivedTteReports ?: 0
                            val monthlyArchiveBtnLabel = if (archivedMonthFolderCount > 0) {
                                "Arsip Bulanan Laporan • $archivedMonthFolderCount Folder ($archivedTteDocCount TTE)"
                            } else {
                                "Arsip Bulanan Laporan • Cover & Cetak Audit"
                            }
                            OutlinedButton(
                                onClick = { showMonthlyDailyArchiveDialog = true },
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color(0xFF181C20),
                                    contentColor = Color(0xFFE0F2FE)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    Color(0xFF38BDF8).copy(alpha = 0.7f)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .testTag("btn_open_monthly_daily_archive")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderCopy,
                                    contentDescription = "Buka Folder Arsip Bulanan Laporan Harian & Cetak Audit",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = monthlyArchiveBtnLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Justify
                                )
                            }

                            // TOMBOL BAGIKAN LAPORAN KE WHATSAPP (JPG) — TERBUKA UNTUK OPERATOR PUSDALOPS & SELURUH PETUGAS
                            if (canShareReportJpg) {
                                OutlinedButton(
                                    onClick = { showShareJpgDialog = true },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF052E16),
                                        contentColor = Color(0xFFDCFCE7)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        Color(0xFF22C55E).copy(alpha = 0.85f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 40.dp)
                                        .testTag("btn_war_room_quick_share_wa_jpg")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Bagikan Laporan Resmi sebagai Gambar (JPG) ke WhatsApp",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isSandboxModeActive) "Bagikan ke WA (JPG • Latihan)" else "Bagikan ke WA (JPG) • Kirim Cepat Laporan",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        lineHeight = 14.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Justify
                                    )
                                }
                            }

                            // TOMBOL SIRENE PERINGATAN DINI (Dengan Dialog Konfirmasi AlertDialog)
                            val fourEyesSirenManager = remember(context) {
                                com.example.siren.FourEyesSirenManager.getInstance(context)
                            }
                            val sirenDrafts by fourEyesSirenManager.drafts.collectAsStateWithLifecycle()
                            val pendingSirenCount = remember(sirenDrafts) {
                                sirenDrafts.count { it.status == com.example.siren.FourEyesSirenState.MENUNGGU_PERSETUJUAN }
                            }
                            val activeSirenCount = remember(sirenDrafts) {
                                sirenDrafts.count { it.status == com.example.siren.FourEyesSirenState.DIAKTIFKAN }
                            }
                            OutlinedButton(
                                onClick = { showSirenConfirmDialog = true },
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = when {
                                        activeSirenCount > 0 -> Color(0xFF3B1219)
                                        pendingSirenCount > 0 -> Color(0xFF2D2112)
                                        else -> Color(0xFF1C1618)
                                    },
                                    contentColor = Color(0xFFFCA5A5)
                                ),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    when {
                                        activeSirenCount > 0 -> Color(0xFFFF5252)
                                        pendingSirenCount > 0 -> Color(0xFFFFB300)
                                        else -> Color(0xFFFF5252).copy(alpha = 0.65f)
                                    }
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .testTag("btn_open_four_eyes_siren_module")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Campaign,
                                    contentDescription = "Buka Modul Sirene Peringatan Dini Four-Eyes",
                                    tint = Color(0xFFFF5252),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        activeSirenCount > 0 -> "Sirene Peringatan Dini ($activeSirenCount AKTIF • $pendingSirenCount Menunggu)"
                                        pendingSirenCount > 0 -> "Sirene Peringatan Dini ($pendingSirenCount Menunggu Persetujuan)"
                                        else -> "Sirene Peringatan Dini • Otoritas Four-Eyes"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFEE2E2),
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Justify
                                )
                            }

                            OperationalLegalBasisBadge(
                                moduleCode = "MODUL SIRENE",
                                isDark = true
                            )

                            // =========================================================================
                            // URUTAN BAWAH: 5 DOKUMEN PRIBADI DEVELOPER (TTE ARSITEK SISTEM) — TERPISAH DARI DOKUMEN DINAS BPBD
                            // =========================================================================
                            if (canAccessTechnicalDoc || isManajerRole || canAccessSystemSettings) {
                                Spacer(modifier = Modifier.height(4.dp))
                                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                                Spacer(modifier = Modifier.height(2.dp))
                                if (canAccessTechnicalDoc) {
                                    OutlinedButton(
                                        onClick = { showTechnicalDocDialog = true },
                                        shape = RoundedCornerShape(9.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color(0xFF14241B),
                                            contentColor = Color(0xFF86EFAC)
                                        ),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22C55E)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 38.dp)
                                            .testTag("btn_open_technical_doc_pdf_dialog")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PictureAsPdf,
                                            contentDescription = "1. Dokumen Teknis & Alur (PDF Developer)",
                                            tint = Color(0xFF4ADE80),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "1. Dokumen Teknis & Alur (PDF • Dev)",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFE2E8F0),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Justify
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    OutlinedButton(
                                        onClick = { showKeynoteDocDialog = true },
                                        shape = RoundedCornerShape(9.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color(0xFF132032),
                                            contentColor = Color(0xFF7DD3FC)
                                        ),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 38.dp)
                                            .testTag("btn_open_keynote_doc_pdf_dialog")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PictureAsPdf,
                                            contentDescription = "2. Keynote Launching & Keunggulan Aplikasi (PDF Developer)",
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "2. Keynote Launching & Keunggulan (PDF • Dev)",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFE2E8F0),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Justify
                                        )
                                    }
                                    if (isAdminSessionForSop) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        OutlinedButton(
                                            onClick = { showSopOperasionalDialog = true },
                                            shape = RoundedCornerShape(9.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = Color(0xFF271B0C),
                                                contentColor = Color(0xFFFDE68A)
                                            ),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 38.dp)
                                                .testTag("btn_open_sop_operasional_pdf_dialog")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = "3. Referensi SOP SIPAGAR KITA (Bab 1–5 Dev PDF)",
                                                tint = Color(0xFFFBBF24),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "3. Referensi SOP Sistem (Bab 1–5 Dev PDF)",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFE2E8F0),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Justify
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        OutlinedButton(
                                            onClick = { showRegionalReplicationDialog = true },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = Color(0xFF0E2220),
                                                contentColor = Color(0xFF99F6E4)
                                            ),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF14B8A6)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 40.dp)
                                                .testTag("btn_open_regional_replication_pdf_dialog")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = "4. Proposal Penawaran Kerja Sama Mandiri & Replika (Dev PDF)",
                                                tint = Color(0xFF5EEAD4),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "4. Proposal Kerja Sama Mandiri & Replika (Dev)",
                                                fontSize = 10.8.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFE2E8F0)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        OutlinedButton(
                                            onClick = { showExecutiveSummaryDialog = true },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = Color(0xFF1A1432),
                                                contentColor = Color(0xFFDDD6FE)
                                            ),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF8B5CF6)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 40.dp)
                                                .testTag("btn_open_executive_summary_pdf_dialog")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = "5. Naskah Ringkas Presentasi Pimpinan (PDF Developer)",
                                                tint = Color(0xFFC4B5FD),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "5. Naskah Ringkas Presentasi Pimpinan (Dev)",
                                                fontSize = 10.8.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFE2E8F0),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (isManajerRole || canAccessSystemSettings) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isManajerRole) {
                                        OutlinedButton(
                                            onClick = {
                                                requestAdminProtectedAction("Kelola Direktori Personil BPBD") {
                                                    rosterList = officerAuthManager.getOfficerRoster()
                                                    showRosterDialog = true
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF93C5FD)),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1E3A8A)),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 38.dp)
                                                .testTag("btn_rbac_kelola_personil")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Badge,
                                                contentDescription = "Kelola Personil BPBD",
                                                tint = Color(0xFF60A5FA),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Kelola Personil",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (canAccessSystemSettings) {
                                        OutlinedButton(
                                            onClick = {
                                                requestAdminProtectedAction("Pengaturan Sistem & Keamanan Perangkat") {
                                                    dashboardSubTab = 3
                                                }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DD3FC)),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF0C4A6E)),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 38.dp)
                                                .testTag("btn_rbac_pengaturan_sistem")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Settings,
                                                contentDescription = "Pengaturan Sistem",
                                                tint = Color(0xFF38BDF8),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Pengaturan Sistem",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onLoginClick,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Verifikasi PIN Petugas", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // PANEL MODE LATIHAN PETUGAS (SANDBOX TERISOLASI) - Hanya ditampilkan saat Mode Latihan aktif atau dibuka manual agar tidak menggeser Core Respon Petugas
        if (isOfficerLoggedIn && (isSandboxModeActive || showSandboxPanel)) {
            item {
                SandboxTrainingControlCard(
                    onOpenDailyReportForm = { showFormLaporanHarian = true },
                    onScenarioInjected = { _ ->
                        dashboardSubTab = 0
                    }
                )
            }
        }

        // SLOW NETWORK WARNING BANNER
        if (isSlowNetwork) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF3C7),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alert_slow_network")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "⚠️ PERINGATAN: JARINGAN LAMBAT (${latencyMs}ms)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFF92400E)
                            )
                            Text(
                                text = "Waktu respon API Firestore melebihi batas 3000ms. Sinkronisasi antar 5 perangkat dialihkan ke antrean retry otomatis berlatar belakang.",
                                fontSize = 11.sp,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                }
            }
        }

        // 2. SUB-TABS BERDASARKAN TIER RBAC BPBD MUKOMUKO:
        // - Tier 1 (Manajer): Laporan, Arsip, Statistik, Pengaturan Sistem, Catatan
        // - Tier 2 (Pengawas/Supervisor/Koord. Administrasi): Laporan, Arsip, Statistik, Catatan (Pengaturan Sistem disembunyikan)
        // - Tier 3 (Operator/Logistik/TRC/null): Laporan, Catatan (Statistik, Validasi, Kelola Personil, Pengaturan Sistem disembunyikan)
        item {
            val visibleSubTabs = buildList {
                add(0 to "🚨 Laporan (${pendingCount + validatedCount})")
                if (canViewStatistics) {
                    add(1 to "🗄️ Arsip ($resolvedCount)")
                    add(2 to "📊 Statistik")
                }
                if (canAccessSystemSettings) {
                    add(3 to "⚙️ Sistem (${activeDevices.size})")
                }
                add(4 to "📝 Catatan")
                if (isStrictKalaksa || isActiveSlaDelegate) {
                    add(5 to "🛡 Mandat & Delegasi")
                }
            }
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14181F), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF2D3748), RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                maxItemsInEachRow = 3
            ) {
                visibleSubTabs.forEach { (idx, label) ->
                    val isSel = dashboardSubTab == idx
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSel) Color(0xFF1E293B) else Color.Transparent,
                        border = if (isSel) {
                            androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.65f))
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (idx == 3) {
                                    if (canAccessSystemSettings && dashboardSubTab != 3) {
                                        requestAdminProtectedAction("Pengaturan Sistem & Sync Multi-Perangkat") {
                                            dashboardSubTab = 3
                                        }
                                    }
                                } else {
                                    dashboardSubTab = idx
                                }
                            }
                            .testTag("dashboard_subtab_$idx")
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSel) Color(0xFF4ADE80) else Color(0xFF94A3B8),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        }

        // 3. STATISTICAL BAR CHART VIEW (TIER 1 & TIER 2 ONLY)
        if (dashboardSubTab == 2 && canViewStatistics) {
            item {
                DisasterMonthlyBarChartCard(reports = reports)
            }
        }

        // 3C. MANDAT DELEGASI SLA — KALAKSA / DELEGATE AKTIF READ-ONLY
        if (dashboardSubTab == 5 && (isStrictKalaksa || isActiveSlaDelegate)) {
            item {
                SlaDelegationScreen(
                    actingNip = officerBadgeId,
                    actingName = officerName,
                    actingRole = officerRole,
                    isDemoOrSandbox = isDemoSessionActive || isSandboxModeActive,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 3B. CATATAN OPERASIONAL PUSDALOPS (IF SELECTED)
        if (dashboardSubTab == 4) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF14181F)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3748)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(680.dp)
                        .testTag("card_pusdalops_notes_container")
                ) {
                    PusdalopsNotesSection(
                        officerName = if (officerBadgeId.isNotBlank()) "$officerName (NIP. $officerBadgeId)" else officerName,
                        officerRole = officerRole,
                        currentDistrict = currentDistrict.name,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // 3C. PENGATURAN SISTEM & DIAGNOSTIK SINKRONISASI (TIER 1 MANAJER ONLY)
        if (hasVerifiedOfficerSession && dashboardSubTab == 3 && canAccessSystemSettings) {
            item {
                SyncDiagnosticsSection(
                    latencyMs = latencyMs,
                    isSlowNetwork = isSlowNetwork,
                    activeDevices = activeDevices,
                    conflictLogs = conflictLogs,
                    integrityResult = integrityCheckResult,
                    isCheckingIntegrity = isCheckingIntegrity,
                    securitySessions = securitySessionsList,
                    loginActivities = loginActivitiesList,
                    isSyncingSecurity = isSyncingSecurityActivities,
                    onSyncSecurityNow = {
                        coroutineScope.launch {
                            runFullSecurityActivitySync()
                            Toast.makeText(
                                context,
                                "Sinkronisasi ${securitySessionsList.size} sesi perangkat & ${loginActivitiesList.size} aktivitas login selesai.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onVerifySecuritySession = { session, approved, note ->
                        val actionLabel = if (approved) {
                            "Verifikasi Hardware & Izinkan (${session.officerName})"
                        } else {
                            "Blokir Akses Perangkat (${session.officerName})"
                        }
                        requestAdminProtectedAction(actionLabel) {
                            coroutineScope.launch {
                                val res = securityManager.verifyDeviceSessionByAdmin(
                                    session = session,
                                    adminName = officerName.ifBlank { "Admin Pusdalops" },
                                    approved = approved,
                                    note = note
                                )
                                res.getOrNull()?.let { updated ->
                                    securitySessionsList = securitySessionsList.map {
                                        if (it.officerNip.equals(updated.officerNip, ignoreCase = true)) updated else it
                                    }
                                    loginActivitiesList = securityManager.fetchLoginActivities()
                                    Toast.makeText(
                                        context,
                                        if (approved) {
                                            "Hardware & token ${updated.officerName} diverifikasi SAH oleh Admin."
                                        } else {
                                            "Akses perangkat ${updated.officerName} berhasil diblokir oleh Admin."
                                        },
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    },
                    onRevokeSecuritySession = { session ->
                        val actionLabel = "Cabut Akses Perangkat (${session.officerName.ifBlank { session.officerNip }})"
                        requestAdminProtectedAction(actionLabel) {
                            val normalizedNip = session.officerNip.trim().lowercase()
                            val isSelfSession = officerBadgeId.trim().equals(session.officerNip.trim(), ignoreCase = true)
                            revokedNipsInSession = revokedNipsInSession + normalizedNip
                            securitySessionsList = securitySessionsList.filterNot {
                                it.officerNip.trim().equals(session.officerNip.trim(), ignoreCase = true)
                            }
                            coroutineScope.launch {
                                securityManager.deleteSecuritySession(
                                    officerNip = session.officerNip,
                                    purgeActivities = false,
                                    revokedByAdmin = officerName.ifBlank { "Admin Pusdalops" }
                                )
                                loginActivitiesList = securityManager.fetchLoginActivities()
                                if (isSelfSession) {
                                    securityManager.clearLocalSession()
                                    com.example.data.auth.AuthManager.getInstance(context).signOut()
                                    officerAuthManager.logoutOfficer()
                                    Toast.makeText(
                                        context,
                                        "Akses sesi Anda (${session.officerName}) dicabut. Logout dijalankan.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    onLogoutClick()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Akses sesi ${session.officerName.ifBlank { "Petugas" }} (NIP ${session.officerNip}) berhasil dicabut dari server.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    },
                    onRunIntegrityCheck = {
                        isCheckingIntegrity = true
                        coroutineScope.launch {
                            val res = com.example.data.sync.IntegrityCheckWorker.performCheck(context, database)
                            integrityCheckResult = res
                            isCheckingIntegrity = false
                            Toast.makeText(context, "Pengecekan Integritas selesai. Konsisten: ${res.isConsistent}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onTestPing = {
                        coroutineScope.launch {
                            val lat = syncController.measureLatency()
                            Toast.makeText(context, "Latensi saat ini: ${lat}ms", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onExportConflictLogsCsv = {
                        coroutineScope.launch {
                            val csv = com.example.data.sync.SyncConflictHandler(context, database).exportConflictLogsToCsv()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Log_Konflik_Sync_BPBD.csv")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Bagikan Log Konflik CSV"))
                        }
                    },
                    onOpenDatabaseExplorer = {
                        requestAdminProtectedAction("Database Explorer (Room SQLite)") {
                            showDatabaseExplorer = true
                        }
                    },
                    onOpenFormLaporanHarian = {
                        showFormLaporanHarian = true
                    },
                    onRequestProtectedAction = { actionTitle, onApproved ->
                        requestAdminProtectedAction(actionTitle, onApproved)
                    }
                )
            }
        }

        // 5. AUTO-PIN MINI-MAP CARD FOR INSPECTING INCIDENTS
        if (pinnedReportForMap != null) {
            val rep = pinnedReportForMap!!
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Box(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 76.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Auto-Pin Peta Lokasi Tinjauan Laporan",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFF0284C7),
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) {
                                Text(
                                    text = "#${rep.id.takeLast(7)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Interactive Mini Map Canvas with Pin & Radar Pulse
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1E293B))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                        ) {
                            MiniMapWithPinCanvas(
                                latitude = rep.latitude,
                                longitude = rep.longitude,
                                disasterType = rep.disasterType
                            )

                            // Coords & District Overlay
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.Black.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = "${rep.village}, Kec. ${rep.district} • ${rep.disasterType}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Surface(
                                        modifier = Modifier.weight(1f, fill = false),
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.Black.copy(alpha = 0.65f)
                                    ) {
                                        Text(
                                            text = "GPS: %.4f, %.4f (±%.0fm)".format(rep.latitude, rep.longitude, rep.gpsAccuracyMeters ?: 5f),
                                            fontSize = 11.sp,
                                            color = Color(0xFF86EFAC),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))

                                    Button(
                                        onClick = {
                                            GoogleMapsHelper.openNavigationRoute(
                                                context = context,
                                                destLat = rep.latitude,
                                                destLon = rep.longitude,
                                                destName = "Bencana ${rep.disasterType} - ${rep.village}"
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Navigation,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Rute Maps", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. SEARCH & MULTI-CATEGORY FILTERS (Tactical Dark HUD)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF14181F)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3748)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Search box
                    val searchKeyboardActions = rememberFormKeyboardActions()
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .formScrollPadding()
                            .testTag("officer_search_input"),
                        placeholder = { Text("Cari ID, jenis bencana, desa, atau pelapor...", fontSize = 11.sp, color = Color(0xFF64748B)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hapus pencarian",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = formDoneKeyboardOptions(),
                        keyboardActions = searchKeyboardActions,
                        shape = RoundedCornerShape(10.dp),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color(0xFFF1F5F9),
                            unfocusedTextColor = Color(0xFFF1F5F9),
                            cursorColor = Color(0xFF4ADE80),
                            focusedContainerColor = Color(0xFF1E1E1E),
                            unfocusedContainerColor = Color(0xFF1E1E1E),
                            focusedIndicatorColor = Color(0xFF4ADE80),
                            unfocusedIndicatorColor = Color(0xFF334155)
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Disaster Category Filter Chips (Scrollable)
                    Text(
                        text = "Kategori Bencana:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF94A3B8)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(categoryOptions) { cat ->
                            val isSel = selectedCategoryFilter == cat
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSel) Color(0xFF14241B) else Color(0xFF1E1E1E),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSel) Color(0xFF4ADE80) else Color(0xFF334155)
                                ),
                                modifier = Modifier.clickable { selectedCategoryFilter = cat }
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) Color(0xFF4ADE80) else Color(0xFFCBD5E1),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // District Selector Dropdown & Casualties Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF1E1E1E),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155)),
                                modifier = Modifier.clickable { isDistrictDropdownExpanded = !isDistrictDropdownExpanded }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = selectedDistrictFilter,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFE2E8F0)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (onlyWithCasualties) Color(0xFF3B1219) else Color(0xFF1E1E1E),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (onlyWithCasualties) Color(0xFFFF5252) else Color(0xFF334155)
                            ),
                            modifier = Modifier.clickable { onlyWithCasualties = !onlyWithCasualties }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (onlyWithCasualties) Color(0xFFFF5252) else Color(0xFF94A3B8),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Ada Korban",
                                    fontSize = 11.sp,
                                    fontWeight = if (onlyWithCasualties) FontWeight.Bold else FontWeight.Normal,
                                    color = if (onlyWithCasualties) Color(0xFFFCA5A5) else Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = isDistrictDropdownExpanded) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1E293B),
                            shadowElevation = 3.dp,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                districtOptions.forEach { dist ->
                                    DropdownMenuItem(
                                        text = { Text(dist, fontSize = 11.sp, color = Color(0xFFE2E8F0)) },
                                        onClick = {
                                            selectedDistrictFilter = dist
                                            isDistrictDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. REPORTS LIST WITH ACTION BUTTONS, EXPORT PDF/CSV & TTE QR PEJABAT
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (dashboardSubTab == 1) "Daftar Arsip Laporan Selesai" else "Antrean Penanganan Bencana Aktif",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${filteredReports.size} laporan",
                        fontSize = 11.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        color = Color(0xFF4ADE80),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (dashboardSubTab == 1 && hasVerifiedOfficerSession) {
                    OutlinedButton(
                        onClick = { showMonthlyDailyArchiveDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF0C4A6E).copy(alpha = 0.55f),
                            contentColor = Color(0xFFE0F2FE)
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_arsip_tab_monthly_daily_archive")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderCopy,
                            contentDescription = "Buka Folder Arsip Bulanan Laporan Harian & Cetak Audit",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Folder Arsip Bulanan Laporan Harian (TTE) • Cover & Cetak Audit",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2
                        )
                    }
                }

                if (isOfficerLoggedIn && UserRole.canShareReportAsJpg(officerRole) && reports.isEmpty()) {
                    OutlinedButton(
                        onClick = { showShareJpgDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF052E16),
                            contentColor = Color(0xFFDCFCE7)
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22C55E)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_arsip_tab_share_wa_jpg")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Bagikan sebagai Gambar (JPG) ke WhatsApp",
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Bagikan ke WA (JPG)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isOfficerLoggedIn && reports.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF14181F),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3748)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val exportList = reports.filter {
                                            it.status.equals("Divalidasi", ignoreCase = true) ||
                                                it.status.equals("Selesai", ignoreCase = true)
                                        }
                                        val finalExport = if (exportList.isNotEmpty()) exportList else reports
                                        ReportExporter.exportToPdf(context, finalExport, officerName, officerBadgeId)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF1E293B),
                                        contentColor = Color(0xFFF8FAFC)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 38.dp)
                                        .testTag("btn_war_room_export_rekap_pdf")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "Cetak PDF Rekapitulasi Laporan Bencana Warga",
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Cetak PDF Rekap (${reports.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        ReportExporter.exportToCsv(context, reports, officerName, officerBadgeId)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF1E293B),
                                        contentColor = Color(0xFFF8FAFC)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4ADE80)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 38.dp)
                                        .testTag("btn_war_room_export_rekap_csv")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "Unduh CSV Rekapitulasi Laporan",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Unduh CSV (Excel)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (UserRole.canShareReportAsJpg(officerRole)) {
                                OutlinedButton(
                                    onClick = { showShareJpgDialog = true },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF052E16),
                                        contentColor = Color(0xFFDCFCE7)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22C55E)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 38.dp)
                                        .testTag("btn_war_room_share_wa_jpg")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Bagikan sebagai Gambar (JPG) ke WhatsApp",
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Bagikan ke WA (JPG)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val exportTargetList = remember(reports) {
                                val validatedOrDone = reports.filter {
                                    it.status.equals("Divalidasi", ignoreCase = true) ||
                                        it.status.equals("Selesai", ignoreCase = true)
                                }
                                if (validatedOrDone.isNotEmpty()) validatedOrDone else reports
                            }
                            val rekapDocKey = com.example.model.TteDocumentCategory.buildStableKey(
                                com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                                "REKAP_WARGA_${exportTargetList.size}"
                            )
                            val rekapTteSpec = com.example.model.TteDocumentDraftSpec(
                                documentKey = rekapDocKey,
                                category = com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                                nomorSurat = com.example.model.OfficialDocumentNumbering.resolveSequentialOfficialNumber(
                                    context = context,
                                    classification = com.example.model.ArchiveClassification.OPERASI_DARURAT,
                                    subTag = "REKAP-WARGA",
                                    documentKey = rekapDocKey
                                ),
                                docTitle = "Rekapitulasi Laporan Bencana Warga (${exportTargetList.size} Kejadian)",
                                perihal = "Rekapitulasi Resmi Laporan Bencana Warga Tervalidasi (${exportTargetList.size} Kejadian)",
                                pengirimTujuan = "Pimpinan BPBD Kab. Mukomuko & Arsip Pusdalops-PB",
                                generateDraftPdfFile = {
                                    com.example.util.ReportExporter.generateRekapLaporanDraftPdfFile(
                                        context = context,
                                        reports = exportTargetList,
                                        officerName = officerName,
                                        officerNip = officerBadgeId
                                    )
                                }
                            )
                            UniversalTteActionBar(
                                spec = rekapTteSpec,
                                darkSurface = true,
                                compact = true
                            )
                        }
                    }
                }
            }
        }

        if (filteredReports.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF14181F),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3748)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 32.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF00E676),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (dashboardSubTab == 1) "Belum Ada Laporan yang Diarsipkan" else "Tidak Ada Laporan Aktif",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFFE2E8F0)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Semua laporan dalam kriteria ini telah ditangani atau periksa kata kunci pencarian.",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredReports, key = { it.id }) { report ->
                OfficerIncidentReportCard(
                    report = report,
                    isOfficerLoggedIn = isOfficerLoggedIn,
                    officerName = officerName,
                    officerRole = officerRole,
                    onInspectMapPin = {
                        pinnedReportForMap = report
                        Toast.makeText(context, "Pin peta dipusatkan ke #${report.id.takeLast(7)} (${report.village})", Toast.LENGTH_SHORT).show()
                    },
                    onUpdateStatus = { targetStatus ->
                        if (isOfficerLoggedIn) {
                            if (targetStatus.equals("Divalidasi", ignoreCase = true)) {
                                if (!UserRole.canValidateReports(officerRole)) {
                                    Toast.makeText(
                                        context,
                                        "Akses Ditolak (RBAC): Tombol Validasi Laporan hanya untuk Manajer, Pengawas, Supervisor, atau Koord. Administrasi.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    onUpdateReportStatus(report.id, targetStatus)
                                    Toast.makeText(
                                        context,
                                        "Status laporan #${report.id.takeLast(7)} divalidasi oleh $officerName ($officerRole)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } else if (targetStatus.equals("Selesai", ignoreCase = true)) {
                                if (!UserRole.canCompleteReports(officerRole)) {
                                    Toast.makeText(
                                        context,
                                        "Akses Ditolak (RBAC): Penyelesaian laporan hanya untuk Tier 1 (Manajer) atau Tier 2 (Pengawas/Supervisor/Koord. Administrasi).",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    onUpdateReportStatus(report.id, targetStatus)
                                    Toast.makeText(
                                        context,
                                        "Status laporan #${report.id.takeLast(7)} diperbarui menjadi '$targetStatus' oleh $officerName ($officerRole)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } else {
                                onUpdateReportStatus(report.id, targetStatus)
                                Toast.makeText(
                                    context,
                                    "Status laporan #${report.id.takeLast(7)} diperbarui menjadi '$targetStatus' oleh $officerName",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            onLoginClick()
                        }
                    },
                    onDeleteReport = if (canDeleteReports && onDeleteReport != null) {
                        {
                            reportPendingDeletion = report
                        }
                    } else null,
                    onOpenNoteEditor = {
                        if (isOfficerLoggedIn) {
                            noteEditingReport = report
                            followUpNoteText = report.additionalNotes
                            followUpStatusTarget = report.status
                        } else {
                            onLoginClick()
                        }
                    },
                    onViewPhoto = { photoUri ->
                        onViewPhoto(photoUri, report)
                    },
                    onMarkHoax = {
                        if (isOfficerLoggedIn) {
                            reportPendingHoax = report
                        } else {
                            onLoginClick()
                        }
                    }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(30.dp))
        }
    }

    // 7. DIALOG GANTI PIN PRIBADI PETUGAS PUSDALOPS (TANPA OPSI RESET KE PIN DEFAULT)
    if (showChangePinDialog) {
        var oldPinInput by remember { mutableStateOf("") }
        var newPinInput by remember { mutableStateOf("") }
        var confirmPinInput by remember { mutableStateOf("") }
        var isOldPinVisible by remember { mutableStateOf(false) }
        var isNewPinVisible by remember { mutableStateOf(false) }
        var isConfirmPinVisible by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        var isProcessingSecurity by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isProcessingSecurity) showChangePinDialog = false },
            icon = {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFEF3C7),
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = "Ganti PIN / Sandi Petugas",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                val pinKeyboardActions = rememberFormKeyboardActions()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Petugas: $officerName (ID/NIP: $officerBadgeId)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "PIN pribadi tersimpan terenkripsi di server Cloud Firestore dan tidak pernah dikembalikan ke PIN default.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 14.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = oldPinInput,
                        onValueChange = {
                            oldPinInput = it
                            errorMessage = null
                        },
                        label = { Text("PIN / Sandi Lama", fontSize = 11.sp) },
                        placeholder = { Text("Masukkan PIN lama Anda", fontSize = 11.sp) },
                        visualTransformation = if (isOldPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                        keyboardActions = pinKeyboardActions,
                        trailingIcon = {
                            IconButton(onClick = { isOldPinVisible = !isOldPinVisible }) {
                                Icon(
                                    imageVector = if (isOldPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isOldPinVisible) "Sembunyikan PIN lama" else "Tampilkan PIN lama",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .formScrollPadding()
                            .testTag("input_old_pin")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = {
                            newPinInput = it
                            errorMessage = null
                        },
                        label = { Text("PIN / Sandi Baru (Min. 4 Digit)", fontSize = 11.sp) },
                        placeholder = { Text("Buat PIN baru yang aman", fontSize = 11.sp) },
                        visualTransformation = if (isNewPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                        keyboardActions = pinKeyboardActions,
                        trailingIcon = {
                            IconButton(onClick = { isNewPinVisible = !isNewPinVisible }) {
                                Icon(
                                    imageVector = if (isNewPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isNewPinVisible) "Sembunyikan PIN baru" else "Tampilkan PIN baru",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .formScrollPadding()
                            .testTag("input_new_pin")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = {
                            confirmPinInput = it
                            errorMessage = null
                        },
                        label = { Text("Konfirmasi PIN Baru", fontSize = 11.sp) },
                        placeholder = { Text("Ulangi PIN baru", fontSize = 11.sp) },
                        visualTransformation = if (isConfirmPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = pinKeyboardActions,
                        trailingIcon = {
                            IconButton(onClick = { isConfirmPinVisible = !isConfirmPinVisible }) {
                                Icon(
                                    imageVector = if (isConfirmPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isConfirmPinVisible) "Sembunyikan konfirmasi PIN" else "Tampilkan konfirmasi PIN",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .formScrollPadding()
                            .testTag("input_confirm_new_pin")
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            color = Color(0xFFDC2626),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isProcessingSecurity) return@Button
                        val trimmedNew = newPinInput.trim()
                        val defaultNipPin = com.example.data.local.OfficerCredentialEntity.generateInitialPinForNip(officerBadgeId)
                        if (oldPinInput.isBlank()) {
                            errorMessage = "Mohon isi PIN / sandi lama Anda saat ini."
                            return@Button
                        }
                        if (trimmedNew.length < 4) {
                            errorMessage = "PIN baru harus minimal 4 karakter / angka."
                            return@Button
                        }
                        if (newPinInput != confirmPinInput) {
                            errorMessage = "Konfirmasi PIN baru tidak sama."
                            return@Button
                        }
                        if (SmartOfficerAuthRepository.FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedNew, ignoreCase = true) }) {
                            errorMessage = "PIN baru dilarang menggunakan PIN default umum (117 / TRC2026 / dsb)."
                            return@Button
                        }
                        if (trimmedNew.equals(defaultNipPin, ignoreCase = true) ||
                            trimmedNew.equals(officerBadgeId.trim().takeLast(6), ignoreCase = true)
                        ) {
                            errorMessage = "PIN baru dilarang menggunakan 6 digit terakhir NIP (PIN default)."
                            return@Button
                        }
                        isProcessingSecurity = true
                        coroutineScope.launch {
                            try {
                                val (integrityResult, result) = kotlinx.coroutines.withTimeout(25_000L) {
                                    val integrity = PlayIntegritySecurityManager.getInstance(context)
                                        .verifyCriticalAction(officerBadgeId.ifBlank { "OFFICER" }, "CHANGE_PIN")
                                    val smartRepo = SmartOfficerAuthRepository.getInstance(context)
                                    val res = smartRepo.changePersonalPin(officerBadgeId, oldPinInput, trimmedNew)
                                    integrity to res
                                }
                                result.onSuccess { msg ->
                                    officerAuthManager.markCloudCustomPinStatus(true)
                                    hasCustomPin = true
                                    showChangePinDialog = false
                                    Toast.makeText(context, "$msg (${integrityResult.verdict})", Toast.LENGTH_LONG).show()
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Gagal memperbarui PIN."
                                }
                            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                                errorMessage = "Waktu koneksi ke server Firebase habis. Periksa sinyal internet lalu coba lagi."
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                errorMessage = e.localizedMessage ?: "Gagal memperbarui PIN."
                            } finally {
                                isProcessingSecurity = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                    enabled = !isProcessingSecurity,
                    modifier = Modifier.testTag("btn_save_changed_pin")
                ) {
                    if (isProcessingSecurity) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Memverifikasi...")
                    } else {
                        Text("Simpan PIN Baru")
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showChangePinDialog = false },
                    enabled = !isProcessingSecurity
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // 7A. DIALOG AUTENTIKASI ADMIN SERVER-SIDE (POST /api/verify-admin-pass + TOKEN SEMENTARA + AUDIT LOG)
    if (hasVerifiedOfficerSession && isAdminAuthDialogVisible) {
        AdminAuthDialog(
            actionTitle = adminAuthActionTitle,
            officerNip = officerBadgeId,
            officerName = officerName,
            officerRole = officerRole,
            onDismiss = {
                isAdminAuthDialogVisible = false
                pendingAdminAction = null
            },
            onAuthorized = { issuedToken ->
                activeAdminToken = issuedToken
                isAdminAuthDialogVisible = false
                val action = pendingAdminAction
                pendingAdminAction = null
                action?.invoke()
            }
        )
    }

    // 7B. DIALOG MANAJEMEN PERSONIL PUSDALOPS & TRC BPBD (WAJIB TEMPORARY ACCESS TOKEN AKTIF)
    if (hasVerifiedOfficerSession && showRosterDialog && isManajerRole) {
        val currentToken = com.example.security.AdminAccessSecurityManager.getActiveTokenForOfficer(officerBadgeId)
        if (currentToken == null) {
            LaunchedEffect(Unit) {
                activeAdminToken = null
                showRosterDialog = false
                Toast.makeText(
                    context,
                    "Token akses sementara telah kedaluwarsa. Silakan verifikasi ulang ke server.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        var rosterMode by remember { mutableStateOf(0) } // 0 = Daftar Personil, 1 = Form Input Personil Baru, 2 = Form Edit Personil
        var selectedRoleTab by remember { mutableStateOf("Semua") }
        var rosterSearchQuery by remember { mutableStateOf("") }

        // Form Input Personil Baru State
        var inputFullName by remember { mutableStateOf("") }
        var inputNip by remember { mutableStateOf("") }
        var inputInitialPin by remember { mutableStateOf("") }
        var inputRole by remember { mutableStateOf(OfficerRoles.PETUGAS_JAGA) }
        var inputShift by remember { mutableStateOf("Shift Siaga 24 Jam") }
        var inputUnit by remember { mutableStateOf("Pusdalops BPBD Kab. Mukomuko") }
        var inputPhone by remember { mutableStateOf("") }
        var formError by remember { mutableStateOf<String?>(null) }
        var isSavingPersonnel by remember { mutableStateOf(false) }

        // Form Edit Personil State (inline di dalam modal yang sama agar bebas bug double-dialog & tanpa celah keyboard)
        var editOriginalNip by remember { mutableStateOf("") }
        var editOfficerId by remember { mutableStateOf("") }
        var editRoomId by remember { mutableStateOf<Long?>(null) }
        var editFullName by remember { mutableStateOf("") }
        var editNip by remember { mutableStateOf("") }
        var editCustomPin by remember { mutableStateOf("") }
        var editRole by remember { mutableStateOf(OfficerRoles.PETUGAS_JAGA) }
        var editShift by remember { mutableStateOf("Shift Siaga 24 Jam") }
        var editUnit by remember { mutableStateOf("Pusdalops BPBD Kab. Mukomuko") }
        var editPhone by remember { mutableStateOf("") }
        var editError by remember { mutableStateOf<String?>(null) }
        var isSavingEdit by remember { mutableStateOf(false) }
        var showArchivedAsnExpanded by remember { mutableStateOf(false) }
        var isSavingPermanentRoster by remember { mutableStateOf(false) }
        var restoringSingleNip by remember { mutableStateOf<String?>(null) }
        val deletedDefaultAsns = remember(rosterList) {
            officerAuthManager.getDeletedDefaultAsnProfiles()
        }

        val cleanPreviewNip = inputNip.trim().replace(Regex("[\\s\\-]+"), "")
        val autoGeneratedPinPreview = remember(cleanPreviewNip) {
            if (cleanPreviewNip.length < 4) {
                "-"
            } else {
                val rawLastSix = cleanPreviewNip.takeLast(6)
                if (rawLastSix.length in 4..6 && rawLastSix.all { it.isDigit() }) {
                    rawLastSix
                } else {
                    com.example.data.local.OfficerCredentialEntity.generateInitialPinForNip(cleanPreviewNip)
                }
            }
        }

        val submitManualPersonnel: () -> Unit = {
            if (!isSavingPersonnel) {
                val validationError = personnelRepository.validatePersonnelInput(inputFullName, inputNip)
                if (validationError != null) {
                    formError = validationError
                } else {
                    isSavingPersonnel = true
                    coroutineScope.launch {
                        val regRes = smartOfficerAuthRepo.registerOrUpdateManualOfficer(
                            fullName = inputFullName.trim(),
                            nip = inputNip.trim(),
                            role = inputRole,
                            unit = inputUnit.trim(),
                            shift = inputShift.trim(),
                            phone = inputPhone.trim(),
                            customInitialPin = inputInitialPin.trim().ifBlank { null }
                        )
                        isSavingPersonnel = false
                        regRes.fold(
                            onSuccess = { regInfo ->
                                rosterList = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    officerAuthManager.getOfficerRoster()
                                }
                                rosterMode = 0
                                formError = null
                                val savedName = regInfo.profile.fullName
                                val savedNip = regInfo.profile.nip
                                val effectivePin = regInfo.effectiveInitialPin
                                inputFullName = ""
                                inputNip = ""
                                inputInitialPin = ""
                                inputPhone = ""
                                val syncLabel = if (regInfo.isCloudCredentialSynced) "tersinkron Cloud" else "tersimpan lokal"
                                Toast.makeText(
                                    context,
                                    "Petugas '$savedName' (NIP: $savedNip) berhasil didaftarkan ($syncLabel)! PIN Login: $effectivePin",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            onFailure = { err ->
                                formError = err.message ?: "Gagal mendaftarkan personil."
                            }
                        )
                    }
                }
            }
        }

        val submitEditPersonnel: () -> Unit = {
            if (!isSavingEdit) {
                val validationError = personnelRepository.validatePersonnelInput(editFullName, editNip)
                val trimmedCustomPin = editCustomPin.trim()
                val cleanTargetNip = editNip.trim().replace(Regex("[\\s\\-]+"), "")
                val defaultNipPin = com.example.data.local.OfficerCredentialEntity.generateInitialPinForNip(cleanTargetNip)
                val pinError = when {
                    trimmedCustomPin.isBlank() -> null
                    trimmedCustomPin.length < 4 -> "PIN khusus baru minimal 4 digit/karakter."
                    SmartOfficerAuthRepository.FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedCustomPin, ignoreCase = true) } ->
                        "PIN khusus tidak boleh menggunakan PIN default umum (117 / TRC2026 / dsb)."
                    trimmedCustomPin.equals(defaultNipPin, ignoreCase = true) ||
                        trimmedCustomPin.equals(cleanTargetNip.takeLast(6), ignoreCase = true) ->
                        "PIN petugas dilarang dikembalikan ke 6 digit terakhir NIP (PIN default)."
                    else -> null
                }
                if (validationError != null) {
                    editError = validationError
                } else if (pinError != null) {
                    editError = pinError
                } else {
                    isSavingEdit = true
                    coroutineScope.launch {
                        val regRes = smartOfficerAuthRepo.registerOrUpdateManualOfficer(
                            fullName = editFullName.trim(),
                            nip = editNip.trim(),
                            role = editRole.trim(),
                            unit = editUnit.trim(),
                            shift = editShift.trim(),
                            phone = editPhone.trim(),
                            customInitialPin = editCustomPin.trim().ifBlank { null },
                            existingId = editOfficerId.ifBlank { "officer_${editOriginalNip.trim()}" },
                            previousNip = editOriginalNip.trim().ifBlank { null },
                            existingRoomId = editRoomId
                        )
                        isSavingEdit = false
                        regRes.fold(
                            onSuccess = { regInfo ->
                                rosterList = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    officerAuthManager.getOfficerRoster()
                                }
                                rosterMode = 0
                                editError = null
                                val syncLabel = if (regInfo.isCloudCredentialSynced) "tersinkron Cloud" else "tersimpan lokal"
                                Toast.makeText(
                                    context,
                                    "Data personil '${regInfo.profile.fullName}' berhasil diperbarui ($syncLabel).",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onFailure = { err ->
                                editError = err.message ?: "Gagal memperbarui data personil."
                            }
                        )
                    }
                }
            }
        }

        val filteredList = rosterList.filter { off ->
            val matchesRole = when (selectedRoleTab) {
                "Semua" -> true
                "Pengawas" -> off.role.contains("Pengawas", ignoreCase = true)
                OfficerRoles.IC -> OfficerRoles.isIcRole(off.role)
                OfficerRoles.SKPDB -> OfficerRoles.isSkpdbRole(off.role)
                "Sekretaris" -> off.role.contains("Sekretaris", ignoreCase = true)
                "Kabid KL" -> off.role.contains("Kabid KL", ignoreCase = true)
                "Kabid RR" -> off.role.contains("Kabid RR", ignoreCase = true)
                "Manajer" -> off.role.contains("Manajer", ignoreCase = true)
                "Supervisor" -> off.role.contains("Supervisor", ignoreCase = true)
                OfficerRoles.OPERATOR -> off.role.contains("Operator", ignoreCase = true)
                OfficerRoles.PETUGAS_JAGA -> off.role.contains("Piket", ignoreCase = true) || off.role.contains("Jaga", ignoreCase = true)
                OfficerRoles.PETUGAS_LAPANGAN -> off.role.contains("Lapangan", ignoreCase = true) || off.role.contains("Logistik", ignoreCase = true) || off.role.contains("TRC", ignoreCase = true)
                else -> off.role.contains(selectedRoleTab, ignoreCase = true)
            }
            val matchesSearch = if (rosterSearchQuery.isBlank()) true else {
                val q = rosterSearchQuery.trim().lowercase()
                off.fullName.lowercase().contains(q) ||
                    off.nip.lowercase().contains(q) ||
                    off.unit.lowercase().contains(q) ||
                    off.role.lowercase().contains(q)
            }
            matchesRole && matchesSearch
        }.sortedWith(
            compareBy<OfficerProfile> { OfficerRoles.getRoleRank(it.role) }
                .thenBy { it.fullName }
        )

        BalancedModalDialog(
            onDismissRequest = {
                if (rosterMode != 0) {
                    rosterMode = 0
                    formError = null
                    editError = null
                } else {
                    showRosterDialog = false
                }
            },
            horizontalMargin = 14.dp,
            extraVerticalMargin = 14.dp
        ) {
            val rosterKeyboardActions = rememberFormKeyboardActions()
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    // Compact Dialog Header (selalu terlihat rapi meski keyboard terbuka)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = when (rosterMode) {
                                1 -> Color(0xFFCCFBF1)
                                2 -> Color(0xFFFFEDD5)
                                else -> Color(0xFFEFF6FF)
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when (rosterMode) {
                                        1 -> Icons.Default.PersonAdd
                                        2 -> Icons.Default.Edit
                                        else -> Icons.Default.Badge
                                    },
                                    contentDescription = null,
                                    tint = when (rosterMode) {
                                        1 -> Color(0xFF0F766E)
                                        2 -> OrangePrimary
                                        else -> Color(0xFF2563EB)
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Text(
                            text = when (rosterMode) {
                                1 -> "Input Personil Pusdalops Baru"
                                2 -> "Edit Data Personil BPBD"
                                else -> "Direktori Personil Pusdalops & TRC"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showRosterDialog = false },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Direktori Personil",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(10.dp))

                    // Scrollable Body: menyesuaikan tinggi otomatis tanpa celah kosong saat keyboard tampil
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (rosterMode == 0) {
                            val validTokenBanner = com.example.security.AdminAccessSecurityManager.getActiveTokenForOfficer(officerBadgeId)
                            if (validTokenBanner != null) {
                                val remMin = (validTokenBanner.remainingSeconds() / 60L).coerceAtLeast(0L)
                                val remSec = validTokenBanner.remainingSeconds() % 60L
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF0FDF4),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .testTag("banner_admin_temp_token")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Token Sementara Aktif • Sisa ${remMin}m ${remSec}d",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF15803D),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "Kunci Sesi",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFDC2626),
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier
                                                .clickable {
                                                    com.example.security.AdminAccessSecurityManager.revokeToken()
                                                    activeAdminToken = null
                                                    showRosterDialog = false
                                                    Toast.makeText(context, "Token akses sementara dikunci.", Toast.LENGTH_SHORT).show()
                                                }
                                                .testTag("btn_revoke_admin_token")
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Daftar resmi nama personil ASN & TRC BPBD Kabupaten Mukomuko yang bertugas sebagai Operator, Petugas Jaga, dan Personil Lapangan di Pusdalops.",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 16.sp
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Search and Add Button Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = rosterSearchQuery,
                                    onValueChange = { rosterSearchQuery = it },
                                    placeholder = {
                                        Text(
                                            text = "Cari nama/NIP personil...",
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = if (rosterSearchQuery.isNotEmpty()) {
                                        {
                                            IconButton(
                                                onClick = { rosterSearchQuery = "" },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Hapus Pencarian",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                    keyboardOptions = formDoneKeyboardOptions(),
                                    keyboardActions = rosterKeyboardActions,
                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                )

                                Button(
                                    onClick = {
                                        rosterMode = 1
                                        formError = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.heightIn(min = 50.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = "Tambah Petugas",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "+ Input",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Category Filter Chips
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val roleTabs = listOf(
                                    "Semua" to "Semua (${rosterList.size})",
                                    "Pengawas" to "Pengawas (${rosterList.count { it.role.contains("Pengawas", ignoreCase = true) }})",
                                    OfficerRoles.IC to "IC (${rosterList.count { OfficerRoles.isIcRole(it.role) }})",
                                    OfficerRoles.SKPDB to "SKPDB (${rosterList.count { OfficerRoles.isSkpdbRole(it.role) }})",
                                    "Sekretaris" to "Sekretaris (${rosterList.count { it.role.contains("Sekretaris", ignoreCase = true) }})",
                                    "Kabid KL" to "Kabid KL (${rosterList.count { it.role.contains("Kabid KL", ignoreCase = true) }})",
                                    "Kabid RR" to "Kabid RR (${rosterList.count { it.role.contains("Kabid RR", ignoreCase = true) }})",
                                    "Manajer" to "Manajer Pusdalops (${rosterList.count { it.role.contains("Manajer", ignoreCase = true) }})",
                                    "Supervisor" to "Supervisor (${rosterList.count { it.role.contains("Supervisor", ignoreCase = true) }})",
                                    OfficerRoles.OPERATOR to "Operator (${rosterList.count { it.role.contains("Operator", ignoreCase = true) }})",
                                    OfficerRoles.PETUGAS_JAGA to "Piket (${rosterList.count { it.role.contains("Piket", ignoreCase = true) || it.role.contains("Jaga", ignoreCase = true) }})",
                                    OfficerRoles.PETUGAS_LAPANGAN to "Staff Logistik (${rosterList.count { it.role.contains("Lapangan", ignoreCase = true) || it.role.contains("Logistik", ignoreCase = true) || it.role.contains("TRC", ignoreCase = true) }})"
                                )
                                items(roleTabs) { (roleKey, label) ->
                                    val isSelected = selectedRoleTab == roleKey
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSelected) Color(0xFF2563EB) else Color(0xFFF1F5F9),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (isSelected) Color(0xFF1D4ED8) else Color(0xFFCBD5E1)
                                        ),
                                        modifier = Modifier.clickable { selectedRoleTab = roleKey }
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else Color(0xFF475569),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Panel Arsip ASN Terhapus: memulihkan & menyimpan permanen ASN yang pernah dihapus (mutasi/pensiun/typo)
                            if (deletedDefaultAsns.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFEFF6FF),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp)
                                        .testTag("card_deleted_asn_archive")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = null,
                                                tint = Color(0xFF1D4ED8),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${deletedDefaultAsns.size} Akun ASN Resmi Sebelumnya Dihapus",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF1E3A8A)
                                                )
                                                Text(
                                                    text = "Pulihkan & simpan permanen ke database Lokal & Cloud agar siap diedit kembali.",
                                                    fontSize = 10.5.sp,
                                                    color = Color(0xFF1E40AF),
                                                    lineHeight = 14.sp
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { showArchivedAsnExpanded = !showArchivedAsnExpanded },
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.heightIn(min = 32.dp)
                                            ) {
                                                Text(
                                                    text = if (showArchivedAsnExpanded) "Tutup" else "Lihat (${deletedDefaultAsns.size})",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF1D4ED8)
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                if (!isSavingPermanentRoster) {
                                                    isSavingPermanentRoster = true
                                                    coroutineScope.launch {
                                                        val res = smartOfficerAuthRepo.restoreDefaultAsnRosterPermanently(
                                                            preserveExistingEdits = true
                                                        )
                                                        isSavingPermanentRoster = false
                                                        res.fold(
                                                            onSuccess = { (restored, cloudSynced) ->
                                                                rosterList = restored
                                                                showArchivedAsnExpanded = false
                                                                val syncInfo = if (cloudSynced) "Lokal & Cloud Firestore" else "Lokal"
                                                                Toast.makeText(
                                                                    context,
                                                                    "Seluruh ${restored.size} ASN berhasil dipulihkan & disimpan permanen ($syncInfo).",
                                                                    Toast.LENGTH_LONG
                                                                ).show()
                                                            },
                                                            onFailure = { err ->
                                                                Toast.makeText(
                                                                    context,
                                                                    err.message ?: "Gagal memulihkan daftar ASN.",
                                                                    Toast.LENGTH_LONG
                                                                ).show()
                                                            }
                                                        )
                                                    }
                                                }
                                            },
                                            enabled = !isSavingPermanentRoster,
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 38.dp)
                                                .testTag("btn_restore_save_all_deleted_asn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isSavingPermanentRoster) {
                                                    "Menyimpan Permanen ke Lokal & Cloud..."
                                                } else {
                                                    "Pulihkan & Simpan Permanen Semua (${deletedDefaultAsns.size} ASN)"
                                                },
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        if (showArchivedAsnExpanded) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                deletedDefaultAsns.forEach { deletedAsn ->
                                                    val isThisRestoring = restoringSingleNip == deletedAsn.nip
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color.White,
                                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDBEAFE)),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = deletedAsn.fullName,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = Color(0xFF0F172A)
                                                                )
                                                                Text(
                                                                    text = "NIP: ${deletedAsn.nip} • ${deletedAsn.role}",
                                                                    fontSize = 10.sp,
                                                                    color = Color(0xFF475569)
                                                                )
                                                            }
                                                            OutlinedButton(
                                                                onClick = {
                                                                    if (restoringSingleNip == null) {
                                                                        restoringSingleNip = deletedAsn.nip
                                                                        coroutineScope.launch {
                                                                            val res = smartOfficerAuthRepo.restoreSingleDeletedAsnPermanently(deletedAsn)
                                                                            restoringSingleNip = null
                                                                            res.fold(
                                                                                onSuccess = { (updatedRoster, _) ->
                                                                                    rosterList = updatedRoster
                                                                                    val cleanOffNip = deletedAsn.nip.trim().replace(Regex("[\\s\\-]+"), "")
                                                                                    val matchInDb = dbPersonnelList.firstOrNull {
                                                                                        it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanOffNip, ignoreCase = true)
                                                                                    }
                                                                                    editOriginalNip = cleanOffNip
                                                                                    editOfficerId = "officer_$cleanOffNip"
                                                                                    editRoomId = matchInDb?.id
                                                                                    editFullName = deletedAsn.fullName
                                                                                    editNip = cleanOffNip
                                                                                    editRole = deletedAsn.role
                                                                                    editUnit = deletedAsn.unit
                                                                                    editShift = deletedAsn.shift
                                                                                    editPhone = deletedAsn.phone
                                                                                    editCustomPin = ""
                                                                                    editError = null
                                                                                    rosterMode = 2
                                                                                    Toast.makeText(
                                                                                        context,
                                                                                        "ASN '${deletedAsn.fullName}' dipulihkan. Silakan edit & simpan.",
                                                                                        Toast.LENGTH_SHORT
                                                                                    ).show()
                                                                                },
                                                                                onFailure = { err ->
                                                                                    Toast.makeText(
                                                                                        context,
                                                                                        err.message ?: "Gagal memulihkan ASN.",
                                                                                        Toast.LENGTH_SHORT
                                                                                    ).show()
                                                                                }
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                enabled = !isThisRestoring && !isSavingPermanentRoster,
                                                                shape = RoundedCornerShape(6.dp),
                                                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 4.dp),
                                                                modifier = Modifier.heightIn(min = 30.dp)
                                                            ) {
                                                                Text(
                                                                    text = "Pulihkan & Edit",
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = Color(0xFF0284C7)
                                                                )
                                                            }
                                                            Button(
                                                                onClick = {
                                                                    if (restoringSingleNip == null) {
                                                                        restoringSingleNip = deletedAsn.nip
                                                                        coroutineScope.launch {
                                                                            val res = smartOfficerAuthRepo.restoreSingleDeletedAsnPermanently(deletedAsn)
                                                                            restoringSingleNip = null
                                                                            res.fold(
                                                                                onSuccess = { (updatedRoster, cloudSynced) ->
                                                                                    rosterList = updatedRoster
                                                                                    val syncLabel = if (cloudSynced) "Lokal & Cloud" else "Lokal"
                                                                                    Toast.makeText(
                                                                                        context,
                                                                                        "'${deletedAsn.fullName}' berhasil dipulihkan & disimpan permanen ($syncLabel).",
                                                                                        Toast.LENGTH_SHORT
                                                                                    ).show()
                                                                                },
                                                                                onFailure = { err ->
                                                                                    Toast.makeText(
                                                                                        context,
                                                                                        err.message ?: "Gagal memulihkan ASN.",
                                                                                        Toast.LENGTH_SHORT
                                                                                    ).show()
                                                                                }
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                enabled = !isThisRestoring && !isSavingPermanentRoster,
                                                                shape = RoundedCornerShape(6.dp),
                                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                modifier = Modifier.heightIn(min = 30.dp)
                                                            ) {
                                                                Text(
                                                                    text = if (isThisRestoring) "..." else "Simpan",
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Personil Cards
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (filteredList.isEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFF8FAFC),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            if (rosterList.isEmpty()) {
                                                Text(
                                                    text = "Belum Ada Personil Terdaftar",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.5.sp,
                                                    color = Color(0xFF334155)
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "Daftar personil Room Database masih bersih. Tekan tombol '+ Input' di atas untuk mendaftarkan Operator, Piket Siaga, Staff Logistik, atau Manajer Pusdalops PB.",
                                                    fontSize = 11.5.sp,
                                                    color = Color(0xFF64748B),
                                                    textAlign = TextAlign.Center,
                                                    lineHeight = 16.sp
                                                )
                                            } else {
                                                Text(
                                                    text = "Tidak Ada Personil yang Cocok",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.5.sp,
                                                    color = Color(0xFF334155)
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "Tidak ditemukan personil pada filter/pencarian ini dari total ${rosterList.size} personil terdaftar.",
                                                    fontSize = 11.5.sp,
                                                    color = Color(0xFF64748B),
                                                    textAlign = TextAlign.Center,
                                                    lineHeight = 16.sp
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))
                                                OutlinedButton(
                                                    onClick = {
                                                        selectedRoleTab = "Semua"
                                                        rosterSearchQuery = ""
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                                ) {
                                                    Text(
                                                        text = "Tampilkan Semua (${rosterList.size})",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    filteredList.forEach { off ->
                                        val (roleBg, roleColor) = com.example.data.local.OfficialAsnBpbdPersonnel.getRoleBadgeColor(off.role)
                                        val roleBorder = roleColor.copy(alpha = 0.35f)
                                        val roleIcon = when {
                                            OfficerRoles.isIcRole(off.role) -> Icons.Default.MilitaryTech
                                            OfficerRoles.isSkpdbRole(off.role) -> Icons.Default.Security
                                            off.role.contains("Pengawas", ignoreCase = true) || off.role.contains("Kalaksa", ignoreCase = true) -> Icons.Default.AdminPanelSettings
                                            off.role.contains("Sekretaris", ignoreCase = true) -> Icons.Default.AdminPanelSettings
                                            off.role.contains("Supervisor", ignoreCase = true) || off.role.contains("Kabid", ignoreCase = true) -> Icons.Default.Shield
                                            off.role.contains("Koord", ignoreCase = true) || off.role.contains("Administrasi", ignoreCase = true) -> Icons.Default.Badge
                                            off.role.contains("Manajer", ignoreCase = true) -> Icons.Default.AdminPanelSettings
                                            off.role.contains("Operator", ignoreCase = true) -> Icons.Default.HeadsetMic
                                            off.role.contains("Logistik", ignoreCase = true) || off.role.contains("TRC", ignoreCase = true) -> Icons.Default.DirectionsCar
                                            else -> Icons.Default.Badge
                                        }
                                        val roleBadgeLabel = off.role

                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White,
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = roleBg,
                                                        border = androidx.compose.foundation.BorderStroke(1.dp, roleBorder),
                                                        modifier = Modifier.size(36.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = roleIcon,
                                                                contentDescription = null,
                                                                tint = roleColor,
                                                                modifier = Modifier.size(19.dp)
                                                            )
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.width(10.dp))

                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = off.fullName,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF0F172A)
                                                        )
                                                        val nipLabel = if (off.nip.startsWith("TRC", ignoreCase = true)) "Reg TRC" else "NIP"
                                                        Text(
                                                            text = "$nipLabel: ${off.nip}",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color(0xFF334155)
                                                        )
                                                        Text(
                                                            text = "${off.unit} • ${off.shift}",
                                                            fontSize = 11.sp,
                                                            color = Color(0xFF64748B)
                                                        )
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.padding(top = 3.dp)
                                                        ) {
                                                            Surface(
                                                                shape = RoundedCornerShape(20.dp),
                                                                color = roleBg,
                                                                border = androidx.compose.foundation.BorderStroke(0.8.dp, roleBorder)
                                                            ) {
                                                                Text(
                                                                    text = roleBadgeLabel.uppercase(),
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = roleColor,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    softWrap = false
                                                                )
                                                            }
                                                            if (off.phone.isNotBlank()) {
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text(
                                                                    text = "📞 ${off.phone}",
                                                                    fontSize = 11.sp,
                                                                    color = Color(0xFF475569)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    // Edit button for Admin: membuka form Edit inline (mode 2) tanpa double-dialog
                                                    IconButton(
                                                        onClick = {
                                                            val cleanOffNip = off.nip.trim().replace(Regex("[\\s\\-]+"), "")
                                                            val matchInDb = dbPersonnelList.firstOrNull {
                                                                it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanOffNip, ignoreCase = true)
                                                            }
                                                            editOriginalNip = cleanOffNip
                                                            editOfficerId = off.id
                                                            editRoomId = matchInDb?.id
                                                            editFullName = matchInDb?.name ?: off.fullName
                                                            editNip = matchInDb?.nip ?: off.nip
                                                            editRole = matchInDb?.role ?: off.role
                                                            editUnit = matchInDb?.unit ?: off.unit
                                                            editShift = matchInDb?.shift ?: off.shift
                                                            editPhone = matchInDb?.phone ?: off.phone
                                                            editCustomPin = ""
                                                            editError = null
                                                            rosterMode = 2
                                                        },
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .testTag("edit_officer_btn")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Edit,
                                                            contentDescription = "Edit Personil",
                                                            tint = Color(0xFF0284C7),
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }

                                                    // Delete button for Admin: membuka konfirmasi hapus permanen (mutasi/pensiun/typo/maintenance)
                                                    IconButton(
                                                        onClick = {
                                                            officerPendingDeletion = off
                                                        },
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .testTag("delete_officer_btn")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Hapus Personil",
                                                            tint = Color(0xFFDC2626),
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(8.dp))

                                                // One-Click Admin Recovery Button: "Pulihkan Akses & Reset Sesi"
                                                val isCurrentlyRevokedOrBlocked = remember(off.nip, revokedNipsInSession, securitySessionsList) {
                                                    val cleanTarget = off.nip.trim().lowercase()
                                                    revokedNipsInSession.contains(cleanTarget) ||
                                                        securitySessionsList.any {
                                                            it.officerNip.trim().equals(cleanTarget, ignoreCase = true) && !it.accessGranted
                                                        }
                                                }
                                                OutlinedButton(
                                                    onClick = { restoringPersonnel = off },
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        containerColor = if (isCurrentlyRevokedOrBlocked) Color(0xFFFEF2F2) else Color(0xFFF0FDF4),
                                                        contentColor = if (isCurrentlyRevokedOrBlocked) Color(0xFFDC2626) else Color(0xFF15803D)
                                                    ),
                                                    border = androidx.compose.foundation.BorderStroke(
                                                        1.dp,
                                                        if (isCurrentlyRevokedOrBlocked) Color(0xFFFCA5A5) else Color(0xFF86EFAC)
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 36.dp)
                                                        .testTag("restore_access_officer_btn_${off.nip}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.VerifiedUser,
                                                        contentDescription = "Pulihkan Akses & Reset Sesi",
                                                        tint = if (isCurrentlyRevokedOrBlocked) Color(0xFFDC2626) else Color(0xFF15803D),
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = if (isCurrentlyRevokedOrBlocked) {
                                                            "Akses Dicabut/Diblokir • Pulihkan Akses & Reset Sesi"
                                                        } else {
                                                            "Pulihkan Akses & Reset Sesi"
                                                        },
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        lineHeight = 14.5.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Tombol Eksplisit: Simpan Permanen & Sinkronkan Daftar Aktif Saat Ini ke Lokal & Cloud
                            Button(
                                onClick = {
                                    if (!isSavingPermanentRoster) {
                                        isSavingPermanentRoster = true
                                        coroutineScope.launch {
                                            val saveRes = smartOfficerAuthRepo.saveAndSyncCurrentRosterPermanently(rosterList)
                                            isSavingPermanentRoster = false
                                            saveRes.fold(
                                                onSuccess = { (savedList, cloudSynced) ->
                                                    rosterList = savedList
                                                    val syncText = if (cloudSynced) "Lokal & Cloud Firestore" else "Database Lokal"
                                                    Toast.makeText(
                                                        context,
                                                        "Daftar ${savedList.size} personil berhasil dikunci & disimpan permanen ($syncText). Siap diedit kapan saja.",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                },
                                                onFailure = { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "Gagal menyimpan daftar personil.",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            )
                                        }
                                    }
                                },
                                enabled = !isSavingPermanentRoster && rosterList.isNotEmpty(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("btn_save_permanent_current_roster")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSavingPermanentRoster) {
                                        "Menyimpan & Menyinkronkan..."
                                    } else {
                                        "Simpan Permanen & Sinkronkan Daftar (${rosterList.size} Personil)"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 15.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Maintenance: Pulihkan Daftar Default ASN BPBD (dengan dialog konfirmasi)
                            OutlinedButton(
                                onClick = { showResetRosterConfirm = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("btn_reset_default_roster")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pulihkan Daftar Default ASN BPBD (Maintenance)",
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp
                                )
                            }

                        } else if (rosterMode == 1) {
                            // MODE 1: FORM INPUT PERSONIL BARU KE ROOM DATABASE & CLOUD
                            Text(
                                text = "Input data personil baru Pusdalops BPBD Kabupaten Mukomuko ke Room Database lokal. Wajib mengisi Nama Lengkap dan NIP ASN atau No. Registrasi TRC.",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 16.sp
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = inputFullName,
                                onValueChange = {
                                    inputFullName = it
                                    formError = null
                                },
                                label = { Text("Nama Petugas & Gelar *", fontSize = 11.sp) },
                                placeholder = { Text("Contoh: Ramdani Pratama, S.T.", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = formNextKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("personnel_input_name")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = inputNip,
                                onValueChange = {
                                    inputNip = it
                                    formError = null
                                },
                                label = { Text("NIP Pegawai ASN / No. Reg TRC *", fontSize = 11.sp) },
                                placeholder = { Text("Contoh: 19850101 201001 1 001 atau 123412", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = formNextKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("personnel_input_nip")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = inputInitialPin,
                                onValueChange = {
                                    inputInitialPin = it
                                    formError = null
                                },
                                label = { Text("PIN Login Awal (Opsional - Otomatis 6 Digit Terakhir NIP)", fontSize = 11.sp) },
                                placeholder = {
                                    Text(
                                        text = if (autoGeneratedPinPreview != "-") {
                                            "Otomatis: $autoGeneratedPinPreview (atau ketik PIN khusus min. 4 digit)"
                                        } else {
                                            "Kosongkan agar otomatis 6 digit terakhir NIP"
                                        },
                                        fontSize = 11.sp
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = formNextKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("personnel_input_initial_pin")
                            )

                            if (cleanPreviewNip.length >= 4) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF0FDF4),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "🔑 Kredensial Login Petugas: Nama '${inputFullName.trim().ifBlank { "..." }}' atau NIP '$cleanPreviewNip' • PIN Login: ${inputInitialPin.trim().ifBlank { autoGeneratedPinPreview }}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF166534),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Penugasan Kedinasan di Pusdalops:",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val roleChoices = listOf(
                                    Triple(OfficerRoles.PENGAWAS, "🏛️ Pengawas BPBD", "Pimpinan pengawasan siaga & koordinasi komando kebijakan bencana"),
                                    Triple(OfficerRoles.IC, "🚨 IC • Incident Commander (Tanggap Darurat)", "Penugasan komandan penanganan darurat saat status Tanggap Darurat aktif"),
                                    Triple(OfficerRoles.SKPDB, "🛡️ SKPDB (Tanggap Darurat)", "Penugasan Tim Sistem Komando Penanganan Darurat Bencana (Operasi, Perencanaan, Logistik, Admin)"),
                                    Triple(OfficerRoles.SEKRETARIS, "📑 Sekretaris", "Koordinasi kesekretariatan, administrasi umum, & tata kelola BPBD"),
                                    Triple(OfficerRoles.KABID_KL, "🚨 Kabid KL", "Kepala Bidang Kedaruratan dan Logistik penanggulangan bencana"),
                                    Triple(OfficerRoles.KABID_RR, "🏗️ Kabid RR", "Kepala Bidang Rehabilitasi dan Rekonstruksi pasca bencana"),
                                    Triple(OfficerRoles.MANAJER, "⭐ Manajer Pusdalops PB", "Kendali operasional, persetujuan laporan ke Kalaksa, & aktivasi Posko TD (Bab II.C.2)"),
                                    Triple(OfficerRoles.SUPERVISOR, "🛡️ Supervisor BPBD", "Pimpinan regu 4 Operator, evaluasi/penandatangan Laporan Harian Hal. 2 & serah terima piket (Bab II.C.3)"),
                                    Triple(OfficerRoles.KOORD_ADMINISTRASI, "📋 Koord. Administrasi", "Administrasi umum, SDM, keuangan, & jadwal piket 24/7 (3 shift normal / 2 darurat) (Bab II.C.2)"),
                                    Triple(OfficerRoles.OPERATOR, "🎧 Operator Pusdalops", "Pantau EWS/BMKG ke Log Book, cross-check, peta/DB, rawat TIK, siapkan Laporan & ajukan QR TTE (Bab II.C.4)"),
                                    Triple(OfficerRoles.PETUGAS_JAGA, "🛡️ Petugas Jaga Siaga / Piket", "Piket Posko Tanggap Darurat Bencana 24 Jam"),
                                    Triple(OfficerRoles.PETUGAS_LAPANGAN, "🚜 Staff Logistik / TRC", "Tim Reaksi Cepat evakuasi, penanganan lapangan & logistik")
                                )

                                roleChoices.forEach { (roleVal, roleTitle, roleDesc) ->
                                    val isSelected = inputRole == roleVal
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                                        border = androidx.compose.foundation.BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) Color(0xFF2563EB) else Color(0xFFE2E8F0)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { inputRole = roleVal }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = roleTitle,
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) Color(0xFF1D4ED8) else Color(0xFF1E293B)
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = roleDesc,
                                                    fontSize = 11.sp,
                                                    lineHeight = 15.sp,
                                                    color = Color(0xFF64748B)
                                                )
                                            }
                                            if (isSelected) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = Color(0xFF2563EB),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Preset Shift Baku (Perka BNPB 15/2012 Bab V.B: 3 Shift Normal / 2 Shift Darurat):",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF475569)
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(com.example.model.Perka15PusdalopsStandard.SHIFT_PRESETS_NORMAL_AND_EMERGENCY) { presetShift ->
                                    val isShiftSelected = inputShift.equals(presetShift, ignoreCase = true)
                                    FilterChip(
                                        selected = isShiftSelected,
                                        onClick = { inputShift = presetShift },
                                        label = { Text(presetShift, fontSize = 10.5.sp) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = inputShift,
                                    onValueChange = { inputShift = it },
                                    label = { Text("Regu / Shift", fontSize = 11.sp) },
                                    singleLine = true,
                                    keyboardOptions = formNextKeyboardOptions(),
                                    keyboardActions = rosterKeyboardActions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .formScrollPadding()
                                )
                                OutlinedTextField(
                                    value = inputUnit,
                                    onValueChange = { inputUnit = it },
                                    label = { Text("Unit / Satuan", fontSize = 11.sp) },
                                    singleLine = true,
                                    keyboardOptions = formNextKeyboardOptions(),
                                    keyboardActions = rosterKeyboardActions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .formScrollPadding()
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = inputPhone,
                                onValueChange = { inputPhone = it },
                                label = { Text("No. Kontak / Radio HT (Opsional)", fontSize = 11.sp) },
                                placeholder = { Text("Contoh: 0812-3456-7890 / Ch-117", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = formDoneKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                            )

                            if (formError != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = formError!!,
                                    color = Color(0xFFDC2626),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            // MODE 2: FORM EDIT DATA PERSONIL BPBD (KOREKSI TYPO NAMA/NIP, JABATAN, UNIT, SHIFT, PIN KHUSUS)
                            Text(
                                text = "Perbarui nama, NIP/No. Reg TRC, jabatan, unit, shift, kontak, atau tetapkan PIN khusus baru. Kosongkan kolom PIN agar PIN pribadi petugas tetap aman dan tidak berubah.",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 16.sp
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = editFullName,
                                onValueChange = {
                                    editFullName = it
                                    editError = null
                                },
                                label = { Text("Nama Lengkap & Gelar *", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = formNextKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("input_edit_personnel_name")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = editNip,
                                onValueChange = {
                                    editNip = it
                                    editError = null
                                },
                                label = { Text("NIP Pegawai ASN / No. Reg TRC *", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = formNextKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("input_edit_personnel_nip")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = editCustomPin,
                                onValueChange = {
                                    editCustomPin = it
                                    editError = null
                                },
                                label = { Text("PIN Khusus Baru (Opsional)", fontSize = 11.sp) },
                                placeholder = { Text("Kosongkan agar PIN petugas tetap aman (tidak berubah)", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = formNextKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("input_edit_personnel_pin")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Jabatan / Penugasan Kedinasan:",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            val editRolePresets = listOf(
                                OfficerRoles.PENGAWAS,
                                OfficerRoles.IC,
                                OfficerRoles.SKPDB,
                                OfficerRoles.SEKRETARIS,
                                OfficerRoles.KABID_KL,
                                OfficerRoles.KABID_RR,
                                OfficerRoles.MANAJER,
                                OfficerRoles.SUPERVISOR,
                                OfficerRoles.KOORD_ADMINISTRASI,
                                OfficerRoles.OPERATOR,
                                OfficerRoles.PETUGAS_JAGA,
                                OfficerRoles.PETUGAS_LAPANGAN
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(editRolePresets) { preset ->
                                    val selected = editRole.equals(preset, ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) OrangePrimary else Color(0xFFF1F5F9),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (selected) OrangePrimary else Color(0xFFCBD5E1)
                                        ),
                                        modifier = Modifier.clickable {
                                            editRole = preset
                                            editError = null
                                        }
                                    ) {
                                        Text(
                                            text = preset,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else Color(0xFF334155),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = editRole,
                                onValueChange = { editRole = it },
                                label = { Text("Jabatan / Peran", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = formNextKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("input_edit_personnel_role")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Preset Shift Baku (Perka BNPB 15/2012 Bab V.B):",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF475569)
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(com.example.model.Perka15PusdalopsStandard.SHIFT_PRESETS_NORMAL_AND_EMERGENCY) { presetShift ->
                                    val isShiftSelected = editShift.equals(presetShift, ignoreCase = true)
                                    FilterChip(
                                        selected = isShiftSelected,
                                        onClick = { editShift = presetShift },
                                        label = { Text(presetShift, fontSize = 10.5.sp) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = editShift,
                                    onValueChange = { editShift = it },
                                    label = { Text("Regu / Shift", fontSize = 11.sp) },
                                    singleLine = true,
                                    keyboardOptions = formNextKeyboardOptions(),
                                    keyboardActions = rosterKeyboardActions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .formScrollPadding()
                                        .testTag("input_edit_personnel_shift")
                                )
                                OutlinedTextField(
                                    value = editUnit,
                                    onValueChange = { editUnit = it },
                                    label = { Text("Unit / Satuan", fontSize = 11.sp) },
                                    singleLine = true,
                                    keyboardOptions = formNextKeyboardOptions(),
                                    keyboardActions = rosterKeyboardActions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .formScrollPadding()
                                        .testTag("input_edit_personnel_unit")
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = editPhone,
                                onValueChange = { editPhone = it },
                                label = { Text("Nomor HP / WhatsApp / Radio HT", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = formDoneKeyboardOptions(),
                                keyboardActions = rosterKeyboardActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .formScrollPadding()
                                    .testTag("input_edit_personnel_phone")
                            )

                            if (editError != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = editError!!,
                                    color = Color(0xFFDC2626),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(10.dp))

                    // Pinned Footer Actions (selalu tampil utuh, tidak ganda, dan seimbang)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (rosterMode) {
                            1 -> {
                                OutlinedButton(
                                    onClick = {
                                        rosterMode = 0
                                        formError = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                ) {
                                    Text(
                                        text = "Kembali ke Daftar",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = submitManualPersonnel,
                                    enabled = !isSavingPersonnel,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .heightIn(min = 44.dp)
                                        .testTag("btn_save_manual_personnel")
                                ) {
                                    Text(
                                        text = if (isSavingPersonnel) "Menyimpan..." else "Simpan Personil",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            2 -> {
                                OutlinedButton(
                                    onClick = {
                                        rosterMode = 0
                                        editError = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                ) {
                                    Text(
                                        text = "Batal",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = submitEditPersonnel,
                                    enabled = !isSavingEdit,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = OrangePrimary),
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .heightIn(min = 44.dp)
                                        .testTag("btn_save_edit_personnel")
                                ) {
                                    Text(
                                        text = if (isSavingEdit) "Menyimpan..." else "Simpan Perubahan",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            else -> {
                                Button(
                                    onClick = { showRosterDialog = false },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text("Selesai", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // DIALOG KONFIRMASI HAPUS PERSONIL PERMANEN OLEH ADMIN (MUTASI / PENSIUN / TYPO / MAINTENANCE)
    if (officerPendingDeletion != null) {
        val targetOff = officerPendingDeletion!!
        val deleteReasons = remember {
            listOf(
                "ASN Pindah Tugas / Mutasi",
                "Pensiun Tugas BPBD",
                "Koreksi Data / Typo",
                "Maintenance Aplikasi"
            )
        }
        var selectedDeleteReason by remember(targetOff) { mutableStateOf(deleteReasons.first()) }
        var isDeletingNow by remember(targetOff) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isDeletingNow) officerPendingDeletion = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = Color(0xFFDC2626)
                )
            },
            title = {
                Text(
                    text = "Hapus Personil Permanen?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Data personil berikut akan dihapus secara permanen dari direktori lokal & Cloud (tidak akan muncul kembali setelah sinkronisasi):",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFEF2F2),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = targetOff.fullName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF991B1B)
                            )
                            Text(
                                text = "NIP: ${targetOff.nip} • ${targetOff.role}",
                                fontSize = 11.5.sp,
                                color = Color(0xFF7F1D1D)
                            )
                        }
                    }
                    Text(
                        text = "Alasan Penghapusan (Audit Log):",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        deleteReasons.forEach { reason ->
                            val isSelected = selectedDeleteReason == reason
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFFFEE2E2) else Color(0xFFF8FAFC),
                                border = androidx.compose.foundation.BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) Color(0xFFDC2626) else Color(0xFFE2E8F0)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedDeleteReason = reason }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = reason,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) Color(0xFF991B1B) else Color(0xFF334155),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFFDC2626),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isDeletingNow) {
                            isDeletingNow = true
                            coroutineScope.launch {
                                val cleanTargetNip = targetOff.nip.trim().replace(Regex("[\\s\\-]+"), "")
                                val matchInDb = dbPersonnelList.firstOrNull {
                                    it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanTargetNip, ignoreCase = true)
                                }
                                val delRes = smartOfficerAuthRepo.deleteOfficerPermanently(
                                    nip = cleanTargetNip,
                                    officerId = targetOff.id,
                                    roomId = matchInDb?.id,
                                    fullName = targetOff.fullName,
                                    role = targetOff.role,
                                    shift = targetOff.shift,
                                    reason = selectedDeleteReason
                                )
                                isDeletingNow = false
                                officerPendingDeletion = null
                                delRes.fold(
                                    onSuccess = { cloudSynced ->
                                        rosterList = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            officerAuthManager.getOfficerRoster()
                                        }
                                        val syncSuffix = if (cloudSynced) " & Cloud Firestore" else " (lokal)"
                                        Toast.makeText(
                                            context,
                                            "Personil '${targetOff.fullName}' berhasil dihapus permanen$syncSuffix.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onFailure = { err ->
                                        Toast.makeText(
                                            context,
                                            err.message ?: "Gagal menghapus data personil.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                )
                            }
                        }
                    },
                    enabled = !isDeletingNow,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("btn_confirm_delete_officer")
                ) {
                    Text(if (isDeletingNow) "Menghapus..." else "Hapus Permanen")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { officerPendingDeletion = null },
                    enabled = !isDeletingNow
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // DIALOG KONFIRMASI PULIHKAN DAFTAR DEFAULT ASN BPBD (MAINTENANCE)
    if (showResetRosterConfirm) {
        var isResettingRoster by remember { mutableStateOf(false) }
        val officialAsnCount = com.example.data.local.OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.size
        AlertDialog(
            onDismissRequest = { if (!isResettingRoster) showResetRosterConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = Color(0xFF2563EB)
                )
            },
            title = {
                Text(
                    text = "Pulihkan & Simpan Daftar Default ASN?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "Tindakan maintenance ini akan memulihkan dan menyimpan secara permanen seluruh daftar resmi $officialAsnCount ASN BPBD Kabupaten Mukomuko (termasuk ASN yang sebelumnya dihapus) ke direktori Lokal & Cloud Firestore, serta tetap mempertahankan perubahan data yang pernah Anda edit.",
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isResettingRoster) {
                            isResettingRoster = true
                            coroutineScope.launch {
                                val restoreRes = smartOfficerAuthRepo.restoreDefaultAsnRosterPermanently(
                                    preserveExistingEdits = true
                                )
                                isResettingRoster = false
                                showResetRosterConfirm = false
                                restoreRes.fold(
                                    onSuccess = { (restoredList, cloudSynced) ->
                                        rosterList = restoredList
                                        val syncSuffix = if (cloudSynced) "ke Lokal & Cloud Firestore" else "ke Database Lokal"
                                        Toast.makeText(
                                            context,
                                            "Daftar default ASN BPBD berhasil dipulihkan & disimpan permanen (${restoredList.size} personil $syncSuffix).",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    },
                                    onFailure = { err ->
                                        Toast.makeText(
                                            context,
                                            err.message ?: "Gagal memulihkan daftar default ASN.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                )
                            }
                        }
                    },
                    enabled = !isResettingRoster,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    modifier = Modifier.testTag("btn_confirm_reset_default_roster")
                ) {
                    Text(if (isResettingRoster) "Memulihkan & Menyimpan..." else "Pulihkan & Simpan Permanen")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showResetRosterConfirm = false },
                    enabled = !isResettingRoster
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // DIALOG PULIHKAN AKSES SESI SATU KLIK DARI DIREKTORI PERSONIL (TANPA MERESET PIN)
    if (restoringPersonnel != null) {
        val targetOfficer = restoringPersonnel!!
        val cleanTargetNip = targetOfficer.nip.trim().replace(Regex("[\\s\\-]+"), "")
        var isRestoringSession by remember(targetOfficer) { mutableStateOf(false) }
        var restoreError by remember(targetOfficer) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                if (!isRestoringSession) {
                    restoringPersonnel = null
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "Pulihkan Akses Sesi",
                    tint = Color(0xFF15803D),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Pulihkan Akses Sesi Petugas",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF0FDF4),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = targetOfficer.fullName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "NIP: ${targetOfficer.nip} • ${targetOfficer.role}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF166534)
                            )
                        }
                    }

                    Text(
                        text = "Pemulihan ini membuka kembali akses perangkat/sesi yang diblokir atau dicabut tanpa mengubah maupun mereset PIN pribadi petugas.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )

                    Button(
                        onClick = {
                            if (isRestoringSession) return@Button
                            isRestoringSession = true
                            restoreError = null
                            coroutineScope.launch {
                                try {
                                    val normalizedTarget = cleanTargetNip.lowercase()
                                    revokedNipsInSession = revokedNipsInSession - normalizedTarget
                                    val res = securityManager.restoreAndVerifyOfficerSessionByAdmin(
                                        officerNip = cleanTargetNip,
                                        officerName = targetOfficer.fullName,
                                        officerRole = targetOfficer.role,
                                        adminName = officerName.ifBlank { "Admin Pusdalops" }
                                    )
                                    res.fold(
                                        onSuccess = { restoredSess ->
                                            securitySessionsList = listOf(restoredSess) + securitySessionsList.filterNot {
                                                it.officerNip.trim().equals(cleanTargetNip, ignoreCase = true)
                                            }
                                            loginActivitiesList = securityManager.fetchLoginActivities()
                                            isRestoringSession = false
                                            restoringPersonnel = null
                                            Toast.makeText(
                                                context,
                                                "Akses & sesi ${targetOfficer.fullName} (NIP: $cleanTargetNip) berhasil dipulihkan (PIN tetap aman). Petugas dapat langsung login kembali.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        },
                                        onFailure = { err ->
                                            isRestoringSession = false
                                            restoreError = err.message ?: "Gagal memulihkan akses sesi petugas."
                                        }
                                    )
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    isRestoringSession = false
                                    restoreError = e.localizedMessage ?: "Gagal memulihkan akses sesi."
                                }
                            }
                        },
                        enabled = !isRestoringSession,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_confirm_restore_session_only")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "Pulihkan Akses Sesi (PIN Tetap)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Aktifkan kembali sesi yang tercabut tanpa menyentuh PIN pribadi",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    if (isRestoringSession) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF15803D)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Menyinkronkan pemulihan akses ke Cloud Firestore...",
                                fontSize = 11.sp,
                                color = Color(0xFF15803D),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (restoreError != null) {
                        Text(
                            text = restoreError!!,
                            color = Color(0xFFDC2626),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(
                    onClick = { restoringPersonnel = null },
                    enabled = !isRestoringSession
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // FULL SCREEN DIALOG DATABASE EXPLORER (PENGATURAN SISTEM - KHUSUS TIER 1 MANAJER)
    if (hasVerifiedOfficerSession && showDatabaseExplorer && canAccessSystemSettings) {
        Dialog(
            onDismissRequest = { showDatabaseExplorer = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            DatabaseExplorerScreen(
                database = database,
                onClose = { showDatabaseExplorer = false }
            )
        }
    }

    // DIALOG KONFIRMASI HAPUS LAPORAN (KHUSUS TIER 1 MANAJER - FULL ACCESS)
    if (reportPendingDeletion != null && canDeleteReports) {
        val targetDelete = reportPendingDeletion!!
        AlertDialog(
            onDismissRequest = { reportPendingDeletion = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Hapus Laporan",
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Hapus Laporan Warga?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            },
            text = {
                Text(
                    text = "Akses Tier 1 (Manajer): Laporan #${targetDelete.id.takeLast(7)} (${targetDelete.disasterType} - Desa ${targetDelete.village}) akan dihapus permanen dari database lokal dan Cloud Firestore.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReport?.invoke(targetDelete.id)
                        Toast.makeText(
                            context,
                            "Laporan #${targetDelete.id.takeLast(7)} berhasil dihapus oleh Manajer $officerName.",
                            Toast.LENGTH_SHORT
                        ).show()
                        reportPendingDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("btn_confirm_delete_report")
                ) {
                    Text("Ya, Hapus Permanen", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { reportPendingDeletion = null }) {
                    Text("Batal", fontSize = 11.sp)
                }
            }
        )
    }

    // DIALOG KONFIRMASI TANDAI SEBAGAI HOAX (ALASAN WAJIB + JEJAK AUDIT NIP + OPSI BLOKIR PELAPOR)
    if (reportPendingHoax != null) {
        val targetHoax = reportPendingHoax!!
        HoaxReportConfirmationDialog(
            report = targetHoax,
            officerName = officerName,
            officerNip = officerBadgeId,
            officerRole = officerRole,
            isProcessing = isProcessingHoaxAction,
            onDismiss = { reportPendingHoax = null },
            onConfirmHoax = { hoaxReason, blockReporter, reverseVerification ->
                isProcessingHoaxAction = true
                coroutineScope.launch {
                    val outcome = com.example.security.CitizenHoaxBlockManager.recordHoaxAuditAndOptionalBlock(
                        context = context,
                        report = targetHoax,
                        hoaxReason = hoaxReason,
                        officerName = officerName,
                        officerNip = officerBadgeId,
                        officerRole = officerRole,
                        blockReporter = blockReporter,
                        reverseVerification = reverseVerification
                    )
                    if (onUpdateReportStatusAndNotes != null) {
                        onUpdateReportStatusAndNotes(
                            targetHoax.id,
                            com.example.model.CitizenReportStatusHelper.STATUS_HOAX,
                            outcome.formattedAuditNote
                        )
                    } else {
                        onUpdateReportStatus(
                            targetHoax.id,
                            com.example.model.CitizenReportStatusHelper.STATUS_HOAX
                        )
                    }
                    isProcessingHoaxAction = false
                    reportPendingHoax = null
                    val blockToastPart = if (outcome.reporterBlocked) {
                        " & perangkat/pelapor diblokir"
                    } else {
                        ""
                    }
                    Toast.makeText(
                        context,
                        "Laporan #${targetHoax.id.takeLast(7)} ditandai HOAX via Pembuktian Terbalik (${reverseVerification.authorityType}; Audit NIP $officerBadgeId tercatat$blockToastPart).",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    // FULL SCREEN DIALOG FORM LAPORAN HARIAN
    if (hasVerifiedOfficerSession && showFormLaporanHarian) {
        Dialog(
            onDismissRequest = { showFormLaporanHarian = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            FormLaporanHarianScreen(
                database = database,
                onClose = { showFormLaporanHarian = false },
                currentDistrict = currentDistrict,
                capSyncResult = capSyncResult,
                hydroAnomalySnapshot = hydroAnomalySnapshot,
                tmaObservations = tmaObservations,
                latestEarthquake = latestEarthquake,
                onOpenEOfficeWorkspace = {
                    showFormLaporanHarian = false
                    showEOfficeModule = true
                }
            )
        }
    }

    // DIALOG ARSIP BULANAN LAPORAN HARIAN (OTOMATIS PISAH PER TGL 1 + COVER + CETAK AUDIT)
    if (hasVerifiedOfficerSession && showMonthlyDailyArchiveDialog) {
        MonthlyDailyReportArchiveDialog(
            onDismiss = { showMonthlyDailyArchiveDialog = false }
        )
    }

    // DIALOG PILIHAN BAGIKAN LAPORAN SEBAGAI GAMBAR (JPG) KE WHATSAPP
    if (isOfficerLoggedIn && UserRole.canShareReportAsJpg(officerRole) && showShareJpgDialog) {
        ShareReportAsJpgDialog(
            reports = liveReports,
            officerName = officerName,
            officerNip = officerBadgeId,
            onDismiss = { showShareJpgDialog = false }
        )
    }

    // FULL SCREEN DIALOG MODUL PASCA BENCANA / DALA (KAJI CEPAT)
    if (hasVerifiedOfficerSession && showDalaModule) {
        Dialog(
            onDismissRequest = { showDalaModule = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            DalaAssessmentScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                onClose = { showDalaModule = false }
            )
        }
    }

    // FULL SCREEN DIALOG MODUL DOKUMENTASI LAPANGAN REAL-TIME
    if (hasVerifiedOfficerSession && showFieldDocModule) {
        Dialog(
            onDismissRequest = { showFieldDocModule = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B1220))
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF111C2E))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Dokumentasi Lapangan BPBD",
                        color = Color(0xFFF1F5F9),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    IconButton(
                        onClick = { showFieldDocModule = false },
                        modifier = Modifier.testTag("btn_close_field_doc_module")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Dokumentasi Lapangan",
                            tint = Color(0xFFF1F5F9)
                        )
                    }
                }
                com.example.ui.fielddoc.FieldDocPanel(
                    officerNip = officerBadgeId,
                    officerName = officerName,
                    officerRole = officerRole,
                    incidentId = "INCIDENT_AKTIF",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // FULL SCREEN DIALOG MODUL MANAJEMEN SHIFT PETUGAS PUSDALOPS
    if (hasVerifiedOfficerSession && showShiftModule) {
        Dialog(
            onDismissRequest = { showShiftModule = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B1220))
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF111C2E))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Shift Petugas Pusdalops",
                        color = Color(0xFFF1F5F9),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    IconButton(
                        onClick = { showShiftModule = false },
                        modifier = Modifier.testTag("btn_close_shift_module")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Manajemen Shift Petugas",
                            tint = Color(0xFFF1F5F9)
                        )
                    }
                }
                com.example.ui.shift.ShiftPanel(
                    officerNip = officerBadgeId,
                    officerName = officerName,
                    officerRole = officerRole,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // FULL SCREEN DIALOG MODUL PENDATAAN & KOORDINASI RELAWAN
    if (hasVerifiedOfficerSession && showVolunteerModule) {
        Dialog(
            onDismissRequest = { showVolunteerModule = false },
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
                onClose = { showVolunteerModule = false }
            )
        }
    }

    // FULL SCREEN DIALOG MODUL MANAJEMEN POSKO, PENGUNGSI, & LOGISTIK DARURAT (MASTER PRD)
    if (hasVerifiedOfficerSession && showPoskoLogisticsModule) {
        Dialog(
            onDismissRequest = { showPoskoLogisticsModule = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            PoskoLogisticsManagementScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                onClose = { showPoskoLogisticsModule = false }
            )
        }
    }

    // FULL SCREEN DIALOG MODUL KOMANDO INSIDEN, KAJI CEPAT TRC (PERKA BNPB 9/2008) & SURAT PENUGASAN KALAKSA
    if (hasVerifiedOfficerSession && showTrcCommandModule) {
        Dialog(
            onDismissRequest = { showTrcCommandModule = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val dialogWindow = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            androidx.compose.runtime.SideEffect {
                dialogWindow?.let { win ->
                    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(win, false)
                    win.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                    win.setLayout(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    win.addFlags(
                        android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                            android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    )
                    @Suppress("DEPRECATION")
                    win.clearFlags(
                        android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                            android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION or
                            android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    )
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                        win.attributes = win.attributes.apply {
                            layoutInDisplayCutoutMode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                            } else {
                                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                            }
                        }
                    }
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        win.isStatusBarContrastEnforced = false
                        win.isNavigationBarContrastEnforced = false
                    }
                    // Gunakan SOFT_INPUT_ADJUST_RESIZE pada seluruh versi Android agar WindowInsets.ime
                    // tetap terkirim penuh ke Dialog edge-to-edge (SOFT_INPUT_ADJUST_NOTHING menekan IME insets pada beberapa OEM).
                    @Suppress("DEPRECATION")
                    win.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                    @Suppress("DEPRECATION")
                    run {
                        win.statusBarColor = android.graphics.Color.TRANSPARENT
                        win.navigationBarColor = android.graphics.Color.TRANSPARENT
                    }
                    androidx.core.view.WindowCompat.getInsetsController(win, win.decorView)?.apply {
                        isAppearanceLightStatusBars = false
                        isAppearanceLightNavigationBars = false
                    }
                    win.setDimAmount(0f)
                }
            }
            TrcCommandAndRapidAssessmentScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                initialSubTab = pendingTrcSubTab,
                highlightIcInstructionId = pendingIcInstructionId,
                onOpenDalaModule = {
                    showTrcCommandModule = false
                    showDalaModule = true
                },
                onOpenPoskoLogisticsModule = {
                    showTrcCommandModule = false
                    showPoskoLogisticsModule = true
                },
                onClose = {
                    showTrcCommandModule = false
                    pendingTrcSubTab = 0
                    pendingIcInstructionId = null
                }
            )
        }
    }

    // FULL SCREEN DIALOG MODUL SIRENE OTORITAS BERLAPIS (FOUR-EYES PRINCIPLE — MASTER PRD BAB 4)
    if (hasVerifiedOfficerSession && showFourEyesSirenModule) {
        Dialog(
            onDismissRequest = { showFourEyesSirenModule = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            FourEyesSirenControlScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                onClose = { showFourEyesSirenModule = false }
            )
        }
    }

    // FULL SCREEN DIALOG MODUL KESEKRETARIATAN (E-OFFICE): SURAT MASUK, SURAT KELUAR & DISPOSISI
    if (hasVerifiedOfficerSession && showEOfficeModule) {
        Dialog(
            onDismissRequest = { showEOfficeModule = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            EOfficeSecretariatScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                currentDistrict = currentDistrict,
                onOpenKrbRtrwTab = onOpenKrbRtrwTab?.let { openTab ->
                    {
                        showEOfficeModule = false
                        openTab()
                    }
                },
                onClose = { showEOfficeModule = false }
            )
        }
    }

    // FULL SCREEN DIALOG KOTAK MASUK TTE (PEJABAT PENANDATANGAN)
    if (hasVerifiedOfficerSession && showTteInboxModule) {
        Dialog(
            onDismissRequest = {
                showTteInboxModule = false
                pendingAutoOpenTteRequestId = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            TteInboxScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                currentDistrict = currentDistrict,
                initialRequestId = pendingAutoOpenTteRequestId,
                onOpenKrbRtrwTab = onOpenKrbRtrwTab?.let { openTab ->
                    {
                        showTteInboxModule = false
                        pendingAutoOpenTteRequestId = null
                        openTab()
                    }
                },
                onClose = {
                    showTteInboxModule = false
                    pendingAutoOpenTteRequestId = null
                }
            )
        }
    }

    // POP-UP NOTIFIKASI REAL-TIME PEJABAT: DOKUMEN MENUNGGU TTE (Dikecualikan pada sesi login Admin)
    if (hasVerifiedOfficerSession &&
        !isAdminSessionForTteNotification &&
        pendingTteRequests.isNotEmpty() &&
        !dismissedTtePopupSession &&
        !showTteInboxModule &&
        !showEOfficeModule
    ) {
        val latestPending = pendingTteRequests.first()
        AlertDialog(
            onDismissRequest = { dismissedTtePopupSession = true },
            modifier = Modifier.testTag("dialog_popup_pending_tte"),
            icon = {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = "Notifikasi Dokumen Menunggu TTE",
                    tint = Color(0xFF059669),
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = "Permintaan TTE Masuk",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Anda memiliki ${pendingTteRequests.size} dokumen yang menunggu TTE.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Terbaru: ${latestPending.docTitle}\nPengaju: ${latestPending.requestedByName} (NIP. ${latestPending.requestedBy})",
                        fontSize = 11.5.sp,
                        color = Color(0xFF334155)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        dismissedTtePopupSession = true
                        showTteInboxModule = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_popup_open_tte_inbox")
                ) {
                    Text("Buka Kotak Masuk TTE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { dismissedTtePopupSession = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Nanti Saja", fontSize = 12.sp)
                }
            }
        )
    }

    // DIALOG UNDUH DAFTAR DATA SELURUH RELAWAN (SESI AKTIF: ARSIP, PELAPORAN BERJENJANG & PENGAKHIRAN PENANGGULANGAN BENCANA)
    if (showDownloadVolunteerArchiveDialog) {
        val archivePurposeOptions = remember {
            listOf(
                "Arsip & Pelaporan Berjenjang kepada Pihak Berkompeten",
                "Dokumentasi Kegiatan Pengakhiran Waktu Penanggulangan Bencana",
                "Arsip Gabungan Pelaporan Berjenjang & Dokumentasi Pasca Tanggap Darurat"
            )
        }
        var selectedArchivePurpose by remember { mutableStateOf(archivePurposeOptions.first()) }

        AlertDialog(
            onDismissRequest = { showDownloadVolunteerArchiveDialog = false },
            modifier = Modifier.testTag("dialog_download_volunteer_archive"),
            icon = {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0D9488),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = "Unduh Daftar Data Seluruh Relawan",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Dokumen ini memuat daftar lengkap seluruh relawan kebencanaan terdaftar (NIK KTP 16 digit, Organisasi, Keahlian, Lokasi Posko, Waktu Check-in/Check-out, & Nomor Surat Tugas) untuk keperluan arsip resmi, pelaporan berjenjang kepada pihak berkompeten, serta dokumentasi pengakhiran waktu penanggulangan bencana.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )

                    Text(
                        text = "Pilih Peruntukan Dokumen:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    archivePurposeOptions.forEachIndexed { idx, purpose ->
                        val isSelected = selectedArchivePurpose == purpose
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color(0xFFF0FDFA) else Color(0xFFF8FAFC),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) Color(0xFF0D9488) else Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedArchivePurpose = purpose }
                                .testTag("option_volunteer_archive_purpose_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.Assignment,
                                    contentDescription = null,
                                    tint = if (isSelected) Color(0xFF0D9488) else Color(0xFF64748B),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = purpose,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color(0xFF0F766E) else Color(0xFF334155)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val dialogMonthTag = remember {
                        java.text.SimpleDateFormat("yyyyMM", java.util.Locale.US).format(java.util.Date())
                    }
                    val dialogPurposeSlug = remember(selectedArchivePurpose) {
                        selectedArchivePurpose.take(18).uppercase(java.util.Locale.ROOT).replace(Regex("[^A-Z0-9]+"), "_")
                    }
                    val dialogDirectoryTteSpec = com.example.model.TteDocumentDraftSpec(
                        documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                            com.example.model.TteDocumentCategory.DIREKTORI_RELAWAN,
                            "${dialogMonthTag}_ALL_$dialogPurposeSlug"
                        ),
                        category = com.example.model.TteDocumentCategory.DIREKTORI_RELAWAN,
                        nomorSurat = "005/REL-DIR/BPBD-MMK/$dialogMonthTag",
                        docTitle = "Direktori Relawan Kebencanaan ($dialogMonthTag)",
                        perihal = "Arsip Direktori Relawan Kebencanaan ($selectedArchivePurpose)",
                        pengirimTujuan = "Pimpinan BPBD Kab. Mukomuko & Arsip Pelaporan Berjenjang",
                        generateDraftPdfFile = {
                            val allVols = try {
                                com.example.data.local.VolunteerDatabase.getInstance(context).volunteerDao().getAllVolunteersOnce()
                            } catch (_: Exception) {
                                emptyList()
                            }
                            com.example.util.VolunteerDirectoryExporter.generateDraftPdfFile(
                                context = context,
                                volunteers = allVols,
                                officerName = officerName,
                                officerNip = officerBadgeId,
                                officerRole = officerRole,
                                documentPurpose = selectedArchivePurpose
                            )
                        }
                    )
                    UniversalTteActionBar(
                        spec = dialogDirectoryTteSpec,
                        darkSurface = false,
                        compact = true
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val chosenPurpose = selectedArchivePurpose
                                showDownloadVolunteerArchiveDialog = false
                                coroutineScope.launch {
                                    com.example.util.VolunteerDirectoryExporter.exportAllVolunteersFromDbToPdf(
                                        context = context,
                                        officerName = officerName,
                                        officerNip = officerBadgeId,
                                        officerRole = officerRole,
                                        documentPurpose = chosenPurpose
                                    )
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("btn_dialog_export_all_volunteers_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Unduh PDF",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Button(
                            onClick = {
                                val chosenPurpose = selectedArchivePurpose
                                showDownloadVolunteerArchiveDialog = false
                                coroutineScope.launch {
                                    com.example.util.VolunteerDirectoryExporter.exportAllVolunteersFromDbToCsv(
                                        context = context,
                                        officerName = officerName,
                                        officerNip = officerBadgeId,
                                        officerRole = officerRole,
                                        documentPurpose = chosenPurpose
                                    )
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("btn_dialog_export_all_volunteers_csv")
                        ) {
                            Icon(
                                imageVector = Icons.Default.TableChart,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Unduh CSV (Excel)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { showDownloadVolunteerArchiveDialog = false }) {
                    Text("Tutup", fontSize = 11.5.sp)
                }
            }
        )
    }

    // 8. OFFICIAL OFFICER FOLLOW-UP & TRC PROOF OF WORK (FOTO BUKTI PENANGANAN) DIALOG
    if (noteEditingReport != null) {
        val activeRep = noteEditingReport!!
        var capturedRawBitmap by remember(activeRep.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
        var previewWatermarkedBitmap by remember(activeRep.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
        var uploadedProofPhotoUrl by remember(activeRep.id) { mutableStateOf<String?>(null) }
        var isUploadingProofPhoto by remember(activeRep.id) { mutableStateOf(false) }
        var isProcessingCapturedPhoto by remember(activeRep.id) { mutableStateOf(false) }
        var proofUploadStatusMessage by remember(activeRep.id) { mutableStateOf<String?>(null) }
        var proofUploadSuccess by remember(activeRep.id) { mutableStateOf(false) }
        var pendingTrcCameraFilePath by androidx.compose.runtime.saveable.rememberSaveable(activeRep.id) {
            mutableStateOf<String?>(null)
        }
        val pendingTrcCameraPrefs = remember(context) {
            context.applicationContext.getSharedPreferences("sipagar_trc_camera_state", Context.MODE_PRIVATE)
        }

        val hasVerifiedProofInDialog = remember(
            activeRep.photoUri,
            activeRep.proofPhotoUri,
            activeRep.additionalNotes,
            followUpNoteText,
            uploadedProofPhotoUrl
        ) {
            com.example.util.ImageUtils.hasVerifiedTrcProofPhoto(
                photoUri = activeRep.photoUri,
                additionalNotes = followUpNoteText.ifBlank { activeRep.additionalNotes },
                sessionUploadedUri = uploadedProofPhotoUrl,
                proofPhotoUri = activeRep.proofPhotoUri
            )
        }

        val prepareWatermarkedPreview: (android.graphics.Bitmap) -> Unit = { rawBmp ->
            capturedRawBitmap = rawBmp
            val sdf = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", java.util.Locale.forLanguageTag("id-ID"))
            val handlingTimeStr = sdf.format(java.util.Date())
            previewWatermarkedBitmap = com.example.util.ImageUtils.renderTrcProofWatermarkOnBitmap(
                source = rawBmp,
                latitude = activeRep.latitude,
                longitude = activeRep.longitude,
                handlingTime = handlingTimeStr,
                officerName = officerName,
                officerNip = officerBadgeId,
                locationLabel = "${activeRep.village}, Kec. ${activeRep.district}"
            )
            proofUploadStatusMessage = "Foto Full HD 1080p berhasil dipotret & diberi Watermark otomatis (GPS, Waktu, Nama Petugas). Tekan 'Upload' untuk menyimpan ke server."
            proofUploadSuccess = false
        }

        // Fallback launcher hanya jika perangkat tidak mendukung FileProvider URI
        val trcCameraPreviewFallbackLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.TakePicturePreview()
        ) { bmp ->
            val effectiveBmp = bmp ?: com.example.util.ImageUtils.createFieldDocumentationBaseBitmap(
                disasterType = activeRep.disasterType,
                locationLabel = "${activeRep.village}, Kec. ${activeRep.district}"
            )
            prepareWatermarkedPreview(effectiveBmp)
        }

        // Primary Full-Resolution 1080p Camera launcher (TakePicture via FileProvider -> persistent filesDir)
        val trcCameraLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.TakePicture()
        ) { success: Boolean ->
            val capturedPath = pendingTrcCameraFilePath
                ?: pendingTrcCameraPrefs.getString("pending_trc_camera_file_path", null)
            pendingTrcCameraFilePath = null
            pendingTrcCameraPrefs.edit().remove("pending_trc_camera_file_path").apply()

            if (success && !capturedPath.isNullOrBlank()) {
                isProcessingCapturedPhoto = true
                proofUploadStatusMessage = "Memproses foto resolusi Full HD 1080p & menanamkan watermark GPS TRC..."
                val sdf = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", java.util.Locale.forLanguageTag("id-ID"))
                val handlingTimeStr = sdf.format(java.util.Date())
                val snapLat = activeRep.latitude
                val snapLon = activeRep.longitude
                val snapLoc = "${activeRep.village}, Kec. ${activeRep.district}"
                val snapOfficerName = officerName
                val snapOfficerNip = officerBadgeId

                coroutineScope.launch {
                    val processed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val fullResBitmap = com.example.util.ImageUtils.decodeCapturedFileSafely(
                            filePath = capturedPath,
                            maxDimension = com.example.util.ImageUtils.OPTIMAL_MAX_DIMENSION
                        ) ?: return@withContext null
                        val watermarkedBitmap = com.example.util.ImageUtils.renderTrcProofWatermarkOnBitmap(
                            source = fullResBitmap,
                            latitude = snapLat,
                            longitude = snapLon,
                            handlingTime = handlingTimeStr,
                            officerName = snapOfficerName,
                            officerNip = snapOfficerNip,
                            locationLabel = snapLoc
                        )
                        try {
                            val outFile = java.io.File(capturedPath)
                            java.io.FileOutputStream(outFile).use { out ->
                                watermarkedBitmap.compress(
                                    android.graphics.Bitmap.CompressFormat.JPEG,
                                    com.example.util.ImageUtils.OPTIMAL_JPEG_QUALITY,
                                    out
                                )
                            }
                        } catch (_: Exception) {
                        }
                        fullResBitmap to watermarkedBitmap
                    }
                    isProcessingCapturedPhoto = false
                    if (processed != null) {
                        capturedRawBitmap = processed.first
                        previewWatermarkedBitmap = processed.second
                        proofUploadStatusMessage = "Foto Full HD 1080p (${processed.second.width}×${processed.second.height} px) berhasil dipotret & diberi Watermark TRC. Tekan 'Upload' untuk menyimpan ke server."
                        proofUploadSuccess = false
                    } else {
                        Toast.makeText(
                            context,
                            "Gagal membaca hasil foto kamera 1080p, silakan ulangi pemotretan.",
                            Toast.LENGTH_SHORT
                        ).show()
                        proofUploadStatusMessage = "Gagal membaca hasil foto kamera. Silakan ulangi."
                    }
                }
            }
        }

        val launchTrcLiveCamera: () -> Unit = {
            try {
                val photoFile = com.example.util.ImageUtils.createPersistentReportPhotoFile(context)
                val contentUri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    photoFile
                )
                pendingTrcCameraFilePath = photoFile.absolutePath
                pendingTrcCameraPrefs.edit()
                    .putString("pending_trc_camera_file_path", photoFile.absolutePath)
                    .commit()
                trcCameraLauncher.launch(contentUri)
            } catch (_: Exception) {
                pendingTrcCameraFilePath = null
                pendingTrcCameraPrefs.edit().remove("pending_trc_camera_file_path").apply()
                trcCameraPreviewFallbackLauncher.launch(null)
            }
        }

        val trcCameraPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                launchTrcLiveCamera()
            } else {
                Toast.makeText(
                    context,
                    "Izin kamera diperlukan untuk mengambil Foto Bukti Penanganan TRC resolusi HD 1080p.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        val performUploadTrcProofPhoto: () -> Unit = {
            val sourceBmp = capturedRawBitmap ?: com.example.util.ImageUtils.createFieldDocumentationBaseBitmap(
                disasterType = activeRep.disasterType,
                locationLabel = "${activeRep.village}, Kec. ${activeRep.district}"
            )
            if (!isUploadingProofPhoto) {
                isUploadingProofPhoto = true
                proofUploadStatusMessage = "Sedang mengunggah Foto Bukti Penanganan TRC ke Cloud Storage... Jangan menutup aplikasi hingga muncul pesan 'Berhasil'."
                proofUploadSuccess = false
                coroutineScope.launch {
                    val uploadRes = com.example.util.ImageUtils.processAndUploadTrcProofPhoto(
                        context = context,
                        rawBitmap = sourceBmp,
                        reportId = activeRep.id,
                        latitude = activeRep.latitude,
                        longitude = activeRep.longitude,
                        locationLabel = "${activeRep.village}, Kec. ${activeRep.district}",
                        officerName = officerName,
                        officerNip = officerBadgeId,
                        existingNotes = followUpNoteText.ifBlank { activeRep.additionalNotes }
                    )
                    previewWatermarkedBitmap = uploadRes.watermarkedBitmap
                    if (uploadRes.success) {
                        uploadedProofPhotoUrl = uploadRes.uploadedPhotoUrl
                        followUpNoteText = uploadRes.updatedNotes
                        proofUploadSuccess = true
                        proofUploadStatusMessage = uploadRes.message

                        // Persist immediately to local Room / Sandbox & Cloud Firestore `citizen_disaster_reports`
                        val currentEffectiveStatus = com.example.model.CitizenReportStatusHelper.normalizeStatus(
                            followUpStatusTarget.ifBlank { activeRep.status }
                        )
                        val db = com.example.data.local.AppDatabase.getDatabase(context)
                        val repo = com.example.data.repository.WeatherRepository(db.weatherDao())
                        repo.updateCitizenReportStatusAndNotes(
                            reportId = activeRep.id,
                            newStatus = currentEffectiveStatus,
                            notes = uploadRes.updatedNotes,
                            officerName = officerName,
                            officerNip = officerBadgeId,
                            officerRole = officerRole,
                            proofPhotoUri = uploadRes.uploadedPhotoUrl
                        )
                        Toast.makeText(
                            context,
                            "Berhasil! Foto Bukti Penanganan TRC tersimpan di citizen_disaster_reports. Tombol 'Selesai' kini aktif.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        proofUploadSuccess = false
                        proofUploadStatusMessage = uploadRes.message
                        Toast.makeText(context, uploadRes.message, Toast.LENGTH_LONG).show()
                    }
                    isUploadingProofPhoto = false
                }
            }
        }

        val isTargetSelesai = followUpStatusTarget.equals("Selesai", ignoreCase = true)
        val canSaveDialog = !isUploadingProofPhoto && (!isTargetSelesai || hasVerifiedProofInDialog)

        AlertDialog(
            onDismissRequest = { if (!isUploadingProofPhoto) noteEditingReport = null },
            icon = {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF15803D),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Assignment,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = "Bukti Penanganan (Proof of Work) & Log TRC",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                val followUpKeyboardActions = rememberFormKeyboardActions()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Laporan: #${activeRep.id.takeLast(7)} • ${activeRep.disasterType}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF15803D)
                    )
                    Text(
                        text = "Lokasi: ${activeRep.village}, Kec. ${activeRep.district} • GPS: ${
                            String.format(java.util.Locale.US, "%.5f, %.5f", activeRep.latitude, activeRep.longitude)
                        }",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // =========================================================================
                    // SEKSI BUKTI PENANGANAN TRC (PROOF OF WORK) - SOP BAB 2.2.B & BAB 3.3
                    // =========================================================================
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (hasVerifiedProofInDialog) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (hasVerifiedProofInDialog) Color(0xFF10B981) else Color(0xFFF59E0B)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (hasVerifiedProofInDialog) Icons.Default.Verified else Icons.Default.PhotoCamera,
                                    contentDescription = null,
                                    tint = if (hasVerifiedProofInDialog) Color(0xFF059669) else Color(0xFFD97706),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "1. Bukti Penanganan Lapangan (Proof of Work)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (hasVerifiedProofInDialog) Color(0xFF065F46) else Color(0xFF92400E)
                                )
                            }

                            Text(
                                text = "Foto 1 (Bukti GPS dari Warga) tetap tersimpan utuh. Foto Bukti Penanganan TRC di bawah ini disimpan terpisah sebagai Foto ke-2 (Work of Proof) ber-Watermark GPS, Waktu & Nama Petugas.",
                                fontSize = 10.sp,
                                lineHeight = 13.5.sp,
                                color = Color(0xFF334155)
                            )

                            if (previewWatermarkedBitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 150.dp, max = 230.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF0F172A))
                                        .border(1.dp, Color(0xFF10B981), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    androidx.compose.foundation.Image(
                                        bitmap = previewWatermarkedBitmap!!.asImageBitmap(),
                                        contentDescription = "Pratinjau Foto Bukti Penanganan TRC Ber-Watermark",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 150.dp, max = 230.dp)
                                            .testTag("img_trc_proof_watermark_preview")
                                    )
                                }
                            }

                            if (isUploadingProofPhoto) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .testTag("trc_proof_uploading_indicator")
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFFD97706)
                                    )
                                    Text(
                                        text = "Sedang mengunggah ke Cloud Storage... Jangan menutup aplikasi.",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB45309)
                                    )
                                }
                            }

                            if (!proofUploadStatusMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (proofUploadSuccess || hasVerifiedProofInDialog) Color(0xFFD1FAE5) else Color(0xFFFEF3C7),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = proofUploadStatusMessage!!,
                                        fontSize = 10.sp,
                                        lineHeight = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (proofUploadSuccess || hasVerifiedProofInDialog) Color(0xFF065F46) else Color(0xFF92400E),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cameraGranted = androidx.core.content.ContextCompat.checkSelfPermission(
                                            context,
                                            android.Manifest.permission.CAMERA
                                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                        if (cameraGranted) {
                                            launchTrcLiveCamera()
                                        } else {
                                            trcCameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                                        }
                                    },
                                    enabled = !isUploadingProofPhoto && !isProcessingCapturedPhoto,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 38.dp)
                                        .testTag("btn_dialog_capture_trc_proof_camera")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoCamera,
                                        contentDescription = "Ambil Foto Bukti Penanganan",
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Ambil Foto Bukti",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = performUploadTrcProofPhoto,
                                    enabled = !isUploadingProofPhoto && !isProcessingCapturedPhoto,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (hasVerifiedProofInDialog) Color(0xFF059669) else Color(0xFFD97706)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 38.dp)
                                        .testTag("btn_dialog_upload_trc_proof_photo")
                                ) {
                                    Icon(
                                        imageVector = if (hasVerifiedProofInDialog) Icons.Default.CheckCircle else Icons.Default.CloudUpload,
                                        contentDescription = "Upload Bukti Penanganan TRC",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (hasVerifiedProofInDialog) "Ter-upload (Ulang)" else "Upload",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "2. Ubah Status Operasional:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val allowedStatuses = if (canValidateReports) {
                        listOf("Diproses", "Divalidasi", "Selesai")
                    } else {
                        listOf("Diproses")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allowedStatuses.forEach { st ->
                            val isSelesaiChip = st.equals("Selesai", ignoreCase = true)
                            val isChipLocked = isSelesaiChip && !hasVerifiedProofInDialog
                            val isSel = followUpStatusTarget.equals(st, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    isChipLocked -> Color(0xFFE2E8F0)
                                    isSel -> Color(0xFF15803D)
                                    else -> Color(0xFFF1F5F9)
                                },
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSel && !isChipLocked) Color(0xFF15803D) else Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        if (isChipLocked) {
                                            Toast.makeText(
                                                context,
                                                "Validasi Keras SOP TRC: Ambil & Upload Foto Bukti Penanganan terlebih dahulu untuk memilih status 'Selesai'.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            followUpStatusTarget = st
                                        }
                                    }
                            ) {
                                Text(
                                    text = if (isChipLocked) "🔒 Selesai" else st,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isChipLocked -> Color(0xFF94A3B8)
                                        isSel -> Color.White
                                        else -> Color(0xFF334155)
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "3. Catatan Tindak Lanjut Personel TRC:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = followUpNoteText,
                        onValueChange = { followUpNoteText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(105.dp)
                            .formScrollPadding(),
                        keyboardOptions = formDoneKeyboardOptions(),
                        keyboardActions = followUpKeyboardActions,
                        placeholder = {
                            Text(
                                "Contoh: Regu TRC Posko Ipuh diterjunkan dengan 2 perahu karet & 1 unit genset. Logistik sembako disalurkan ke posko darurat balai desa.",
                                fontSize = 11.sp
                            )
                        },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalStatus = com.example.model.CitizenReportStatusHelper.normalizeStatus(
                            followUpStatusTarget.ifBlank { activeRep.status }
                        )
                        if (finalStatus.equals("Selesai", ignoreCase = true) && !hasVerifiedProofInDialog) {
                            Toast.makeText(
                                context,
                                "Validasi Keras SOP TRC: Wajib mengunggah Foto Bukti Penanganan sebelum menutup laporan menjadi 'Selesai'.",
                                Toast.LENGTH_LONG
                            ).show()
                            return@Button
                        }
                        val finalNote = followUpNoteText.trim()
                        if (!uploadedProofPhotoUrl.isNullOrBlank()) {
                            coroutineScope.launch {
                                val db = com.example.data.local.AppDatabase.getDatabase(context)
                                val repo = com.example.data.repository.WeatherRepository(db.weatherDao())
                                repo.updateCitizenReportStatusAndNotes(
                                    reportId = activeRep.id,
                                    newStatus = finalStatus,
                                    notes = finalNote,
                                    officerName = officerName,
                                    officerNip = officerBadgeId,
                                    officerRole = officerRole,
                                    proofPhotoUri = uploadedProofPhotoUrl
                                )
                            }
                        } else if (onUpdateReportStatusAndNotes != null) {
                            onUpdateReportStatusAndNotes(activeRep.id, finalStatus, finalNote)
                        } else {
                            onUpdateReportStatus(activeRep.id, finalStatus)
                        }
                        Toast.makeText(
                            context,
                            "Log tindak lanjut tersimpan resmi oleh $officerName (NIP. $officerBadgeId)",
                            Toast.LENGTH_SHORT
                        ).show()
                        noteEditingReport = null
                    },
                    enabled = canSaveDialog,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D))
                ) {
                    Text("Simpan Tindak Lanjut", fontSize = 11.sp)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { if (!isUploadingProofPhoto) noteEditingReport = null },
                    enabled = !isUploadingProofPhoto
                ) {
                    Text("Batal", fontSize = 11.sp)
                }
            }
        )
    }

    if (slaDialogMode != "NONE" && activeSlaReport != null) {
        val delegatedMandate = if (slaDialogMode == "DELEGATED") activeSlaMandate else null
        AlertDialog(
            onDismissRequest = { /* Wajib diisi, tidak dapat ditutup */ },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            title = {
                Text(
                    text = "TANGGAPAN WAJIB KALAKSA",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB91C1C)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (delegatedMandate != null) {
                        val endHour = remember(delegatedMandate.expiresAt) {
                            java.text.SimpleDateFormat("HH:mm 'WIB' (dd MMM)", java.util.Locale.forLanguageTag("id-ID"))
                                .format(java.util.Date(delegatedMandate.expiresAt))
                        }
                        Surface(
                            color = Color(0xFFFFF7ED),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEA580C)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Didelegasikan oleh Kalaksa ${delegatedMandate.delegatorName} — Mandat ${delegatedMandate.mandateId}, berlaku s.d. $endHour",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF9A3412),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Text(
                        text = "${overdueSlaReports.size} laporan warga melewati SLA 25 menit sejak diterima hingga SPT terbit.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(overdueSlaReports, key = { it.id }) { item ->
                            FilterChip(
                                selected = item.id == activeSlaReport.id,
                                onClick = {
                                    selectedSlaReportId = item.id
                                    kalaksaReasonInput = ""
                                },
                                label = { Text("${item.disasterType} #${item.id.takeLast(5)}") }
                            )
                        }
                    }
                    Text(
                        text = "Lokasi: Desa ${activeSlaReport.village}, Kec. ${activeSlaReport.district}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = kalaksaReasonInput,
                        onValueChange = { kalaksaReasonInput = it },
                        label = { Text("Alasan Keterlambatan SLA (Wajib min. 10 karakter)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val trimmed = kalaksaReasonInput.trim()
                Button(
                    enabled = !isSavingKalaksaReason && trimmed.length >= 10,
                    onClick = {
                        val isAuthorizedDirect = officerRole.trim().lowercase() in allowedSlaRoles
                        val isAuthorizedDelegated = delegatedMandate != null &&
                            officerBadgeId.trim().equals(delegatedMandate.delegateNip.trim(), ignoreCase = true) &&
                            delegatedMandate.scope.contains("SLA_REASON", ignoreCase = true) &&
                            delegatedMandate.expiresAt > System.currentTimeMillis()
                        if (!isAuthorizedDirect && !isAuthorizedDelegated) return@Button
                        val targetId = activeSlaReport.id
                        val now = System.currentTimeMillis()
                        val actingNip = officerBadgeId.trim()
                        val effectiveKalaksaNip = delegatedMandate?.delegatorNip ?: actingNip
                        val effectiveDelegationId = delegatedMandate?.mandateId
                        isSavingKalaksaReason = true
                        coroutineScope.launch(Dispatchers.IO) {
                            slaDao.updateKalaksaReason(
                                reportId = targetId,
                                reason = trimmed,
                                now = now,
                                nip = effectiveKalaksaNip,
                                slaActedByNip = actingNip,
                                slaDelegationId = effectiveDelegationId
                            )
                            if (!isDemoSessionActive && !isSandboxModeActive) {
                                runCatching {
                                    val payload = mutableMapOf<String, Any>(
                                        "kalaksaReason" to trimmed,
                                        "kalaksaReasonAt" to now,
                                        "kalaksaNip" to effectiveKalaksaNip,
                                        "slaActedByNip" to actingNip,
                                        "handledByOfficerRole" to officerRole.trim(),
                                        "updatedAt" to now
                                    )
                                    effectiveDelegationId?.let { payload["slaDelegationId"] = it }
                                    com.example.data.local.FirestoreHelper.getFirestoreOrThrow(context).getOrNull()
                                        ?.collection("citizen_disaster_reports")
                                        ?.document(targetId)
                                        ?.set(payload, com.google.firebase.firestore.SetOptions.merge())
                                }
                            }
                            withContext(Dispatchers.Main) {
                                kalaksaReasonInput = ""
                                selectedSlaReportId = null
                                isSavingKalaksaReason = false
                            }
                        }
                    }
                ) {
                    Text("Kirim Tanggapan")
                }
            }
        )
    }
}







