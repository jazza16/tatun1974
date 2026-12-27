package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MukomukoVolunteerPoskoCatalog
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.CrossModuleOpsAggregator
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.IncidentCommandRepository
import com.example.ui.jitupasna.JitupasnaPanel
import com.example.model.CrossModuleOpsSnapshot
import com.example.data.repository.PoskoLogisticCommodity
import com.example.data.repository.IncidentSummaryRepository
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.repository.TrcLogisticsFollowUpRequest
import com.example.data.repository.TrcPeriodicUpdateLog
import com.example.data.repository.TrcRapidAssessmentRepository
import com.example.data.repository.TrcRapidAssessmentState
import com.example.data.repository.TrcStandards
import com.example.model.TteDocumentCategory
import com.example.model.TteDocumentDraftSpec
import com.example.model.TteSignatoryTarget
import com.example.model.UrgentNeedCategory
import com.example.model.UrgentNeedStatus
import com.example.util.TrcRapidAssessmentPdfExporter

private val CmdNavy = Color(0xFF0F172A)
private val CmdCard = Color(0xFF1E293B)
private val CmdBorder = Color(0xFF334155)
private val CmdCyan = Color(0xFF38BDF8)
private val CmdAmber = Color(0xFFFBBF24)
private val CmdOrange = Color(0xFFEA580C)
private val CmdGreen = Color(0xFF16A34A)
private val CmdRed = Color(0xFFDC2626)

/**
 * Model Sub-Tab internal di dalam Klaster Komando TRC.
 * Mempertahankan indeks [tabIndex] (0..15) lama sehingga Composable modul tidak perlu diubah.
 */
data class KomandoSubTab(
    val title: String,
    val tabIndex: Int,
    val testTag: String
)

/**
 * 6 Klaster Induk Navigasi Layar Komando TRC & Kaji Cepat BPBD Kabupaten Mukomuko.
 * Mengkonsolidasikan seluruh 24 tab operasional (0..23) ke dalam siklus pra, saat, dan pasca-bencana.
 */
enum class KomandoCluster(
    val title: String,
    val testTag: String,
    val defaultTabIndex: Int,
    val allTabIndices: Set<Int>,
    val subTabs: List<KomandoSubTab>
) {
    KAJI_POSKO(
        title = "KOMANDO, POSKO & KEMANUSIAAN",
        testTag = "cluster_kaji_posko",
        defaultTabIndex = 0,
        allTabIndices = setOf(0, 1, 3, 7, 8, 16, 17, 19, 20),
        subTabs = listOf(
            KomandoSubTab("Kaji Cepat Insiden", 0, "tab_incident_command_system"),
            KomandoSubTab("Personil & Posko", 3, "tab_trc_posko_coordination"),
            KomandoSubTab("Kesehatan Posko", 7, "tab_trc_posko_health"),
            KomandoSubTab("Kapasitas Shelter", 8, "tab_shelter_facility"),
            KomandoSubTab("Dapur Umum & WASH", 16, "tab_dapur_umum_wash"),
            KomandoSubTab("RFL & DVI", 17, "tab_missing_rfl_dvi"),
            KomandoSubTab("Huntara & GEDSI", 19, "tab_huntara_gedsi"),
            KomandoSubTab("Ternak & Aset", 20, "tab_livestock_livelihood")
        )
    ),
    OPERASI_TRC(
        title = "OPERASI TRC & MESH",
        testTag = "cluster_operasi_trc",
        defaultTabIndex = 4,
        allTabIndices = setOf(4, 5, 6, 27),
        subTabs = listOf(
            KomandoSubTab("Personil TRC & SPT", 4, "tab_trc_personnel_spt"),
            KomandoSubTab("Aset & Alat TRC", 6, "tab_trc_asset_inventory"),
            KomandoSubTab("Mesh Offline TRC", 5, "tab_trc_tactical_mesh"),
            KomandoSubTab("Multi-Hop & Drone", 27, "tab_tactical_mesh_relay")
        )
    ),
    LOGISTIK_DONASI(
        title = "LOGISTIK, DONASI & ANGGARAN",
        testTag = "cluster_logistik_donasi",
        defaultTabIndex = 2,
        allTabIndices = setOf(2, 11, 15, 18),
        subTabs = listOf(
            KomandoSubTab("Gudang/Logistik", 2, "tab_trc_needs_logistics"),
            KomandoSubTab("Distribusi", 15, "tab_donation_csr"),
            KomandoSubTab("Manajemen Donasi", 11, "tab_donation_management"),
            KomandoSubTab("RKB, BTT & DSP", 18, "tab_btt_dsp_budget")
        )
    ),
    PASCA_BENCANA(
        title = "PASCA-BENCANA",
        testTag = "cluster_pasca_bencana",
        defaultTabIndex = 23,
        allTabIndices = setOf(23, 24, 25, 10, 28, 29),
        subTabs = listOf(
            KomandoSubTab("Ringkasan & Pintu DALA", 23, "tab_pasca_dala_overview"),
            KomandoSubTab("JITUPASNA 5 Sektor", 24, "tab_jitupasna_five_sector"),
            KomandoSubTab("R3P & Huntap", 25, "tab_r3p_huntap_tracker"),
            KomandoSubTab("Rehabilitasi Rumah", 10, "tab_rehabilitation_progress"),
            KomandoSubTab("Ekspor DIBI", 28, "tab_dibi_satudata_export"),
            KomandoSubTab("JITUPASNA HUD", 29, "tab_jitupasna_hud")
        )
    ),
    MITIGASI_EWS(
        title = "PRA-BENCANA & MITIGASI",
        testTag = "cluster_mitigasi_ews",
        defaultTabIndex = 13,
        allTabIndices = setOf(13, 14, 21, 22),
        subTabs = listOf(
            KomandoSubTab("Sensor EWS & Zonasi", 13, "tab_ews_geojson_zonasi"),
            KomandoSubTab("Alat Berat & Rute", 14, "tab_heavy_equipment_routing"),
            KomandoSubTab("Destana, KSB & SPAB", 21, "tab_destana_ksb_spab"),
            KomandoSubTab("Evakuasi Rentan", 22, "tab_vulnerable_evac_priority")
        )
    ),
    KOMANDO_PUBLIK(
        title = "PUSDALOPS, OPD & PUBLIK",
        testTag = "cluster_komando_publik",
        defaultTabIndex = 9,
        allTabIndices = setOf(9, 12, 26),
        subTabs = listOf(
            KomandoSubTab("Koordinasi OPD", 9, "tab_clustered_opd"),
            KomandoSubTab("Akun Eksternal", 26, "tab_external_cluster_portal"),
            KomandoSubTab("Transparansi Publik", 12, "tab_public_transparency")
        )
    );

    companion object {
        fun fromTabIndex(tabIndex: Int): KomandoCluster {
            return when (tabIndex) {
                0, 1, 3, 7, 8, 16, 17, 19, 20 -> KAJI_POSKO
                4, 5, 6, 27 -> OPERASI_TRC
                2, 11, 15, 18 -> LOGISTIK_DONASI
                10, 23, 24, 25, 28, 29 -> PASCA_BENCANA
                13, 14, 21, 22 -> MITIGASI_EWS
                9, 12, 26 -> KOMANDO_PUBLIK
                else -> KAJI_POSKO
            }
        }
    }
}

/**
 * Modul Sistem Informasi Insiden Komando, Kaji Cepat (Rapid Assessment) & Penugasan Personil TRC BPBD
 * Kabupaten Mukomuko — mengacu pada Peraturan Kepala BNPB Nomor 9 Tahun 2008 tentang Prosedur Tetap TRC.
 *
 * Tersinkron langsung 2-arah dengan:
 * 1. Form Pasca Bencana / DALA (`bpbd_dala_autosave_prefs`)
 * 2. Modul Manajemen Posko & Gudang Logistik (`PoskoLogisticsRepository`)
 * 3. Direktori Kontak Seluruh ASN BPBD & Otorisasi Kalaksa (`DocumentSettingsRepository`)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrcCommandAndRapidAssessmentScreen(
    officerName: String,
    officerNip: String,
    officerRole: String,
    initialSubTab: Int = 0,
    highlightIcInstructionId: String? = null,
    onOpenDalaModule: () -> Unit = {},
    onOpenPoskoLogisticsModule: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isOfficerSessionActive = OfficerAuthManager(context).isOfficerLoggedIn()
    if (!isOfficerSessionActive) {
        InternalModuleLockedScreen(
            moduleTitle = "Komando TRC & Kaji Cepat",
            testTag = "trc_screen_locked",
            onClose = onClose
        )
        return
    }
    BackHandler { onClose() }

    val trcRepo = remember(context) { TrcRapidAssessmentRepository.getInstance(context) }
    val poskoRepo = remember(context) { PoskoLogisticsRepository.getInstance(context) }
    val icsRepo = remember(context) { IncidentCommandRepository.getInstance(context) }
    val summaryRepo = remember(context) { IncidentSummaryRepository.getInstance(context) }
    val incidentSummary by summaryRepo.observeSummary().collectAsStateWithLifecycle(initialValue = summaryRepo.getSnapshot())
    val crossOpsSnapshot by remember(context) {
        CrossModuleOpsAggregator.observeSnapshot(context)
    }.collectAsStateWithLifecycle(initialValue = CrossModuleOpsSnapshot())

    val assessment by trcRepo.assessment.collectAsStateWithLifecycle()
    val commandRecord by icsRepo.incidentCommand.collectAsStateWithLifecycle()
    val periodicLogs by trcRepo.periodicLogs.collectAsStateWithLifecycle()
    val assignmentOrders by trcRepo.assignmentOrders.collectAsStateWithLifecycle()
    val warehouseStocks by poskoRepo.logisticStocks.collectAsStateWithLifecycle()
    val poskoUnits by poskoRepo.poskoUnits.collectAsStateWithLifecycle()
    val trcFollowUpRequests by poskoRepo.trcFollowUpRequests.collectAsStateWithLifecycle()

    val allAsnRoster = remember(context) { trcRepo.loadAllAsnTrcRoster() }
    val matchingWarehouse = remember(assessment.urgentNeeds, warehouseStocks) {
        trcRepo.findMatchingWarehouseStocks(assessment.urgentNeeds)
    }

    var selectedCluster by rememberSaveable {
        mutableStateOf(KomandoCluster.fromTabIndex(initialSubTab.coerceIn(0, 29)))
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(initialSubTab.coerceIn(0, 29)) }
    LaunchedEffect(initialSubTab, highlightIcInstructionId) {
        if (highlightIcInstructionId != null || initialSubTab in 0..29) {
            val target = initialSubTab.coerceIn(0, 29)
            selectedTab = target
            selectedCluster = KomandoCluster.fromTabIndex(target)
        }
    }
    LaunchedEffect(selectedTab) {
        if (selectedTab !in selectedCluster.allTabIndices) {
            selectedCluster = KomandoCluster.fromTabIndex(selectedTab)
        }
    }
    val adaptiveInsets = rememberAdaptiveSystemBarInsets()
    val isImeVisible = adaptiveInsets.isKeyboardOpen

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = CmdNavy,
        bottomBar = {
            Surface(color = CmdNavy) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(adaptiveInsets.effectiveBottomInset)
                )
            }
        },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = adaptiveInsets.topBarInset),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF090E17),
                    titleContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_close_trc_command")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Konsol Pusdalops",
                            tint = Color.White
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "KOMANDO TRC & KAJI CEPAT",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            lineHeight = 16.sp
                        )
                        Text(
                            text = "Perka BNPB No. 9/2008 • ${assessment.alertLevel}",
                            fontSize = 10.5.sp,
                            color = CmdAmber,
                            lineHeight = 13.5.sp
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            val res = trcRepo.syncToDalaAndPoskoLogistics(
                                officerName = officerName,
                                officerNip = officerNip
                            )
                            res.onSuccess { sync ->
                                Toast.makeText(
                                    context,
                                    "Tersinkron ke Form DALA & ${sync.syncedPoskoCount} Posko/Logistik!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Sinkronisasi gagal", Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CmdOrange),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .heightIn(min = 38.dp)
                            .testTag("btn_trc_sync_all_top")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Sinkron DALA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    ContextualSopInfoButton(
                        moduleKey = if (selectedTab == 0) com.example.model.SopModuleKey.ICS else com.example.model.SopModuleKey.DALA,
                        iconTint = Color.White,
                        buttonSize = 36.dp,
                        iconSize = 21.dp,
                        isDark = true
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            // RINGKASAN KOMANDO INSIDEN & STATUS SIAGA HIDROMETEOROLOGI (otomatis terlipat saat keyboard aktif)
            AnimatedVisibility(
                visible = !isImeVisible,
                enter = fadeIn(tween(140)) + expandVertically(tween(160)),
                exit = fadeOut(tween(80)) + shrinkVertically(tween(110))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CmdCard,
                    border = BorderStroke(1.dp, CmdOrange.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("KAJI CEPAT INSIDEN", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = CmdAmber)
                        Text(
                            text = "${incidentSummary.totalPengungsi} Pengungsi • ${incidentSummary.totalRumahRusak} Rmh",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            lineHeight = 16.5.sp
                        )
                        Text(
                            text = "Kec. ${incidentSummary.primaryDistrict} • Rentan: ${incidentSummary.totalKelompokRentan}",
                            fontSize = 10.sp,
                            color = Color(0xFF94A3B8),
                            lineHeight = 13.5.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CmdCard,
                    border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("PERSONIL & POSKO", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = CmdCyan)
                        Text(
                            text = "${allAsnRoster.size} ASN • ${incidentSummary.totalPoskoAktif} Posko",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            lineHeight = 16.5.sp
                        )
                        Text(
                            text = if (assessment.lastSyncedDalaAt.isNotBlank()) "DALA: Tersinkron" else "SSOT: ${incidentSummary.totalPoskoAktif} Posko Aktif",
                            fontSize = 10.sp,
                            color = if (assessment.lastSyncedDalaAt.isNotBlank()) Color(0xFF86EFAC) else CmdAmber,
                            lineHeight = 13.5.sp
                        )
                    }
                }
            }
            }

            // =========================================================================
            // 1. BARIS KLASTER INDUK (6 KLASTER HORIZONTAL TACTICAL DARK HUD)
            // 2. BARIS SUB-TAB INTERNAL KLASTER TERPILIH
            // Otomatis terlipat saat keyboard aktif di tab Mesh Chat agar kolom chat luas
            // =========================================================================
            AnimatedVisibility(
                visible = !(isImeVisible && selectedTab == 5),
                enter = fadeIn(tween(140)) + expandVertically(tween(160)),
                exit = fadeOut(tween(80)) + shrinkVertically(tween(110))
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF070B12))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                KomandoCluster.entries.forEach { cluster ->
                    val isClusterSelected = selectedCluster == cluster
                    val clusterAccent = when (cluster) {
                        KomandoCluster.KAJI_POSKO -> CmdAmber
                        KomandoCluster.OPERASI_TRC -> CmdOrange
                        KomandoCluster.LOGISTIK_DONASI -> CmdGreen
                        KomandoCluster.PASCA_BENCANA -> Color(0xFF818CF8)
                        KomandoCluster.MITIGASI_EWS -> Color(0xFFF43F5E)
                        KomandoCluster.KOMANDO_PUBLIK -> CmdCyan
                    }

                    val clusterBadgeCount = when (cluster) {
                        KomandoCluster.KAJI_POSKO -> crossOpsSnapshot.totalShelters + crossOpsSnapshot.rflActiveMissingCount
                        KomandoCluster.OPERASI_TRC -> assignmentOrders.size + crossOpsSnapshot.vulnerableEvacP1Count + crossOpsSnapshot.meshRelayPendingCount
                        KomandoCluster.LOGISTIK_DONASI -> crossOpsSnapshot.donationRecordsCount + warehouseStocks.count { it.currentStock <= it.minThreshold }
                        KomandoCluster.PASCA_BENCANA -> crossOpsSnapshot.jitupasnaTotalItems + crossOpsSnapshot.r3pHuntapTotalItems + crossOpsSnapshot.dibiExportsCount
                        KomandoCluster.MITIGASI_EWS -> crossOpsSnapshot.ewsActiveAlertCount + crossOpsSnapshot.activeRoadBlocksCount + crossOpsSnapshot.sarActiveGridsCount
                        KomandoCluster.KOMANDO_PUBLIK -> crossOpsSnapshot.opdCoordinationsCount + crossOpsSnapshot.externalTasksActiveCount
                    }

                    FilterChip(
                        selected = isClusterSelected,
                        onClick = {
                            selectedCluster = cluster
                            val keepsTab = selectedTab in cluster.allTabIndices
                            if (!keepsTab) {
                                selectedTab = cluster.defaultTabIndex
                            }
                        },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = cluster.title,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isClusterSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                    color = if (isClusterSelected) Color.White else Color(0xFF94A3B8)
                                )
                                if (clusterBadgeCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = clusterAccent.copy(alpha = if (isClusterSelected) 0.35f else 0.18f),
                                        border = BorderStroke(0.8.dp, clusterAccent.copy(alpha = 0.7f))
                                    ) {
                                        Text(
                                            text = clusterBadgeCount.toString(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (isClusterSelected) Color.White else clusterAccent,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        },
                        colors = HudFilterChipDefaults.colors(accent = clusterAccent),
                        border = HudFilterChipDefaults.border(selected = isClusterSelected, accent = clusterAccent),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(cluster.testTag)
                    )
                }
            }

            // =========================================================================
            // 2. BARIS SUB-TAB INTERNAL KLASTER TERPILIH
            // =========================================================================
            val currentSubTabs = selectedCluster.subTabs
            val activeSubTabIndex = currentSubTabs.indexOfFirst {
                if (it.tabIndex == 0) selectedTab == 0 || selectedTab == 1 else selectedTab == it.tabIndex
            }.coerceAtLeast(0)

            PrimaryScrollableTabRow(
                selectedTabIndex = activeSubTabIndex,
                containerColor = Color(0xFF090E17),
                contentColor = CmdAmber,
                edgePadding = 12.dp
            ) {
                currentSubTabs.forEach { subTab ->
                    val isSubTabSelected = if (subTab.tabIndex == 0) {
                        selectedTab == 0 || selectedTab == 1
                    } else {
                        selectedTab == subTab.tabIndex
                    }
                    Tab(
                        selected = isSubTabSelected,
                        onClick = { selectedTab = subTab.tabIndex },
                        modifier = Modifier.testTag(subTab.testTag),
                        text = {
                            Text(
                                text = subTab.title,
                                fontSize = 12.sp,
                                fontWeight = if (isSubTabSelected) FontWeight.ExtraBold else FontWeight.Bold
                            )
                        }
                    )
                }
            }
            }
            }

            // =========================================================================
            // 3. SUB-MODE TOGGLE KHUSUS KAJI CEPAT INSIDEN (IC VS FORM RAPID)
            // =========================================================================
            if (selectedCluster == KomandoCluster.KAJI_POSKO && (selectedTab == 0 || selectedTab == 1)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0C1322))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = {
                            Text(
                                text = "1. Insiden Komando (IC)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = HudFilterChipDefaults.colors(accent = CmdAmber),
                        border = HudFilterChipDefaults.border(selected = selectedTab == 0, accent = CmdAmber),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("tab_sub_incident_command")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = {
                            Text(
                                text = "2. Form Kaji Cepat (Rapid)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = HudFilterChipDefaults.colors(accent = CmdCyan),
                        border = HudFilterChipDefaults.border(selected = selectedTab == 1, accent = CmdCyan),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("tab_trc_rapid_assessment")
                    )
                }
            }

            AnimatedVisibility(
                visible = !isImeVisible && selectedTab != 18,
                enter = fadeIn(tween(140)) + expandVertically(tween(160)),
                exit = fadeOut(tween(80)) + shrinkVertically(tween(110))
            ) {
                CrossModuleCoordinationStrip(
                    snapshot = crossOpsSnapshot,
                    selectedTabIndex = selectedTab,
                    onJumpToTab = { targetTab ->
                        selectedCluster = KomandoCluster.fromTabIndex(targetTab)
                        selectedTab = targetTab
                    }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
            when (selectedTab) {
                0 -> IncidentCommandSystemTab(
                    assessment = assessment,
                    activePoskoCount = poskoUnits.size,
                    criticalStockCount = warehouseStocks.count { it.currentStock <= it.minThreshold },
                    totalAsnCount = allAsnRoster.size,
                    officerName = officerName,
                    officerNip = officerNip,
                    officerRole = officerRole,
                    highlightIcInstructionId = highlightIcInstructionId
                )
                1 -> TrcRapidAssessmentInputTab(
                    assessment = assessment,
                    officerName = officerName,
                    officerNip = officerNip,
                    officerRole = officerRole,
                    onUpdate = { trcRepo.updateAssessment(it) },
                    onResetForm = { trcRepo.resetAssessmentToBlank() }
                )
                2 -> TrcNeedsDalaAndLogisticsTab(
                    assessment = assessment,
                    matchingWarehouse = matchingWarehouse,
                    trcFollowUpRequests = trcFollowUpRequests,
                    onAddNeed = { cat, qty, unit, status, notes ->
                        trcRepo.addUrgentNeed(cat, qty, unit, status, notes)
                    },
                    onToggleNeed = { trcRepo.toggleUrgentNeedStatus(it) },
                    onRemoveNeed = { trcRepo.removeUrgentNeed(it) },
                    onSyncToDalaAndPosko = {
                        trcRepo.syncToDalaAndPoskoLogistics(officerName, officerNip)
                    },
                    onPullFromDala = { trcRepo.importFromExistingDalaDraft() },
                    onOpenDalaModule = onOpenDalaModule
                )
                3 -> TrcPoskoAndCoordinationTab(
                    commandRecord = commandRecord,
                    assessment = assessment,
                    periodicLogs = periodicLogs,
                    onUpdate = { trcRepo.updateAssessment(it) },
                    onAddPeriodicLog = { summary ->
                        trcRepo.addPeriodicReportLog(summary, officerName)
                    },
                    onSyncPoskoNow = {
                        trcRepo.syncToDalaAndPoskoLogistics(officerName, officerNip)
                    }
                )
                4 -> TrcPersonnelAssignmentTab(
                    assessment = assessment,
                    allAsnRoster = allAsnRoster,
                    issuedOrders = assignmentOrders,
                    officerName = officerName,
                    officerRole = officerRole,
                    onOrderIssued = { order ->
                        trcRepo.issueAssignmentOrderAuthorized(officerRole, order)
                    }
                )
                5 -> TacticalMeshPanel(
                    officerName = officerName,
                    officerNip = officerNip,
                    officerRole = officerRole,
                    districtName = assessment.district,
                    isCompactImeMode = isImeVisible
                )
                6 -> if (isOfficerSessionActive) {
                    TrcAssetPanel(
                        officerNip = officerNip,
                        officerName = officerName,
                        officerRole = officerRole,
                        incidentId = null
                    )
                }
                7 -> if (isOfficerSessionActive) {
                    PoskoHealthPanel(
                        officerNip = officerNip,
                        officerName = officerName,
                        officerRole = officerRole
                    )
                }
                8 -> if (isOfficerSessionActive) {
                    ShelterFacilityPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
                9 -> if (isOfficerSessionActive) {
                    ClusteredOpdCoordinationPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
                10 -> if (isOfficerSessionActive) {
                    RehabilitationProgressPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
                11 -> if (isOfficerSessionActive) {
                    DonationManagementPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
                12 -> if (isOfficerSessionActive) {
                    PublicTransparencyPortalPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
                13 -> if (isOfficerSessionActive) {
                    EwsAndGeoJsonZonasiPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
                14 -> if (isOfficerSessionActive) {
                    HeavyEquipmentAndRoutingPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
                15 -> if (isOfficerSessionActive) {
                    DonationPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole,
                        defaultIncidentId = commandRecord.id,
                        defaultIncidentName = commandRecord.incidentName
                    )
                }
                16 -> if (isOfficerSessionActive) {
                    PoskoKitchenWashPanel(
                        officerNip = officerNip,
                        officerName = officerName,
                        officerRole = officerRole,
                        daftarPosko = poskoUnits.map {
                            val displayPoskoName = if (it.poskoName.contains(it.district, ignoreCase = true)) {
                                it.poskoName
                            } else {
                                "${it.poskoName} (${it.district})"
                            }
                            PoskoRingkas(
                                poskoId = it.poskoId,
                                namaPosko = displayPoskoName,
                                totalPengungsi = it.totalJiwa,
                                balita = it.balita,
                                ibuMenyusui = it.ibuHamil,
                                lansia = it.lansia
                            )
                        }
                    )
                }
                17 -> if (isOfficerSessionActive) {
                    MissingPersonRflDviPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole,
                        incidentId = commandRecord.id,
                        incidentName = commandRecord.incidentName,
                        availablePoskos = poskoUnits.map { it.poskoId to it.poskoName }
                    )
                }
                18 -> if (isOfficerSessionActive) {
                    EmergencyBudgetBttDspPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole,
                        incidentId = commandRecord.id,
                        incidentName = commandRecord.incidentName,
                        activeSkNumber = commandRecord.skSkpdbNumber.ifBlank { commandRecord.skNumber },
                        activeDisasterStatus = commandRecord.status
                    )
                }
                19 -> if (isOfficerSessionActive) {
                    HuntaraGedsiProtectionPanel(
                        officerName = officerName,
                        officerRole = officerRole,
                        incidentId = commandRecord.id,
                        incidentName = commandRecord.incidentName,
                        officerNip = officerNip
                    )
                }
                20 -> if (isOfficerSessionActive) {
                    LivestockLivelihoodPanel(
                        officerName = officerName,
                        officerRole = officerRole,
                        incidentId = commandRecord.id,
                        incidentName = commandRecord.incidentName,
                        officerNip = officerNip
                    )
                }
                21 -> if (isOfficerSessionActive) {
                    DestanaKsbSpabPanel(
                        officerName = officerName,
                        officerRole = officerRole,
                        officerNip = officerNip
                    )
                }
                22 -> if (isOfficerSessionActive) {
                    VulnerableEvacPriorityPanel(
                        officerName = officerName,
                        officerRole = officerRole,
                        onJumpToTab = { targetTab ->
                            selectedCluster = KomandoCluster.fromTabIndex(targetTab)
                            selectedTab = targetTab
                        },
                        officerNip = officerNip
                    )
                }
                23 -> if (isOfficerSessionActive) {
                    PascaBencanaDalaOverviewTab(
                        incidentSummary = incidentSummary,
                        assessment = assessment,
                        commandRecord = commandRecord,
                        onOpenDalaModule = onOpenDalaModule,
                        onJumpToJitupasna = {
                            selectedCluster = KomandoCluster.PASCA_BENCANA
                            selectedTab = 24
                        },
                        onJumpToR3pHuntap = {
                            selectedCluster = KomandoCluster.PASCA_BENCANA
                            selectedTab = 25
                        },
                        onJumpToRehab = {
                            selectedCluster = KomandoCluster.PASCA_BENCANA
                            selectedTab = 10
                        },
                        onJumpToLogistics = {
                            selectedCluster = KomandoCluster.LOGISTIK_DONASI
                            selectedTab = 2
                        }
                    )
                }
                24 -> if (isOfficerSessionActive) {
                    JitupasnaFiveSectorPanel(
                        officerName = officerName,
                        officerRole = officerRole,
                        officerNip = officerNip,
                        incidentId = commandRecord.id,
                        incidentName = commandRecord.incidentName,
                        incidentSummary = incidentSummary,
                        onOpenDalaModule = onOpenDalaModule
                    )
                }
                25 -> if (isOfficerSessionActive) {
                    R3pHuntapPanel(
                        officerName = officerName,
                        officerRole = officerRole,
                        officerNip = officerNip,
                        incidentId = commandRecord.id,
                        incidentName = commandRecord.incidentName,
                        onJumpToTab = { targetTab ->
                            selectedCluster = KomandoCluster.fromTabIndex(targetTab)
                            selectedTab = targetTab
                        }
                    )
                }
                26 -> if (isOfficerSessionActive) {
                    ExternalClusterPortalPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole,
                        incidentId = commandRecord.id
                    )
                }
                27 -> if (isOfficerSessionActive) {
                    TacticalMeshRelayPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
                28 -> if (isOfficerSessionActive) {
                    DibiSatuDataExportPanel(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole,
                        incidentId = commandRecord.id
                    )
                }
                29 -> if (isOfficerSessionActive) {
                    JitupasnaPanel(
                        officerNip = officerNip,
                        officerName = officerName,
                        officerRole = officerRole,
                        incidentId = commandRecord.id,
                        incidentName = commandRecord.incidentName,
                        incidentLocation = commandRecord.location,
                        skNumber = commandRecord.skNumber
                    )
                }
            }
            }
        }
    }
}

// =================================================================================================
// TAB 1: KAJI CEPAT (RAPID ASSESSMENT — LOKASI, KORBAN, KERUSAKAN, GANGGUAN LAYANAN, SUMBER DAYA)
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TrcRapidAssessmentInputTab(
    assessment: TrcRapidAssessmentState,
    officerName: String,
    officerNip: String,
    officerRole: String,
    onUpdate: ((TrcRapidAssessmentState) -> TrcRapidAssessmentState) -> Unit,
    onResetForm: () -> Unit = {}
) {
    val context = LocalContext.current
    val icsRepo = remember(context) { IncidentCommandRepository.getInstance(context) }
    val commandRecord by icsRepo.incidentCommand.collectAsStateWithLifecycle()
    val icsOfficers by icsRepo.officersDirectory.collectAsStateWithLifecycle()
    val skpdbValidation = remember(commandRecord, icsOfficers) {
        commandRecord.validateMandatorySkpdbRules(icsOfficers)
    }

    var hazardExpanded by remember { mutableStateOf(false) }
    var showDistrictPickerDialog by remember { mutableStateOf(false) }
    var accessExpanded by remember { mutableStateOf(false) }
    var showStatusStatementDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    val districts = remember { MukomukoVolunteerPoskoCatalog.POSKO_LIST.map { it.districtName } }

    if (showDistrictPickerDialog) {
        val currentSelection = assessment.effectiveDistricts.toSet()
        AlertDialog(
            onDismissRequest = { showDistrictPickerDialog = false },
            containerColor = CmdCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Pilih Wilayah Kecamatan (${currentSelection.size}/${districts.size})",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Centang lebih dari satu kecamatan jika kejadian melintasi beberapa lokasi dalam 1 insiden.",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        districts = districts,
                                        district = districts.joinToString(", ")
                                    )
                                }
                            },
                            border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_rapid_districts_select_all")
                        ) {
                            Text("Pilih Semua", fontSize = 11.sp, color = CmdCyan, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdate { it.copy(districts = emptyList(), district = "") }
                            },
                            border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_rapid_districts_clear_all")
                        ) {
                            Text("Bersihkan", fontSize = 11.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        districts.forEach { dist ->
                            val isChecked = currentSelection.any { it.equals(dist, ignoreCase = true) }
                            val toggle = {
                                val nextList = if (isChecked) {
                                    assessment.effectiveDistricts.filterNot { it.equals(dist, ignoreCase = true) }
                                } else {
                                    (assessment.effectiveDistricts + dist).distinct()
                                }
                                onUpdate {
                                    it.copy(
                                        districts = nextList,
                                        district = nextList.joinToString(", ")
                                    )
                                }
                            }
                            Surface(
                                onClick = toggle,
                                shape = RoundedCornerShape(8.dp),
                                color = if (isChecked) Color(0xFF0C2A47) else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("option_rapid_district_${dist.lowercase().replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { toggle() },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = CmdCyan,
                                            uncheckedColor = Color(0xFF64748B),
                                            checkmarkColor = Color(0xFF0F172A)
                                        )
                                    )
                                    Text(
                                        text = "Kec. $dist",
                                        fontSize = 13.sp,
                                        fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isChecked) Color.White else Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showDistrictPickerDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CmdCyan),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_confirm_rapid_districts")
                ) {
                    Text("Selesai", color = Color(0xFF0F172A), fontWeight = FontWeight.ExtraBold)
                }
            }
        )
    }

    if (showStatusStatementDialog) {
        DisasterStatusStatementDialog(
            commandRecord = commandRecord,
            assessment = assessment,
            onDismiss = { showStatusStatementDialog = false }
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = CmdCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = {
                Text(
                    text = "Kosongkan Form Rapid TRC?",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            },
            text = {
                Text(
                    text = "Seluruh isian draf Form Rapid (termasuk data lama yang tersimpan di perangkat) akan dikosongkan dan nomor tiket insiden baru akan dibuat. Lanjutkan?",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetForm()
                        showResetConfirmDialog = false
                        Toast.makeText(context, "Form Rapid berhasil dikosongkan.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CmdRed),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_confirm_rapid_reset_blank")
                ) {
                    Text("Kosongkan", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal", color = Color(0xFFCBD5E1))
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_trc_rapid_assessment"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Landasan Hukum Protap TRC (UU 24/2007 & Perka BNPB No. 9/2008) & Pedoman Resmi BNPB
        item {
            OperationalLegalBasisBadge(
                moduleCode = "MODUL TRC",
                isDark = true
            )
        }

        item {
            TrcVsDalaBnpbPolicyGuideCard(
                activeMode = "TRC",
                initiallyExpanded = false,
                testTag = "card_trc_rapid_policy_guide"
            )
        }

        // Banner Acuan Regulasi, Sifat Data Estimasi Awal & Metode Kaji Cepat TRC
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1A2E)),
                border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = CmdCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "PROTAP TRC — PERKA BNPB NOMOR 9 TAHUN 2008 (FASE 1x24 JAM TANGGAP DARURAT)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CmdCyan
                        )
                    }
                    Text(
                        text = "• Sifat & Akurasi Data: SEMENTARA (ESTIMASI AWAL) & DINAMIS — angka korban atau kerusakan masih dapat berubah seiring penyisiran lapangan sebelum diverifikasi final melalui Kaji Mendalam / DaLA.\n" +
                            "• Tujuan Utama: Menentukan penetapan status darurat, penyelamatan nyawa, evakuasi & distribusi logistik mendesak.\n" +
                            "• Metode & Pelaksana: Pengamatan visual cepat, wawancara singkat, atau pantauan drone oleh personel TRC BPBD.",
                        fontSize = 10.5.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 14.5.sp
                    )
                }
            }
        }

        // Kartu Cetak & Ekspor PDF Resmi Form Rapid (Bukti Rekomendasi Penetapan Status Darurat Kepala Daerah)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0B253C)),
                border = BorderStroke(1.2.dp, CmdCyan.copy(alpha = 0.75f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_trc_rapid_print_actions")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = "Cetak Form Rapid",
                                tint = CmdCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "CETAK FORM RAPID (BUKTI STATUS DARURAT)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CmdCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF172554),
                            border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = "PDF RESMI A4",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFBAE6FD),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Hasil Form Rapid ini dapat langsung dicetak atau diekspor ke PDF ber-Kop BPBD sebagai dokumen bukti pendukung Rekomendasi Penetapan Status Keadaan Darurat oleh Kepala Daerah (Bupati Mukomuko). Penanda tangan TTE: Ketua TRC BPBD Kabupaten Mukomuko.",
                        fontSize = 10.5.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 14.5.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                TrcRapidAssessmentPdfExporter.printRapidAssessmentPdf(
                                    context = context,
                                    assessment = assessment,
                                    commandRecord = commandRecord,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CmdCyan),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_rapid_print_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null,
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cetak Form Rapid",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    TrcRapidAssessmentPdfExporter.generateAndShareRapidAssessmentPdf(
                                        context = context,
                                        assessment = assessment,
                                        commandRecord = commandRecord,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole,
                                        launchShareIntent = true
                                    )
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Gagal mengekspor PDF Form Rapid.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            border = BorderStroke(1.dp, CmdAmber),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_rapid_export_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = CmdAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Unduh / Bagikan PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CmdAmber,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showResetConfirmDialog = true },
                        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_rapid_reset_blank")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Kosongkan Form Rapid",
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kosongkan Form (Reset Draf)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFCA5A5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 1. Identitas Kejadian, Status Siaga & Cakupan Lokasi
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. IDENTITAS INSIDEN & CAKUPAN LOKASI", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CmdAmber)

                    // Status Siaga Darurat Chips
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TrcStandards.ALERT_STATUSES.forEach { st ->
                            val selected = assessment.alertLevel == st
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdate { it.copy(alertLevel = st) } },
                                label = { Text(st, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CmdNavy,
                                    labelColor = Color(0xFFCBD5E1),
                                    selectedContainerColor = if (st.contains("TANGGAP")) CmdRed else CmdOrange,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 40.dp)
                            )
                        }
                    }

                    // Status Komando ICS / SKPDB (Opsi 1: Kondisional Pra-Penetapan vs Aktif)
                    Text(
                        text = "Status Komando (ICS / SKPDB):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CmdCyan
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !assessment.isSkpdbActive,
                            onClick = { onUpdate { it.copy(isSkpdbActive = false) } },
                            label = { Text("Belum Dibentuk (Pra-Penetapan)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CmdNavy,
                                labelColor = Color(0xFFCBD5E1),
                                selectedContainerColor = Color(0xFF1D4ED8),
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_rapid_skpdb_inactive")
                        )
                        FilterChip(
                            selected = assessment.isSkpdbActive,
                            onClick = { onUpdate { it.copy(isSkpdbActive = true) } },
                            label = { Text("SKPDB / IC Sudah Aktif", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CmdNavy,
                                labelColor = Color(0xFFCBD5E1),
                                selectedContainerColor = Color(0xFF15803D),
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_rapid_skpdb_active")
                        )
                    }

                    if (!assessment.isSkpdbActive) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0C1A2E),
                            border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_trc_skpdb_sync")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "ℹ PRA-PENETAPAN STATUS DARURAT (BELUM ADA IC AKTIF)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CmdCyan
                                )
                                Text(
                                    text = "Koordinator sementara di lapangan: Ketua TRC (Perka BNPB 9/2008). Struktur ICS/SKPDB & penunjukan IC akan ditetapkan setelah SK Bupati terbit berdasarkan laporan ini.",
                                    fontSize = 9.6.sp,
                                    color = Color(0xFFCBD5E1),
                                    lineHeight = 13.5.sp
                                )
                            }
                        }
                    } else {
                        val isDaruratConflict = assessment.alertLevel.contains("TANGGAP DARURAT", ignoreCase = true) && !skpdbValidation.isCompliant
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDaruratConflict) Color(0xFF450A0A) else CmdNavy,
                            border = BorderStroke(
                                1.dp,
                                if (isDaruratConflict) CmdRed else Color(0xFF4ADE80).copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_trc_skpdb_sync")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (skpdbValidation.isCompliant) {
                                        "✓ SINKRON SKPDB (${commandRecord.status.uppercase()}): IC ${commandRecord.icName}"
                                    } else {
                                        "⛔ ATURAN MUTLAK SKPDB: ${skpdbValidation.violations.first()}"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (skpdbValidation.isCompliant) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                                )
                                Text(
                                    text = "Posko Utama: ${commandRecord.poskoUtamaName} • SK SKPDB: ${commandRecord.skSkpdbNumber}",
                                    fontSize = 9.6.sp,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(expanded = hazardExpanded, onExpandedChange = { hazardExpanded = !hazardExpanded }) {
                        OutlinedTextField(
                            value = assessment.disasterType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Jenis Bencana / Ancaman Hidrometeorologi") },
                            placeholder = { Text("Pilih jenis bencana...") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = hazardExpanded) },
                            colors = trcInputColors(),
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = hazardExpanded, onDismissRequest = { hazardExpanded = false }) {
                            TrcStandards.HYDROMETEORO_HAZARDS.forEach { hz ->
                                DropdownMenuItem(
                                    text = { Text(hz) },
                                    onClick = {
                                        val validNextEffects = TrcStandards.allValidEffectsForHazard(hz)
                                        onUpdate { current ->
                                            current.copy(
                                                disasterType = hz,
                                                disasterEffects = current.disasterEffects.filter { it in validNextEffects },
                                                floodWaterDepthCm = if (hz.contains("Banjir", ignoreCase = true)) current.floodWaterDepthCm else 0
                                            )
                                        }
                                        hazardExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Akibat / Efek Bencana (Dinamis sesuai Jenis Bencana + Umum + Lainnya)
                    val specificEffects = remember(assessment.disasterType) {
                        TrcStandards.disasterEffectsForHazard(assessment.disasterType)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0C1A2E),
                        border = BorderStroke(1.dp, CmdBorder),
                        modifier = Modifier.fillMaxWidth().testTag("section_rapid_disaster_effects")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (assessment.disasterType.isNotBlank()) {
                                    "Akibat / Efek Kejadian (${assessment.disasterType}):"
                                } else {
                                    "Akibat / Efek Kejadian (Pilih jenis bencana untuk daftar lengkap):"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CmdCyan
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                specificEffects.forEach { eff ->
                                    val selected = eff in assessment.disasterEffects
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onUpdate { cur ->
                                                val next = if (selected) {
                                                    cur.disasterEffects - eff
                                                } else {
                                                    (cur.disasterEffects + eff).distinct()
                                                }
                                                cur.copy(
                                                    disasterEffects = next,
                                                    floodWaterDepthCm = if (eff == "Terendam" && selected) 0 else cur.floodWaterDepthCm
                                                )
                                            }
                                        },
                                        label = { Text(eff, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = CmdNavy,
                                            labelColor = Color(0xFFCBD5E1),
                                            selectedContainerColor = Color(0xFF0284C7),
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            if (assessment.disasterType.contains("Banjir", ignoreCase = true) &&
                                assessment.disasterEffects.any { it.equals("Terendam", ignoreCase = true) }
                            ) {
                                TrcNumberField(
                                    label = "Tinggi Genangan / Muka Air (cm, opsional)",
                                    value = assessment.floodWaterDepthCm,
                                    modifier = Modifier.fillMaxWidth().testTag("input_trc_flood_depth_cm")
                                ) { n -> onUpdate { it.copy(floodWaterDepthCm = n) } }
                            }

                            Text(
                                text = "Dampak Umum / Lintas Bencana:",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TrcStandards.GENERAL_DISASTER_EFFECTS.forEach { eff ->
                                    val selected = eff in assessment.disasterEffects
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onUpdate { cur ->
                                                val next = if (selected) {
                                                    cur.disasterEffects - eff
                                                } else {
                                                    (cur.disasterEffects + eff).distinct()
                                                }
                                                cur.copy(disasterEffects = next)
                                            }
                                        },
                                        label = { Text(eff, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = CmdNavy,
                                            labelColor = Color(0xFFCBD5E1),
                                            selectedContainerColor = Color(0xFF0F766E),
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = assessment.disasterEffectsOther,
                                onValueChange = { v -> onUpdate { it.copy(disasterEffectsOther = v) } },
                                label = { Text("Akibat Lainnya (Opsional)") },
                                placeholder = { Text("Contoh: Tanggul desa retak, kebun sawit tergenang") },
                                singleLine = true,
                                colors = trcInputColors(),
                                modifier = Modifier.fillMaxWidth().testTag("input_trc_effects_other")
                            )
                        }
                    }

                    // Multi-Choice Wilayah Kecamatan (15 Kec. Mukomuko)
                    val selectedDistricts = assessment.effectiveDistricts
                    Surface(
                        onClick = { showDistrictPickerDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = CmdNavy,
                        border = BorderStroke(1.dp, if (selectedDistricts.isNotEmpty()) CmdCyan.copy(alpha = 0.7f) else CmdBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_rapid_open_district_picker")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Wilayah Kecamatan (${selectedDistricts.size}/${districts.size} dipilih)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selectedDistricts.isNotEmpty()) CmdCyan else Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = if (selectedDistricts.isEmpty()) {
                                            "Ketuk untuk memilih 1 atau beberapa kecamatan..."
                                        } else {
                                            assessment.formattedDistrictsLabel(districts.size)
                                        },
                                        fontSize = 12.5.sp,
                                        color = if (selectedDistricts.isEmpty()) Color(0xFF64748B) else Color.White,
                                        fontWeight = if (selectedDistricts.isEmpty()) FontWeight.Normal else FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Pilih",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CmdAmber
                                )
                            }
                            if (selectedDistricts.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    selectedDistricts.forEach { dist ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFF0C4A6E),
                                            border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.55f))
                                        ) {
                                            Text(
                                                text = "Kec. $dist",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFE0F2FE),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = assessment.villageLocation,
                        onValueChange = { v -> onUpdate { it.copy(villageLocation = v) } },
                        label = { Text("Desa / Kelurahan / Titik Dampak") },
                        placeholder = { Text("Contoh: Ipuh: Desa Medan Jaya; Malin Deman: Desa Talang Arah") },
                        minLines = 1,
                        maxLines = 3,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_village")
                    )

                    OutlinedTextField(
                        value = assessment.occurrenceTimeWib,
                        onValueChange = { v -> onUpdate { it.copy(occurrenceTimeWib = v) } },
                        label = { Text("Hari / Tanggal & Waktu Kejadian (WIB)") },
                        placeholder = { Text("Contoh: 27 Des 2026, 14:30 WIB") },
                        singleLine = true,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_occurrence_time")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = assessment.coordinates,
                            onValueChange = { v -> onUpdate { it.copy(coordinates = v) } },
                            label = { Text("Koordinat GPS") },
                            singleLine = true,
                            colors = trcInputColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = assessment.weatherCondition,
                            onValueChange = { v -> onUpdate { it.copy(weatherCondition = v) } },
                            label = { Text("Cuaca Lapangan") },
                            singleLine = true,
                            colors = trcInputColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    ExposedDropdownMenuBox(expanded = accessExpanded, onExpandedChange = { accessExpanded = !accessExpanded }) {
                        OutlinedTextField(
                            value = assessment.accessStatus,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kondisi Akses Menuju Lokasi") },
                            placeholder = { Text("Pilih kondisi akses...") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accessExpanded) },
                            colors = trcInputColors(),
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = accessExpanded, onDismissRequest = { accessExpanded = false }) {
                            TrcStandards.ACCESS_CONDITIONS.forEach { acc ->
                                DropdownMenuItem(
                                    text = { Text(acc) },
                                    onClick = {
                                        onUpdate { it.copy(accessStatus = acc) }
                                        accessExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = assessment.chronologyAndCause,
                        onValueChange = { v -> onUpdate { it.copy(chronologyAndCause = v) } },
                        label = { Text("Kronologis Singkat & Penyebab Kejadian") },
                        placeholder = { Text("Uraikan pemicu & urutan singkat kejadian bencana") },
                        minLines = 2,
                        maxLines = 4,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_chronology")
                    )
                }
            }
        }

        // 2. Korban Jiwa, Pengungsi & Kelompok Rentan (Sinkron 1:1 ke DALA & Posko)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("2. KORBAN, PENGUNGSI & KELOMPOK RENTAN", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CmdAmber)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrcNumberField("KK Terdampak", assessment.affectedFamilies, Modifier.weight(1f).testTag("input_trc_affected_families")) { n ->
                            onUpdate { it.copy(affectedFamilies = n) }
                        }
                        TrcNumberField("Jiwa Terdampak", assessment.affectedPopulation, Modifier.weight(1f).testTag("input_trc_affected_population")) { n ->
                            onUpdate { it.copy(affectedPopulation = n) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrcNumberField("Meninggal", assessment.dead, Modifier.weight(1f)) { n -> onUpdate { it.copy(dead = n) } }
                        TrcNumberField("Hilang", assessment.missing, Modifier.weight(1f)) { n -> onUpdate { it.copy(missing = n) } }
                        TrcNumberField("Luka Berat", assessment.heavyInjured, Modifier.weight(1f)) { n -> onUpdate { it.copy(heavyInjured = n) } }
                        TrcNumberField("Luka Ringan", assessment.lightInjured, Modifier.weight(1f)) { n -> onUpdate { it.copy(lightInjured = n) } }
                    }
                    TrcNumberField("Total Pengungsi (Jiwa)", assessment.totalEvacuees, Modifier.fillMaxWidth().testTag("input_trc_evacuees")) { n ->
                        onUpdate { it.copy(totalEvacuees = n) }
                    }
                    OutlinedTextField(
                        value = assessment.evacuationLocations,
                        onValueChange = { v -> onUpdate { it.copy(evacuationLocations = v) } },
                        label = { Text("Lokasi / Titik Pengungsian Sementara") },
                        placeholder = { Text("Contoh: Balai Desa, Masjid, Tenda Darurat") },
                        singleLine = true,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_evacuation_locations")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrcNumberField("Lansia", assessment.lansia, Modifier.weight(1f)) { n -> onUpdate { it.copy(lansia = n) } }
                        TrcNumberField("Bumil", assessment.ibuHamil, Modifier.weight(1f)) { n -> onUpdate { it.copy(ibuHamil = n) } }
                        TrcNumberField("Balita", assessment.balita, Modifier.weight(1f)) { n -> onUpdate { it.copy(balita = n) } }
                        TrcNumberField("Disabilitas", assessment.disabilitas, Modifier.weight(1f)) { n -> onUpdate { it.copy(disabilitas = n) } }
                    }
                    if (assessment.totalEvacuees > 0 && assessment.totalVulnerable > assessment.totalEvacuees) {
                        Text(
                            text = "PERINGATAN: Total Kelompok Rentan (${assessment.totalVulnerable}) melebihi Total Pengungsi (${assessment.totalEvacuees}).",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFCA5A5)
                        )
                    }
                }
            }
        }

        // 3. Kerusakan Fisik, Gangguan Layanan Umum & Sumber Daya Tersedia
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("3. KERUSAKAN FISIK & GANGGUAN LAYANAN UMUM", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CmdAmber)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrcNumberField("Rmh RB", assessment.houseHeavy, Modifier.weight(1f)) { n -> onUpdate { it.copy(houseHeavy = n) } }
                        TrcNumberField("Rmh RS", assessment.houseModerate, Modifier.weight(1f)) { n -> onUpdate { it.copy(houseModerate = n) } }
                        TrcNumberField("Rmh RR", assessment.houseLight, Modifier.weight(1f)) { n -> onUpdate { it.copy(houseLight = n) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrcNumberField("Sekolah", assessment.schoolUnits, Modifier.weight(1f)) { n -> onUpdate { it.copy(schoolUnits = n) } }
                        TrcNumberField("Faskes", assessment.puskesmasUnits, Modifier.weight(1f)) { n -> onUpdate { it.copy(puskesmasUnits = n) } }
                        TrcNumberField("Kantor", assessment.officeUnits, Modifier.weight(1f)) { n -> onUpdate { it.copy(officeUnits = n) } }
                        TrcNumberField("Ibadah/Lain", assessment.worshipAndOtherPublicUnits, Modifier.weight(1f).testTag("input_trc_worship_units")) { n ->
                            onUpdate { it.copy(worshipAndOtherPublicUnits = n) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrcNumberField("Jalan (m)", assessment.roadMeters, Modifier.weight(1f)) { n -> onUpdate { it.copy(roadMeters = n) } }
                        TrcNumberField("Jembatan", assessment.bridgeUnits, Modifier.weight(1f)) { n -> onUpdate { it.copy(bridgeUnits = n) } }
                        TrcNumberField("Irigasi (m)", assessment.irrigationMeters, Modifier.weight(1f)) { n -> onUpdate { it.copy(irrigationMeters = n) } }
                    }
                    OutlinedTextField(
                        value = if (assessment.estimatedLossIdr <= 0L) "" else assessment.estimatedLossIdr.toString(),
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                            onUpdate { it.copy(estimatedLossIdr = clean) }
                        },
                        label = { Text("Estimasi Kerugian Awal (Rp)") },
                        placeholder = { Text("Kosongkan jika belum diestimasi") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_estimated_loss")
                    )

                    Text(
                        text = "Gangguan Layanan Umum & Pemerintahan (Ketuk yang terdampak):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CmdCyan
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TrcStandards.PUBLIC_SERVICES_LIST.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { srv ->
                                    val active = srv in assessment.disruptedServices
                                    Surface(
                                        onClick = {
                                            val next = if (active) {
                                                assessment.disruptedServices - srv
                                            } else {
                                                assessment.disruptedServices + srv
                                            }
                                            onUpdate { it.copy(disruptedServices = next) }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) Color(0xFF7F1D1D) else CmdNavy,
                                        border = BorderStroke(
                                            width = if (active) 1.5.dp else 1.dp,
                                            color = if (active) Color(0xFFF87171) else CmdBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (active) Icons.Default.Warning else Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (active) Color(0xFFFCA5A5) else Color(0xFF64748B),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = srv,
                                                fontSize = 10.5.sp,
                                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (active) Color.White else Color(0xFFCBD5E1),
                                                lineHeight = 13.5.sp
                                            )
                                        }
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = assessment.availableResources,
                        onValueChange = { v -> onUpdate { it.copy(availableResources = v) } },
                        label = { Text("Sumber Daya & Peralatan Tersedia di Lokasi") },
                        minLines = 2,
                        maxLines = 4,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = assessment.fieldFindingsNarrative,
                        onValueChange = { v -> onUpdate { it.copy(fieldFindingsNarrative = v) } },
                        label = { Text("Ringkasan Temuan Kaji Cepat Lapangan (Terbawa ke DALA)") },
                        minLines = 2,
                        maxLines = 5,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = assessment.secondaryHazardRisk,
                        onValueChange = { v -> onUpdate { it.copy(secondaryHazardRisk = v) } },
                        label = { Text("Potensi Bencana Susulan / Ancaman Lanjutan") },
                        placeholder = { Text("Contoh: Debit sungai naik, potensi longsor susulan saat hujan") },
                        minLines = 2,
                        maxLines = 4,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_secondary_hazard")
                    )
                }
            }
        }

        // 3b. Aktivasi Posko Lapangan, Unsur Lintas Sektor & Tindakan Penanganan Awal
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "3b. POSKO LAPANGAN, LINTAS SEKTOR & TINDAKAN AWAL",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CmdAmber
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Posko Lapangan Sementara Diaktivasi",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Aktifkan bila posko lapangan/titik kumpul TRC sudah didirikan",
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = assessment.poskoActivated,
                            onCheckedChange = { checked -> onUpdate { it.copy(poskoActivated = checked) } },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF16A34A)
                            ),
                            modifier = Modifier.testTag("switch_trc_posko_activated")
                        )
                    }

                    if (assessment.poskoActivated) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = assessment.activatedPoskoName,
                                onValueChange = { v -> onUpdate { it.copy(activatedPoskoName = v) } },
                                label = { Text("Nama Posko Lapangan") },
                                singleLine = true,
                                colors = trcInputColors(),
                                modifier = Modifier.weight(1.4f).testTag("input_trc_posko_name")
                            )
                            OutlinedTextField(
                                value = assessment.activatedPoskoCode,
                                onValueChange = { v -> onUpdate { it.copy(activatedPoskoCode = v) } },
                                label = { Text("Kode Posko") },
                                singleLine = true,
                                colors = trcInputColors(),
                                modifier = Modifier.weight(1f).testTag("input_trc_posko_code")
                            )
                        }
                    }

                    Text(
                        text = "Unsur Lintas Sektor yang Terlibat (Pilih sesuai kondisi lapangan):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CmdCyan
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TrcStandards.CROSS_SECTOR_AGENCIES.forEach { agency ->
                            val selected = agency in assessment.crossSectorPartners
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) {
                                        assessment.crossSectorPartners - agency
                                    } else {
                                        assessment.crossSectorPartners + agency
                                    }
                                    onUpdate { it.copy(crossSectorPartners = next) }
                                },
                                label = { Text(agency, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CmdNavy,
                                    labelColor = Color(0xFFCBD5E1),
                                    selectedContainerColor = Color(0xFF0E7490),
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = assessment.initialActionsTaken,
                        onValueChange = { v -> onUpdate { it.copy(initialActionsTaken = v) } },
                        label = { Text("Tindakan Penanganan Awal yang Sudah Dilakukan") },
                        placeholder = { Text("Contoh: Evakuasi warga rentan, kaji cepat awal, koordinasi desa") },
                        minLines = 2,
                        maxLines = 4,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_initial_actions")
                    )
                }
            }
        }

        // 4. Rekomendasi Penetapan Status Darurat Kepala Daerah & Cetak Bukti Resmi
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdAmber.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "4. REKOMENDASI STATUS DARURAT KEPALA DAERAH & CETAK BUKTI",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CmdAmber
                    )

                    TrcNumberField(
                        label = "Usulan Masa Status Darurat (Hari)",
                        value = assessment.suggestedDurationDays,
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_suggested_duration")
                    ) { n -> onUpdate { it.copy(suggestedDurationDays = n) } }

                    OutlinedTextField(
                        value = assessment.recommendationToKalaksa,
                        onValueChange = { v -> onUpdate { it.copy(recommendationToKalaksa = v) } },
                        label = { Text("Saran / Rekomendasi Penetapan Status Darurat (untuk Kalaksa & Bupati)") },
                        minLines = 2,
                        maxLines = 5,
                        colors = trcInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_trc_rapid_recommendation")
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0C1A2E),
                        border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_rapid_tte_ketua_trc")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "PENANDA TANGAN TTE: KETUA TRC BPBD KABUPATEN MUKOMUKO",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CmdCyan
                            )
                            Text(
                                text = "Kolom pengesahan TTE Form Rapid disahkan khusus oleh Ketua TRC BPBD Kabupaten Mukomuko (bukan ASN Tier 1/2/3).",
                                fontSize = 10.sp,
                                color = Color(0xFFCBD5E1),
                                lineHeight = 13.5.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = assessment.leadOfficerName,
                            onValueChange = { v -> onUpdate { it.copy(leadOfficerName = v) } },
                            label = { Text("Nama Ketua TRC (Penanda Tangan TTE)") },
                            placeholder = { Text(officerName.ifBlank { "Nama Ketua TRC" }) },
                            singleLine = true,
                            colors = trcInputColors(),
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("input_rapid_ketua_trc_name")
                        )
                        OutlinedTextField(
                            value = assessment.leadOfficerNip,
                            onValueChange = { v -> onUpdate { it.copy(leadOfficerNip = v) } },
                            label = { Text("NIP / Reg. Ketua TRC") },
                            placeholder = { Text(officerNip.ifBlank { "Opsional" }) },
                            singleLine = true,
                            colors = trcInputColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_rapid_ketua_trc_nip")
                        )
                    }

                    val rapidReportNumber = remember(assessment.incidentCode) {
                        TrcRapidAssessmentPdfExporter.buildDefaultReportNumber(assessment.incidentCode)
                    }
                    val rapidTteKey = remember(assessment.incidentCode) {
                        TteDocumentCategory.buildStableKey(
                            TteDocumentCategory.FORM_RAPID_TRC,
                            assessment.incidentCode
                        )
                    }
                    val presetKetuaName = assessment.leadOfficerName.trim()
                        .ifBlank { officerName.trim() }
                        .ifBlank { TteDocumentCategory.KETUA_TRC_JABATAN_LABEL }
                    val presetKetuaNip = assessment.leadOfficerNip.trim()
                        .ifBlank { officerNip.trim() }
                    val rapidTteSpec = remember(
                        rapidTteKey,
                        rapidReportNumber,
                        assessment,
                        commandRecord,
                        presetKetuaName,
                        presetKetuaNip
                    ) {
                        val districtLabelForTte = assessment.formattedDistrictsLabel()
                        TteDocumentDraftSpec(
                            documentKey = rapidTteKey,
                            category = TteDocumentCategory.FORM_RAPID_TRC,
                            nomorSurat = rapidReportNumber,
                            docTitle = if (districtLabelForTte.isNotBlank()) {
                                "Form Rapid TRC • ${assessment.incidentCode} (${assessment.formattedDistrictsCompact()})"
                            } else {
                                "Form Rapid TRC • ${assessment.incidentCode}"
                            },
                            perihal = if (districtLabelForTte.isNotBlank()) {
                                "Laporan Hasil Kaji Cepat Bencana (Form Rapid TRC) $districtLabelForTte — Bukti Rekomendasi Status Darurat Bupati Mukomuko"
                            } else {
                                "Laporan Hasil Kaji Cepat Bencana (Form Rapid TRC) — Bukti Rekomendasi Status Darurat Bupati Mukomuko"
                            },
                            pengirimTujuan = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL,
                            signatoryTargets = listOf(
                                TteSignatoryTarget(
                                    slotKey = "ketua_trc",
                                    roleLabel = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL,
                                    fullName = presetKetuaName,
                                    nip = presetKetuaNip,
                                    role = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
                                )
                            ),
                            generateDraftPdfFile = {
                                val bytes = TrcRapidAssessmentPdfExporter.buildRapidAssessmentPdfBytes(
                                    context = context,
                                    assessment = assessment,
                                    commandRecord = commandRecord,
                                    officerName = presetKetuaName,
                                    officerNip = presetKetuaNip,
                                    officerRole = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
                                )
                                TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                    context = context,
                                    safeFileName = "Draft_Form_Rapid_${assessment.incidentCode}.pdf",
                                    pdfBytes = bytes
                                )
                            }
                        )
                    }

                    UniversalTteActionBar(
                        spec = rapidTteSpec,
                        darkSurface = true,
                        compact = false
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                TrcRapidAssessmentPdfExporter.printRapidAssessmentPdf(
                                    context = context,
                                    assessment = assessment,
                                    commandRecord = commandRecord,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CmdCyan),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_rapid_print_pdf_bottom")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, tint = Color(0xFF0F172A), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cetak Form Rapid",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    TrcRapidAssessmentPdfExporter.generateAndShareRapidAssessmentPdf(
                                        context = context,
                                        assessment = assessment,
                                        commandRecord = commandRecord,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole,
                                        launchShareIntent = true
                                    )
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Gagal mengekspor PDF Form Rapid.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            border = BorderStroke(1.dp, CmdAmber),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_rapid_export_pdf_bottom")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = CmdAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Bagikan PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CmdAmber,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showStatusStatementDialog = true },
                        border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_rapid_open_status_statement")
                    ) {
                        Text(
                            text = "DRAF SURAT PERNYATAAN STATUS BENCANA (BUPATI)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CmdCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
    }
}

// =================================================================================================
// TAB 2: PENILAIAN DAMPAK & KEBUTUHAN + SINKRONISASI FORM DALA & GUDANG LOGISTIK POSKO
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TrcNeedsDalaAndLogisticsTab(
    assessment: TrcRapidAssessmentState,
    matchingWarehouse: List<PoskoLogisticCommodity>,
    trcFollowUpRequests: List<TrcLogisticsFollowUpRequest>,
    onAddNeed: (UrgentNeedCategory, Int, String, UrgentNeedStatus, String) -> Unit,
    onToggleNeed: (String) -> Unit,
    onRemoveNeed: (String) -> Unit,
    onSyncToDalaAndPosko: () -> Result<com.example.data.repository.TrcFullSyncResult>,
    onPullFromDala: () -> Boolean,
    onOpenDalaModule: () -> Unit
) {
    val context = LocalContext.current
    var selectedCat by remember { mutableStateOf(UrgentNeedCategory.LOGISTIK) }
    var catExpanded by remember { mutableStateOf(false) }
    var qtyText by remember { mutableStateOf("20") }
    var unitText by remember { mutableStateOf("Paket") }
    var notesText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_trc_needs_logistics"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Kartu Sinkronisasi Penuh TRC <-> Form DALA & Manajemen Posko/Logistik
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1A2E)),
                border = BorderStroke(1.2.dp, CmdGreen.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Assessment, contentDescription = null, tint = Color(0xFF86EFAC), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SINKRONISASI TERPADU: TRC ↔ FORM DALA & POSKO LOGISTIK",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF86EFAC)
                        )
                    }
                    Text(
                        text = if (assessment.lastSyncedDalaAt.isNotBlank()) {
                            "Sinkronisasi terakhir: ${assessment.lastSyncedDalaAt}. Seluruh korban, kerusakan, posko & kebutuhan TRC otomatis mengisi Form DALA serta Manajemen Posko."
                        } else {
                            "Kirim temuan Kaji Cepat TRC langsung ke Form DALA (Standar BNPB) dan aktifkan Posko/Logistik secara serentak tanpa input ganda."
                        },
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1)
                    )

                    Button(
                        onClick = {
                            val res = onSyncToDalaAndPosko()
                            res.onSuccess { sync ->
                                Toast.makeText(
                                    context,
                                    "Berhasil! Form DALA & ${sync.syncedPoskoCount} Posko/Logistik tersinkron (${sync.syncedAtWib}).",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Sinkronisasi gagal", Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CmdGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_trc_sync_dala_posko")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("KIRIM & SINKRON KE FORM DALA + POSKO LOGISTIK", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val ok = onPullFromDala()
                                Toast.makeText(
                                    context,
                                    if (ok) "Data draft Form DALA berhasil ditarik ke TRC!" else "Belum ada draft DALA tersimpan.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            border = BorderStroke(1.dp, CmdCyan),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Text("Tarik dari DALA", fontSize = 11.sp, color = CmdCyan, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenDalaModule,
                            border = BorderStroke(1.dp, CmdOrange),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Text("Buka Form DALA", fontSize = 11.sp, color = CmdAmber, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Input Penilaian Kebutuhan Mendesak (Needs Assessment)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("PENILAIAN KEBUTUHAN MENDESAK (NEEDS ASSESSMENT)", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CmdAmber)

                    ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                        OutlinedTextField(
                            value = selectedCat.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kategori Kebutuhan") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            colors = trcInputColors(),
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            UrgentNeedCategory.entries.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.label) },
                                    onClick = {
                                        selectedCat = cat
                                        unitText = cat.defaultUnit
                                        catExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it.filter { c -> c.isDigit() } },
                            label = { Text("Jumlah") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = trcInputColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unitText,
                            onValueChange = { unitText = it },
                            label = { Text("Satuan") },
                            singleLine = true,
                            colors = trcInputColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text("Rincian Kebutuhan Lapangan") },
                        placeholder = { Text("Misal: Selimut & tenda keluarga untuk 40 KK") },
                        singleLine = true,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onAddNeed(
                                selectedCat,
                                qtyText.toIntOrNull() ?: 1,
                                unitText,
                                UrgentNeedStatus.MENDESAK,
                                notesText
                            )
                            notesText = ""
                            Toast.makeText(context, "Kebutuhan mendesak TRC ditambahkan!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CmdOrange),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("TAMBAH KEBUTUHAN MENDESAK TRC", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Daftar Kebutuhan Mendesak Aktif
        items(assessment.urgentNeeds, key = { it.id }) { need ->
            val isUrgent = need.status == UrgentNeedStatus.MENDESAK
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, if (isUrgent) CmdRed.copy(alpha = 0.7f) else CmdGreen.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${need.category.label} • ${need.quantity} ${need.unit}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        if (need.notes.isNotBlank()) {
                            Text(need.notes, fontSize = 11.sp, color = Color(0xFFCBD5E1))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { onToggleNeed(need.id) },
                            border = BorderStroke(1.dp, if (isUrgent) CmdRed else CmdGreen),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) {
                            Text(
                                text = need.status.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isUrgent) Color(0xFFFCA5A5) else Color(0xFF86EFAC)
                            )
                        }
                        IconButton(onClick = { onRemoveNeed(need.id) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 3. Rekomendasi TRC & Monitoring Status Tindak Lanjut Logistik (Mutlak Otoritas Petugas Logistik/Gudang)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.2.dp, CmdCyan.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth().testTag("card_trc_warehouse_sync")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = CmdCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "REKOMENDASI & MONITORING STATUS LOGISTIK",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CmdCyan,
                                lineHeight = 14.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF422006),
                            border = BorderStroke(1.dp, CmdAmber.copy(alpha = 0.8f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = CmdAmber,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "OTORITAS GUDANG",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CmdAmber,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0C1A2E),
                        border = BorderStroke(1.dp, CmdAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Pemisahan Kewenangan: Pengeluaran stok, droping barang & penerbitan Surat Jalan mutlak otoritas Petugas Logistik/Gudang. TRC tidak dapat mengakses/mengeluarkan stok gudang dan hanya mengirimkan rekomendasi kebutuhan serta memantau status tindak lanjut.",
                            fontSize = 10.5.sp,
                            color = Color(0xFFFDE68A),
                            lineHeight = 14.5.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    // Status Antrean Rekomendasi TRC di Gudang Logistik
                    if (trcFollowUpRequests.isNotEmpty()) {
                        Text(
                            text = "Status Tindak Lanjut Rekomendasi TRC (${trcFollowUpRequests.size} Permintaan):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        trcFollowUpRequests.forEach { req ->
                            val isFulfilled = !req.isPending
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CmdNavy,
                                border = BorderStroke(1.dp, if (isFulfilled) CmdGreen else CmdAmber.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${req.itemName} • ${req.requestedQuantity} ${req.unit}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Tujuan: ${req.poskoName} (Kec. ${req.district})",
                                            fontSize = 10.5.sp,
                                            color = Color(0xFFCBD5E1)
                                        )
                                        if (req.fulfilledRefDocNo.isNotBlank()) {
                                            Text(
                                                text = "Surat Jalan Gudang: ${req.fulfilledRefDocNo} (${req.fulfilledAtIso})",
                                                fontSize = 10.sp,
                                                color = Color(0xFF86EFAC),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isFulfilled) Color(0xFF052E16) else Color(0xFF451A03),
                                        border = BorderStroke(1.dp, if (isFulfilled) CmdGreen else CmdAmber)
                                    ) {
                                        Text(
                                            text = if (isFulfilled) "SUDAH DIDROPING" else "MENUNGGU GUDANG",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (isFulfilled) Color(0xFF86EFAC) else CmdAmber,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Monitoring Ketersediaan Stok Gudang (Mode Pantau TRC — Read-Only):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CmdCyan
                    )

                    matchingWarehouse.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CmdNavy,
                            border = BorderStroke(1.dp, if (item.isCritical) CmdRed else CmdBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Stok Gudang: ${item.currentStock} ${item.unit} • ${item.rackBinLocation} • ${item.stockHealthLabel}",
                                        fontSize = 10.5.sp,
                                        color = if (item.isCritical) Color(0xFFFCA5A5) else CmdCyan
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (item.isCritical) Color(0xFF450A0A) else Color(0xFF0F172A),
                                    border = BorderStroke(
                                        1.dp,
                                        if (item.isCritical) CmdRed else CmdCyan.copy(alpha = 0.6f)
                                    )
                                ) {
                                    Text(
                                        text = if (item.isCritical) "STOK KRITIS" else "TERPANTAU",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (item.isCritical) Color(0xFFFCA5A5) else CmdCyan,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
    }
}

// =================================================================================================
// TAB 3: AKTIVASI POSKO, KOORDINASI LINTAS SEKTOR, PENANGANAN AWAL & LAPORAN BERKALA PIMPINAN
// =================================================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrcPoskoAndCoordinationTab(
    commandRecord: com.example.data.repository.IncidentCommandRecord,
    assessment: TrcRapidAssessmentState,
    periodicLogs: List<TrcPeriodicUpdateLog>,
    onUpdate: ((TrcRapidAssessmentState) -> TrcRapidAssessmentState) -> Unit,
    onAddPeriodicLog: (String) -> Result<TrcPeriodicUpdateLog>,
    onSyncPoskoNow: () -> Result<com.example.data.repository.TrcFullSyncResult>
) {
    val context = LocalContext.current
    var periodicInput by rememberSaveable { mutableStateOf("") }
    var showStatusStatementDialog by remember { mutableStateOf(false) }

    if (showStatusStatementDialog) {
        DisasterStatusStatementDialog(
            commandRecord = commandRecord,
            assessment = assessment,
            onDismiss = { showStatusStatementDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_trc_posko_coordination"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Aktivasi Posko Lapangan & Sinkronisasi
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdOrange.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("1. AKTIVASI POSKO LAPANGAN TRC", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CmdAmber)
                        Switch(
                            checked = assessment.poskoActivated,
                            onCheckedChange = { checked -> onUpdate { it.copy(poskoActivated = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CmdGreen)
                        )
                    }

                    OutlinedTextField(
                        value = assessment.activatedPoskoName,
                        onValueChange = { v -> onUpdate { it.copy(activatedPoskoName = v) } },
                        label = { Text("Nama Posko Lapangan yang Diaktifkan") },
                        singleLine = true,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val res = onSyncPoskoNow()
                            res.onSuccess { sync ->
                                Toast.makeText(
                                    context,
                                    "Posko Lapangan aktif & tersinkron ke Manajemen Posko (${sync.syncedPoskoCount} Posko) & Peta Relawan!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Gagal sinkron Posko", Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CmdGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("AKTIFKAN & SINKRONKAN POSKO KE MANAJEMEN POSKO", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // 2. Koordinasi Lintas Sektor (TNI, Polri, Basarnas, Perangkat Daerah, Relawan)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = CmdCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("2. KOORDINASI LINTAS SEKTOR (${assessment.crossSectorPartners.size} UNSUR)", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CmdCyan)
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TrcStandards.CROSS_SECTOR_AGENCIES.chunked(2).forEach { rowAgencies ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowAgencies.forEach { agency ->
                                    val active = agency in assessment.crossSectorPartners
                                    Surface(
                                        onClick = {
                                            val next = if (active) {
                                                assessment.crossSectorPartners - agency
                                            } else {
                                                assessment.crossSectorPartners + agency
                                            }
                                            onUpdate { it.copy(crossSectorPartners = next) }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) Color(0xFF064E3B) else CmdNavy,
                                        border = BorderStroke(
                                            width = if (active) 1.5.dp else 1.dp,
                                            color = if (active) Color(0xFF34D399) else CmdBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (active) Color(0xFF6EE7B7) else Color(0xFF64748B),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = agency,
                                                fontSize = 10.5.sp,
                                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (active) Color.White else Color(0xFFCBD5E1),
                                                lineHeight = 13.5.sp
                                            )
                                        }
                                    }
                                }
                                if (rowAgencies.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Penanganan Awal, Evakuasi & Rekomendasi ke Kalaksa BPBD
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("3. PENANGANAN AWAL & REKOMENDASI PIMPINAN", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CmdAmber)
                    OutlinedTextField(
                        value = assessment.initialActionsTaken,
                        onValueChange = { v -> onUpdate { it.copy(initialActionsTaken = v) } },
                        label = { Text("Tindakan Evakuasi & Penanganan Darurat Awal") },
                        minLines = 2,
                        maxLines = 4,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = assessment.recommendationToKalaksa,
                        onValueChange = { v -> onUpdate { it.copy(recommendationToKalaksa = v) } },
                        label = { Text("Saran / Rekomendasi Langkah Strategis ke Kalaksa BPBD") },
                        minLines = 2,
                        maxLines = 4,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { showStatusStatementDialog = true },
                        border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_trc_open_status_statement")
                    ) {
                        Text(
                            text = "DRAF SURAT PERNYATAAN STATUS BENCANA (BUPATI)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CmdCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. Pelaporan Berkala ke Pimpinan BPBD
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("4. PELAPORAN BERKALA TRC KE PIMPINAN BPBD", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CmdCyan)
                    OutlinedTextField(
                        value = periodicInput,
                        onValueChange = { periodicInput = it },
                        label = { Text("Catat Perkembangan Situasi / Laporan Berkala") },
                        placeholder = { Text("Misal: 2 jam pascakejadian, debit sungai mulai surut 20 cm, evakuasi selesai...") },
                        minLines = 2,
                        colors = trcInputColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_trc_periodic_report")
                    )
                    Button(
                        onClick = {
                            val res = onAddPeriodicLog(periodicInput)
                            res.onSuccess {
                                periodicInput = ""
                                Toast.makeText(context, "Laporan berkala TRC tercatat ke log Pimpinan!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Isi laporan berkala", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CmdOrange),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_submit_trc_periodic_report")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CATAT LAPORAN BERKALA KE PIMPINAN", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        items(periodicLogs, key = { it.id }) { log ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CmdCard,
                border = BorderStroke(1.dp, CmdBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.timestampWib, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = CmdCyan)
                        Text(log.alertLevel, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = CmdAmber)
                    }
                    Text(log.summary, fontSize = 12.sp, color = Color.White, lineHeight = 16.sp)
                    Text("Pelapor: ${log.reporterName}", fontSize = 10.sp, color = Color(0xFF94A3B8))
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
    }
}

@Composable
private fun PascaBencanaDalaOverviewTab(
    incidentSummary: com.example.data.repository.IncidentSummaryData,
    assessment: TrcRapidAssessmentState,
    commandRecord: IncidentCommandRecord,
    onOpenDalaModule: () -> Unit,
    onJumpToJitupasna: () -> Unit,
    onJumpToR3pHuntap: () -> Unit,
    onJumpToRehab: () -> Unit,
    onJumpToLogistics: () -> Unit
) {
    val lossMillions = incidentSummary.estimatedLossIdr / 1_000_000L
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("panel_pasca_dala_overview"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CmdCard),
                border = BorderStroke(1.dp, Color(0xFF818CF8).copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "RINGKASAN PASCA-BENCANA & PINTU DALA",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFA5B4FC)
                    )
                    Text(
                        text = "${commandRecord.incidentName.ifBlank { "Insiden Aktif Kab. Mukomuko" }} • Kec. ${incidentSummary.primaryDistrict}",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Data SSOT Pusdalops-PB & DALA menjadi acuan bersama pasca-darurat sebelum penentuan kebutuhan rehabilitasi dan rekonstruksi.",
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 15.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0F172A),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Rumah Rusak (SSOT)", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Text(
                                    "${incidentSummary.totalRumahRusak} Unit",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CmdAmber
                                )
                                Text(
                                    "RB ${incidentSummary.houseHeavyDamaged} • RS ${incidentSummary.houseModerateDamaged} • RR ${incidentSummary.houseLightDamaged}",
                                    fontSize = 10.sp,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0F172A),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Estimasi Kerugian DALA", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Text(
                                    "Rp ${lossMillions} Jt",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFA5B4FC)
                                )
                                Text(
                                    if (assessment.lastSyncedDalaAt.isNotBlank()) "Sinkron: ${assessment.lastSyncedDalaAt}" else "Belum sinkron manual",
                                    fontSize = 10.sp,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenDalaModule,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_dala_from_pasca")
                        ) {
                            Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buka Form DALA", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onJumpToRehab,
                            border = BorderStroke(1.dp, CmdGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_jump_rehab_from_pasca")
                        ) {
                            Text("Progres Rehab", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF86EFAC))
                        }
                    }
                    OutlinedButton(
                        onClick = onJumpToJitupasna,
                        border = BorderStroke(1.dp, Color(0xFF818CF8)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_jump_jitupasna_from_pasca")
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = null, tint = Color(0xFFA5B4FC), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Matriks JITUPASNA 5 Sektor (Damage vs Loss)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFA5B4FC))
                    }
                    OutlinedButton(
                        onClick = onJumpToR3pHuntap,
                        border = BorderStroke(1.dp, Color(0xFF2DD4BF)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_jump_r3p_huntap_from_pasca")
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = null, tint = Color(0xFF2DD4BF), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Dokumen R3P Multi-Pendanaan & Huntap", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2DD4BF))
                    }
                    OutlinedButton(
                        onClick = onJumpToLogistics,
                        border = BorderStroke(1.dp, CmdCyan.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_jump_trc_sync_from_pasca")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = CmdCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sinkron Kebutuhan & Logistik TRC", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = CmdCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrcNumberField(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(7)
            onValueChange(digits.toIntOrNull() ?: 0)
        },
        label = { Text(label, fontSize = 9.5.sp, lineHeight = 12.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        colors = trcInputColors(),
        modifier = modifier
    )
}
