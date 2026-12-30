package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.PoskoLogisticCommodity
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.repository.PoskoRefugeeUnit
import com.example.data.repository.WarehouseAnalyticsSummary
import com.example.data.repository.WarehouseStandards
import com.example.util.KtpOcrExtractionResult
import com.example.util.MukomukoNikValidator
import com.example.util.NikRegionStatus
import com.example.util.PoskoStockOpnameExporter

private val CommandNavy = Color(0xFF0F172A)
private val CommandCardBg = Color(0xFF1E293B)
private val CriticalRed = Color(0xFFDC2626)
private val CriticalRedBg = Color(0xFF450A0A)
private val SafeGreen = Color(0xFF16A34A)
private val SafeGreenBg = Color(0xFF052E16)
private val WarningAmber = Color(0xFFD97706)
private val BpbdOrange = Color(0xFFEA580C)

/**
 * Layar Utama Modul Manajemen Posko, Monitoring Lapangan (Seluruh 15+ Posko Kecamatan & DALA),
 * serta Sistem Manajemen Gudang (WMS) & Rantai Pasok Logistik Darurat BPBD Kabupaten Mukomuko.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PoskoLogisticsManagementScreen(
    officerName: String,
    officerNip: String,
    officerRole: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isOfficerSessionActive = com.example.data.local.OfficerAuthManager(context).isOfficerLoggedIn()
    if (!isOfficerSessionActive) {
        InternalModuleLockedScreen(
            moduleTitle = "Manajemen Posko & Logistik",
            testTag = "posko_screen_locked",
            onClose = onClose
        )
        return
    }
    BackHandler { onClose() }

    val repository = remember { PoskoLogisticsRepository.getInstance(context) }
    val trcRepository = remember { com.example.data.repository.TrcRapidAssessmentRepository.getInstance(context) }

    val poskoUnits by repository.poskoUnits.collectAsStateWithLifecycle()
    val logisticStocks by repository.logisticStocks.collectAsStateWithLifecycle()
    val distributionLedger by repository.distributionLedger.collectAsStateWithLifecycle()
    val movementLedger by repository.movementLedger.collectAsStateWithLifecycle()
    val dalaLockedSnapshot by repository.dalaLockedSnapshot.collectAsStateWithLifecycle()
    val trcFollowUpRequests by repository.trcFollowUpRequests.collectAsStateWithLifecycle()
    val trcAssessment by trcRepository.assessment.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var distributionFormMode by rememberSaveable { mutableStateOf("SCAN_EKTP") }
    var editingCommodity by remember { mutableStateOf<PoskoLogisticCommodity?>(null) }
    var showAddCommodityDialog by remember { mutableStateOf(false) }
    var showStockOpnameExportDialog by remember { mutableStateOf(false) }

    // State Dialog Operasional WMS (Inbound, Outbound Dispatch ke Posko, Stock Opname Fisik)
    var showInboundDialog by remember { mutableStateOf(false) }
    var inboundInitialItem by remember { mutableStateOf<PoskoLogisticCommodity?>(null) }
    var showOutboundDialog by remember { mutableStateOf(false) }
    var outboundInitialItem by remember { mutableStateOf<PoskoLogisticCommodity?>(null) }
    var showOpnameDialog by remember { mutableStateOf(false) }
    var opnameInitialItem by remember { mutableStateOf<PoskoLogisticCommodity?>(null) }

    val totalAllRefugees = remember(poskoUnits) { poskoUnits.sumOf { it.totalJiwa } }
    val totalAllVulnerable = remember(poskoUnits) { poskoUnits.sumOf { it.totalKelompokRentan } }
    val activeRefugeePoskoCount = remember(poskoUnits) { poskoUnits.count { it.totalJiwa > 0 } }
    val warehouseAnalytics = remember(logisticStocks) { repository.getWarehouseAnalytics(logisticStocks) }
    val fefoQueue = remember(logisticStocks) { repository.getFefoPickingQueue(logisticStocks) }
    val reorderRecommendations = remember(logisticStocks) { repository.getReorderRecommendations(logisticStocks) }

    val criticalStocksCount = warehouseAnalytics.criticalCount
    val fefoWarningCount = warehouseAnalytics.fefoExpiringCount + warehouseAnalytics.expiredOrQuarantineCount

    val adaptiveInsets = rememberAdaptiveSystemBarInsets()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = CommandNavy,
        bottomBar = {
            Surface(color = CommandNavy) {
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
                            .testTag("btn_close_posko_logistics")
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
                            text = "MANAJEMEN POSKO & LOGISTIK",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "WMS Gudang & ${poskoUnits.size} Posko • ${officerName.ifBlank { "Petugas Posko" }}",
                            fontSize = 11.sp,
                            color = Color(0xFF38BDF8)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showStockOpnameExportDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_top_export_stock_opname")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Unduh Laporan Stock Opname BMN/BMD",
                            tint = Color(0xFF38BDF8)
                        )
                    }
                    Button(
                        onClick = {
                            val locked = repository.captureAndLockDalaSnapshot(officerName)
                            Toast.makeText(
                                context,
                                "Snapshot Posko (${locked.totalJiwa} Jiwa) berhasil dikunci untuk Modul DaLA!",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BpbdOrange),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .heightIn(min = 38.dp)
                            .testTag("btn_lock_posko_snapshot_top")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Kunci Snapshot Posko untuk DaLA",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Snapshot DaLA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ContextualSopInfoButton(
                        moduleKey = com.example.model.SopModuleKey.LOGISTIK,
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
        ) {
            OperationalLegalBasisBadge(
                moduleCode = "MODUL LOGISTIK",
                isDark = true,
                modifier = Modifier.padding(start = 14.dp, top = 10.dp, end = 14.dp)
            )

            // SUMMARY CARDS (MONITOR SEMUA POSKO & KESEHATAN GUDANG WMS)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    onClick = { selectedTab = 1 },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CommandCardBg),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("card_summary_total_refugees")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "MONITOR ${poskoUnits.size} POSKO",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$totalAllRefugees Jiwa",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = "$activeRefugeePoskoCount/${poskoUnits.size} Posko Terisi • Rentan: $totalAllVulnerable",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }

                Card(
                    onClick = { selectedTab = 0 },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (criticalStocksCount > 0) CriticalRedBg else SafeGreenBg
                    ),
                    border = BorderStroke(
                        1.5.dp,
                        if (criticalStocksCount > 0) CriticalRed else SafeGreen
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("card_summary_critical_logistics")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = if (criticalStocksCount > 0) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GUDANG & FEFO",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$criticalStocksCount Kritis • ${warehouseAnalytics.belowRopCount} ROP",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = if (criticalStocksCount > 0) Color(0xFFFEE2E2) else Color.White
                        )
                        Text(
                            text = if (fefoWarningCount > 0) {
                                "Util ${warehouseAnalytics.overallUtilizationPercent}% • FEFO: $fefoWarningCount Item"
                            } else {
                                "Util ${warehouseAnalytics.overallUtilizationPercent}% • Masa Exp Aman"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFDE047)
                        )
                    }
                }
            }

            // SUB-TAB NAVIGATION (4 MODUL TERPADU: GUDANG WMS, MONITOR SEMUA POSKO, DISTRIBUSI NIK, & RANTAI PASOK)
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF090E17),
                contentColor = Color(0xFFFBBF24),
                edgePadding = 12.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("tab_posko_logistics_stock"),
                    text = {
                        Text(
                            text = "1. Gudang & Stok FEFO ($criticalStocksCount Kritis)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("tab_posko_refugee_validation"),
                    text = {
                        Text(
                            text = "2. Semua Posko (${poskoUnits.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.testTag("tab_posko_nik_distribution"),
                    text = {
                        Text(
                            text = "3. Distribusi Warga (NIK / Darurat)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    modifier = Modifier.testTag("tab_posko_warehouse_movements"),
                    text = {
                        Text(
                            text = "4. Mutasi & Rantai Pasok (${reorderRecommendations.size} ROP)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    modifier = Modifier.testTag("tab_posko_health_surveillance"),
                    text = {
                        Text(
                            text = "5. Kesehatan & Psikososial",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                )
            }

            when (selectedTab) {
                0 -> PoskoLogisticsStockTab(
                    logisticStocks = logisticStocks,
                    analytics = warehouseAnalytics,
                    onEditStock = { editingCommodity = it },
                    onAddCommodityClick = { showAddCommodityDialog = true },
                    onDownloadStockOpnameClick = { showStockOpnameExportDialog = true },
                    onOpenInbound = { item ->
                        inboundInitialItem = item
                        showInboundDialog = true
                    },
                    onOpenOutbound = { item ->
                        outboundInitialItem = item
                        showOutboundDialog = true
                    },
                    onOpenOpname = { item ->
                        opnameInitialItem = item
                        showOpnameDialog = true
                    },
                    onOpenEmergencyDistribution = {
                        distributionFormMode = "DARURAT_NON_KTP"
                        selectedTab = 2
                    }
                )
                1 -> PoskoRefugeeValidationTab(
                    poskoUnits = poskoUnits,
                    dalaLockedSnapshot = dalaLockedSnapshot,
                    officerName = officerName,
                    onValidateAndSave = { poskoId, total, lansia, bumil, balita, disabilitas ->
                        repository.validateAndUpdatePoskoRefugees(
                            poskoId = poskoId,
                            totalJiwa = total,
                            lansia = lansia,
                            ibuHamil = bumil,
                            balita = balita,
                            disabilitas = disabilitas,
                            officerName = officerName
                        )
                    },
                    onCaptureSnapshotForDala = {
                        repository.captureAndLockDalaSnapshot(officerName)
                    }
                )
                2 -> PoskoNikAidDistributionTab(
                    logisticStocks = logisticStocks,
                    poskoUnits = poskoUnits,
                    distributionLedger = distributionLedger,
                    officerName = officerName,
                    officerNip = officerNip,
                    officerRole = officerRole,
                    activeIncidentCode = trcAssessment.incidentCode,
                    selectedMode = distributionFormMode,
                    onModeChange = { distributionFormMode = it },
                    onDistribute = { nik, kk, name, vuln, commodityCode, qty, poskoCode, allowOutside, verifierRole, domicileReason, verifiedByScan, scanSource ->
                        repository.distributeLogisticToNik(
                            recipientNik = nik,
                            recipientNoKk = kk,
                            recipientName = name,
                            vulnerabilityGroup = vuln,
                            commodityCode = commodityCode,
                            quantity = qty,
                            poskoCode = poskoCode,
                            officerName = officerName,
                            allowNonMukomukoOverride = allowOutside,
                            domicileVerifierRole = verifierRole,
                            nonMukomukoDomicileReason = domicileReason,
                            isVerifiedByKtpScan = verifiedByScan,
                            ktpScanSource = scanSource
                        )
                    },
                    onDistributeEmergency = { name, optionalNik, address, vuln, personCount, commodityCode, qty, poskoCode, urgencyReason, isUnreg, customName, customUnit, unregSource ->
                        repository.distributeEmergencyRapidAid(
                            recipientName = name,
                            recipientNikOptional = optionalNik,
                            beneficiaryAddressOrDesa = address,
                            vulnerabilityGroup = vuln,
                            recipientCountPersons = personCount,
                            commodityCode = commodityCode,
                            quantity = qty,
                            poskoCode = poskoCode,
                            urgencyReason = urgencyReason,
                            officerName = officerName,
                            isUnregisteredItem = isUnreg,
                            customItemName = customName,
                            customItemUnit = customUnit,
                            unregisteredItemSource = unregSource
                        )
                    },
                    onDistributeEmergencyBatch = { name, optionalNik, address, vuln, personCount, poskoCode, urgencyReason, items ->
                        repository.distributeEmergencyRapidAidBatch(
                            recipientName = name,
                            recipientNikOptional = optionalNik,
                            beneficiaryAddressOrDesa = address,
                            vulnerabilityGroup = vuln,
                            recipientCountPersons = personCount,
                            poskoCode = poskoCode,
                            urgencyReason = urgencyReason,
                            officerName = officerName,
                            items = items
                        )
                    }
                )
                3 -> WarehouseMovementAndSupplyChainTab(
                    fefoQueue = fefoQueue,
                    reorderRecommendations = reorderRecommendations,
                    movementLedger = movementLedger,
                    trcFollowUpRequests = trcFollowUpRequests,
                    onFulfillTrcRequest = { reqId ->
                        repository.fulfillTrcFollowUpRequest(reqId, officerName)
                    },
                    onQuickInbound = { item ->
                        inboundInitialItem = item
                        showInboundDialog = true
                    },
                    onQuickDispatch = { item ->
                        outboundInitialItem = item
                        showOutboundDialog = true
                    }
                )
                4 -> PoskoHealthPanel(
                    officerNip = officerNip,
                    officerName = officerName,
                    officerRole = officerRole
                )
            }
        }
    }

    // DIALOG OPERASIONAL WMS 1: INBOUND RECEIVING (BARANG MASUK GUDANG)
    if (showInboundDialog && logisticStocks.isNotEmpty()) {
        WarehouseInboundReceivingDialog(
            commodities = logisticStocks,
            initialCommodity = inboundInitialItem,
            onDismiss = { showInboundDialog = false },
            onConfirm = { code, qty, batch, exp, zone, rack, source, refDoc, notes ->
                repository.receiveInboundStock(
                    commodityCode = code,
                    quantity = qty,
                    batchNumber = batch,
                    expiryDateIso = exp,
                    warehouseZone = zone,
                    rackBinLocation = rack,
                    sourceFund = source,
                    referenceDocNo = refDoc,
                    notes = notes,
                    officerName = officerName
                )
            }
        )
    }

    // DIALOG OPERASIONAL WMS 2: OUTBOUND DISPATCH / DROPING KE SALAH SATU DARI 15+ POSKO
    if (showOutboundDialog && logisticStocks.isNotEmpty() && poskoUnits.isNotEmpty()) {
        WarehouseOutboundDispatchDialog(
            commodities = fefoQueue,
            poskoUnits = poskoUnits,
            initialCommodity = outboundInitialItem,
            onDismiss = { showOutboundDialog = false },
            onConfirm = { code, qty, destCode, destName, notes ->
                repository.dispatchStockToPosko(
                    commodityCode = code,
                    quantity = qty,
                    destinationPoskoCode = destCode,
                    destinationPoskoName = destName,
                    notes = notes,
                    officerName = officerName
                )
            }
        )
    }

    // DIALOG OPERASIONAL WMS 3: STOCK OPNAME FISIK & REKONSILIASI SELISIH
    if (showOpnameDialog && logisticStocks.isNotEmpty()) {
        WarehouseStockOpnameDialog(
            commodities = logisticStocks,
            initialCommodity = opnameInitialItem,
            onDismiss = { showOpnameDialog = false },
            onConfirm = { code, physicalCount, condition, reason ->
                repository.recordStockOpnameAdjustment(
                    commodityCode = code,
                    physicalCount = physicalCount,
                    itemCondition = condition,
                    reasonNotes = reason,
                    officerName = officerName
                )
            }
        )
    }

    // DIALOG RESMI UNDUH BERITA ACARA STOCK OPNAME LOGISTIK & PERTANGGUNGJAWABAN BMN/BMD (PDF & CSV/EXCEL)
    if (showStockOpnameExportDialog) {
        val purposeOptions = PoskoStockOpnameExporter.OFFICIAL_REPORT_PURPOSES
        var selectedPurpose by remember { mutableStateOf(purposeOptions.first()) }

        AlertDialog(
            onDismissRequest = { showStockOpnameExportDialog = false },
            containerColor = CommandCardBg,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = {
                Column {
                    Text(
                        text = "Unduh Laporan Stock Opname & BMN/BMD",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Tertib Administrasi Pemerintah & Tata Kelola Aset Kebencanaan BPBD",
                        fontSize = 11.sp,
                        color = Color(0xFF38BDF8)
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pilih tujuan pelaporan administrasi pemerintah untuk dicantumkan pada Berita Acara Stock Opname (${logisticStocks.size} Komoditas Logistik, ${poskoUnits.size} Posko Terpantau, & ${distributionLedger.size} Mutasi Distribusi NIK 16 Digit):",
                        fontSize = 11.5.sp,
                        color = Color(0xFFCBD5E1)
                    )

                    purposeOptions.forEach { purpose ->
                        val isSelected = purpose == selectedPurpose
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color(0xFF064E3B) else Color(0xFF0F172A),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) Color(0xFF34D399) else Color(0xFF334155)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedPurpose = purpose }
                        ) {
                            Text(
                                text = purpose,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0xFF334155))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                showStockOpnameExportDialog = false
                                PoskoStockOpnameExporter.exportStockOpnameToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole,
                                    documentPurpose = selectedPurpose
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_confirm_export_stock_opname_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Unduh PDF Resmi",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                showStockOpnameExportDialog = false
                                PoskoStockOpnameExporter.exportStockOpnameToCsv(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole,
                                    documentPurpose = selectedPurpose
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SafeGreen),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_confirm_export_stock_opname_csv")
                        ) {
                            Icon(
                                imageVector = Icons.Default.TableChart,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Unduh CSV/Excel",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val opnameMonthKey = java.text.SimpleDateFormat("yyyyMM", java.util.Locale.US)
                        .format(java.util.Date())
                    val opnamePurposeSlug = selectedPurpose.replace(Regex("[^A-Za-z0-9]"), "_").take(24)
                    val opnameTteSpec = com.example.model.TteDocumentDraftSpec(
                        documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                            com.example.model.TteDocumentCategory.BERITA_ACARA_OPNAME,
                            "${opnameMonthKey}_$opnamePurposeSlug"
                        ),
                        category = com.example.model.TteDocumentCategory.BERITA_ACARA_OPNAME,
                        nomorSurat = com.example.model.OfficialDocumentNumbering.buildLogisticsDocumentNumber("BA-OPNAME-028"),
                        docTitle = "Berita Acara Stock Opname Logistik ($opnameMonthKey)",
                        perihal = selectedPurpose,
                        pengirimTujuan = "Kepala Pelaksana BPBD & Pejabat Penatausahaan BMN/BMD Kab. Mukomuko",
                        generateDraftPdfFile = {
                            PoskoStockOpnameExporter.generateDraftPdfFile(
                                context = context,
                                officerName = officerName,
                                officerNip = officerNip,
                                officerRole = officerRole,
                                documentPurpose = selectedPurpose
                            )
                        }
                    )
                    UniversalTteActionBar(
                        spec = opnameTteSpec,
                        darkSurface = true,
                        compact = true
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showStockOpnameExportDialog = false }) {
                    Text("Tutup", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // DIALOG UPDATE STOK, LOKASI RAK/ZONA WMS, ROP & TANGGAL KEDALUWARSA FEFO
    editingCommodity?.let { commodity ->
        var stockInput by remember(commodity) { mutableStateOf(commodity.currentStock.toString()) }
        var expiryInput by remember(commodity) { mutableStateOf(commodity.expiryDateIso.orEmpty()) }
        var rackInput by remember(commodity) { mutableStateOf(commodity.rackBinLocation) }
        var batchInput by remember(commodity) { mutableStateOf(commodity.batchNumber) }
        var ropInput by remember(commodity) { mutableStateOf(commodity.reorderPoint.toString()) }
        var maxCapInput by remember(commodity) { mutableStateOf(commodity.maxStockCapacity.toString()) }

        AlertDialog(
            onDismissRequest = { editingCommodity = null },
            containerColor = CommandCardBg,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = {
                Text(
                    text = "Update Stok & Slotting Gudang: ${commodity.name}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Kode: ${commodity.code} • ${commodity.warehouseZone}\nAturan: Stok < 10 = KRITIS, Stok <= ROP = Reorder.",
                        fontSize = 11.5.sp,
                        color = Color(0xFF94A3B8)
                    )
                    OutlinedTextField(
                        value = stockInput,
                        onValueChange = { raw -> stockInput = raw.filter { it.isDigit() } },
                        label = { Text("Jumlah Stok Tersedia (${commodity.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF38BDF8),
                            unfocusedLabelColor = Color(0xFF94A3B8)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_update_logistic_stock")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rackInput,
                            onValueChange = { rackInput = it },
                            label = { Text("Lokasi Rak/Bin") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color(0xFF38BDF8),
                                unfocusedLabelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = batchInput,
                            onValueChange = { batchInput = it },
                            label = { Text("No. Batch") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color(0xFF38BDF8),
                                unfocusedLabelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ropInput,
                            onValueChange = { ropInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Ambang ROP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color(0xFFFBBF24),
                                unfocusedLabelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxCapInput,
                            onValueChange = { maxCapInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Kapasitas Maks") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color(0xFF38BDF8),
                                unfocusedLabelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = expiryInput,
                        onValueChange = { expiryInput = it },
                        label = { Text("Tanggal Kedaluwarsa FEFO (YYYY-MM-DD)") },
                        placeholder = { Text("Contoh: 2027-06-30") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFFFBBF24),
                            unfocusedLabelColor = Color(0xFF94A3B8)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_update_logistic_expiry")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedStock = stockInput.toIntOrNull() ?: 0
                        repository.updateCommodityStock(
                            code = commodity.code,
                            newStock = parsedStock,
                            newExpiryDateIso = expiryInput.trim().ifEmpty { null },
                            newRackBinLocation = rackInput.trim(),
                            newBatchNumber = batchInput.trim(),
                            newReorderPoint = ropInput.toIntOrNull(),
                            newMaxCapacity = maxCapInput.toIntOrNull()
                        )
                        editingCommodity = null
                        Toast.makeText(
                            context,
                            "Stok & Slotting ${commodity.name} diperbarui ($parsedStock ${commodity.unit} di $rackInput).",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SafeGreen),
                    modifier = Modifier.testTag("btn_confirm_update_stock")
                ) {
                    Text("Simpan Stok", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCommodity = null }) {
                    Text("Batal", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // DIALOG TAMBAH KOMODITAS (SKU) LOGISTIK BARU DENGAN SLOTTING GUDANG WMS
    if (showAddCommodityDialog) {
        var nameInput by remember { mutableStateOf("") }
        var unitInput by remember { mutableStateOf("Paket") }
        var stockInput by remember { mutableStateOf("25") }
        var ropInput by remember { mutableStateOf("20") }
        var maxCapInput by remember { mutableStateOf("100") }
        var expiryInput by remember { mutableStateOf("2027-06-30") }
        var selectedZone by remember { mutableStateOf(WarehouseStandards.ZONE_A_PANGAN) }
        var rackInput by remember { mutableStateOf("RAK-A2-01") }
        var batchInput by remember { mutableStateOf("BCH-2026-NEW") }
        var sourceInput by remember { mutableStateOf(WarehouseStandards.SOURCE_FUND_OPTIONS.first()) }
        var zoneExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddCommodityDialog = false },
            containerColor = CommandCardBg,
            titleContentColor = Color.White,
            title = {
                Text(
                    text = "+ Registrasi SKU Komoditas Gudang Baru",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Nama Barang Logistik") },
                        placeholder = { Text("Misal: Susu Balita / Genset Portable") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(expanded = zoneExpanded, onExpandedChange = { zoneExpanded = !zoneExpanded }) {
                        OutlinedTextField(
                            value = selectedZone,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Zona Gudang") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = zoneExpanded) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = zoneExpanded, onDismissRequest = { zoneExpanded = false }) {
                            WarehouseStandards.ALL_ZONES.forEach { z ->
                                DropdownMenuItem(
                                    text = { Text(z) },
                                    onClick = {
                                        selectedZone = z
                                        zoneExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stockInput,
                            onValueChange = { stockInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Stok Awal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unitInput,
                            onValueChange = { unitInput = it },
                            label = { Text("Satuan") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rackInput,
                            onValueChange = { rackInput = it },
                            label = { Text("Rak / Bin") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = batchInput,
                            onValueChange = { batchInput = it },
                            label = { Text("No. Batch") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ropInput,
                            onValueChange = { ropInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Ambang ROP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxCapInput,
                            onValueChange = { maxCapInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Kapasitas Maks") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = expiryInput,
                        onValueChange = { expiryInput = it },
                        label = { Text("Tgl Kedaluwarsa FEFO (YYYY-MM-DD)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sourceInput,
                        onValueChange = { sourceInput = it },
                        label = { Text("Sumber Dana / Pemasok") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            val inferredCat = when {
                                selectedZone.contains("Medis", ignoreCase = true) -> "MEDIS"
                                selectedZone.contains("Hunian", ignoreCase = true) -> "HUNIAN"
                                selectedZone.contains("Air", ignoreCase = true) -> "AIR_SANITASI"
                                else -> "PANGAN"
                            }
                            repository.addCustomCommodity(
                                name = nameInput,
                                category = inferredCat,
                                unit = unitInput,
                                initialStock = stockInput.toIntOrNull() ?: 0,
                                expiryDateIso = expiryInput,
                                poskoCode = "POSKO-MM-001",
                                warehouseZone = selectedZone,
                                rackBinLocation = rackInput,
                                batchNumber = batchInput,
                                reorderPoint = ropInput.toIntOrNull() ?: 20,
                                maxStockCapacity = maxCapInput.toIntOrNull() ?: 100,
                                sourceFund = sourceInput,
                                officerName = officerName
                            )
                            showAddCommodityDialog = false
                            Toast.makeText(
                                context,
                                "SKU ${nameInput.trim()} ditambahkan ke $rackInput!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BpbdOrange)
                ) {
                    Text("Tambah Komoditas", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCommodityDialog = false }) {
                    Text("Batal", color = Color(0xFF94A3B8))
                }
            }
        )
    }
}

// =================================================================================================
// SUB-TAB 1: GUDANG & STOK LOGISTIK WMS (SLOTTING ZONA/RAK, BATCH, ROP, KRITIS < 10 & FEFO)
// =================================================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PoskoLogisticsStockTab(
    logisticStocks: List<PoskoLogisticCommodity>,
    analytics: WarehouseAnalyticsSummary,
    onEditStock: (PoskoLogisticCommodity) -> Unit,
    onAddCommodityClick: () -> Unit,
    onDownloadStockOpnameClick: () -> Unit,
    onOpenInbound: (PoskoLogisticCommodity?) -> Unit,
    onOpenOutbound: (PoskoLogisticCommodity?) -> Unit,
    onOpenOpname: (PoskoLogisticCommodity?) -> Unit,
    onOpenEmergencyDistribution: () -> Unit
) {
    var activeFilter by rememberSaveable { mutableStateOf("SEMUA") }

    val filteredStocks = remember(logisticStocks, activeFilter) {
        when (activeFilter) {
            "SEMUA" -> logisticStocks
            "KRITIS_ROP" -> logisticStocks.filter { it.isCritical || it.isBelowReorderPoint }
            "FEFO" -> logisticStocks.filter { it.isExpired || it.isExpiringSoonFefo || it.itemCondition == "KARANTINA_FEFO" }
            else -> logisticStocks.filter { it.warehouseZone == activeFilter }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_posko_logistics_stock"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Panel KPI Gudang & Peta Zona Penyimpanan (WMS)
        item {
            WarehouseSupplyChainKpiBanner(
                analytics = analytics,
                onSelectZoneFilter = { zone ->
                    activeFilter = if (activeFilter == zone) "SEMUA" else zone
                }
            )
        }

        // 2. Tombol Cepat Operasional Gudang: Terima Masuk (Inbound), Kirim ke Posko (Outbound), Opname Fisik
        item {
            WarehouseQuickOperationsBar(
                onOpenInbound = { onOpenInbound(null) },
                onOpenOutbound = { onOpenOutbound(null) },
                onOpenOpname = { onOpenOpname(null) }
            )
        }

        // 2b. Opsi Pintas Tindakan Awal Darurat: Distribusi Logistik Warga Tanpa Scan e-KTP (Alasan Mendesak)
        item {
            EmergencyRapidDistributionQuickBanner(
                onOpenEmergencyForm = onOpenEmergencyDistribution
            )
        }

        // 3. KARTU TERTIB ADMINISTRASI PEMERINTAH: UNDUH BERITA ACARA STOCK OPNAME & BMN/BMD
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_stock_opname_bmn_export")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PELAPORAN STOCK OPNAME & TATA KELOLA BMN/BMD",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF38BDF8),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0284C7).copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8))
                        ) {
                            Text(
                                text = "TERTIB ASET",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Unduh Berita Acara Pemeriksaan Fisik (Stock Opname) persediaan gudang, status kelayakan FEFO, serta buku besar mutasi bantuan warga (NIK 16 Digit) sebagai bukti pertanggungjawaban BMN/BMD (PDF & Excel/CSV).",
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 15.sp
                    )

                    Button(
                        onClick = onDownloadStockOpnameClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_stock_opname_export_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "UNDUH LAPORAN STOCK OPNAME BMN/BMD (PDF / CSV)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. Filter Zona & Status + Tombol Tambah SKU Baru
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.padding(end = 8.dp)) {
                        Text(
                            text = "INVENTORI GUDANG & SLOTTING RAK (${filteredStocks.size}/${logisticStocks.size} SKU)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFBBF24)
                        )
                        Text(
                            text = "Kritis < 10 unit (Merah) • Reorder <= ROP (Kuning) • FEFO <= 30 hari.",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Button(
                        onClick = onAddCommodityClick,
                        colors = ButtonDefaults.buttonColors(containerColor = BpbdOrange),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_add_custom_logistic")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Tambah SKU",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                val filterChips = listOf(
                    "SEMUA" to "Semua (${logisticStocks.size})",
                    "KRITIS_ROP" to "Kritis/ROP (${analytics.criticalCount + analytics.belowRopCount})",
                    "FEFO" to "FEFO/Exp (${analytics.fefoExpiringCount + analytics.expiredOrQuarantineCount})",
                    WarehouseStandards.ZONE_A_PANGAN to "Zona A",
                    WarehouseStandards.ZONE_B_MEDIS to "Zona B",
                    WarehouseStandards.ZONE_C_HUNIAN to "Zona C",
                    WarehouseStandards.ZONE_D_AIR to "Zona D"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filterChips) { (key, label) ->
                        FilterChip(
                            selected = activeFilter == key,
                            onClick = { activeFilter = key },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0xFF0F172A),
                                labelColor = Color(0xFFCBD5E1),
                                selectedContainerColor = BpbdOrange,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 40.dp)
                        )
                    }
                }
            }
        }

        // 5. Daftar Kartu Komoditas Logistik Lengkap (Slotting Rak, Batch, ROP, Utilisasi & Aksi Cepat)
        items(filteredStocks, key = { it.code }) { item ->
            val isCrit = item.isCritical
            val isRop = item.isBelowReorderPoint
            val isExp = item.isExpired || item.itemCondition == "KARANTINA_FEFO"
            val isFefoSoon = item.isExpiringSoonFefo

            val statusBadgeColor = when {
                isExp -> CriticalRed
                isCrit -> CriticalRed
                isRop -> WarningAmber
                isFefoSoon -> WarningAmber
                else -> SafeGreen
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isCrit || isExp) CriticalRedBg else CommandCardBg
                ),
                border = BorderStroke(
                    width = if (isCrit || isExp) 2.dp else 1.dp,
                    color = when {
                        isCrit || isExp -> CriticalRed
                        isRop -> WarningAmber
                        else -> Color(0xFF334155)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("logistic_card_${item.code}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = statusBadgeColor,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isCrit || isExp || isRop) Icons.Default.Warning else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    lineHeight = 18.sp
                                )
                                Text(
                                    text = "${item.code} • ${item.warehouseZone}",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF38BDF8),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusBadgeColor
                        ) {
                            Text(
                                text = item.stockHealthLabel,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Metadata Slotting Rak/Bin, Batch & Sumber Pengadaan
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.75f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Rak/Bin: ${item.rackBinLocation}  •  Batch: ${item.batchNumber}  •  Kondisi: ${item.itemCondition}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE2E8F0)
                            )
                            Text(
                                text = "Sumber: ${item.sourceFund}  •  ROP: ${item.reorderPoint} ${item.unit}  •  Kapasitas: ${item.maxStockCapacity} ${item.unit}",
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    // Bar Stok vs Kapasitas Maksimal
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sisa Stok: ${item.currentStock} / ${item.maxStockCapacity} ${item.unit}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isCrit) Color(0xFFFDE047) else Color(0xFF38BDF8),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "Terisi ${item.utilizationPercent}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (item.utilizationPercent / 100f).coerceIn(0f, 1f) },
                            color = statusBadgeColor,
                            trackColor = Color(0xFF0F172A),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }

                    if (!item.expiryDateIso.isNullOrBlank()) {
                        val fefoText = when {
                            isExp -> "KEDALUWARSA / KARANTINA (${item.expiryDateIso}) - TARIK DARI RAK!"
                            isFefoSoon -> "FEFO PRIORITAS KELUAR: Exp ${item.expiryDateIso} (<= 30 Hari)"
                            else -> "Masa Kedaluwarsa FEFO: ${item.expiryDateIso}"
                        }
                        Text(
                            text = fefoText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 15.sp,
                            color = when {
                                isExp -> Color(0xFFF87171)
                                isFefoSoon -> Color(0xFFFBBF24)
                                else -> Color(0xFF94A3B8)
                            }
                        )
                    }

                    // Baris Aksi Cepat per SKU (Terima, Kirim ke Posko, Update Slotting)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenInbound(item) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SafeGreen),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                        ) {
                            Text(
                                text = "+ Terima",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF86EFAC)
                            )
                        }

                        OutlinedButton(
                            onClick = { onOpenOutbound(item) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BpbdOrange),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                        ) {
                            Text(
                                text = "Kirim Posko",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFBBF24)
                            )
                        }

                        OutlinedButton(
                            onClick = { onEditStock(item) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("btn_edit_stock_${item.code}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Ubah Stok",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Edit",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

// =================================================================================================
// SUB-TAB 2: MONITOR SEMUA POSKO (15 KECAMATAN + POSKO DALA) & VALIDASI PENGUNGSI TERPILAH
// =================================================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PoskoRefugeeValidationTab(
    poskoUnits: List<PoskoRefugeeUnit>,
    dalaLockedSnapshot: com.example.data.repository.PoskoDalaLockedSnapshot?,
    officerName: String,
    onValidateAndSave: (String, Int, Int, Int, Int, Int) -> Result<PoskoRefugeeUnit>,
    onCaptureSnapshotForDala: () -> com.example.data.repository.PoskoDalaLockedSnapshot
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var poskoStatusFilter by rememberSaveable { mutableStateOf("SEMUA") }

    var selectedPoskoId by rememberSaveable {
        mutableStateOf(poskoUnits.firstOrNull()?.poskoId ?: "posko_mm_01")
    }
    val selectedPosko = poskoUnits.firstOrNull { it.poskoId == selectedPoskoId }
        ?: poskoUnits.firstOrNull()
        ?: return

    val filteredPoskoUnits = remember(poskoUnits, searchQuery, poskoStatusFilter) {
        val q = searchQuery.trim().lowercase()
        poskoUnits.filter { posko ->
            val matchesFilter = when (poskoStatusFilter) {
                "AKTIF" -> posko.totalJiwa > 0
                "DALA" -> posko.isFromDala
                "SIAGA" -> posko.totalJiwa == 0
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                posko.poskoName.lowercase().contains(q) ||
                posko.district.lowercase().contains(q) ||
                posko.poskoCode.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val totalCapacityAll = remember(poskoUnits) { poskoUnits.sumOf { it.maxCapacity }.coerceAtLeast(1) }
    val totalJiwaAll = remember(poskoUnits) { poskoUnits.sumOf { it.totalJiwa } }
    val activePoskoCount = remember(poskoUnits) { poskoUnits.count { it.totalJiwa > 0 } }
    val dalaPoskoCount = remember(poskoUnits) { poskoUnits.count { it.isFromDala } }
    val siagaPoskoCount = remember(poskoUnits) { poskoUnits.count { it.totalJiwa == 0 } }

    var totalJiwaText by remember(selectedPosko) { mutableStateOf(selectedPosko.totalJiwa.toString()) }
    var lansiaText by remember(selectedPosko) { mutableStateOf(selectedPosko.lansia.toString()) }
    var ibuHamilText by remember(selectedPosko) { mutableStateOf(selectedPosko.ibuHamil.toString()) }
    var balitaText by remember(selectedPosko) { mutableStateOf(selectedPosko.balita.toString()) }
    var disabilitasText by remember(selectedPosko) { mutableStateOf(selectedPosko.disabilitas.toString()) }

    var validationErrorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(totalJiwaText, lansiaText, ibuHamilText, balitaText, disabilitasText) {
        val total = totalJiwaText.toIntOrNull() ?: 0
        val sumRentan = (lansiaText.toIntOrNull() ?: 0) +
            (ibuHamilText.toIntOrNull() ?: 0) +
            (balitaText.toIntOrNull() ?: 0) +
            (disabilitasText.toIntOrNull() ?: 0)
        validationErrorMsg = if (sumRentan > total) {
            "VALIDASI DITOLAK: Total Kelompok Rentan ($sumRentan jiwa) TIDAK BOLEH melebihi Total Jiwa ($total jiwa)!"
        } else {
            null
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_posko_refugee_validation"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Papan Monitoring Kondisi Lapangan Seluruh Posko (15 Kecamatan + Posko Baru DALA)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CommandCardBg),
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_all_posko_field_monitor")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "MONITOR KONDISI LAPANGAN (${poskoUnits.size} POSKO)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFBBF24)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SafeGreen
                        ) {
                            Text(
                                text = "15 KEC + $dalaPoskoCount DALA",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Seluruh Posko Induk 15 Kecamatan Kabupaten Mukomuko dan Posko Baru hasil input Form DALA ditampilkan langsung untuk monitoring & pelaporan cepat. Ketuk salah satu Posko untuk memperbarui data pengungsi.",
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 15.sp
                    )

                    val overallOcc = ((totalJiwaAll * 100) / totalCapacityAll).coerceIn(0, 100)
                    LinearProgressIndicator(
                        progress = { (overallOcc / 100f).coerceIn(0f, 1f) },
                        color = if (overallOcc >= 80) CriticalRed else Color(0xFF38BDF8),
                        trackColor = Color(0xFF0F172A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "Terisi: $activePoskoCount Posko • Siaga (0 Jiwa): $siagaPoskoCount Posko • Okupansi Total: $totalJiwaAll / $totalCapacityAll Jiwa ($overallOcc%)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF94A3B8)
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari Posko, Kecamatan, atau Kode...", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF94A3B8))
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color(0xFF334155)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_search_all_posko")
                    )

                    val filters = listOf(
                        "SEMUA" to "Semua (${poskoUnits.size})",
                        "AKTIF" to "Berpengungsi ($activePoskoCount)",
                        "DALA" to "Posko DALA ($dalaPoskoCount)",
                        "SIAGA" to "Siaga ($siagaPoskoCount)"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filters) { (key, label) ->
                            FilterChip(
                                selected = poskoStatusFilter == key,
                                onClick = { poskoStatusFilter = key },
                                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFF0F172A),
                                    labelColor = Color(0xFFCBD5E1),
                                    selectedContainerColor = BpbdOrange,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 40.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Daftar Kartu SELURUH Posko (Langsung Terlihat & Responsif dalam LazyColumn)
        items(filteredPoskoUnits, key = { it.poskoId }) { posko ->
            val isSelected = posko.poskoId == selectedPosko.poskoId
            val statusColor = when (posko.operationalStatus) {
                "PENUH" -> CriticalRed
                "DARURAT DALA" -> BpbdOrange
                "AKTIF" -> SafeGreen
                else -> Color(0xFF475569)
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) Color(0xFF064E3B) else CommandCardBg,
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) Color(0xFF34D399) else statusColor.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedPoskoId = posko.poskoId }
                    .testTag("posko_monitor_card_${posko.poskoId}")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${posko.poskoCode} • ${posko.poskoName}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                lineHeight = 17.sp
                            )
                            Text(
                                text = "Kec. ${posko.district} • Update: ${posko.updatedAtIso} (${posko.updatedByOfficer})",
                                fontSize = 10.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusColor
                        ) {
                            Text(
                                text = posko.operationalStatus,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (posko.occupancyPercent / 100f).coerceIn(0f, 1f) },
                        color = statusColor,
                        trackColor = Color(0xFF0F172A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )

                    Text(
                        text = "Pengungsi: ${posko.totalJiwa}/${posko.maxCapacity} Jiwa (${posko.occupancyPercent}%) • Lansia: ${posko.lansia} • Bumil: ${posko.ibuHamil} • Balita: ${posko.balita} • Disabilitas: ${posko.disabilitas}",
                        fontSize = 11.sp,
                        color = if (posko.totalJiwa > 0) Color(0xFFE2E8F0) else Color(0xFF94A3B8),
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // 3. Form Input Pengungsi dengan Validasi Ketat untuk Posko Terpilih
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CommandCardBg),
                border = BorderStroke(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "UPDATE DATA PENGUNGSI: ${selectedPosko.poskoCode} (${selectedPosko.district})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF38BDF8)
                    )
                    Text(
                        text = "${selectedPosko.poskoName}\nAturan Validasi Ketat: (Lansia + Ibu Hamil + Balita + Disabilitas) <= Total Jiwa",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )

                    PoskoDigitInputField(
                        label = "TOTAL JIWA PENGUNGSI (0 = SIAGA)",
                        value = totalJiwaText,
                        onValueChange = { totalJiwaText = it },
                        testTag = "input_posko_total_jiwa"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PoskoDigitInputField(
                            label = "Lansia (>=60 Th)",
                            value = lansiaText,
                            onValueChange = { lansiaText = it },
                            testTag = "input_posko_lansia",
                            modifier = Modifier.weight(1f)
                        )
                        PoskoDigitInputField(
                            label = "Ibu Hamil",
                            value = ibuHamilText,
                            onValueChange = { ibuHamilText = it },
                            testTag = "input_posko_ibuhamil",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PoskoDigitInputField(
                            label = "Balita (0-5 Th)",
                            value = balitaText,
                            onValueChange = { balitaText = it },
                            testTag = "input_posko_balita",
                            modifier = Modifier.weight(1f)
                        )
                        PoskoDigitInputField(
                            label = "Disabilitas",
                            value = disabilitasText,
                            onValueChange = { disabilitasText = it },
                            testTag = "input_posko_disabilitas",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (validationErrorMsg != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CriticalRedBg,
                            border = BorderStroke(1.5.dp, CriticalRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_posko_refugee_validation_error")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE047)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = validationErrorMsg.orEmpty(),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val result = onValidateAndSave(
                                selectedPosko.poskoId,
                                totalJiwaText.toIntOrNull() ?: 0,
                                lansiaText.toIntOrNull() ?: 0,
                                ibuHamilText.toIntOrNull() ?: 0,
                                balitaText.toIntOrNull() ?: 0,
                                disabilitasText.toIntOrNull() ?: 0
                            )
                            result.onSuccess {
                                validationErrorMsg = null
                                Toast.makeText(
                                    context,
                                    "Data Pengungsi ${it.poskoCode} (${it.totalJiwa} Jiwa) berhasil divalidasi & disimpan!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { err ->
                                validationErrorMsg = err.message
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SafeGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_save_posko_refugees")
                    ) {
                        Text(
                            text = "VALIDASI & SIMPAN DATA PENGUNGSI POSKO",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }

        // 4. Card Integrasi Snapshot Data Posko ke Modul DaLA
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                border = BorderStroke(1.dp, BpbdOrange.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "INTEGRASI AUTO-POPULATE KE MODUL DALA",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFBBF24),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (dalaLockedSnapshot?.isLocked == true) SafeGreen else BpbdOrange
                        ) {
                            Text(
                                text = if (dalaLockedSnapshot?.isLocked == true) "SNAPSHOT TERKUNCI" else "LIVE POSKO",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = if (dalaLockedSnapshot != null) {
                            "Terkunci: ${dalaLockedSnapshot.totalJiwa} Jiwa (Rentan: ${dalaLockedSnapshot.totalKelompokRentan} Jiwa) • ${dalaLockedSnapshot.lockedAtIso}"
                        } else {
                            "Data pengungsi dari seluruh ${poskoUnits.size} Posko otomatis terhubung ke panel Read-Only pada Modul Pasca-Bencana (DaLA)."
                        },
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1)
                    )

                    OutlinedButton(
                        onClick = {
                            val snap = onCaptureSnapshotForDala()
                            Toast.makeText(
                                context,
                                "Snapshot Data Posko (${snap.totalJiwa} Jiwa) berhasil dikunci untuk Laporan DaLA!",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BpbdOrange),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_lock_posko_snapshot_tab")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "KUNCI SNAPSHOT DATA POSKO UNTUK DALA",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

// =================================================================================================
// SUB-TAB 3: DISTRIBUSI BANTUAN WARGA (ANTI-DATA GANDA NIK 16 DIGIT + PEMILIH SEMUA 15+ POSKO)
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PoskoNikAidDistributionTab(
    logisticStocks: List<PoskoLogisticCommodity>,
    poskoUnits: List<PoskoRefugeeUnit>,
    distributionLedger: List<com.example.data.repository.NikAidDistributionRecord>,
    officerName: String,
    officerNip: String,
    officerRole: String,
    activeIncidentCode: String,
    selectedMode: String,
    onModeChange: (String) -> Unit,
    onDistribute: (String, String, String, String, String, Int, String, Boolean, String, String, Boolean, String) -> Result<com.example.data.repository.NikAidDistributionRecord>,
    onDistributeEmergency: (String, String, String, String, Int, String, Int, String, String, Boolean, String, String, String) -> Result<com.example.data.repository.NikAidDistributionRecord>,
    onDistributeEmergencyBatch: (String, String, String, String, Int, String, String, List<com.example.data.repository.PoskoLogisticsRepository.EmergencyRapidAidItemInput>) -> Result<List<com.example.data.repository.NikAidDistributionRecord>>
) {
    val context = LocalContext.current
    var nikInput by rememberSaveable { mutableStateOf("") }
    var kkInput by rememberSaveable { mutableStateOf("") }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var isVerifiedByKtpScan by rememberSaveable { mutableStateOf(false) }
    var ktpScanSource by rememberSaveable { mutableStateOf("") }
    var selectedVuln by rememberSaveable { mutableStateOf("Lansia") }
    var selectedCommodityCode by rememberSaveable {
        mutableStateOf(logisticStocks.firstOrNull()?.code ?: "LOG-SEMBAKO")
    }
    var quantityInput by rememberSaveable { mutableStateOf("1") }
    var selectedPoskoCode by rememberSaveable {
        mutableStateOf(poskoUnits.firstOrNull()?.poskoCode ?: "POSKO-MM-001")
    }
    var allowNonMukomukoOverride by rememberSaveable { mutableStateOf(false) }
    var domicileVerifierRole by rememberSaveable {
        mutableStateOf(MukomukoNikValidator.NON_MUKOMUKO_VERIFIER_OPTIONS.first())
    }
    var nonMukomukoDomicileReason by rememberSaveable { mutableStateOf("") }
    var errorBannerText by remember { mutableStateOf<String?>(null) }
    var commodityDropdownExpanded by remember { mutableStateOf(false) }
    var poskoDropdownExpanded by remember { mutableStateOf(false) }
    var showKtpScannerDialog by remember { mutableStateOf(false) }
    var isProcessingPhotoOcr by remember { mutableStateOf(false) }
    var lastOcrStatusNote by remember { mutableStateOf<String?>(null) }

    val applyKtpExtraction: (KtpOcrExtractionResult, String) -> Unit = { extracted, sourceTag ->
        if (extracted.extractedName.trim().length < 3) {
            errorBannerText = "NIK (${extracted.nik}) terbaca, namun Nama pemilik e-KTP belum terbaca utuh. Silakan scan ulang lebih dekat/terang karena input manual dikunci."
        } else {
            nikInput = extracted.nik
            nameInput = extracted.extractedName.trim()
            isVerifiedByKtpScan = true
            ktpScanSource = sourceTag
            if (extracted.isLikelySenior) {
                selectedVuln = "Lansia"
            }
            allowNonMukomukoOverride = false
            nonMukomukoDomicileReason = ""

            val existingDuplicate = distributionLedger.firstOrNull {
                it.recipientNik == extracted.nik && it.commodityCode == selectedCommodityCode
            }
            if (existingDuplicate != null) {
                errorBannerText = "ANTI-DATA GANDA (DETEKSI SCAN): NIK ${extracted.nik} (${existingDuplicate.recipientName}) SUDAH MENERIMA ${existingDuplicate.commodityName} di ${existingDuplicate.poskoCode}!"
            } else {
                errorBannerText = null
            }

            val seniorHint = if (extracted.isLikelySenior && extracted.estimatedAgeYears != null) {
                " • Usia ±${extracted.estimatedAgeYears} th (Lansia otomatis)"
            } else {
                ""
            }
            val sourceLabel = if (sourceTag == "SCAN_FOTO_EKTP") "Foto e-KTP" else "Kamera e-KTP"
            lastOcrStatusNote = "🔒 Terkunci Hasil Scan $sourceLabel: NIK & Nama terisi otomatis$seniorHint"
            Toast.makeText(
                context,
                "e-KTP terkunci: ${extracted.nik} • ${extracted.extractedName}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val ktpPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhotoOcr = true
            extractKtpFromPhotoUri(
                context = context,
                uri = uri,
                onSuccess = { extracted ->
                    isProcessingPhotoOcr = false
                    applyKtpExtraction(extracted, "SCAN_FOTO_EKTP")
                },
                onError = { errMsg ->
                    isProcessingPhotoOcr = false
                    errorBannerText = errMsg
                }
            )
        }
    }

    if (showKtpScannerDialog) {
        KtpRapidScannerDialog(
            onDismiss = { showKtpScannerDialog = false },
            onKtpCaptured = { extracted ->
                showKtpScannerDialog = false
                applyKtpExtraction(extracted, "SCAN_KAMERA_EKTP")
            }
        )
    }

    val nikValidation = remember(nikInput) {
        MukomukoNikValidator.verifyNikStructure(nikInput)
    }

    val selectedCommodity = logisticStocks.firstOrNull { it.code == selectedCommodityCode }
        ?: logisticStocks.firstOrNull()
    val selectedPosko = poskoUnits.firstOrNull { it.poskoCode == selectedPoskoCode }
        ?: poskoUnits.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_posko_nik_distribution"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pemilih Mode Form Distribusi: Scan e-KTP Ketat vs Tindakan Awal Darurat (Non-Scan e-KTP)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isScanMode = selectedMode != "DARURAT_NON_KTP"
                Button(
                    onClick = { onModeChange("SCAN_EKTP") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isScanMode) Color(0xFF0284C7) else Color(0xFF1E293B)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isScanMode) Color(0xFF38BDF8) else Color(0xFF334155)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_mode_dist_scan_ektp")
                ) {
                    Text(
                        text = "Scan e-KTP (Ketat)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = { onModeChange("DARURAT_NON_KTP") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!isScanMode) BpbdOrange else Color(0xFF1E293B)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (!isScanMode) Color(0xFFFBBF24) else Color(0xFF334155)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_mode_dist_emergency_non_ktp")
                ) {
                    Text(
                        text = "Darurat Awal (Non-KTP)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (selectedMode == "DARURAT_NON_KTP") {
            item {
                val emergencyRecords = remember(distributionLedger) {
                    distributionLedger.filter { it.isEmergencyInitialAction }
                }
                EmergencyLogisticsDistributionForm(
                    logisticStocks = logisticStocks,
                    poskoUnits = poskoUnits,
                    selectedPoskoCode = selectedPoskoCode,
                    onSelectPoskoCode = { selectedPoskoCode = it },
                    emergencyRecords = emergencyRecords,
                    officerName = officerName,
                    officerNip = officerNip,
                    officerRole = officerRole,
                    activeIncidentCode = activeIncidentCode,
                    onSubmitEmergencyDistribution = onDistributeEmergency,
                    onSubmitEmergencyDistributionBatch = onDistributeEmergencyBatch
                )
            }
        } else {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CommandCardBg),
                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VpnKey,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "DISTRIBUSI BANTUAN ANTI-DATA GANDA (NIK 16 DIGIT PK)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFBBF24)
                        )
                    }
                    Text(
                        text = "Dilengkapi verifikasi kode wilayah Kemendagri Kab. Mukomuko (170601–170615), pengaman KTP luar daerah, anti-data ganda NIK per komoditas, dan mutasi stok gudang otomatis.",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )

                    // Pemilih Posko Penyalur (Seluruh 15+ Posko Kecamatan & DALA)
                    ExposedDropdownMenuBox(
                        expanded = poskoDropdownExpanded,
                        onExpandedChange = { poskoDropdownExpanded = !poskoDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedPosko?.let {
                                "${it.poskoCode} • ${it.district} (${it.totalJiwa} Jiwa)"
                            } ?: selectedPoskoCode,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Posko Penyalur (${poskoUnits.size} Posko)") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = poskoDropdownExpanded)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color(0xFF38BDF8),
                                unfocusedLabelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = poskoDropdownExpanded,
                            onDismissRequest = { poskoDropdownExpanded = false }
                        ) {
                            poskoUnits.forEach { posko ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${posko.poskoCode} • ${posko.poskoName}")
                                    },
                                    onClick = {
                                        selectedPoskoCode = posko.poskoCode
                                        poskoDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Tombol Capture Cepat e-KTP/NIK (Kamera Live Offline & Foto Galeri) untuk situasi antrian darurat ("chaos")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { showKtpScannerDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1.65f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_ktp_rapid_scanner")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DocumentScanner,
                                contentDescription = "Scan Cepat e-KTP dengan Kamera",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SCAN CEPAT e-KTP",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                ktpPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingPhotoOcr,
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_pick_ktp_photo_ocr")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = "Baca NIK dari Foto e-KTP",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isProcessingPhotoOcr) "Membaca..." else "Dari Foto",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8),
                                maxLines = 1
                            )
                        }
                    }

                    // Banner Kunci Anti-Kecurangan: Wajib Scan e-KTP (Non-Manual)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF172554),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_anti_fraud_scan_only_lock")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Terkunci Anti-Kecurangan",
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "MODE ANTI-KECURANGAN AKTIF: Kolom NIK & Nama dikunci (tidak dapat diketik manual) dan wajib berasal dari hasil Scan Cepat e-KTP.",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE0F2FE),
                                lineHeight = 14.sp
                            )
                        }
                    }

                    if (lastOcrStatusNote != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF0C4A6E),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_ktp_ocr_autofill_info")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = lastOcrStatusNote.orEmpty(),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFE0F2FE),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        nikInput = ""
                                        nameInput = ""
                                        isVerifiedByKtpScan = false
                                        ktpScanSource = ""
                                        lastOcrStatusNote = null
                                        errorBannerText = null
                                        allowNonMukomukoOverride = false
                                        nonMukomukoDomicileReason = ""
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("btn_reset_scanned_ktp")
                                ) {
                                    Text(
                                        text = "Scan Ulang",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFBBF24)
                                    )
                                }
                            }
                        }
                    }

                    // Kolom NIK Penerima Bantuan — TERKUNCI (readOnly = true, hanya terisi dari Scan Cepat e-KTP)
                    OutlinedTextField(
                        value = nikInput,
                        onValueChange = { /* Dikunci: wajib hasil Scan Cepat e-KTP */ },
                        readOnly = true,
                        singleLine = true,
                        label = {
                            Text(
                                "NIK Penerima Bantuan (Terkunci • Hasil Scan e-KTP)",
                                fontSize = 11.sp
                            )
                        },
                        placeholder = {
                            Text(
                                "Tekan SCAN CEPAT e-KTP atau Dari Foto di atas",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Kolom NIK terkunci hasil scan e-KTP",
                                tint = if (isVerifiedByKtpScan) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF38BDF8),
                            unfocusedLabelColor = Color(0xFF94A3B8),
                            focusedBorderColor = if (isVerifiedByKtpScan) SafeGreen else Color(0xFF475569),
                            unfocusedBorderColor = if (isVerifiedByKtpScan) SafeGreen.copy(alpha = 0.75f) else Color(0xFF475569)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_dist_recipient_nik")
                    )

                    NikKemendagriLiveStatusPanel(
                        nikInput = nikInput,
                        validation = nikValidation,
                        allowNonMukomukoOverride = allowNonMukomukoOverride,
                        onAllowNonMukomukoChange = { checked ->
                            allowNonMukomukoOverride = checked
                            errorBannerText = null
                        },
                        selectedVerifierRole = domicileVerifierRole,
                        onSelectVerifierRole = { role ->
                            domicileVerifierRole = role
                            errorBannerText = null
                        },
                        domicileReason = nonMukomukoDomicileReason,
                        onDomicileReasonChange = { reason ->
                            nonMukomukoDomicileReason = reason
                            errorBannerText = null
                        }
                    )

                    // Kolom Nama Lengkap Kepala Keluarga / Pengungsi — TERKUNCI (readOnly = true, hanya terisi dari Scan Cepat e-KTP)
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { /* Dikunci: wajib hasil Scan Cepat e-KTP */ },
                        readOnly = true,
                        label = {
                            Text(
                                "Nama Lengkap Kepala Keluarga (Terkunci • Hasil Scan e-KTP)",
                                fontSize = 11.sp
                            )
                        },
                        placeholder = {
                            Text(
                                "Terisi otomatis dari hasil pemindaian e-KTP",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Kolom Nama terkunci hasil scan e-KTP",
                                tint = if (isVerifiedByKtpScan) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF38BDF8),
                            unfocusedLabelColor = Color(0xFF94A3B8),
                            focusedBorderColor = if (isVerifiedByKtpScan) SafeGreen else Color(0xFF475569),
                            unfocusedBorderColor = if (isVerifiedByKtpScan) SafeGreen.copy(alpha = 0.75f) else Color(0xFF475569)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_dist_recipient_name")
                    )

                    // Pemilih Komoditas Logistik
                    ExposedDropdownMenuBox(
                        expanded = commodityDropdownExpanded,
                        onExpandedChange = { commodityDropdownExpanded = !commodityDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedCommodity?.let {
                                "${it.name} (Sisa: ${it.currentStock} ${it.unit} • ${it.rackBinLocation})"
                            } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Pilih Komoditas Bantuan") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = commodityDropdownExpanded)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color(0xFF38BDF8),
                                unfocusedLabelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = commodityDropdownExpanded,
                            onDismissRequest = { commodityDropdownExpanded = false }
                        ) {
                            logisticStocks.forEach { item ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${item.name} • Stok: ${item.currentStock} ${item.unit} (${item.rackBinLocation})")
                                    },
                                    onClick = {
                                        selectedCommodityCode = item.code
                                        commodityDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PoskoDigitInputField(
                            label = "Jumlah (${selectedCommodity?.unit ?: "Unit"})",
                            value = quantityInput,
                            onValueChange = { quantityInput = it },
                            testTag = "input_dist_quantity",
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = selectedVuln,
                            onValueChange = { selectedVuln = it },
                            label = { Text("Kategori Rentan", fontSize = 11.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color(0xFF38BDF8),
                                unfocusedLabelColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (errorBannerText != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CriticalRedBg,
                            border = BorderStroke(1.5.dp, CriticalRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_nik_duplicate_error")
                        ) {
                            Text(
                                text = errorBannerText.orEmpty(),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val res = onDistribute(
                                nikInput,
                                kkInput,
                                nameInput,
                                selectedVuln,
                                selectedCommodityCode,
                                quantityInput.toIntOrNull() ?: 1,
                                selectedPoskoCode,
                                allowNonMukomukoOverride,
                                domicileVerifierRole,
                                nonMukomukoDomicileReason,
                                isVerifiedByKtpScan,
                                ktpScanSource
                            )
                            res.onSuccess { rec ->
                                errorBannerText = null
                                lastOcrStatusNote = null
                                nikInput = ""
                                nameInput = ""
                                isVerifiedByKtpScan = false
                                ktpScanSource = ""
                                allowNonMukomukoOverride = false
                                nonMukomukoDomicileReason = ""
                                val regionToast = if (rec.isMukomukoNik) {
                                    "KTP Mukomuko (${rec.originRegionCode})"
                                } else {
                                    "KTP Luar Daerah (Audit Domisili)"
                                }
                                Toast.makeText(
                                    context,
                                    "Distribusi ${rec.commodityName} ke NIK ${rec.recipientNik} [$regionToast • Terkunci Scan e-KTP] berhasil dicatat!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { err ->
                                errorBannerText = err.message
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                !isVerifiedByKtpScan -> Color(0xFF475569)
                                nikValidation.status == NikRegionStatus.VALID_MUKOMUKO -> SafeGreen
                                nikValidation.status == NikRegionStatus.VALID_OUTSIDE_MUKOMUKO -> if (allowNonMukomukoOverride) WarningAmber else BpbdOrange
                                else -> BpbdOrange
                            }
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_submit_nik_distribution")
                    ) {
                        Icon(
                            imageVector = if (isVerifiedByKtpScan) Icons.Default.LocalShipping else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                !isVerifiedByKtpScan ->
                                    "WAJIB SCAN e-KTP DULU UNTUK MENYERAHKAN BANTUAN"
                                nikValidation.status == NikRegionStatus.VALID_MUKOMUKO ->
                                    "VERIFIKASI KTP MUKOMUKO & SERAHKAN BANTUAN"
                                nikValidation.status == NikRegionStatus.VALID_OUTSIDE_MUKOMUKO && allowNonMukomukoOverride ->
                                    "SERAHKAN BANTUAN BERSYARAT (AUDIT KTP LUAR)"
                                else ->
                                    "VERIFIKASI NIK 16 DIGIT & SERAHKAN BANTUAN"
                            },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }
        }

        // Riwayat Ledger Distribusi Bantuan (Scan e-KTP & Darurat Awal Non-Scan)
        item {
            Text(
                text = "LOG AUDIT DISTRIBUSI BANTUAN (${distributionLedger.size} TRANSAKSI TERCATAT)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF38BDF8)
            )
        }

        items(distributionLedger, key = { it.distributionId }) { log ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CommandCardBg),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "NIK PK: ${log.recipientNik}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF38BDF8)
                        )
                        Text(
                            text = log.timestampIso,
                            fontSize = 10.5.sp,
                            color = Color(0xFF94A3B8),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${log.recipientName} (${log.vulnerabilityGroup})",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Menerima: ${log.quantity} ${log.unit} ${log.commodityName} • ${log.poskoCode}",
                        fontSize = 11.5.sp,
                        color = Color(0xFF86EFAC),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    NikRegionAuditBadge(record = log)
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

@Composable
private fun PoskoDigitInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() }) },
        label = { Text(label, fontSize = 11.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedLabelColor = Color(0xFF38BDF8),
            unfocusedLabelColor = Color(0xFF94A3B8)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}
