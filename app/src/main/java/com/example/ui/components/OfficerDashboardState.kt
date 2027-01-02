package com.example.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.example.data.api.BmkgNowcastingCapSyncResult
import com.example.data.api.HydrometeorologyAnomalySnapshot
import com.example.data.auth.AuthManager
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.local.Personnel
import com.example.data.local.SlaDelegationMandateEntity
import com.example.data.repository.EOfficeRepository
import com.example.data.repository.PersonnelRepository
import com.example.data.repository.SmartOfficerAuthRepository
import com.example.data.repository.TmaObservationRecord
import com.example.data.repository.TteApprovalRepository
import com.example.data.sync.DeviceHeartbeat
import com.example.data.sync.IntegrityCheckResult
import com.example.data.sync.SyncController
import com.example.model.BmkgEarthquake
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReportStatusHelper
import com.example.model.District
import com.example.model.SignatureRequestRecord
import com.example.security.AdminAccessSecurityManager
import com.example.security.DeviceSecuritySession
import com.example.security.OfficerLoginActivity
import com.example.security.SecurityManager
import com.example.util.DisasterTriageNotificationManager
import com.example.util.DisplayScaleLockHelper
import com.example.util.MonthlyDailyReportArchiveManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

/**
 * State holder & dependency container for OfficerDashboardConsoleView.
 * Extracting remember'd state out of the root composable keeps JVM bytecode,
 * local registers, and operand stack depth well below ART DexVerifier limits.
 */
@Stable
internal class OfficerDashboardState(
    context: Context
) {
    val officerAuthManager = OfficerAuthManager(context)
    val database = AppDatabase.getInstance(context)
    val personnelRepository = PersonnelRepository(database.personnelDao())
    val smartOfficerAuthRepo = SmartOfficerAuthRepository(context)
    val syncController = SyncController.getInstance(context, database)
    val securityManager = SecurityManager.getInstance(context)
    val tteApprovalRepo = TteApprovalRepository.getInstance(context)
    val slaDelegationDao = database.slaDelegationDao()
    val slaDao = database.weatherDao()
    val realtimeNewReportDetector = OfficerRealtimeNewReportDetector.sharedSessionDetector
    val hostDashboardActivity = DisplayScaleLockHelper.findActivity(context)

    val allowedSlaRoles = setOf(
        "kalaksa", "manajer", "manajer pusdalops", "kepala pelaksana", "pengawas bpbd"
    )
    val knownOfficialNips: List<String> =
        OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.map { it.nip.trim() }.filter { it.isNotBlank() }
    val categoryOptions: List<String> = listOf(
        "Semua Kategori", "Banjir", "Cuaca Ekstrem", "Keamanan Pesisir",
        "Gempa Bumi", "Tanah Longsor", "Pohon Tumbang", "Kebakaran Hutan/Lahan", "Lainnya"
    )
    val districtOptions: List<String> = listOf("Semua Kecamatan") + listOf(
        "Kota Mukomuko", "Ipuh", "Teramang Jaya", "Penarik", "Lubuk Pinang",
        "Pondok Suguh", "Air Dikit", "Selagan Raya", "XIV Koto", "Malin Deman",
        "V Koto", "Teras Terunjam", "Sungai Rumbai", "Air Rami", "Air Manjunto"
    )
    val lastSecuritySyncMs = AtomicLong(0L)

    // Tab & filtering state
    var dashboardSubTab by mutableIntStateOf(0)
    var searchQuery by mutableStateOf("")
    var debouncedSearchQuery by mutableStateOf("")
    var selectedStatusFilter by mutableStateOf("Semua")
    var selectedCategoryFilter by mutableStateOf("Semua Kategori")
    var selectedDistrictFilter by mutableStateOf("Semua Kecamatan")
    var isDistrictDropdownExpanded by mutableStateOf(false)
    var onlyWithCasualties by mutableStateOf(false)

    // Report action / alert / map state
    var reportPendingDeletion by mutableStateOf<CitizenDisasterReport?>(null)
    var reportPendingHoax by mutableStateOf<CitizenDisasterReport?>(null)
    var isProcessingHoaxAction by mutableStateOf(false)
    var unacknowledgedAlertQueue by mutableStateOf(realtimeNewReportDetector.getUnacknowledgedAlerts())
    var activeRealtimeAlertReport by mutableStateOf(unacknowledgedAlertQueue.firstOrNull())
    var realtimeCloudReports by mutableStateOf<List<CitizenDisasterReport>>(emptyList())
    var pinnedReportForMap by mutableStateOf<CitizenDisasterReport?>(null)

    // Follow-up note & PIN / Admin Auth dialog state
    var noteEditingReport by mutableStateOf<CitizenDisasterReport?>(null)
    var followUpNoteText by mutableStateOf("")
    var followUpStatusTarget by mutableStateOf("")
    var showChangePinDialog by mutableStateOf(false)
    var isAdminAuthDialogVisible by mutableStateOf(false)
    var adminAuthActionTitle by mutableStateOf("")
    var pendingAdminAction by mutableStateOf<(() -> Unit)?>(null)

    // SLA state
    var slaNowMs by mutableStateOf(System.currentTimeMillis())
    var selectedSlaReportId by mutableStateOf<String?>(null)
    var kalaksaReasonInput by mutableStateOf("")
    var isSavingKalaksaReason by mutableStateOf(false)

    // Module overlay flags
    var showDatabaseExplorer by mutableStateOf(false)
    var showFormLaporanHarian by mutableStateOf(false)
    var showDalaModule by mutableStateOf(false)
    var showShiftModule by mutableStateOf(false)
    var showVolunteerModule by mutableStateOf(false)
    var showTrcCommandModule by mutableStateOf(false)
    var pendingTrcSubTab by mutableIntStateOf(0)
    var pendingIcInstructionId by mutableStateOf<String?>(null)
    var showPoskoLogisticsModule by mutableStateOf(false)
    var showFourEyesSirenModule by mutableStateOf(false)
    var showEOfficeModule by mutableStateOf(false)
    var pendingAutoOpenEOfficeMailId by mutableStateOf<String?>(null)
    var showTteInboxModule by mutableStateOf(false)
    var showMonthlyDailyArchiveDialog by mutableStateOf(false)
    var showShareJpgDialog by mutableStateOf(false)
    var monthlyArchiveSnapshot by mutableStateOf<MonthlyDailyReportArchiveManager.MonthlyArchiveSnapshot?>(null)
    var pendingAutoOpenTteRequestId by mutableStateOf<String?>(null)
    var dismissedTtePopupSession by mutableStateOf(false)
    var showDownloadVolunteerArchiveDialog by mutableStateOf(false)
    var showJarvisPreview by mutableStateOf(false)
    var showJarvisNlsPermission by mutableStateOf(false)
    var activeJarvisPrefill by mutableStateOf<com.example.service.JarvisDailyReportPrefill?>(null)
    var pendingJarvisSharedText by mutableStateOf<String?>(null)

    // Sandbox, Integrity, Roster & Security state
    var showSandboxPanel by mutableStateOf(false)
    var integrityCheckResult by mutableStateOf<IntegrityCheckResult?>(null)
    var isCheckingIntegrity by mutableStateOf(false)
    var officerPendingDeletion by mutableStateOf<OfficerProfile?>(null)
    var showResetRosterConfirm by mutableStateOf(false)
    var restoringPersonnel by mutableStateOf<OfficerProfile?>(null)
    var securitySessionsList by mutableStateOf<List<DeviceSecuritySession>>(emptyList())
    var loginActivitiesList by mutableStateOf<List<OfficerLoginActivity>>(emptyList())
    var isSyncingSecurityActivities by mutableStateOf(false)
    var revokedNipsInSession by mutableStateOf<Set<String>>(emptySet())
    var currentFirebaseUid by mutableStateOf(
        try { FirebaseAuth.getInstance().currentUser?.uid } catch (_: Exception) { null }
    )
    var showRosterDialog by mutableStateOf(false)
    var rosterList by mutableStateOf<List<OfficerProfile>>(emptyList())

    fun handleIncomingPendingReportsStream(incomingList: List<CitizenDisasterReport>) {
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

    fun requestAdminProtectedAction(
        context: Context,
        coroutineScope: CoroutineScope,
        hasVerifiedOfficerSession: Boolean,
        officerBadgeId: String,
        officerName: String,
        officerRole: String,
        onLogoutClick: () -> Unit,
        title: String,
        action: () -> Unit
    ) {
        if (!hasVerifiedOfficerSession || !officerAuthManager.isOfficerLoggedIn()) {
            AdminAccessSecurityManager.revokeToken()
            Toast.makeText(
                context,
                "Akses ditolak: Sesi login Petugas aktif diperlukan.",
                Toast.LENGTH_SHORT
            ).show()
            onLogoutClick()
            return
        }
        val validToken = AdminAccessSecurityManager.getActiveTokenForOfficer(officerBadgeId)
        if (validToken != null) {
            coroutineScope.launch {
                runCatching {
                    AdminAccessSecurityManager.recordTokenReuseAttempt(
                        context = context,
                        officerNip = officerBadgeId,
                        officerName = officerName,
                        officerRole = officerRole,
                        actionTitle = title,
                        token = validToken
                    )
                }
            }
            action()
        } else {
            adminAuthActionTitle = title
            pendingAdminAction = action
            isAdminAuthDialogVisible = true
        }
    }

    suspend fun runFullSecurityActivitySync(
        hasVerifiedOfficerSession: Boolean,
        isDemoSessionActive: Boolean,
        isOfficerLoggedIn: Boolean,
        officerBadgeId: String,
        officerName: String,
        officerRole: String,
        activeDevices: List<DeviceHeartbeat>
    ) {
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
}

@OptIn(FlowPreview::class)
@Composable
internal fun OfficerDashboardSideEffects(
    context: Context,
    state: OfficerDashboardState,
    coroutineScope: CoroutineScope,
    isOfficerLoggedIn: Boolean,
    hasVerifiedOfficerSession: Boolean,
    isDemoSessionActive: Boolean,
    officerBadgeId: String,
    officerName: String,
    officerRole: String,
    canAccessSystemSettings: Boolean,
    canViewStatistics: Boolean,
    liveReports: List<CitizenDisasterReport>,
    activeDevices: List<DeviceHeartbeat>,
    activeRosterList: List<OfficerProfile>,
    openTteInboxRequestId: Int,
    initialTteRequestId: String?,
    onTteInboxRouteConsumed: (() -> Unit)?,
    openTrcCommandRequestId: Int,
    initialTrcSubTab: Int,
    initialIcInstructionId: String?,
    onTrcCommandRouteConsumed: (() -> Unit)?,
    openPoskoLogisticsRequestId: Int,
    onPoskoLogisticsRouteConsumed: (() -> Unit)?,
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
    onSyncReports: (((Int) -> Unit) -> Unit)?,
    onLogoutClick: () -> Unit
) {
    LaunchedEffect(officerRole, canAccessSystemSettings, canViewStatistics) {
        if (state.dashboardSubTab == 3 && !canAccessSystemSettings) {
            state.dashboardSubTab = 0
        } else if ((state.dashboardSubTab == 1 || state.dashboardSubTab == 2) && !canViewStatistics) {
            state.dashboardSubTab = 0
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { state.searchQuery }
            .debounce(500L)
            .collectLatest { state.debouncedSearchQuery = it }
    }

    LaunchedEffect(Unit) {
        while (true) {
            state.slaNowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    DisposableEffect(hasVerifiedOfficerSession, isDemoSessionActive) {
        if (!hasVerifiedOfficerSession || isDemoSessionActive) {
            state.realtimeCloudReports = emptyList()
            onDispose { OfficerAlarmPlayer.stopActiveRingtone() }
        } else {
            val pendingReportsListener = FirestoreHelper.listenPendingCitizenReportsRealtime(
                onUpdate = { pendingReports ->
                    if (pendingReports.isNotEmpty()) {
                        val existingById = state.realtimeCloudReports.associateBy { it.id }.toMutableMap()
                        pendingReports.forEach { r -> existingById[r.id] = r }
                        state.realtimeCloudReports = existingById.values.sortedByDescending { it.timestamp }
                    }
                    state.handleIncomingPendingReportsStream(pendingReports)
                }
            )
            onDispose {
                pendingReportsListener?.remove()
                OfficerAlarmPlayer.stopActiveRingtone()
            }
        }
    }

    LaunchedEffect(isOfficerLoggedIn, isDemoSessionActive) {
        if (isOfficerLoggedIn && !isDemoSessionActive) {
            while (isActive) {
                delay(180_000L)
                onSyncReports?.invoke { _ -> }
            }
        }
    }

    LaunchedEffect(liveReports) {
        state.handleIncomingPendingReportsStream(liveReports)
        val currentPinnedId = state.pinnedReportForMap?.id
        state.pinnedReportForMap = if (currentPinnedId != null) {
            liveReports.find { it.id == currentPinnedId }
                ?: liveReports.firstOrNull { !CitizenReportStatusHelper.isResolved(it.status) }
                ?: liveReports.firstOrNull()
        } else {
            liveReports.firstOrNull { !CitizenReportStatusHelper.isResolved(it.status) }
                ?: liveReports.firstOrNull()
        }
    }

    LaunchedEffect(
        hasVerifiedOfficerSession,
        officerBadgeId,
        openTteInboxRequestId,
        initialTteRequestId,
        openTrcCommandRequestId,
        initialTrcSubTab,
        initialIcInstructionId,
        openPoskoLogisticsRequestId,
        openReportIdRequestId,
        initialReportId,
        openEOfficeMailRequestId,
        initialEOfficeMailId
    ) {
        if (!hasVerifiedOfficerSession) return@LaunchedEffect
        runCatching { EOfficeRepository.getInstance(context).startRealtimeListeners() }
        runCatching { state.tteApprovalRepo.startRealtimeListener() }
        runCatching { state.tteApprovalRepo.refreshForActiveOfficer() }
        state.monthlyArchiveSnapshot = runCatching {
            MonthlyDailyReportArchiveManager.runAutoRolloverIfNeeded(context)
        }.getOrNull()

        val intent = state.hostDashboardActivity?.intent
        val hasHostTteExtra = intent?.getBooleanExtra("EXTRA_OPEN_TTE_INBOX", false) == true
        val hostTteRequestId = intent?.getStringExtra("EXTRA_OPEN_TTE_REQUEST_ID")
            ?.takeIf { it.isNotBlank() }
        if (openTteInboxRequestId > 0 || hasHostTteExtra || !initialTteRequestId.isNullOrBlank()) {
            intent?.removeExtra("EXTRA_OPEN_TTE_INBOX")
            intent?.removeExtra("EXTRA_OPEN_TTE_REQUEST_ID")
            state.pendingAutoOpenTteRequestId = initialTteRequestId ?: hostTteRequestId
            state.dismissedTtePopupSession = true
            state.showTteInboxModule = true
            onTteInboxRouteConsumed?.invoke()
        }

        val hasHostTrcExtra = intent?.getBooleanExtra(
            DisasterTriageNotificationManager.EXTRA_OPEN_TRC_COMMAND,
            false
        ) == true
        val hostIcInstructionId = intent?.getStringExtra(
            DisasterTriageNotificationManager.EXTRA_OPEN_IC_INSTRUCTION_ID
        )?.takeIf { it.isNotBlank() }
        val hostTrcSubTab = intent?.getIntExtra(
            DisasterTriageNotificationManager.EXTRA_OPEN_TRC_SUB_TAB,
            0
        ) ?: 0
        if (openTrcCommandRequestId > 0 || hasHostTrcExtra || !initialIcInstructionId.isNullOrBlank() || hostIcInstructionId != null) {
            intent?.removeExtra(DisasterTriageNotificationManager.EXTRA_OPEN_TRC_COMMAND)
            intent?.removeExtra(DisasterTriageNotificationManager.EXTRA_OPEN_TRC_SUB_TAB)
            intent?.removeExtra(DisasterTriageNotificationManager.EXTRA_OPEN_IC_INSTRUCTION_ID)
            state.pendingTrcSubTab = if (openTrcCommandRequestId > 0) initialTrcSubTab else hostTrcSubTab
            state.pendingIcInstructionId = initialIcInstructionId ?: hostIcInstructionId
            state.showTrcCommandModule = true
            onTrcCommandRouteConsumed?.invoke()
        }

        val hasHostPoskoExtra = intent?.getBooleanExtra(
            DisasterTriageNotificationManager.EXTRA_OPEN_POSKO_LOGISTICS,
            false
        ) == true
        if (openPoskoLogisticsRequestId > 0 || hasHostPoskoExtra) {
            intent?.removeExtra(DisasterTriageNotificationManager.EXTRA_OPEN_POSKO_LOGISTICS)
            state.showPoskoLogisticsModule = true
            onPoskoLogisticsRouteConsumed?.invoke()
        }

        val resolvedMailId = initialEOfficeMailId?.trim()?.takeIf { it.isNotEmpty() }
        if (openEOfficeMailRequestId > 0 || resolvedMailId != null) {
            state.pendingAutoOpenEOfficeMailId = resolvedMailId
            state.showEOfficeModule = true
            onEOfficeMailRouteConsumed?.invoke()
        }

        val resolvedReportId = initialReportId?.trim()?.takeIf { it.isNotEmpty() }
        if (openReportIdRequestId > 0 && resolvedReportId != null) {
            val matched = liveReports.firstOrNull { it.id == resolvedReportId }
            state.selectedStatusFilter = "Semua"
            state.selectedCategoryFilter = "Semua Kategori"
            state.selectedDistrictFilter = "Semua Kecamatan"
            state.onlyWithCasualties = false
            state.dashboardSubTab = if (matched != null && (
                    CitizenReportStatusHelper.isResolved(matched.status) ||
                    CitizenReportStatusHelper.isHoax(matched.status)
                )
            ) 1 else 0
            if (matched != null) {
                state.pinnedReportForMap = matched
            }
            state.searchQuery = resolvedReportId
            state.debouncedSearchQuery = resolvedReportId
            onReportRouteConsumed?.invoke()
        }
    }

    LaunchedEffect(
        hasVerifiedOfficerSession,
        isDemoSessionActive,
        openJarvisPreviewRequestId,
        openJarvisNlsSettingsRequestId,
        pendingJarvisSharedText
    ) {
        if (!hasVerifiedOfficerSession || isDemoSessionActive ||
            com.example.training.SandboxTrainingManager.isSandboxModeActive()
        ) {
            return@LaunchedEffect
        }
        val intent = state.hostDashboardActivity?.intent
        val hasHostJarvisPreview = intent?.getBooleanExtra(
            com.example.service.JarvisStandbyManager.EXTRA_OPEN_JARVIS_PREVIEW,
            false
        ) == true
        val hasHostJarvisNls = intent?.getBooleanExtra(
            com.example.service.JarvisStandbyManager.EXTRA_OPEN_JARVIS_NLS_SETTINGS,
            false
        ) == true

        if (!pendingJarvisSharedText.isNullOrBlank()) {
            state.pendingJarvisSharedText = pendingJarvisSharedText
            state.showJarvisPreview = true
            onJarvisSharedTextConsumed?.invoke()
        }

        if (openJarvisNlsSettingsRequestId > 0 || hasHostJarvisNls) {
            intent?.removeExtra(com.example.service.JarvisStandbyManager.EXTRA_OPEN_JARVIS_NLS_SETTINGS)
            state.showJarvisNlsPermission = true
            onJarvisRouteConsumed?.invoke()
        } else if (openJarvisPreviewRequestId > 0 || hasHostJarvisPreview) {
            intent?.removeExtra(com.example.service.JarvisStandbyManager.EXTRA_OPEN_JARVIS_PREVIEW)
            state.showJarvisPreview = true
            onJarvisRouteConsumed?.invoke()
        }
    }

    DisposableEffect(Unit) {
        val auth = try { FirebaseAuth.getInstance() } catch (_: Exception) { null }
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            state.currentFirebaseUid = firebaseAuth.currentUser?.uid
        }
        auth?.addAuthStateListener(authListener)
        onDispose { auth?.removeAuthStateListener(authListener) }
    }

    DisposableEffect(state.currentFirebaseUid, hasVerifiedOfficerSession, officerBadgeId, isDemoSessionActive) {
        if (!hasVerifiedOfficerSession || isDemoSessionActive) {
            state.securitySessionsList = emptyList()
            state.loginActivitiesList = emptyList()
            onDispose { }
        } else {
            val sessionListener = state.securityManager.listenSecuritySessionsRealtime(
                officerNipFilter = "",
                activeOfficerNipForRevocation = officerBadgeId,
                onActiveSessionRevoked = {
                    if (hasVerifiedOfficerSession && !SecurityManager.isPinResetSuppressed(officerBadgeId)) {
                        Toast.makeText(
                            context,
                            "Akses sesi perangkat Anda telah dicabut dari server. Logout paksa dijalankan.",
                            Toast.LENGTH_LONG
                        ).show()
                        state.securityManager.clearLocalSession()
                        AuthManager.getInstance(context).signOut()
                        state.officerAuthManager.logoutOfficer()
                        onLogoutClick()
                    }
                }
            ) { list ->
                val currentHeartbeats = activeDevices
                val currentRevoked = state.revokedNipsInSession
                coroutineScope.launch(Dispatchers.Default) {
                    try {
                        val reconciled = state.securityManager.reconcileWithActiveHeartbeats(
                            sessions = list,
                            heartbeats = currentHeartbeats,
                            persistToCache = false
                        ).filterNot {
                            currentRevoked.contains(it.officerNip.trim().lowercase())
                        }
                        withContext(Dispatchers.Main) {
                            state.securitySessionsList = reconciled
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                    }
                }
            }
            val activityListener = state.securityManager.listenLoginActivitiesRealtime { activities ->
                state.loginActivitiesList = activities
            }
            onDispose {
                sessionListener?.remove()
                activityListener?.remove()
            }
        }
    }

    LaunchedEffect(activeDevices, hasVerifiedOfficerSession) {
        if (hasVerifiedOfficerSession && activeDevices.isNotEmpty()) {
            val currentSessions = state.securitySessionsList
            val currentRevoked = state.revokedNipsInSession
            val reconciled = withContext(Dispatchers.Default) {
                state.securityManager.reconcileWithActiveHeartbeats(
                    sessions = currentSessions,
                    heartbeats = activeDevices,
                    persistToCache = false
                ).filterNot {
                    currentRevoked.contains(it.officerNip.trim().lowercase())
                }
            }
            state.securitySessionsList = reconciled
        }
    }

    LaunchedEffect(state.currentFirebaseUid, hasVerifiedOfficerSession, officerBadgeId) {
        if (hasVerifiedOfficerSession && officerBadgeId.isNotBlank()) {
            onSyncReports?.invoke { _ -> }
            state.syncController.sendHeartbeatNow()
        }
    }

    LaunchedEffect(state.dashboardSubTab, state.currentFirebaseUid, hasVerifiedOfficerSession) {
        if (state.dashboardSubTab == 3 && hasVerifiedOfficerSession && canAccessSystemSettings) {
            val now = System.currentTimeMillis()
            if (now - state.lastSecuritySyncMs.get() >= 30_000L) {
                state.lastSecuritySyncMs.set(now)
                state.runFullSecurityActivitySync(
                    hasVerifiedOfficerSession = hasVerifiedOfficerSession,
                    isDemoSessionActive = isDemoSessionActive,
                    isOfficerLoggedIn = isOfficerLoggedIn,
                    officerBadgeId = officerBadgeId,
                    officerName = officerName,
                    officerRole = officerRole,
                    activeDevices = activeDevices
                )
            }
        }
    }

    DisposableEffect(hasVerifiedOfficerSession) {
        val officersReg = if (hasVerifiedOfficerSession) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    state.personnelRepository.seedDefaultAsnPersonnelIfNeeded(context)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                }
            }
            state.personnelRepository.startAutoSyncFromCloud(coroutineScope, context)
        } else {
            null
        }
        onDispose { officersReg?.remove() }
    }

    LaunchedEffect(activeRosterList) {
        val synced = withContext(Dispatchers.IO) {
            if (activeRosterList.isNotEmpty()) {
                val filteredActive = activeRosterList.filterNot { state.officerAuthManager.isNipDeleted(it.nip) }
                if (filteredActive.isNotEmpty()) {
                    state.officerAuthManager.syncRosterLocallyWithoutCloudWrite(filteredActive)
                }
            }
            state.officerAuthManager.getOfficerRoster()
        }
        state.rosterList = synced
    }
}

@Composable
internal fun OfficerDashboardDialogsHost(
    state: OfficerDashboardState,
    coroutineScope: CoroutineScope,
    hasVerifiedOfficerSession: Boolean,
    isOfficerLoggedIn: Boolean,
    isDemoSessionActive: Boolean,
    isSandboxModeActive: Boolean,
    isManajerRole: Boolean,
    canAccessSystemSettings: Boolean,
    canValidateReports: Boolean,
    canDeleteReports: Boolean,
    isAdminSessionForTteNotification: Boolean,
    currentDistrict: District,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    liveReports: List<CitizenDisasterReport>,
    dbPersonnelList: List<Personnel>,
    pendingTteRequests: List<SignatureRequestRecord>,
    showFieldDocModule: Boolean,
    onCloseFieldDoc: () -> Unit,
    capSyncResult: BmkgNowcastingCapSyncResult?,
    hydroAnomalySnapshot: HydrometeorologyAnomalySnapshot?,
    tmaObservations: List<TmaObservationRecord>,
    latestEarthquake: BmkgEarthquake?,
    slaDialogMode: String,
    activeSlaMandate: SlaDelegationMandateEntity?,
    overdueSlaReports: List<CitizenDisasterReport>,
    activeSlaReport: CitizenDisasterReport?,
    onOpenKrbRtrwTab: (() -> Unit)?,
    onDeleteReport: ((String) -> Unit)?,
    onUpdateReportStatus: (String, String) -> Unit,
    onUpdateReportStatusAndNotes: ((String, String, String) -> Unit)?
) {
    OfficerDashboardSecurityDialogs(
        state = state,
        coroutineScope = coroutineScope,
        hasVerifiedOfficerSession = hasVerifiedOfficerSession,
        isManajerRole = isManajerRole,
        officerName = officerName,
        officerBadgeId = officerBadgeId,
        officerRole = officerRole,
        dbPersonnelList = dbPersonnelList
    )

    OfficerModuleOverlayDialogs(
        hasVerifiedOfficerSession = hasVerifiedOfficerSession,
        isOfficerLoggedIn = isOfficerLoggedIn,
        canAccessSystemSettings = canAccessSystemSettings,
        canDeleteReports = canDeleteReports,
        isAdminSessionForTteNotification = isAdminSessionForTteNotification,
        database = state.database,
        currentDistrict = currentDistrict,
        officerName = officerName,
        officerBadgeId = officerBadgeId,
        officerRole = officerRole,
        liveReports = liveReports,
        capSyncResult = capSyncResult,
        hydroAnomalySnapshot = hydroAnomalySnapshot,
        tmaObservations = tmaObservations,
        latestEarthquake = latestEarthquake,
        showDatabaseExplorer = state.showDatabaseExplorer,
        reportPendingDeletion = state.reportPendingDeletion,
        reportPendingHoax = state.reportPendingHoax,
        isProcessingHoaxAction = state.isProcessingHoaxAction,
        showFormLaporanHarian = state.showFormLaporanHarian,
        showMonthlyDailyArchiveDialog = state.showMonthlyDailyArchiveDialog,
        showShareJpgDialog = state.showShareJpgDialog,
        showDalaModule = state.showDalaModule,
        showFieldDocModule = showFieldDocModule,
        showShiftModule = state.showShiftModule,
        showVolunteerModule = state.showVolunteerModule,
        showPoskoLogisticsModule = state.showPoskoLogisticsModule,
        showTrcCommandModule = state.showTrcCommandModule,
        pendingTrcSubTab = state.pendingTrcSubTab,
        pendingIcInstructionId = state.pendingIcInstructionId,
        showFourEyesSirenModule = state.showFourEyesSirenModule,
        showEOfficeModule = state.showEOfficeModule,
        pendingAutoOpenEOfficeMailId = state.pendingAutoOpenEOfficeMailId,
        showTteInboxModule = state.showTteInboxModule,
        pendingAutoOpenTteRequestId = state.pendingAutoOpenTteRequestId,
        pendingTteRequests = pendingTteRequests,
        dismissedTtePopupSession = state.dismissedTtePopupSession,
        activeJarvisPrefill = state.activeJarvisPrefill,
        showJarvisPreview = state.showJarvisPreview,
        showJarvisNlsPermission = state.showJarvisNlsPermission,
        pendingJarvisSharedText = state.pendingJarvisSharedText,
        coroutineScope = coroutineScope,
        onOpenKrbRtrwTab = onOpenKrbRtrwTab,
        onDeleteReport = onDeleteReport,
        onUpdateReportStatus = onUpdateReportStatus,
        onUpdateReportStatusAndNotes = onUpdateReportStatusAndNotes,
        onCloseDatabaseExplorer = { state.showDatabaseExplorer = false },
        onDismissDeleteReport = { state.reportPendingDeletion = null },
        onDismissHoax = { state.reportPendingHoax = null },
        onProcessingHoaxChange = { state.isProcessingHoaxAction = it },
        onCloseFormLaporanHarian = {
            state.showFormLaporanHarian = false
            state.activeJarvisPrefill = null
        },
        onOpenEOfficeFromForm = {
            state.showFormLaporanHarian = false
            state.activeJarvisPrefill = null
            state.showEOfficeModule = true
        },
        onCloseMonthlyDailyArchive = { state.showMonthlyDailyArchiveDialog = false },
        onCloseShareJpg = { state.showShareJpgDialog = false },
        onCloseDala = { state.showDalaModule = false },
        onCloseFieldDoc = onCloseFieldDoc,
        onCloseShift = { state.showShiftModule = false },
        onCloseVolunteer = { state.showVolunteerModule = false },
        onClosePoskoLogistics = { state.showPoskoLogisticsModule = false },
        onOpenDalaFromTrc = {
            state.showTrcCommandModule = false
            state.showDalaModule = true
        },
        onOpenPoskoFromTrc = {
            state.showTrcCommandModule = false
            state.showPoskoLogisticsModule = true
        },
        onCloseTrcCommand = {
            state.showTrcCommandModule = false
            state.pendingTrcSubTab = 0
            state.pendingIcInstructionId = null
        },
        onCloseFourEyesSiren = { state.showFourEyesSirenModule = false },
        onCloseEOffice = {
            state.showEOfficeModule = false
            state.pendingAutoOpenEOfficeMailId = null
        },
        onEOfficeMailConsumed = {
            state.pendingAutoOpenEOfficeMailId = null
        },
        onCloseTteInbox = {
            state.showTteInboxModule = false
            state.pendingAutoOpenTteRequestId = null
        },
        onDismissTtePopup = { state.dismissedTtePopupSession = true },
        onOpenTteInboxFromPopup = {
            state.dismissedTtePopupSession = true
            state.showTteInboxModule = true
        },
        onJarvisSharedTextConsumed = { state.pendingJarvisSharedText = null },
        onOpenJarvisNlsPermission = { state.showJarvisNlsPermission = true },
        onApplyJarvisDraftToDailyForm = { prefill ->
            state.activeJarvisPrefill = prefill
            state.showJarvisPreview = false
            state.showFormLaporanHarian = true
        },
        onCloseJarvisPreview = { state.showJarvisPreview = false },
        onCloseJarvisNlsPermission = { state.showJarvisNlsPermission = false }
    )

    OfficerDashboardReportDialogs(
        state = state,
        coroutineScope = coroutineScope,
        canValidateReports = canValidateReports,
        isDemoSessionActive = isDemoSessionActive,
        isSandboxModeActive = isSandboxModeActive,
        officerName = officerName,
        officerBadgeId = officerBadgeId,
        officerRole = officerRole,
        slaDialogMode = slaDialogMode,
        activeSlaMandate = activeSlaMandate,
        overdueSlaReports = overdueSlaReports,
        activeSlaReport = activeSlaReport,
        onUpdateReportStatus = onUpdateReportStatus,
        onUpdateReportStatusAndNotes = onUpdateReportStatusAndNotes
    )
}

@Composable
private fun OfficerDashboardSecurityDialogs(
    state: OfficerDashboardState,
    coroutineScope: CoroutineScope,
    hasVerifiedOfficerSession: Boolean,
    isManajerRole: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    dbPersonnelList: List<Personnel>
) {
    if (state.showChangePinDialog) {
        OfficerChangePinDialog(
            officerName = officerName,
            officerBadgeId = officerBadgeId,
            officerAuthManager = state.officerAuthManager,
            coroutineScope = coroutineScope,
            onPinChanged = {},
            onDismiss = { state.showChangePinDialog = false }
        )
    }

    if (hasVerifiedOfficerSession && state.isAdminAuthDialogVisible) {
        AdminAuthDialog(
            actionTitle = state.adminAuthActionTitle,
            officerNip = officerBadgeId,
            officerName = officerName,
            officerRole = officerRole,
            onDismiss = {
                state.isAdminAuthDialogVisible = false
                state.pendingAdminAction = null
            },
            onAuthorized = {
                state.isAdminAuthDialogVisible = false
                val action = state.pendingAdminAction
                state.pendingAdminAction = null
                action?.invoke()
            }
        )
    }

    if (hasVerifiedOfficerSession && state.showRosterDialog && isManajerRole) {
        OfficerPersonnelRosterDialog(
            officerBadgeId = officerBadgeId,
            rosterList = state.rosterList,
            dbPersonnelList = dbPersonnelList,
            revokedNipsInSession = state.revokedNipsInSession,
            securitySessionsList = state.securitySessionsList,
            officerAuthManager = state.officerAuthManager,
            personnelRepository = state.personnelRepository,
            smartOfficerAuthRepo = state.smartOfficerAuthRepo,
            coroutineScope = coroutineScope,
            onRosterListUpdated = { state.rosterList = it },
            onTokenRevoked = {},
            onRequestDeleteOfficer = { state.officerPendingDeletion = it },
            onRequestRestoreOfficer = { state.restoringPersonnel = it },
            onRequestResetRosterConfirm = { state.showResetRosterConfirm = true },
            onDismiss = { state.showRosterDialog = false }
        )
    }

    state.officerPendingDeletion?.let { targetOff ->
        OfficerDeletePersonnelDialog(
            targetOff = targetOff,
            dbPersonnelList = dbPersonnelList,
            officerAuthManager = state.officerAuthManager,
            smartOfficerAuthRepo = state.smartOfficerAuthRepo,
            coroutineScope = coroutineScope,
            onRosterUpdated = { state.rosterList = it },
            onDismiss = { state.officerPendingDeletion = null }
        )
    }

    if (state.showResetRosterConfirm) {
        OfficerResetDefaultRosterDialog(
            smartOfficerAuthRepo = state.smartOfficerAuthRepo,
            coroutineScope = coroutineScope,
            onRosterRestored = { state.rosterList = it },
            onDismiss = { state.showResetRosterConfirm = false }
        )
    }

    state.restoringPersonnel?.let { targetOfficer ->
        OfficerRestorePersonnelSessionDialog(
            targetOfficer = targetOfficer,
            officerName = officerName,
            revokedNipsInSession = state.revokedNipsInSession,
            securitySessionsList = state.securitySessionsList,
            securityManager = state.securityManager,
            coroutineScope = coroutineScope,
            onStateUpdated = { updatedRevoked, updatedSessions, updatedActivities ->
                state.revokedNipsInSession = updatedRevoked
                state.securitySessionsList = updatedSessions
                state.loginActivitiesList = updatedActivities
            },
            onDismiss = { state.restoringPersonnel = null }
        )
    }
}

@Composable
private fun OfficerDashboardReportDialogs(
    state: OfficerDashboardState,
    coroutineScope: CoroutineScope,
    canValidateReports: Boolean,
    isDemoSessionActive: Boolean,
    isSandboxModeActive: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    slaDialogMode: String,
    activeSlaMandate: SlaDelegationMandateEntity?,
    overdueSlaReports: List<CitizenDisasterReport>,
    activeSlaReport: CitizenDisasterReport?,
    onUpdateReportStatus: (String, String) -> Unit,
    onUpdateReportStatusAndNotes: ((String, String, String) -> Unit)?
) {
    if (state.showDownloadVolunteerArchiveDialog) {
        OfficerDownloadVolunteerArchiveDialog(
            officerName = officerName,
            officerBadgeId = officerBadgeId,
            officerRole = officerRole,
            coroutineScope = coroutineScope,
            onDismiss = { state.showDownloadVolunteerArchiveDialog = false }
        )
    }

    state.noteEditingReport?.let { activeRep ->
        OfficerFollowUpProofDialog(
            activeRep = activeRep,
            followUpNoteText = state.followUpNoteText,
            followUpStatusTarget = state.followUpStatusTarget,
            canValidateReports = canValidateReports,
            officerName = officerName,
            officerBadgeId = officerBadgeId,
            officerRole = officerRole,
            coroutineScope = coroutineScope,
            onFollowUpNoteChange = { state.followUpNoteText = it },
            onFollowUpStatusChange = { state.followUpStatusTarget = it },
            onUpdateReportStatus = onUpdateReportStatus,
            onUpdateReportStatusAndNotes = onUpdateReportStatusAndNotes,
            onDismiss = { state.noteEditingReport = null }
        )
    }

    if (slaDialogMode != "NONE" && activeSlaReport != null) {
        OfficerSlaOverdueDialog(
            slaDialogMode = slaDialogMode,
            activeSlaMandate = activeSlaMandate,
            overdueSlaReports = overdueSlaReports,
            activeSlaReport = activeSlaReport,
            kalaksaReasonInput = state.kalaksaReasonInput,
            isSavingKalaksaReason = state.isSavingKalaksaReason,
            officerRole = officerRole,
            officerBadgeId = officerBadgeId,
            allowedSlaRoles = state.allowedSlaRoles,
            isDemoSessionActive = isDemoSessionActive,
            isSandboxModeActive = isSandboxModeActive,
            slaDao = state.slaDao,
            coroutineScope = coroutineScope,
            onSelectReport = { reportId ->
                state.selectedSlaReportId = reportId
                state.kalaksaReasonInput = ""
            },
            onReasonInputChange = { state.kalaksaReasonInput = it },
            onSavingChange = { state.isSavingKalaksaReason = it },
            onSaved = {
                state.kalaksaReasonInput = ""
                state.selectedSlaReportId = null
                state.isSavingKalaksaReason = false
            }
        )
    }
}
