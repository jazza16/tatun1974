package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.api.BmkgNowcastingCapSyncResult
import com.example.data.api.HydrometeorologyAnomalySnapshot
import com.example.data.auth.AuthManager
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficerRoles
import com.example.data.local.SyncConflictLogEntity
import com.example.data.repository.SlaDelegationManager
import com.example.data.repository.TmaObservationRecord
import com.example.data.sync.DeviceHeartbeat
import com.example.data.sync.IntegrityCheckWorker
import com.example.data.sync.SyncConflictHandler
import com.example.model.ArchiveClassification
import com.example.model.BmkgEarthquake
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReportStatusHelper
import com.example.model.CitizenReporterTypes
import com.example.model.District
import com.example.model.OfficialDocumentNumbering
import com.example.model.SignatureRequestRecord
import com.example.model.TteDocumentCategory
import com.example.model.TteDocumentDraftSpec
import com.example.security.UserRole
import com.example.training.SandboxTrainingManager
import com.example.util.GoogleMapsHelper
import com.example.util.ImageUtils
import com.example.util.ReportExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Bundle state UI dan parameter data untuk [OfficerDashboardConsoleView].
 * Mengelompokkan parameter agar signature @Composable tetap ringkas dan aman terhadap R8.
 */
data class OfficerDashboardUiState(
    val reports: List<CitizenDisasterReport>,
    val currentDistrict: District,
    val isOfficerLoggedIn: Boolean,
    val officerName: String,
    val officerBadgeId: String,
    val officerShift: String,
    val officerRole: String = OfficerRoles.PETUGAS_JAGA,
    val openTteInboxRequestId: Int = 0,
    val initialTteRequestId: String? = null,
    val openTrcCommandRequestId: Int = 0,
    val initialTrcSubTab: Int = 0,
    val initialIcInstructionId: String? = null,
    val openPoskoLogisticsRequestId: Int = 0,
    val openReportIdRequestId: Int = 0,
    val initialReportId: String? = null,
    val openEOfficeMailRequestId: Int = 0,
    val initialEOfficeMailId: String? = null,
    val openJarvisPreviewRequestId: Int = 0,
    val openJarvisNlsSettingsRequestId: Int = 0,
    val pendingJarvisSharedText: String? = null,
    val capSyncResult: BmkgNowcastingCapSyncResult? = null,
    val hydroAnomalySnapshot: HydrometeorologyAnomalySnapshot? = null,
    val tmaObservations: List<TmaObservationRecord> = emptyList(),
    val latestEarthquake: BmkgEarthquake? = null
)

/**
 * Bundle seluruh callback aksi dan navigasi untuk [OfficerDashboardConsoleView].
 */
data class OfficerDashboardCallbacks(
    val onLoginClick: () -> Unit,
    val onLogoutClick: () -> Unit,
    val onUpdateReportStatus: (String, String) -> Unit,
    val onUpdateReportStatusAndNotes: ((String, String, String) -> Unit)? = null,
    val onDeleteReport: ((String) -> Unit)? = null,
    val onViewPhoto: (String, CitizenDisasterReport) -> Unit,
    val onSyncReports: (((Int) -> Unit) -> Unit)? = null,
    val onOpenKrbRtrwTab: (() -> Unit)? = null,
    val onTteInboxRouteConsumed: (() -> Unit)? = null,
    val onTrcCommandRouteConsumed: (() -> Unit)? = null,
    val onPoskoLogisticsRouteConsumed: (() -> Unit)? = null,
    val onReportRouteConsumed: (() -> Unit)? = null,
    val onEOfficeMailRouteConsumed: (() -> Unit)? = null,
    val onJarvisRouteConsumed: (() -> Unit)? = null,
    val onJarvisSharedTextConsumed: (() -> Unit)? = null,
    val onLoadMoreReports: (() -> Unit)? = null
)

/**
 * Modul Petugas Dashboard Aman (Khusus Staf Pusdalops BPBD & Tim Reaksi Cepat TRC).
 * Signature utama memakai bundle [OfficerDashboardUiState] + [OfficerDashboardCallbacks]
 * dan state holder non-composable [OfficerDashboardState] untuk mencegah VerifyError
 * pada R8 full mode + Jetpack Compose.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficerDashboardConsoleView(
    uiState: OfficerDashboardUiState,
    callbacks: OfficerDashboardCallbacks,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state = remember(context) { OfficerDashboardState(context) }
    val coroutineScope = rememberCoroutineScope()
    var showFieldDocModule by rememberSaveable { mutableStateOf(false) }

    val officerRole = uiState.officerRole
    val officerName = uiState.officerName
    val officerBadgeId = uiState.officerBadgeId
    val isOfficerLoggedIn = uiState.isOfficerLoggedIn

    val hasVerifiedOfficerSession = isOfficerLoggedIn && state.officerAuthManager.isOfficerLoggedIn()
    val isDemoSessionActive = hasVerifiedOfficerSession && state.officerAuthManager.isDemoSession()
    val currentUserRole = remember(officerRole) { UserRole.fromRoleString(officerRole) }
    val isManajerRole = UserRole.isManajer(officerRole)
    val canAccessSystemSettings = UserRole.canAccessSystemSettings(officerRole)
    val canValidateReports = UserRole.canValidateReports(officerRole)
    val canViewStatistics = UserRole.canViewStatistics(officerRole)
    val canDeleteReports = UserRole.canDeleteReports(officerRole)

    val isSandboxModeActive by SandboxTrainingManager.isSandboxEnabled.collectAsStateWithLifecycle()
    val sandboxReportsList by SandboxTrainingManager.sandboxReports.collectAsStateWithLifecycle()
    val activeSlaMandate by state.slaDelegationDao.observeActiveMandate(state.slaNowMs)
        .collectAsStateWithLifecycle(initialValue = null)
    val overdueSlaEntities by state.slaDao.observeOverdueSlaReports()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val dbPersonnelList by state.personnelRepository.allPersonnel
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val latencyMs by state.syncController.latencyMs.collectAsStateWithLifecycle()
    val isSlowNetwork by state.syncController.isSlowNetwork.collectAsStateWithLifecycle()
    val activeDevices by state.syncController.activeDevices.collectAsStateWithLifecycle()
    val conflictLogs by state.database.syncConflictLogDao().getAllConflictLogs()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val pendingTteRequests by state.tteApprovalRepo.pendingForCurrentSignatory
        .collectAsStateWithLifecycle()

    val isKalaksaOrManajer = remember(hasVerifiedOfficerSession, officerRole) {
        hasVerifiedOfficerSession && officerRole.trim().lowercase() in state.allowedSlaRoles
    }
    val isStrictKalaksa = remember(hasVerifiedOfficerSession, officerRole) {
        hasVerifiedOfficerSession && SlaDelegationManager.isKalaksaRole(officerRole)
    }
    val isActiveSlaDelegate = remember(hasVerifiedOfficerSession, officerBadgeId, activeSlaMandate) {
        val mandate = activeSlaMandate
        if (mandate == null) {
            false
        } else {
            hasVerifiedOfficerSession &&
                officerBadgeId.trim().isNotBlank() &&
                officerBadgeId.trim().equals(mandate.delegateNip.trim(), ignoreCase = true) &&
                mandate.scope.contains("SLA_REASON", ignoreCase = true)
        }
    }
    val slaDialogMode = when {
        isKalaksaOrManajer -> "DIRECT"
        isActiveSlaDelegate -> "DELEGATED"
        else -> "NONE"
    }
    val isAdminSessionForTteNotification = hasVerifiedOfficerSession &&
        state.officerAuthManager.isAdminTteNotificationExcludedSession()

    val liveReports = remember(uiState.reports, state.realtimeCloudReports, isSandboxModeActive, sandboxReportsList) {
        mergeLiveReports(uiState.reports, state.realtimeCloudReports, isSandboxModeActive, sandboxReportsList)
    }
    val overdueSlaReports = remember(isSandboxModeActive, sandboxReportsList, overdueSlaEntities) {
        buildOverdueSlaReports(isSandboxModeActive, sandboxReportsList, overdueSlaEntities)
    }
    val activeSlaReport = remember(overdueSlaReports, state.selectedSlaReportId) {
        val matched = overdueSlaReports.firstOrNull { it.id == state.selectedSlaReportId }
        if (matched != null) {
            matched
        } else {
            overdueSlaReports.firstOrNull()
        }
    }
    val activeRosterList = remember(dbPersonnelList) {
        dbPersonnelList.map { p ->
            val cleanNip = p.nip.trim().replace(Regex("[\\s\\-]+"), "")
            OfficerProfile(
                id = "officer_$cleanNip",
                fullName = p.name,
                nip = if (cleanNip.isNotBlank()) cleanNip else p.nip.trim(),
                role = p.role,
                unit = p.unit,
                shift = p.shift,
                phone = p.phone
            )
        }
    }

    OfficerDashboardSideEffects(
        context = context,
        state = state,
        coroutineScope = coroutineScope,
        isOfficerLoggedIn = isOfficerLoggedIn,
        hasVerifiedOfficerSession = hasVerifiedOfficerSession,
        isDemoSessionActive = isDemoSessionActive,
        officerBadgeId = officerBadgeId,
        officerName = officerName,
        officerRole = officerRole,
        canAccessSystemSettings = canAccessSystemSettings,
        canViewStatistics = canViewStatistics,
        liveReports = liveReports,
        activeDevices = activeDevices,
        activeRosterList = activeRosterList,
        openTteInboxRequestId = uiState.openTteInboxRequestId,
        initialTteRequestId = uiState.initialTteRequestId,
        onTteInboxRouteConsumed = callbacks.onTteInboxRouteConsumed,
        openTrcCommandRequestId = uiState.openTrcCommandRequestId,
        initialTrcSubTab = uiState.initialTrcSubTab,
        initialIcInstructionId = uiState.initialIcInstructionId,
        onTrcCommandRouteConsumed = callbacks.onTrcCommandRouteConsumed,
        openPoskoLogisticsRequestId = uiState.openPoskoLogisticsRequestId,
        onPoskoLogisticsRouteConsumed = callbacks.onPoskoLogisticsRouteConsumed,
        openReportIdRequestId = uiState.openReportIdRequestId,
        initialReportId = uiState.initialReportId,
        onReportRouteConsumed = callbacks.onReportRouteConsumed,
        openEOfficeMailRequestId = uiState.openEOfficeMailRequestId,
        initialEOfficeMailId = uiState.initialEOfficeMailId,
        onEOfficeMailRouteConsumed = callbacks.onEOfficeMailRouteConsumed,
        openJarvisPreviewRequestId = uiState.openJarvisPreviewRequestId,
        openJarvisNlsSettingsRequestId = uiState.openJarvisNlsSettingsRequestId,
        pendingJarvisSharedText = uiState.pendingJarvisSharedText,
        onJarvisRouteConsumed = callbacks.onJarvisRouteConsumed,
        onJarvisSharedTextConsumed = callbacks.onJarvisSharedTextConsumed,
        onSyncReports = callbacks.onSyncReports,
        onLogoutClick = callbacks.onLogoutClick
    )

    if (!hasVerifiedOfficerSession) {
        InternalModuleLockedScreen(
            moduleTitle = "Ruang Kerja Konsol Pusdalops",
            testTag = "officer_dashboard_locked",
            onClose = callbacks.onLoginClick,
            modifier = modifier
        )
        return
    }

    OfficerDashboardLazyContent(
        context = context,
        state = state,
        coroutineScope = coroutineScope,
        reports = uiState.reports,
        liveReports = liveReports,
        currentDistrict = uiState.currentDistrict,
        isOfficerLoggedIn = isOfficerLoggedIn,
        hasVerifiedOfficerSession = hasVerifiedOfficerSession,
        isDemoSessionActive = isDemoSessionActive,
        isSandboxModeActive = isSandboxModeActive,
        officerName = officerName,
        officerBadgeId = officerBadgeId,
        officerShift = uiState.officerShift,
        officerRole = officerRole,
        currentUserRole = currentUserRole,
        isManajerRole = isManajerRole,
        canAccessSystemSettings = canAccessSystemSettings,
        canViewStatistics = canViewStatistics,
        canDeleteReports = canDeleteReports,
        isStrictKalaksa = isStrictKalaksa,
        isActiveSlaDelegate = isActiveSlaDelegate,
        isAdminSessionForTteNotification = isAdminSessionForTteNotification,
        pendingTteRequests = pendingTteRequests,
        latencyMs = latencyMs,
        isSlowNetwork = isSlowNetwork,
        activeDevices = activeDevices,
        conflictLogs = conflictLogs,
        onLoginClick = callbacks.onLoginClick,
        onLogoutClick = callbacks.onLogoutClick,
        onUpdateReportStatus = callbacks.onUpdateReportStatus,
        onDeleteReport = callbacks.onDeleteReport,
        onViewPhoto = callbacks.onViewPhoto,
        onLoadMoreReports = callbacks.onLoadMoreReports,
        onOpenFieldDoc = { showFieldDocModule = true },
        modifier = modifier
    )

    OfficerDashboardDialogsHost(
        state = state,
        coroutineScope = coroutineScope,
        hasVerifiedOfficerSession = hasVerifiedOfficerSession,
        isOfficerLoggedIn = isOfficerLoggedIn,
        isDemoSessionActive = isDemoSessionActive,
        isSandboxModeActive = isSandboxModeActive,
        isManajerRole = isManajerRole,
        canAccessSystemSettings = canAccessSystemSettings,
        canValidateReports = canValidateReports,
        canDeleteReports = canDeleteReports,
        isAdminSessionForTteNotification = isAdminSessionForTteNotification,
        currentDistrict = uiState.currentDistrict,
        officerName = officerName,
        officerBadgeId = officerBadgeId,
        officerRole = officerRole,
        liveReports = liveReports,
        dbPersonnelList = dbPersonnelList,
        pendingTteRequests = pendingTteRequests,
        showFieldDocModule = showFieldDocModule,
        onCloseFieldDoc = { showFieldDocModule = false },
        capSyncResult = uiState.capSyncResult,
        hydroAnomalySnapshot = uiState.hydroAnomalySnapshot,
        tmaObservations = uiState.tmaObservations,
        latestEarthquake = uiState.latestEarthquake,
        slaDialogMode = slaDialogMode,
        activeSlaMandate = activeSlaMandate,
        overdueSlaReports = overdueSlaReports,
        activeSlaReport = activeSlaReport,
        onOpenKrbRtrwTab = callbacks.onOpenKrbRtrwTab,
        onDeleteReport = callbacks.onDeleteReport,
        onUpdateReportStatus = callbacks.onUpdateReportStatus,
        onUpdateReportStatusAndNotes = callbacks.onUpdateReportStatusAndNotes
    )
}

/**
 * Overload kompatibilitas tipis (tanpa percabangan/elvis bertumpuk) agar pemanggil lama
 * tetap terkompilasi tanpa memindahkan atau menghapus parameter apa pun.
 */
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
    openReportIdRequestId: Int = 0,
    initialReportId: String? = null,
    onReportRouteConsumed: (() -> Unit)? = null,
    openEOfficeMailRequestId: Int = 0,
    initialEOfficeMailId: String? = null,
    onEOfficeMailRouteConsumed: (() -> Unit)? = null,
    capSyncResult: BmkgNowcastingCapSyncResult? = null,
    hydroAnomalySnapshot: HydrometeorologyAnomalySnapshot? = null,
    tmaObservations: List<TmaObservationRecord> = emptyList(),
    latestEarthquake: BmkgEarthquake? = null,
    onLoadMoreReports: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiState = OfficerDashboardUiState(
        reports = reports,
        currentDistrict = currentDistrict,
        isOfficerLoggedIn = isOfficerLoggedIn,
        officerName = officerName,
        officerBadgeId = officerBadgeId,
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
        capSyncResult = capSyncResult,
        hydroAnomalySnapshot = hydroAnomalySnapshot,
        tmaObservations = tmaObservations,
        latestEarthquake = latestEarthquake
    )
    val callbacks = OfficerDashboardCallbacks(
        onLoginClick = onLoginClick,
        onLogoutClick = onLogoutClick,
        onUpdateReportStatus = onUpdateReportStatus,
        onUpdateReportStatusAndNotes = onUpdateReportStatusAndNotes,
        onDeleteReport = onDeleteReport,
        onViewPhoto = onViewPhoto,
        onSyncReports = onSyncReports,
        onOpenKrbRtrwTab = onOpenKrbRtrwTab,
        onTteInboxRouteConsumed = onTteInboxRouteConsumed,
        onTrcCommandRouteConsumed = onTrcCommandRouteConsumed,
        onPoskoLogisticsRouteConsumed = onPoskoLogisticsRouteConsumed,
        onReportRouteConsumed = onReportRouteConsumed,
        onEOfficeMailRouteConsumed = onEOfficeMailRouteConsumed,
        onLoadMoreReports = onLoadMoreReports
    )
    OfficerDashboardConsoleView(
        uiState = uiState,
        callbacks = callbacks,
        modifier = modifier
    )
}

private fun buildOverdueSlaReports(
    isSandboxModeActive: Boolean,
    sandboxReportsList: List<CitizenDisasterReport>,
    overdueSlaEntities: List<com.example.data.local.CitizenDisasterReportEntity>
): List<CitizenDisasterReport> {
    if (isSandboxModeActive) {
        return sandboxReportsList.filter { report ->
            report.slaExceededAt != null &&
                report.kalaksaReason.isNullOrBlank() &&
                !CitizenReporterTypes.isSlaExempt(report.jenisPelapor)
        }
    }
    return overdueSlaEntities
        .filterNot { entity -> CitizenReporterTypes.isSlaExempt(entity.jenisPelapor) }
        .map { entity ->
            CitizenDisasterReport(
                id = entity.id,
                disasterType = entity.disasterType,
                incidentTime = entity.incidentTime,
                incidentLocation = entity.incidentLocation,
                district = entity.district,
                village = entity.village,
                latitude = entity.latitude,
                longitude = entity.longitude,
                status = entity.status,
                slaExceededAt = entity.slaExceededAt,
                kalaksaReason = entity.kalaksaReason,
                jenisPelapor = entity.jenisPelapor
            )
        }
}

private fun mergeLiveReports(
    reports: List<CitizenDisasterReport>,
    realtimeCloudReports: List<CitizenDisasterReport>,
    isSandboxModeActive: Boolean,
    sandboxReportsList: List<CitizenDisasterReport>
): List<CitizenDisasterReport> {
    if (isSandboxModeActive) return sandboxReportsList.sortedByDescending { it.timestamp }
    if (realtimeCloudReports.isEmpty()) return reports.sortedByDescending { it.timestamp }
    val combinedMap = LinkedHashMap<String, CitizenDisasterReport>()
    for (local in reports) {
        combinedMap[local.id] = local
    }
    for (remote in realtimeCloudReports) {
        val existing = combinedMap[remote.id]
        if (existing == null) {
            combinedMap[remote.id] = remote
        } else {
            val bestPhoto = ImageUtils.selectBestPhotoUri(remote.photoUri, existing.photoUri)
            val remoteRank = CitizenReportStatusHelper.statusRank(remote.status)
            val localRank = CitizenReportStatusHelper.statusRank(existing.status)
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
    return combinedMap.values.sortedByDescending { it.timestamp }
}

private fun filterOfficerReports(
    liveReports: List<CitizenDisasterReport>,
    dashboardSubTab: Int,
    selectedStatusFilter: String,
    selectedCategoryFilter: String,
    selectedDistrictFilter: String,
    onlyWithCasualties: Boolean,
    debouncedSearchQuery: String
): List<CitizenDisasterReport> {
    val baseReports = when (dashboardSubTab) {
        1 -> liveReports.filter {
            CitizenReportStatusHelper.isResolved(it.status) ||
                CitizenReportStatusHelper.isHoax(it.status)
        }
        else -> liveReports.filter {
            !CitizenReportStatusHelper.isResolved(it.status) &&
                !CitizenReportStatusHelper.isHoax(it.status)
        }
    }
    return baseReports.filter { rep ->
        val matchesStatus = CitizenReportStatusHelper.matchesFilter(rep.status, selectedStatusFilter)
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

@Composable
private fun OfficerDashboardHeader(
    context: Context,
    state: OfficerDashboardState,
    isOfficerLoggedIn: Boolean,
    hasVerifiedOfficerSession: Boolean,
    isDemoSessionActive: Boolean,
    isSandboxModeActive: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerShift: String,
    officerRole: String,
    currentUserRole: UserRole,
    isManajerRole: Boolean,
    canAccessSystemSettings: Boolean,
    isAdminSessionForTteNotification: Boolean,
    pendingTteRequests: List<SignatureRequestRecord>,
    liveReports: List<CitizenDisasterReport>,
    totalCount: Int,
    pendingCount: Int,
    validatedCount: Int,
    resolvedCount: Int,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onOpenFieldDoc: () -> Unit,
    onRequestProtected: (String, () -> Unit) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isDemoSessionActive) {
            DemoSandboxModeBanner(onLogoutClick = onLogoutClick)
        }

        val alertReport = state.activeRealtimeAlertReport
        if (alertReport != null) {
            OfficerRealtimeRedAlertBanner(
                alertReport = alertReport,
                unacknowledgedCount = state.unacknowledgedAlertQueue.size.coerceAtLeast(1),
                onInspectAndAcknowledge = { targetReport ->
                    state.realtimeNewReportDetector.markReportAsRead(targetReport.id)
                    state.pinnedReportForMap = targetReport
                    state.dashboardSubTab = 0
                    state.selectedStatusFilter = "Semua"
                    state.selectedCategoryFilter = "Semua Kategori"
                    state.selectedDistrictFilter = "Semua Kecamatan"
                    state.onlyWithCasualties = false
                    val remaining = state.unacknowledgedAlertQueue.filterNot { it.id == targetReport.id }
                    state.unacknowledgedAlertQueue = remaining
                    state.activeRealtimeAlertReport = remaining.firstOrNull()
                    Toast.makeText(
                        context,
                        "Membuka & memfokuskan laporan baru ${targetReport.id} di Peta & Antrean Aktif.",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onDismissAlarm = { targetReport ->
                    state.realtimeNewReportDetector.markReportAsRead(targetReport.id)
                    val remaining = state.unacknowledgedAlertQueue.filterNot { it.id == targetReport.id }
                    state.unacknowledgedAlertQueue = remaining
                    state.activeRealtimeAlertReport = remaining.firstOrNull()
                }
            )
        }

        if (!isAdminSessionForTteNotification && pendingTteRequests.isNotEmpty()) {
            val firstRequest = pendingTteRequests.first()
            PendingTteSignatoryBanner(
                pendingCount = pendingTteRequests.size,
                latestTitle = firstRequest.docTitle,
                latestRequester = firstRequest.requestedByName,
                onClick = { state.showTteInboxModule = true }
            )
        }

        OfficerCommandBarSection(
            isOfficerLoggedIn = isOfficerLoggedIn,
            hasVerifiedOfficerSession = hasVerifiedOfficerSession,
            isDemoSessionActive = isDemoSessionActive,
            isSandboxModeActive = isSandboxModeActive,
            officerName = officerName,
            officerBadgeId = officerBadgeId,
            officerRole = officerRole,
            officerShift = officerShift,
            currentUserRole = currentUserRole,
            isManajerRole = isManajerRole,
            canAccessSystemSettings = canAccessSystemSettings,
            officerAuthManager = state.officerAuthManager,
            liveReports = liveReports,
            totalCount = totalCount,
            pendingCount = pendingCount,
            validatedCount = validatedCount,
            resolvedCount = resolvedCount,
            isAdminSessionForTteNotification = isAdminSessionForTteNotification,
            pendingTteRequests = pendingTteRequests,
            monthlyArchiveSnapshot = state.monthlyArchiveSnapshot,
            onLoginClick = onLoginClick,
            onLogoutClick = onLogoutClick,
            onToggleSandboxPanel = { state.showSandboxPanel = !state.showSandboxPanel },
            onShowChangePinDialog = { state.showChangePinDialog = true },
            onShowShareJpgDialog = { state.showShareJpgDialog = true },
            onShowDalaModule = { state.showDalaModule = true },
            onShowFieldDocModule = onOpenFieldDoc,
            onShowFormLaporanHarian = { state.showFormLaporanHarian = true },
            onShowVolunteerModule = { state.showVolunteerModule = true },
            onShowDownloadVolunteerArchiveDialog = { state.showDownloadVolunteerArchiveDialog = true },
            onShowShiftModule = { state.showShiftModule = true },
            onShowPoskoLogisticsModule = { state.showPoskoLogisticsModule = true },
            onShowEOfficeModule = { state.showEOfficeModule = true },
            onShowTteInboxModule = { state.showTteInboxModule = true },
            onShowMonthlyDailyArchiveDialog = { state.showMonthlyDailyArchiveDialog = true },
            onShowFourEyesSirenModule = { state.showFourEyesSirenModule = true },
            onOpenTrcCommand = { subTab, instructionId ->
                state.pendingTrcSubTab = subTab
                state.pendingIcInstructionId = instructionId
                state.showTrcCommandModule = true
            },
            onOpenKelolaPersonil = {
                onRequestProtected("Kelola Direktori Personil BPBD") {
                    state.rosterList = state.officerAuthManager.getOfficerRoster()
                    state.showRosterDialog = true
                }
            },
            onOpenPengaturanSistem = {
                onRequestProtected("Pengaturan Sistem & Keamanan Perangkat") {
                    state.dashboardSubTab = 3
                }
            },
            onShowJarvisStandby = { state.showJarvisPreview = true },
            onShowJarvisNlsPermission = { state.showJarvisNlsPermission = true }
        )

        if (isOfficerLoggedIn && (isSandboxModeActive || state.showSandboxPanel)) {
            SandboxTrainingControlCard(
                onOpenDailyReportForm = { state.showFormLaporanHarian = true },
                onScenarioInjected = { _ -> state.dashboardSubTab = 0 }
            )
        }
    }
}

@Composable
private fun OfficerDashboardStatusCard(
    context: Context,
    state: OfficerDashboardState,
    coroutineScope: CoroutineScope,
    reports: List<CitizenDisasterReport>,
    currentDistrict: District,
    isOfficerLoggedIn: Boolean,
    hasVerifiedOfficerSession: Boolean,
    isDemoSessionActive: Boolean,
    isSandboxModeActive: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    pendingCount: Int,
    validatedCount: Int,
    resolvedCount: Int,
    canViewStatistics: Boolean,
    canAccessSystemSettings: Boolean,
    isStrictKalaksa: Boolean,
    isActiveSlaDelegate: Boolean,
    latencyMs: Long,
    isSlowNetwork: Boolean,
    activeDevices: List<DeviceHeartbeat>,
    conflictLogs: List<SyncConflictLogEntity>,
    onLogoutClick: () -> Unit,
    onRequestProtected: (String, () -> Unit) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isSlowNetwork) {
            SlowNetworkWarningBanner(latencyMs = latencyMs)
        }

        OfficerSubTabBar(
            dashboardSubTab = state.dashboardSubTab,
            pendingCount = pendingCount,
            validatedCount = validatedCount,
            resolvedCount = resolvedCount,
            activeDevicesCount = activeDevices.size,
            canViewStatistics = canViewStatistics,
            canAccessSystemSettings = canAccessSystemSettings,
            isStrictKalaksa = isStrictKalaksa,
            isActiveSlaDelegate = isActiveSlaDelegate,
            onSelectTab = { idx ->
                if (idx == 3) {
                    if (canAccessSystemSettings && state.dashboardSubTab != 3) {
                        onRequestProtected("Pengaturan Sistem & Sync Multi-Perangkat") {
                            state.dashboardSubTab = 3
                        }
                    }
                } else {
                    state.dashboardSubTab = idx
                }
            }
        )

        if (state.dashboardSubTab == 2 && canViewStatistics) {
            DisasterMonthlyBarChartCard(reports = reports)
        }

        if (state.dashboardSubTab == 5 && (isStrictKalaksa || isActiveSlaDelegate)) {
            SlaDelegationScreen(
                actingNip = officerBadgeId,
                actingName = officerName,
                actingRole = officerRole,
                isDemoOrSandbox = isDemoSessionActive || isSandboxModeActive,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (state.dashboardSubTab == 4) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF14181F)),
                border = BorderStroke(1.dp, Color(0xFF2D3748)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(680.dp)
                    .testTag("card_pusdalops_notes_container")
            ) {
                val formattedOfficer = if (officerBadgeId.isNotBlank()) {
                    "$officerName (NIP. $officerBadgeId)"
                } else {
                    officerName
                }
                PusdalopsNotesSection(
                    officerName = formattedOfficer,
                    officerRole = officerRole,
                    currentDistrict = currentDistrict.name,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (hasVerifiedOfficerSession && state.dashboardSubTab == 3 && canAccessSystemSettings) {
            OfficerSyncDiagnosticsCard(
                context = context,
                state = state,
                coroutineScope = coroutineScope,
                hasVerifiedOfficerSession = hasVerifiedOfficerSession,
                isDemoSessionActive = isDemoSessionActive,
                isOfficerLoggedIn = isOfficerLoggedIn,
                officerName = officerName,
                officerBadgeId = officerBadgeId,
                officerRole = officerRole,
                latencyMs = latencyMs,
                isSlowNetwork = isSlowNetwork,
                activeDevices = activeDevices,
                conflictLogs = conflictLogs,
                onLogoutClick = onLogoutClick,
                onRequestProtectedAction = onRequestProtected
            )
        }
    }
}

@Composable
private fun OfficerDashboardWeatherSection(
    state: OfficerDashboardState
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val pinnedReport = state.pinnedReportForMap
        if (pinnedReport != null) {
            OfficerAutoPinMiniMapCard(rep = pinnedReport)
        }

        OfficerSearchFilterCard(
            searchQuery = state.searchQuery,
            selectedCategoryFilter = state.selectedCategoryFilter,
            selectedDistrictFilter = state.selectedDistrictFilter,
            isDistrictDropdownExpanded = state.isDistrictDropdownExpanded,
            onlyWithCasualties = state.onlyWithCasualties,
            categoryOptions = state.categoryOptions,
            districtOptions = state.districtOptions,
            onSearchQueryChange = { state.searchQuery = it },
            onCategorySelect = { state.selectedCategoryFilter = it },
            onToggleDistrictDropdown = { state.isDistrictDropdownExpanded = !state.isDistrictDropdownExpanded },
            onDistrictSelect = {
                state.selectedDistrictFilter = it
                state.isDistrictDropdownExpanded = false
            },
            onToggleCasualties = { state.onlyWithCasualties = !state.onlyWithCasualties }
        )
    }
}

@Composable
private fun OfficerDashboardReportsSection(
    state: OfficerDashboardState,
    hasVerifiedOfficerSession: Boolean,
    isOfficerLoggedIn: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    reports: List<CitizenDisasterReport>,
    filteredCount: Int
) {
    OfficerReportsHeaderSection(
        dashboardSubTab = state.dashboardSubTab,
        hasVerifiedOfficerSession = hasVerifiedOfficerSession,
        isOfficerLoggedIn = isOfficerLoggedIn,
        officerName = officerName,
        officerBadgeId = officerBadgeId,
        officerRole = officerRole,
        reports = reports,
        filteredCount = filteredCount,
        onOpenMonthlyArchive = { state.showMonthlyDailyArchiveDialog = true },
        onOpenShareJpg = { state.showShareJpgDialog = true }
    )
}

@Composable
private fun OfficerDashboardLazyContent(
    context: Context,
    state: OfficerDashboardState,
    coroutineScope: CoroutineScope,
    reports: List<CitizenDisasterReport>,
    liveReports: List<CitizenDisasterReport>,
    currentDistrict: District,
    isOfficerLoggedIn: Boolean,
    hasVerifiedOfficerSession: Boolean,
    isDemoSessionActive: Boolean,
    isSandboxModeActive: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerShift: String,
    officerRole: String,
    currentUserRole: UserRole,
    isManajerRole: Boolean,
    canAccessSystemSettings: Boolean,
    canViewStatistics: Boolean,
    canDeleteReports: Boolean,
    isStrictKalaksa: Boolean,
    isActiveSlaDelegate: Boolean,
    isAdminSessionForTteNotification: Boolean,
    pendingTteRequests: List<SignatureRequestRecord>,
    latencyMs: Long,
    isSlowNetwork: Boolean,
    activeDevices: List<DeviceHeartbeat>,
    conflictLogs: List<SyncConflictLogEntity>,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onUpdateReportStatus: (String, String) -> Unit,
    onDeleteReport: ((String) -> Unit)?,
    onViewPhoto: (String, CitizenDisasterReport) -> Unit,
    onLoadMoreReports: (() -> Unit)?,
    onOpenFieldDoc: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalCount = liveReports.size
    val pendingCount = remember(liveReports) { liveReports.count { CitizenReportStatusHelper.isPending(it.status) } }
    val validatedCount = remember(liveReports) { liveReports.count { CitizenReportStatusHelper.isValidated(it.status) } }
    val resolvedCount = remember(liveReports) { liveReports.count { CitizenReportStatusHelper.isResolved(it.status) } }

    val filteredReports = remember(
        liveReports,
        state.dashboardSubTab,
        state.selectedStatusFilter,
        state.selectedCategoryFilter,
        state.selectedDistrictFilter,
        state.onlyWithCasualties,
        state.debouncedSearchQuery
    ) {
        filterOfficerReports(
            liveReports = liveReports,
            dashboardSubTab = state.dashboardSubTab,
            selectedStatusFilter = state.selectedStatusFilter,
            selectedCategoryFilter = state.selectedCategoryFilter,
            selectedDistrictFilter = state.selectedDistrictFilter,
            onlyWithCasualties = state.onlyWithCasualties,
            debouncedSearchQuery = state.debouncedSearchQuery
        )
    }

    val requestProtected: (String, () -> Unit) -> Unit = { title, action ->
        state.requestAdminProtectedAction(
            context = context,
            coroutineScope = coroutineScope,
            hasVerifiedOfficerSession = hasVerifiedOfficerSession,
            officerBadgeId = officerBadgeId,
            officerName = officerName,
            officerRole = officerRole,
            onLogoutClick = onLogoutClick,
            title = title,
            action = action
        )
    }

    val officerListState = rememberLazyListState()
    LaunchedEffect(officerListState, filteredReports.size, onLoadMoreReports) {
        val loader = onLoadMoreReports
        if (loader == null || filteredReports.size < 18) return@LaunchedEffect
        snapshotFlow {
            val lastItem = officerListState.layoutInfo.visibleItemsInfo.lastOrNull()
            if (lastItem != null) lastItem.index else -1
        }.collect { lastVisible ->
            val totalItems = officerListState.layoutInfo.totalItemsCount
            if (totalItems > 0 && lastVisible >= (totalItems - 3).coerceAtLeast(17)) {
                loader.invoke()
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
        item(key = "officer_dashboard_header_section") {
            OfficerDashboardHeader(
                context = context,
                state = state,
                isOfficerLoggedIn = isOfficerLoggedIn,
                hasVerifiedOfficerSession = hasVerifiedOfficerSession,
                isDemoSessionActive = isDemoSessionActive,
                isSandboxModeActive = isSandboxModeActive,
                officerName = officerName,
                officerBadgeId = officerBadgeId,
                officerShift = officerShift,
                officerRole = officerRole,
                currentUserRole = currentUserRole,
                isManajerRole = isManajerRole,
                canAccessSystemSettings = canAccessSystemSettings,
                isAdminSessionForTteNotification = isAdminSessionForTteNotification,
                pendingTteRequests = pendingTteRequests,
                liveReports = liveReports,
                totalCount = totalCount,
                pendingCount = pendingCount,
                validatedCount = validatedCount,
                resolvedCount = resolvedCount,
                onLoginClick = onLoginClick,
                onLogoutClick = onLogoutClick,
                onOpenFieldDoc = onOpenFieldDoc,
                onRequestProtected = requestProtected
            )
        }

        item(key = "officer_dashboard_status_card_section") {
            OfficerDashboardStatusCard(
                context = context,
                state = state,
                coroutineScope = coroutineScope,
                reports = reports,
                currentDistrict = currentDistrict,
                isOfficerLoggedIn = isOfficerLoggedIn,
                hasVerifiedOfficerSession = hasVerifiedOfficerSession,
                isDemoSessionActive = isDemoSessionActive,
                isSandboxModeActive = isSandboxModeActive,
                officerName = officerName,
                officerBadgeId = officerBadgeId,
                officerRole = officerRole,
                pendingCount = pendingCount,
                validatedCount = validatedCount,
                resolvedCount = resolvedCount,
                canViewStatistics = canViewStatistics,
                canAccessSystemSettings = canAccessSystemSettings,
                isStrictKalaksa = isStrictKalaksa,
                isActiveSlaDelegate = isActiveSlaDelegate,
                latencyMs = latencyMs,
                isSlowNetwork = isSlowNetwork,
                activeDevices = activeDevices,
                conflictLogs = conflictLogs,
                onLogoutClick = onLogoutClick,
                onRequestProtected = requestProtected
            )
        }

        item(key = "officer_dashboard_weather_filter_section") {
            OfficerDashboardWeatherSection(state = state)
        }

        item(key = "officer_dashboard_reports_header_section") {
            OfficerDashboardReportsSection(
                state = state,
                hasVerifiedOfficerSession = hasVerifiedOfficerSession,
                isOfficerLoggedIn = isOfficerLoggedIn,
                officerName = officerName,
                officerBadgeId = officerBadgeId,
                officerRole = officerRole,
                reports = reports,
                filteredCount = filteredReports.size
            )
        }

        if (filteredReports.isEmpty()) {
            item { OfficerEmptyReportsCard(isArchiveTab = state.dashboardSubTab == 1) }
        } else {
            items(filteredReports, key = { it.id }) { report ->
                val deleteAction: (() -> Unit)? = if (canDeleteReports && onDeleteReport != null) {
                    { state.reportPendingDeletion = report }
                } else {
                    null
                }
                OfficerIncidentReportCard(
                    report = report,
                    isOfficerLoggedIn = isOfficerLoggedIn,
                    officerName = officerName,
                    officerRole = officerRole,
                    onInspectMapPin = {
                        state.pinnedReportForMap = report
                        Toast.makeText(
                            context,
                            "Pin peta dipusatkan ke #${report.id.takeLast(7)} (${report.village})",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onUpdateStatus = { targetStatus ->
                        handleOfficerStatusUpdate(
                            context = context,
                            isOfficerLoggedIn = isOfficerLoggedIn,
                            officerName = officerName,
                            officerRole = officerRole,
                            reportId = report.id,
                            targetStatus = targetStatus,
                            onUpdateReportStatus = onUpdateReportStatus,
                            onLoginClick = onLoginClick
                        )
                    },
                    onDeleteReport = deleteAction,
                    onOpenNoteEditor = {
                        if (isOfficerLoggedIn) {
                            state.noteEditingReport = report
                            state.followUpNoteText = report.additionalNotes
                            state.followUpStatusTarget = report.status
                        } else {
                            onLoginClick()
                        }
                    },
                    onViewPhoto = { photoUri -> onViewPhoto(photoUri, report) },
                    onMarkHoax = {
                        if (isOfficerLoggedIn) state.reportPendingHoax = report else onLoginClick()
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(30.dp)) }
    }
}

private fun handleOfficerStatusUpdate(
    context: Context,
    isOfficerLoggedIn: Boolean,
    officerName: String,
    officerRole: String,
    reportId: String,
    targetStatus: String,
    onUpdateReportStatus: (String, String) -> Unit,
    onLoginClick: () -> Unit
) {
    if (!isOfficerLoggedIn) {
        onLoginClick()
        return
    }
    if (targetStatus.equals("Divalidasi", ignoreCase = true)) {
        if (!UserRole.canValidateReports(officerRole)) {
            Toast.makeText(
                context,
                "Akses Ditolak (RBAC): Tombol Validasi Laporan hanya untuk Manajer, Pengawas, Supervisor, atau Koord. Administrasi.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            onUpdateReportStatus(reportId, targetStatus)
            Toast.makeText(
                context,
                "Status laporan #${reportId.takeLast(7)} divalidasi oleh $officerName ($officerRole)",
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
            onUpdateReportStatus(reportId, targetStatus)
            Toast.makeText(
                context,
                "Status laporan #${reportId.takeLast(7)} diperbarui menjadi '$targetStatus' oleh $officerName ($officerRole)",
                Toast.LENGTH_SHORT
            ).show()
        }
    } else {
        onUpdateReportStatus(reportId, targetStatus)
        Toast.makeText(
            context,
            "Status laporan #${reportId.takeLast(7)} diperbarui menjadi '$targetStatus' oleh $officerName",
            Toast.LENGTH_SHORT
        ).show()
    }
}

@Composable
private fun OfficerSyncDiagnosticsCard(
    context: Context,
    state: OfficerDashboardState,
    coroutineScope: CoroutineScope,
    hasVerifiedOfficerSession: Boolean,
    isDemoSessionActive: Boolean,
    isOfficerLoggedIn: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    latencyMs: Long,
    isSlowNetwork: Boolean,
    activeDevices: List<DeviceHeartbeat>,
    conflictLogs: List<SyncConflictLogEntity>,
    onLogoutClick: () -> Unit,
    onRequestProtectedAction: (String, () -> Unit) -> Unit
) {
    SyncDiagnosticsSection(
        latencyMs = latencyMs,
        isSlowNetwork = isSlowNetwork,
        activeDevices = activeDevices,
        conflictLogs = conflictLogs,
        integrityResult = state.integrityCheckResult,
        isCheckingIntegrity = state.isCheckingIntegrity,
        securitySessions = state.securitySessionsList,
        loginActivities = state.loginActivitiesList,
        isSyncingSecurity = state.isSyncingSecurityActivities,
        onSyncSecurityNow = {
            coroutineScope.launch {
                state.runFullSecurityActivitySync(
                    hasVerifiedOfficerSession = hasVerifiedOfficerSession,
                    isDemoSessionActive = isDemoSessionActive,
                    isOfficerLoggedIn = isOfficerLoggedIn,
                    officerBadgeId = officerBadgeId,
                    officerName = officerName,
                    officerRole = officerRole,
                    activeDevices = activeDevices
                )
                Toast.makeText(
                    context,
                    "Sinkronisasi ${state.securitySessionsList.size} sesi perangkat & ${state.loginActivitiesList.size} aktivitas login selesai.",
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
            onRequestProtectedAction(actionLabel) {
                coroutineScope.launch {
                    val res = state.securityManager.verifyDeviceSessionByAdmin(
                        session = session,
                        adminName = officerName.ifBlank { "Admin Pusdalops" },
                        approved = approved,
                        note = note
                    )
                    res.getOrNull()?.let { updated ->
                        state.securitySessionsList = state.securitySessionsList.map {
                            if (it.officerNip.equals(updated.officerNip, ignoreCase = true)) updated else it
                        }
                        state.loginActivitiesList = state.securityManager.fetchLoginActivities()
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
            onRequestProtectedAction(actionLabel) {
                val normalizedNip = session.officerNip.trim().lowercase()
                val isSelfSession = officerBadgeId.trim().equals(session.officerNip.trim(), ignoreCase = true)
                state.revokedNipsInSession = state.revokedNipsInSession + normalizedNip
                state.securitySessionsList = state.securitySessionsList.filterNot {
                    it.officerNip.trim().equals(session.officerNip.trim(), ignoreCase = true)
                }
                coroutineScope.launch {
                    state.securityManager.deleteSecuritySession(
                        officerNip = session.officerNip,
                        purgeActivities = false,
                        revokedByAdmin = officerName.ifBlank { "Admin Pusdalops" }
                    )
                    state.loginActivitiesList = state.securityManager.fetchLoginActivities()
                    if (isSelfSession) {
                        state.securityManager.clearLocalSession()
                        AuthManager.getInstance(context).signOut()
                        state.officerAuthManager.logoutOfficer()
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
            state.isCheckingIntegrity = true
            coroutineScope.launch {
                val res = IntegrityCheckWorker.performCheck(context, state.database)
                state.integrityCheckResult = res
                state.isCheckingIntegrity = false
                Toast.makeText(context, "Pengecekan Integritas selesai. Konsisten: ${res.isConsistent}", Toast.LENGTH_SHORT).show()
            }
        },
        onTestPing = {
            coroutineScope.launch {
                val lat = state.syncController.measureLatency()
                Toast.makeText(context, "Latensi saat ini: ${lat}ms", Toast.LENGTH_SHORT).show()
            }
        },
        onExportConflictLogsCsv = {
            coroutineScope.launch {
                val csv = SyncConflictHandler(context, state.database).exportConflictLogsToCsv()
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Log_Konflik_Sync_BPBD.csv")
                    putExtra(Intent.EXTRA_TEXT, csv)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Bagikan Log Konflik CSV"))
            }
        },
        onOpenDatabaseExplorer = {
            onRequestProtectedAction("Database Explorer (Room SQLite)") {
                state.showDatabaseExplorer = true
            }
        },
        onOpenFormLaporanHarian = { state.showFormLaporanHarian = true },
        onRequestProtectedAction = onRequestProtectedAction
    )
}

@Composable
private fun DemoSandboxModeBanner(onLogoutClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0C4A6E),
        border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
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
                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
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

@Composable
private fun PendingTteSignatoryBanner(
    pendingCount: Int,
    latestTitle: String,
    latestRequester: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF064E3B),
        border = BorderStroke(1.5.dp, Color(0xFF34D399)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
                    text = "Anda memiliki $pendingCount dokumen yang menunggu TTE.",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "$latestTitle • Dari $latestRequester",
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

@Composable
private fun SlowNetworkWarningBanner(latencyMs: Long) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFEF3C7),
        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfficerSubTabBar(
    dashboardSubTab: Int,
    pendingCount: Int,
    validatedCount: Int,
    resolvedCount: Int,
    activeDevicesCount: Int,
    canViewStatistics: Boolean,
    canAccessSystemSettings: Boolean,
    isStrictKalaksa: Boolean,
    isActiveSlaDelegate: Boolean,
    onSelectTab: (Int) -> Unit
) {
    val visibleSubTabs = buildList {
        add(0 to "🚨 Laporan (${pendingCount + validatedCount})")
        if (canViewStatistics) {
            add(1 to "🗄️ Arsip ($resolvedCount)")
            add(2 to "📊 Statistik")
        }
        if (canAccessSystemSettings) {
            add(3 to "⚙️ Sistem ($activeDevicesCount)")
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
                border = if (isSel) BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.65f)) else null,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelectTab(idx) }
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

@Composable
private fun OfficerAutoPinMiniMapCard(rep: CitizenDisasterReport) {
    val context = LocalContext.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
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

@Composable
private fun OfficerSearchFilterCard(
    searchQuery: String,
    selectedCategoryFilter: String,
    selectedDistrictFilter: String,
    isDistrictDropdownExpanded: Boolean,
    onlyWithCasualties: Boolean,
    categoryOptions: List<String>,
    districtOptions: List<String>,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onToggleDistrictDropdown: () -> Unit,
    onDistrictSelect: (String) -> Unit,
    onToggleCasualties: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF14181F)),
        border = BorderStroke(1.dp, Color(0xFF2D3748)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            val searchKeyboardActions = rememberFormKeyboardActions()
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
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
                        IconButton(onClick = { onSearchQueryChange("") }) {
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
                        border = BorderStroke(1.dp, if (isSel) Color(0xFF4ADE80) else Color(0xFF334155)),
                        modifier = Modifier.clickable { onCategorySelect(cat) }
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF1E1E1E),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.clickable(onClick = onToggleDistrictDropdown)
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
                    border = BorderStroke(1.dp, if (onlyWithCasualties) Color(0xFFFF5252) else Color(0xFF334155)),
                    modifier = Modifier.clickable(onClick = onToggleCasualties)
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
                    border = BorderStroke(1.dp, Color(0xFF334155)),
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
                                onClick = { onDistrictSelect(dist) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficerReportsHeaderSection(
    dashboardSubTab: Int,
    hasVerifiedOfficerSession: Boolean,
    isOfficerLoggedIn: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    reports: List<CitizenDisasterReport>,
    filteredCount: Int,
    onOpenMonthlyArchive: () -> Unit,
    onOpenShareJpg: () -> Unit
) {
    val context = LocalContext.current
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
                text = "$filteredCount laporan",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFF4ADE80),
                maxLines = 1,
                softWrap = false
            )
        }

        if (dashboardSubTab == 1 && hasVerifiedOfficerSession) {
            OutlinedButton(
                onClick = onOpenMonthlyArchive,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF0C4A6E).copy(alpha = 0.55f),
                    contentColor = Color(0xFFE0F2FE)
                ),
                border = BorderStroke(1.dp, Color(0xFF38BDF8)),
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
                onClick = onOpenShareJpg,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF052E16),
                    contentColor = Color(0xFFDCFCE7)
                ),
                border = BorderStroke(1.dp, Color(0xFF22C55E)),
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
                border = BorderStroke(1.dp, Color(0xFF2D3748)),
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
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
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
                            border = BorderStroke(1.dp, Color(0xFF4ADE80)),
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
                            onClick = onOpenShareJpg,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color(0xFF052E16),
                                contentColor = Color(0xFFDCFCE7)
                            ),
                            border = BorderStroke(1.dp, Color(0xFF22C55E)),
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
                    val rekapDocKey = TteDocumentCategory.buildStableKey(
                        TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                        "REKAP_WARGA_${exportTargetList.size}"
                    )
                    val rekapTteSpec = TteDocumentDraftSpec(
                        documentKey = rekapDocKey,
                        category = TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                        nomorSurat = OfficialDocumentNumbering.resolveSequentialOfficialNumber(
                            context = context,
                            classification = ArchiveClassification.OPERASI_DARURAT,
                            subTag = "REKAP-WARGA",
                            documentKey = rekapDocKey
                        ),
                        docTitle = "Rekapitulasi Laporan Bencana Warga (${exportTargetList.size} Kejadian)",
                        perihal = "Rekapitulasi Resmi Laporan Bencana Warga Tervalidasi (${exportTargetList.size} Kejadian)",
                        pengirimTujuan = "Pimpinan BPBD Kab. Mukomuko & Arsip Pusdalops-PB",
                        generateDraftPdfFile = {
                            ReportExporter.generateRekapLaporanDraftPdfFile(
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

@Composable
private fun OfficerEmptyReportsCard(isArchiveTab: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF14181F),
        border = BorderStroke(1.dp, Color(0xFF2D3748)),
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
                text = if (isArchiveTab) "Belum Ada Laporan yang Diarsipkan" else "Tidak Ada Laporan Aktif",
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
