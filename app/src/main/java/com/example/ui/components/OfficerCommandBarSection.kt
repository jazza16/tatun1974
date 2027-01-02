package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.fcm.FcmTokenManager
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.EmergencyModeState
import com.example.data.repository.EmergencyModeSyncRepository
import com.example.data.repository.EOfficeRepository
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.IncidentCommandRepository
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.repository.TrcRapidAssessmentRepository
import kotlinx.coroutines.launch
import com.example.model.CitizenDisasterReport
import com.example.model.EOfficeMailStatus
import com.example.model.SignatureRequestRecord
import com.example.security.UserRole
import com.example.siren.FourEyesSirenManager
import com.example.siren.FourEyesSirenState
import com.example.ui.theme.geminiGradientBorder
import com.example.util.ExecutiveSummaryPresentationPdfExporter
import com.example.util.IcCommandNotificationHelper
import com.example.util.MonthlyDailyReportArchiveManager
import com.example.util.RegionalReplicationNotePdfExporter
import com.example.util.ReportExporter
import com.example.util.SopOperasionalSipagarPdfExporter
import com.example.util.TechnicalArchitecturePdfExporter

@Composable
internal fun OfficerCommandBarSection(
    isOfficerLoggedIn: Boolean,
    hasVerifiedOfficerSession: Boolean,
    isDemoSessionActive: Boolean,
    isSandboxModeActive: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    officerShift: String,
    currentUserRole: UserRole,
    isManajerRole: Boolean,
    canAccessSystemSettings: Boolean,
    officerAuthManager: OfficerAuthManager,
    liveReports: List<CitizenDisasterReport>,
    totalCount: Int,
    pendingCount: Int,
    validatedCount: Int,
    resolvedCount: Int,
    isAdminSessionForTteNotification: Boolean,
    pendingTteRequests: List<SignatureRequestRecord>,
    monthlyArchiveSnapshot: MonthlyDailyReportArchiveManager.MonthlyArchiveSnapshot?,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onToggleSandboxPanel: () -> Unit,
    onShowChangePinDialog: () -> Unit,
    onShowShareJpgDialog: () -> Unit,
    onShowDalaModule: () -> Unit,
    onShowFieldDocModule: () -> Unit,
    onShowFormLaporanHarian: () -> Unit,
    onShowVolunteerModule: () -> Unit,
    onShowDownloadVolunteerArchiveDialog: () -> Unit,
    onShowShiftModule: () -> Unit,
    onShowPoskoLogisticsModule: () -> Unit,
    onShowEOfficeModule: () -> Unit,
    onShowTteInboxModule: () -> Unit,
    onShowMonthlyDailyArchiveDialog: () -> Unit,
    onShowFourEyesSirenModule: () -> Unit,
    onOpenTrcCommand: (subTab: Int, instructionId: String?) -> Unit,
    onOpenKelolaPersonil: () -> Unit,
    onOpenPengaturanSistem: () -> Unit,
    onShowJarvisStandby: () -> Unit = {},
    onShowJarvisNlsPermission: () -> Unit = {}
) {
    val context = LocalContext.current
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

    val icsRepo = remember(context) { IncidentCommandRepository.getInstance(context) }
    val commandRecord by icsRepo.incidentCommand.collectAsStateWithLifecycle()
    val emergencyModeRepo = remember(context) { EmergencyModeSyncRepository.getInstance(context) }
    val emergencyModeState by emergencyModeRepo.state.collectAsStateWithLifecycle()
    val isPureAdminForEmergencyMode = isOfficerLoggedIn && !isSandboxModeActive &&
        !isDemoSessionActive &&
        officerAuthManager.isAdminTteNotificationExcludedSession()
    val isAdminForEmergencyMode = isOfficerLoggedIn && !isSandboxModeActive &&
        !isDemoSessionActive &&
        EmergencyModeSyncRepository.isAdminAuthorizedForToggle(
            isAdminSessionActive = isPureAdminForEmergencyMode,
            officerRole = officerRole
        )
    LaunchedEffect(emergencyModeRepo) {
        emergencyModeRepo.startRealtimeListener()
    }
    val trcRepo = remember(context) { TrcRapidAssessmentRepository.getInstance(context) }
    val trcAssessment by trcRepo.assessment.collectAsStateWithLifecycle()

    OfficerCommandBarPreviewDialogs(
        showTechnicalDocDialog = showTechnicalDocDialog && canAccessTechnicalDoc,
        showKeynoteDocDialog = showKeynoteDocDialog && canAccessTechnicalDoc,
        showSopOperasionalDialog = showSopOperasionalDialog && isAdminSessionForSop,
        showRegionalReplicationDialog = showRegionalReplicationDialog && isAdminSessionForSop,
        showExecutiveSummaryDialog = showExecutiveSummaryDialog && isAdminSessionForSop,
        showPreparednessCloudPanel = showPreparednessCloudPanel && isOfficerLoggedIn,
        showSirenConfirmDialog = showSirenConfirmDialog,
        officerName = officerName,
        officerBadgeId = officerBadgeId,
        officerRole = officerRole,
        onDismissTechnicalDoc = { showTechnicalDocDialog = false },
        onDismissKeynoteDoc = { showKeynoteDocDialog = false },
        onDismissSopOperasional = { showSopOperasionalDialog = false },
        onDismissRegionalReplication = { showRegionalReplicationDialog = false },
        onDismissExecutiveSummary = { showExecutiveSummaryDialog = false },
        onDismissPreparednessCloud = { showPreparednessCloudPanel = false },
        onDismissSirenConfirm = { showSirenConfirmDialog = false },
        onConfirmSiren = {
            showSirenConfirmDialog = false
            onShowFourEyesSirenModule()
        }
    )

    val commandCardShape = RoundedCornerShape(18.dp)
    Card(
        shape = commandCardShape,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF12161D)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .geminiGradientBorder(borderWidth = 2.dp, shape = commandCardShape)
            .testTag("officer_command_bar")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            OfficerCommandBarHeader(
                isOfficerLoggedIn = isOfficerLoggedIn,
                isDemoSessionActive = isDemoSessionActive,
                isSandboxModeActive = isSandboxModeActive,
                canAccessTechnicalDoc = canAccessTechnicalDoc,
                isAdminSessionForSop = isAdminSessionForSop,
                isExportAuthorized = isExportAuthorized,
                canShareReportJpg = canShareReportJpg,
                officerName = officerName,
                officerBadgeId = officerBadgeId,
                liveReports = liveReports,
                showOverflowMenu = showOverflowMenu,
                onShowOverflowMenuChange = { showOverflowMenu = it },
                onShowTechnicalDoc = { showTechnicalDocDialog = true },
                onShowKeynoteDoc = { showKeynoteDocDialog = true },
                onShowSopOperasional = { showSopOperasionalDialog = true },
                onShowRegionalReplication = { showRegionalReplicationDialog = true },
                onShowExecutiveSummary = { showExecutiveSummaryDialog = true },
                onShowPreparednessCloud = { showPreparednessCloudPanel = true },
                onShowShareJpgDialog = onShowShareJpgDialog,
                onToggleSandboxPanel = onToggleSandboxPanel,
                onShowChangePinDialog = onShowChangePinDialog,
                onLogoutClick = onLogoutClick
            )

            Spacer(modifier = Modifier.height(6.dp))
            OperationalLegalBasisBadge(
                moduleCode = "MODUL KONSOL",
                isDark = true
            )

            if (isOfficerLoggedIn) {
                Spacer(modifier = Modifier.height(10.dp))
                OfficerInfoSummaryCard(
                    hasVerifiedOfficerSession = hasVerifiedOfficerSession,
                    currentUserRole = currentUserRole,
                    officerName = officerName,
                    officerBadgeId = officerBadgeId,
                    officerRole = officerRole,
                    officerShift = officerShift
                )

                Spacer(modifier = Modifier.height(10.dp))
                OfficerCommandBarIcsBanner(
                    commandRecord = commandRecord,
                    emergencyModeState = emergencyModeState,
                    emergencyModeRepo = emergencyModeRepo,
                    isAdminForEmergencyMode = isAdminForEmergencyMode,
                    isAdminSessionActive = isPureAdminForEmergencyMode,
                    officerName = officerName,
                    officerBadgeId = officerBadgeId,
                    officerRole = officerRole,
                    onOpenTrcCommand = onOpenTrcCommand
                )

                Spacer(modifier = Modifier.height(10.dp))
                OfficerTriageMetricsCard(
                    totalCount = totalCount,
                    totalEvacuees = trcAssessment.totalEvacuees,
                    pendingCount = pendingCount,
                    validatedCount = validatedCount,
                    resolvedCount = resolvedCount
                )

                Spacer(modifier = Modifier.height(8.dp))
                OfficerCommandBarActionsSection(
                    hasVerifiedOfficerSession = hasVerifiedOfficerSession,
                    isSandboxModeActive = isSandboxModeActive,
                    officerBadgeId = officerBadgeId,
                    isAdminSessionForTteNotification = isAdminSessionForTteNotification,
                    pendingTteRequests = pendingTteRequests,
                    monthlyArchiveSnapshot = monthlyArchiveSnapshot,
                    canShareReportJpg = canShareReportJpg,
                    canAccessTechnicalDoc = canAccessTechnicalDoc,
                    isAdminSessionForSop = isAdminSessionForSop,
                    isManajerRole = isManajerRole,
                    canAccessSystemSettings = canAccessSystemSettings,
                    onShowDalaModule = onShowDalaModule,
                    onShowFieldDocModule = onShowFieldDocModule,
                    onShowFormLaporanHarian = onShowFormLaporanHarian,
                    onShowVolunteerModule = onShowVolunteerModule,
                    onOpenFormRapidTrc = { onOpenTrcCommand(1, null) },
                    onShowShiftModule = onShowShiftModule,
                    onShowPoskoLogisticsModule = onShowPoskoLogisticsModule,
                    onShowEOfficeModule = onShowEOfficeModule,
                    onShowTteInboxModule = onShowTteInboxModule,
                    onShowMonthlyDailyArchiveDialog = onShowMonthlyDailyArchiveDialog,
                    onShowShareJpgDialog = onShowShareJpgDialog,
                    onShowSirenConfirmDialog = { showSirenConfirmDialog = true },
                    onShowTechnicalDoc = { showTechnicalDocDialog = true },
                    onShowKeynoteDoc = { showKeynoteDocDialog = true },
                    onShowSopOperasional = { showSopOperasionalDialog = true },
                    onShowRegionalReplication = { showRegionalReplicationDialog = true },
                    onShowExecutiveSummary = { showExecutiveSummaryDialog = true },
                    onOpenKelolaPersonil = onOpenKelolaPersonil,
                    onOpenPengaturanSistem = onOpenPengaturanSistem,
                    onShowJarvisStandby = onShowJarvisStandby,
                    onShowJarvisNlsPermission = onShowJarvisNlsPermission
                )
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

@Composable
private fun OfficerCommandBarPreviewDialogs(
    showTechnicalDocDialog: Boolean,
    showKeynoteDocDialog: Boolean,
    showSopOperasionalDialog: Boolean,
    showRegionalReplicationDialog: Boolean,
    showExecutiveSummaryDialog: Boolean,
    showPreparednessCloudPanel: Boolean,
    showSirenConfirmDialog: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    onDismissTechnicalDoc: () -> Unit,
    onDismissKeynoteDoc: () -> Unit,
    onDismissSopOperasional: () -> Unit,
    onDismissRegionalReplication: () -> Unit,
    onDismissExecutiveSummary: () -> Unit,
    onDismissPreparednessCloud: () -> Unit,
    onDismissSirenConfirm: () -> Unit,
    onConfirmSiren: () -> Unit
) {
    if (showTechnicalDocDialog) {
        TechnicalArchitecturePdfExporter.TechnicalArchitecturePreviewDialog(
            officerName = officerName,
            officerNip = officerBadgeId,
            onDismiss = onDismissTechnicalDoc
        )
    }

    if (showKeynoteDocDialog) {
        TechnicalArchitecturePdfExporter.KeynoteLaunchingPreviewDialog(
            onDismiss = onDismissKeynoteDoc
        )
    }

    if (showSopOperasionalDialog) {
        SopOperasionalSipagarPdfExporter.SopOperasionalPreviewDialog(
            officerName = officerName,
            officerNip = officerBadgeId,
            onDismiss = onDismissSopOperasional
        )
    }

    if (showRegionalReplicationDialog) {
        RegionalReplicationNotePdfExporter.RegionalReplicationPreviewDialog(
            officerName = officerName,
            officerNip = officerBadgeId,
            onDismiss = onDismissRegionalReplication
        )
    }

    if (showExecutiveSummaryDialog) {
        ExecutiveSummaryPresentationPdfExporter.ExecutiveSummaryPreviewDialog(
            officerName = officerName,
            officerNip = officerBadgeId,
            onDismiss = onDismissExecutiveSummary
        )
    }

    if (showPreparednessCloudPanel) {
        PusdalopsPreparednessCloudPanelDialog(
            officerName = officerName,
            officerNip = officerBadgeId,
            officerRole = officerRole,
            onDismiss = onDismissPreparednessCloud
        )
    }

    if (showSirenConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissSirenConfirm,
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
                    onClick = onConfirmSiren,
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
                    onClick = onDismissSirenConfirm,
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
}

@Composable
private fun OfficerCommandBarHeader(
    isOfficerLoggedIn: Boolean,
    isDemoSessionActive: Boolean,
    isSandboxModeActive: Boolean,
    canAccessTechnicalDoc: Boolean,
    isAdminSessionForSop: Boolean,
    isExportAuthorized: Boolean,
    canShareReportJpg: Boolean,
    officerName: String,
    officerBadgeId: String,
    liveReports: List<CitizenDisasterReport>,
    showOverflowMenu: Boolean,
    onShowOverflowMenuChange: (Boolean) -> Unit,
    onShowTechnicalDoc: () -> Unit,
    onShowKeynoteDoc: () -> Unit,
    onShowSopOperasional: () -> Unit,
    onShowRegionalReplication: () -> Unit,
    onShowExecutiveSummary: () -> Unit,
    onShowPreparednessCloud: () -> Unit,
    onShowShareJpgDialog: () -> Unit,
    onToggleSandboxPanel: () -> Unit,
    onShowChangePinDialog: () -> Unit,
    onLogoutClick: () -> Unit
) {
    val context = LocalContext.current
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
                    border = BorderStroke(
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

                Box {
                    IconButton(
                        onClick = { onShowOverflowMenuChange(true) },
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
                        onDismissRequest = { onShowOverflowMenuChange(false) },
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
                                    onShowOverflowMenuChange(false)
                                    onShowTechnicalDoc()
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
                                    onShowOverflowMenuChange(false)
                                    onShowKeynoteDoc()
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
                                        onShowOverflowMenuChange(false)
                                        onShowSopOperasional()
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
                                        onShowOverflowMenuChange(false)
                                        onShowRegionalReplication()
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
                                        onShowOverflowMenuChange(false)
                                        onShowExecutiveSummary()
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
                                    onShowOverflowMenuChange(false)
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
                                    onShowOverflowMenuChange(false)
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
                                    onShowOverflowMenuChange(false)
                                    onShowShareJpgDialog()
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
                                    onShowOverflowMenuChange(false)
                                    onShowPreparednessCloud()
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
                                onShowOverflowMenuChange(false)
                                onToggleSandboxPanel()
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
                                    onShowOverflowMenuChange(false)
                                    onShowChangePinDialog()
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
                                onShowOverflowMenuChange(false)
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
                    border = BorderStroke(1.dp, Color(0xFFDC2626)),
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
}

@Composable
private fun OfficerInfoSummaryCard(
    hasVerifiedOfficerSession: Boolean,
    currentUserRole: UserRole,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    officerShift: String
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF181C24),
        border = BorderStroke(1.dp, Color(0xFF2D3748)),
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
                border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.5f)),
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
                        border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.7f)),
                        modifier = Modifier.testTag("badge_rbac_tier")
                    ) {
                        Text(
                            text = currentUserRole.tierCode,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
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
                var isFcmAktif by remember(hasVerifiedOfficerSession, officerBadgeId) {
                    mutableStateOf(FcmTokenManager.isFcmActive(context))
                }
                var showFcmDiagnosticDialog by remember { mutableStateOf(false) }
                val fcmAccentColor = if (isFcmAktif) Color(0xFF4ADE80) else Color(0xFFF59E0B)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = fcmAccentColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, fcmAccentColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showFcmDiagnosticDialog = true }
                        .testTag("badge_fcm_status")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (isFcmAktif) {
                                Icons.Default.NotificationsActive
                            } else {
                                Icons.Default.NotificationsOff
                            },
                            contentDescription = "Buka diagnostik dan uji FCM",
                            tint = fcmAccentColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isFcmAktif) "FCM: Aktif • Uji" else "FCM: Nonaktif • Diagnostik",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = fcmAccentColor,
                            maxLines = 1
                        )
                    }
                }
                if (showFcmDiagnosticDialog) {
                    FcmDiagnosticDialog(
                        officerBadgeId = officerBadgeId,
                        officerName = officerName,
                        officerRole = officerRole,
                        onDismiss = {
                            isFcmAktif = FcmTokenManager.isFcmActive(context)
                            showFcmDiagnosticDialog = false
                        },
                        onFcmStatusChanged = { active ->
                            isFcmAktif = active
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun OfficerCommandBarIcsBanner(
    commandRecord: IncidentCommandRecord,
    emergencyModeState: EmergencyModeState,
    emergencyModeRepo: EmergencyModeSyncRepository,
    isAdminForEmergencyMode: Boolean,
    isAdminSessionActive: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    onOpenTrcCommand: (subTab: Int, instructionId: String?) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val activePrimaryIcAlert by IcCommandNotificationHelper.activePrimaryAlert.collectAsStateWithLifecycle()
    val latestIcInstruction = commandRecord.icInstructions.firstOrNull()
    val hasUnackedPrimaryIc = activePrimaryIcAlert != null ||
        (latestIcInstruction != null &&
            !IcCommandNotificationHelper.isSeededDefaultId(latestIcInstruction.id) &&
            !IcCommandNotificationHelper.isInstructionAcknowledged(context, latestIcInstruction.id))
    val isKondusif = emergencyModeState.isKondusif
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

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bannerBgColor,
        border = BorderStroke(width = if (hasUnackedPrimaryIc) 2.dp else 1.5.dp, color = bannerBorderColor),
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
                        text = if (hasUnackedPrimaryIc) "⚡ NOTIFIKASI PRIMER IC" else "INSIDEN KOMANDO (ICS)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = bannerBorderColor,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isAdminForEmergencyMode) {
                    val isSyncingMode = emergencyModeState.isSyncing
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1E1E1E),
                        border = BorderStroke(
                            1.dp,
                            if (isSyncingMode) Color(0xFF64748B) else bannerBorderColor.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(enabled = !isSyncingMode) {
                                val nextMode = if (isKondusif) {
                                    EmergencyModeSyncRepository.MODE_DARURAT
                                } else {
                                    EmergencyModeSyncRepository.MODE_KONDUSIF
                                }
                                coroutineScope.launch {
                                    val result = emergencyModeRepo.setEmergencyModeByAdmin(
                                        targetMode = nextMode,
                                        updatedByName = officerName,
                                        isAdminSessionActive = isAdminSessionActive,
                                        officerRole = officerRole,
                                        updatedByNip = officerBadgeId
                                    )
                                    result.onSuccess { updated ->
                                        val label = if (updated.isDarurat) "DARURAT" else "Kondusif"
                                        Toast.makeText(
                                            context,
                                            "Mode pusat disinkronkan ke $label (v${updated.version}).",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }.onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.message ?: "Gagal memperbarui Mode Darurat di server.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                            .testTag("btn_toggle_ics_banner_status")
                    ) {
                        Text(
                            text = when {
                                isSyncingMode -> "Menyimpan..."
                                isKondusif -> "Ubah ke Darurat ⇄"
                                else -> "Ubah ke Kondusif ⇄"
                            },
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSyncingMode) Color(0xFF94A3B8) else Color(0xFFE2E8F0),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isKondusif) Color(0xFF143524) else Color(0xFF45161A),
                        border = BorderStroke(
                            1.dp,
                            bannerBorderColor.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.testTag("badge_ics_banner_readonly_status")
                    ) {
                        Text(
                            text = if (isKondusif) "Kondusif" else "DARURAT",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isKondusif) Color(0xFF86EFAC) else Color(0xFFFCA5A5),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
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
                    border = BorderStroke(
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
                                        if (hasUnackedPrimaryIc) "⚡ PERINTAH PRIMER IC SEGERA" else "Mandat Terkini IC"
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
                                        IcCommandNotificationHelper.acknowledgePrimaryInstruction(
                                            context = context,
                                            instructionId = latestIcInstruction.id
                                        )
                                        onOpenTrcCommand(0, latestIcInstruction.id)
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
                onClick = { onOpenTrcCommand(0, latestIcInstruction?.id) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF14181A),
                    contentColor = Color(0xFFE2E8F0)
                ),
                border = BorderStroke(1.dp, bannerBorderColor),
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
}

@Composable
private fun OfficerTriageMetricsCard(
    totalCount: Int,
    totalEvacuees: Int,
    pendingCount: Int,
    validatedCount: Int,
    resolvedCount: Int
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF14181F),
        border = BorderStroke(1.dp, Color(0xFF2D3748)),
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
                    text = "$totalCount Aduan Masuk • $totalEvacuees Pengungsi Terdata",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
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
}

@Composable
private fun OfficerCommandBarActionsSection(
    hasVerifiedOfficerSession: Boolean,
    isSandboxModeActive: Boolean,
    officerBadgeId: String,
    isAdminSessionForTteNotification: Boolean,
    pendingTteRequests: List<SignatureRequestRecord>,
    monthlyArchiveSnapshot: MonthlyDailyReportArchiveManager.MonthlyArchiveSnapshot?,
    canShareReportJpg: Boolean,
    canAccessTechnicalDoc: Boolean,
    isAdminSessionForSop: Boolean,
    isManajerRole: Boolean,
    canAccessSystemSettings: Boolean,
    onShowDalaModule: () -> Unit,
    onShowFieldDocModule: () -> Unit,
    onShowFormLaporanHarian: () -> Unit,
    onShowVolunteerModule: () -> Unit,
    onOpenFormRapidTrc: () -> Unit,
    onShowShiftModule: () -> Unit,
    onShowPoskoLogisticsModule: () -> Unit,
    onShowEOfficeModule: () -> Unit,
    onShowTteInboxModule: () -> Unit,
    onShowMonthlyDailyArchiveDialog: () -> Unit,
    onShowShareJpgDialog: () -> Unit,
    onShowSirenConfirmDialog: () -> Unit,
    onShowTechnicalDoc: () -> Unit,
    onShowKeynoteDoc: () -> Unit,
    onShowSopOperasional: () -> Unit,
    onShowRegionalReplication: () -> Unit,
    onShowExecutiveSummary: () -> Unit,
    onOpenKelolaPersonil: () -> Unit,
    onOpenPengaturanSistem: () -> Unit,
    onShowJarvisStandby: () -> Unit = {},
    onShowJarvisNlsPermission: () -> Unit = {}
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onShowDalaModule,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF181C20),
                    contentColor = Color(0xFFE2E8F0)
                ),
                border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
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
                onClick = onShowFieldDocModule,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF181C20),
                    contentColor = Color(0xFFE2E8F0)
                ),
                border = BorderStroke(1.dp, Color(0xFFFB923C).copy(alpha = 0.75f)),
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
                onClick = onShowFormLaporanHarian,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF181C20),
                    contentColor = Color(0xFFE2E8F0)
                ),
                border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onShowVolunteerModule,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF181C20),
                    contentColor = Color(0xFFE2E8F0)
                ),
                border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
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
                onClick = onOpenFormRapidTrc,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF1E1B10),
                    contentColor = Color(0xFFFEF3C7)
                ),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.78f)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_command_bar_open_rapid_trc")
            ) {
                Icon(
                    imageVector = Icons.Default.Assessment,
                    contentDescription = "Buka Form Kaji Cepat Bencana (Rapid TRC)",
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Form Kaji Cepat",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFEF3C7),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        OutlinedButton(
            onClick = onShowShiftModule,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color(0xFF111C2E),
                contentColor = Color(0xFFF1F5F9)
            ),
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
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

        val poskoRepo = remember { PoskoLogisticsRepository.getInstance(context) }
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
            onClick = onShowPoskoLogisticsModule,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isCriticalStockGlowing) Color(0xFFDC2626) else Color(0xFF181C20)
            ),
            border = BorderStroke(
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

        val eOfficeRepo = remember(context) { EOfficeRepository.getInstance(context) }
        LaunchedEffect(hasVerifiedOfficerSession, officerBadgeId) {
            if (hasVerifiedOfficerSession) {
                eOfficeRepo.startRealtimeListeners()
                eOfficeRepo.refreshAlertsForActiveOfficer()
            }
        }
        val eOfficeIncomingMails by eOfficeRepo.incomingMails.collectAsStateWithLifecycle()
        val myPendingDispositions by eOfficeRepo.myPendingDispositions.collectAsStateWithLifecycle()
        val newIncomingMailCount = remember(eOfficeIncomingMails) {
            eOfficeIncomingMails.count { it.status == EOfficeMailStatus.BARU }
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
            onClick = onShowEOfficeModule,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (myPendingDispositions.isNotEmpty()) Color(0xFF0F2942) else Color(0xFF181C20),
                contentColor = Color(0xFFE0F2FE)
            ),
            border = BorderStroke(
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

        val showPendingTteNotice = !isAdminSessionForTteNotification && pendingTteRequests.isNotEmpty()
        val tteInboxButtonLabel = if (showPendingTteNotice) {
            "Kotak Masuk TTE • ${pendingTteRequests.size} Dokumen Menunggu"
        } else {
            "Kotak Masuk TTE • Persetujuan & Riwayat"
        }
        OutlinedButton(
            onClick = onShowTteInboxModule,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (showPendingTteNotice) Color(0xFF064E3B) else Color(0xFF181C20),
                contentColor = Color(0xFFD1FAE5)
            ),
            border = BorderStroke(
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

        val archivedMonthFolderCount = monthlyArchiveSnapshot?.archivedPreviousMonthFolders?.size ?: 0
        val archivedTteDocCount = monthlyArchiveSnapshot?.totalArchivedTteReports ?: 0
        val monthlyArchiveBtnLabel = if (archivedMonthFolderCount > 0) {
            "Arsip Bulanan Laporan • $archivedMonthFolderCount Folder ($archivedTteDocCount TTE)"
        } else {
            "Arsip Bulanan Laporan • Cover & Cetak Audit"
        }
        OutlinedButton(
            onClick = onShowMonthlyDailyArchiveDialog,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color(0xFF181C20),
                contentColor = Color(0xFFE0F2FE)
            ),
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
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

        if (canShareReportJpg) {
            OutlinedButton(
                onClick = onShowShareJpgDialog,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF052E16),
                    contentColor = Color(0xFFDCFCE7)
                ),
                border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.85f)),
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

        if (!isSandboxModeActive) {
            val jarvisDb = remember(context) { com.example.data.local.AppDatabase.getInstance(context) }
            val jarvisDraftCount by jarvisDb.aiReportDraftDao()
                .observePendingDraftCount()
                .collectAsStateWithLifecycle(initialValue = 0)
            val isNlsActive = com.example.service.JarvisStandbyManager.isNlsServiceComponentActive(context)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onShowJarvisStandby,
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF172554),
                        contentColor = Color(0xFFDBEAFE)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (jarvisDraftCount > 0) Color(0xFFF59E0B) else Color(0xFF60A5FA).copy(alpha = 0.75f)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_jarvis_preview")
                ) {
                    Icon(
                        imageVector = Icons.Default.TipsAndUpdates,
                        contentDescription = "Buka Preview Jarvis Standby Auto-Capture WA",
                        tint = if (jarvisDraftCount > 0) Color(0xFFFBBF24) else Color(0xFF93C5FD),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (jarvisDraftCount > 0) {
                            "Jarvis Standby ($jarvisDraftCount Draf AI)"
                        } else {
                            "Jarvis Standby • Draf WA Resmi"
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onShowJarvisNlsPermission,
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = if (isNlsActive) Color(0xFF064E3B) else Color(0xFF1E293B),
                            shape = RoundedCornerShape(9.dp)
                        )
                        .testTag("btn_open_jarvis_nls_settings")
                ) {
                    Icon(
                        imageVector = if (isNlsActive) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                        contentDescription = "Pengaturan Izin Akses Notifikasi Jarvis Standby",
                        tint = if (isNlsActive) Color(0xFF34D399) else Color(0xFFCBD5E1),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        val fourEyesSirenManager = remember(context) { FourEyesSirenManager.getInstance(context) }
        val sirenDrafts by fourEyesSirenManager.drafts.collectAsStateWithLifecycle()
        val pendingSirenCount = remember(sirenDrafts) {
            sirenDrafts.count { it.status == FourEyesSirenState.MENUNGGU_PERSETUJUAN }
        }
        val activeSirenCount = remember(sirenDrafts) {
            sirenDrafts.count { it.status == FourEyesSirenState.DIAKTIFKAN }
        }
        OutlinedButton(
            onClick = onShowSirenConfirmDialog,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = when {
                    activeSirenCount > 0 -> Color(0xFF3B1219)
                    pendingSirenCount > 0 -> Color(0xFF2D2112)
                    else -> Color(0xFF1C1618)
                },
                contentColor = Color(0xFFFCA5A5)
            ),
            border = BorderStroke(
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

        if (canAccessTechnicalDoc || isManajerRole || canAccessSystemSettings) {
            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(2.dp))
            if (canAccessTechnicalDoc) {
                OfficerDeveloperDocsSection(
                    isAdminSessionForSop = isAdminSessionForSop,
                    onShowTechnicalDoc = onShowTechnicalDoc,
                    onShowKeynoteDoc = onShowKeynoteDoc,
                    onShowSopOperasional = onShowSopOperasional,
                    onShowRegionalReplication = onShowRegionalReplication,
                    onShowExecutiveSummary = onShowExecutiveSummary
                )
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
                        onClick = onOpenKelolaPersonil,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF93C5FD)),
                        border = BorderStroke(1.dp, Color(0xFF1E3A8A)),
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
                        onClick = onOpenPengaturanSistem,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DD3FC)),
                        border = BorderStroke(1.dp, Color(0xFF0C4A6E)),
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
}

@Composable
private fun OfficerDeveloperDocsSection(
    isAdminSessionForSop: Boolean,
    onShowTechnicalDoc: () -> Unit,
    onShowKeynoteDoc: () -> Unit,
    onShowSopOperasional: () -> Unit,
    onShowRegionalReplication: () -> Unit,
    onShowExecutiveSummary: () -> Unit
) {
    OutlinedButton(
        onClick = onShowTechnicalDoc,
        shape = RoundedCornerShape(9.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0xFF14241B),
            contentColor = Color(0xFF86EFAC)
        ),
        border = BorderStroke(1.dp, Color(0xFF22C55E)),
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
        onClick = onShowKeynoteDoc,
        shape = RoundedCornerShape(9.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0xFF132032),
            contentColor = Color(0xFF7DD3FC)
        ),
        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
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
            onClick = onShowSopOperasional,
            shape = RoundedCornerShape(9.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color(0xFF271B0C),
                contentColor = Color(0xFFFDE68A)
            ),
            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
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
            onClick = onShowRegionalReplication,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color(0xFF0E2220),
                contentColor = Color(0xFF99F6E4)
            ),
            border = BorderStroke(1.dp, Color(0xFF14B8A6)),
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
            onClick = onShowExecutiveSummary,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color(0xFF1A1432),
                contentColor = Color(0xFFDDD6FE)
            ),
            border = BorderStroke(1.dp, Color(0xFF8B5CF6)),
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
