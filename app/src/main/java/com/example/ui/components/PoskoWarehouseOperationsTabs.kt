package com.example.ui.components

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.example.data.local.OfficerAuthManager
import com.example.data.local.VolunteerEntity
import com.example.data.repository.PoskoLogisticCommodity
import com.example.data.repository.PoskoRefugeeUnit
import com.example.data.repository.ReorderRecommendation
import com.example.data.repository.TrcLogisticsFollowUpRequest
import com.example.data.repository.TrcRapidAssessmentRepository
import com.example.data.repository.VolunteerRepository
import com.example.data.repository.WarehouseAnalyticsSummary
import com.example.data.repository.WarehouseMovementRecord
import com.example.data.repository.WarehouseStandards
import com.example.util.LogisticsDistributionTeam
import com.example.util.PersonnelAutoSyncResolver
import com.example.util.TrcAssignmentPdfGenerator

private val WmsCardBg = Color(0xFF1E293B)
private val WmsSurfaceDark = Color(0xFF0F172A)
private val WmsBorder = Color(0xFF334155)
private val WmsCyan = Color(0xFF38BDF8)
private val WmsAmber = Color(0xFFFBBF24)
private val WmsGreen = Color(0xFF16A34A)
private val WmsRed = Color(0xFFDC2626)
private val WmsOrange = Color(0xFFEA580C)

/**
 * Panel KPI Manajemen Gudang (WMS) & Peta Utilisasi Zona Penyimpanan (Zona A–D).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarehouseSupplyChainKpiBanner(
    analytics: WarehouseAnalyticsSummary,
    onSelectZoneFilter: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = WmsCardBg),
        border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_wms_kpi_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        imageVector = Icons.Default.Warehouse,
                        contentDescription = null,
                        tint = WmsCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SISTEM GUDANG & RANTAI PASOK (WMS)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WmsCyan
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = WmsSurfaceDark,
                    border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "UTILISASI ${analytics.overallUtilizationPercent}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Progress Bar Utilisasi Kapasitas Rak Gudang
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { (analytics.overallUtilizationPercent / 100f).coerceIn(0f, 1f) },
                    color = when {
                        analytics.overallUtilizationPercent < 30 -> WmsAmber
                        analytics.overallUtilizationPercent > 90 -> WmsOrange
                        else -> WmsCyan
                    },
                    trackColor = WmsSurfaceDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "${analytics.totalSku} SKU Aktif • ${analytics.totalUnitsStored}/${analytics.totalMaxCapacity} Unit Tersimpan • Kritis: ${analytics.criticalCount} • Perlu ROP: ${analytics.belowRopCount} • FEFO <=30 Hr: ${analytics.fefoExpiringCount}",
                    fontSize = 10.5.sp,
                    color = Color(0xFFCBD5E1),
                    lineHeight = 14.sp
                )
            }

            // Ringkasan Slotting Zona Gudang (Zona A–D)
            if (analytics.zoneSummaries.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    analytics.zoneSummaries.forEach { zone ->
                        val shortLabel = zone.zoneName.substringBefore(" - ")
                        val accentColor = when {
                            zone.criticalCount > 0 -> WmsRed
                            zone.belowRopCount > 0 -> WmsAmber
                            else -> WmsGreen
                        }
                        Surface(
                            onClick = { onSelectZoneFilter(zone.zoneName) },
                            shape = RoundedCornerShape(10.dp),
                            color = WmsSurfaceDark,
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$shortLabel (${zone.skuCount} SKU)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${zone.totalUnits} Unit • Isi ${zone.utilizationPercent}%",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tombol Cepat 3 Operasi Utama Gudang: Inbound (Terima), Outbound (Kirim ke Posko), & Stock Opname Fisik.
 */
@Composable
fun WarehouseQuickOperationsBar(
    onOpenInbound: () -> Unit,
    onOpenOutbound: () -> Unit,
    onOpenOpname: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onOpenInbound,
            colors = ButtonDefaults.buttonColors(containerColor = WmsGreen),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("btn_wms_inbound_receive")
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CallReceived,
                    contentDescription = "Terima Barang Masuk Gudang",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Terima Masuk",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Button(
            onClick = onOpenOutbound,
            colors = ButtonDefaults.buttonColors(containerColor = WmsOrange),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("btn_wms_outbound_dispatch")
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CallMade,
                    contentDescription = "Kirim Logistik ke Posko",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Kirim Posko",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Button(
            onClick = onOpenOpname,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("btn_wms_stock_opname")
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.FactCheck,
                    contentDescription = "Stock Opname Fisik",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Opname Fisik",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// =================================================================================================
// SUB-TAB 4: MUTASI GUDANG, ANTREAN FEFO & REKOMENDASI REORDER POINT (RANTAI PASOK)
// =================================================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarehouseMovementAndSupplyChainTab(
    fefoQueue: List<PoskoLogisticCommodity>,
    reorderRecommendations: List<ReorderRecommendation>,
    movementLedger: List<WarehouseMovementRecord>,
    trcFollowUpRequests: List<TrcLogisticsFollowUpRequest> = emptyList(),
    onFulfillTrcRequest: (String) -> Result<WarehouseMovementRecord> = {
        Result.failure(IllegalStateException("Otoritas gudang belum terhubung"))
    },
    onQuickInbound: (PoskoLogisticCommodity) -> Unit,
    onQuickDispatch: (PoskoLogisticCommodity) -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by rememberSaveable { mutableStateOf("SEMUA") }
    val filteredMovements = remember(movementLedger, selectedFilter) {
        if (selectedFilter == "SEMUA") movementLedger
        else movementLedger.filter { it.movementType == selectedFilter }
    }

    val volunteerRepo = remember(context) { VolunteerRepository.getInstance(context) }
    val volunteers by volunteerRepo.allVolunteers.collectAsState(
        initial = PersonnelAutoSyncResolver.getCachedOrSeededVolunteers()
    )
    LaunchedEffect(volunteers) {
        if (volunteers.isNotEmpty()) {
            PersonnelAutoSyncResolver.updateCachedVolunteers(volunteers)
        }
    }

    val trcRepo = remember(context) { TrcRapidAssessmentRepository.getInstance(context) }
    val asnRoster = remember(trcRepo) { trcRepo.loadAllAsnTrcRoster() }
    val assignmentOrders by trcRepo.assignmentOrders.collectAsState()
    val currentTrcAssessment by trcRepo.assessment.collectAsState()

    // Auto-sinkronisasi antrean rekomendasi Kaji Cepat TRC ke Gudang Logistik apabila antrean masih kosong,
    // sehingga fitur Cetak SPT Distribusi Logistik & Surat Jalan Distribusi Logistik SELALU tersedia di Tab 4.
    LaunchedEffect(trcFollowUpRequests.size, currentTrcAssessment.incidentCode) {
        if (trcFollowUpRequests.isEmpty() && currentTrcAssessment.urgentNeeds.isNotEmpty()) {
            try {
                val latestSptNo = assignmentOrders.firstOrNull()?.letterNumber.orEmpty()
                com.example.data.repository.PoskoLogisticsRepository.getInstance(context).syncTrcApprovedFindings(
                    report = currentTrcAssessment,
                    assignmentLetterNumber = latestSptNo
                )
            } catch (_: Exception) {
            }
        }
    }

    val effectiveTrcRequests: List<TrcLogisticsFollowUpRequest> = remember(
        trcFollowUpRequests,
        currentTrcAssessment,
        assignmentOrders
    ) {
        if (trcFollowUpRequests.isNotEmpty()) {
            trcFollowUpRequests
        } else {
            val report = currentTrcAssessment
            val latestSptNo = assignmentOrders.firstOrNull()?.letterNumber.orEmpty()
            val poskoName = report.activatedPoskoName.ifBlank { "Posko Utama Pusdalops Mukomuko" }
            val poskoDistrict = report.district.ifBlank { "Kota Mukomuko" }
            val trcCode = "TRC-${report.incidentCode.takeLast(3).ifBlank { "006" }}"
            val mappedNeeds = report.urgentNeeds.mapIndexed { idx, need ->
                val mappedSkuCode = when (need.category) {
                    com.example.model.UrgentNeedCategory.LOGISTIK -> "LOG-SEMBAKO"
                    com.example.model.UrgentNeedCategory.AIR_BERSIH -> "LOG-AIR"
                    com.example.model.UrgentNeedCategory.TENDA -> "LOG-TENDA"
                    com.example.model.UrgentNeedCategory.MEDIS -> "LOG-OBAT"
                    com.example.model.UrgentNeedCategory.ALAT_BERAT -> "LOG-TENDA"
                }
                TrcLogisticsFollowUpRequest(
                    requestId = "REQ-${report.incidentCode}-${need.id.ifBlank { idx.toString() }}",
                    trcReportId = report.incidentCode,
                    assignmentLetterNumber = latestSptNo,
                    poskoId = "POSKO_TRC_${report.incidentCode}",
                    poskoCode = trcCode,
                    poskoName = poskoName,
                    district = poskoDistrict,
                    commodityCode = mappedSkuCode,
                    itemName = need.category.label,
                    requestedQuantity = need.quantity.coerceAtLeast(1),
                    unit = need.unit.ifBlank { need.category.defaultUnit },
                    priority = if (need.status == com.example.model.UrgentNeedStatus.MENDESAK) "MENDESAK" else "TERSEDIA",
                    notes = need.notes,
                    kalaksaName = "RURI IRWANDI, ST, MT",
                    approvedAtIso = "2026-12-02 08:00 WIB",
                    status = "MENUNGGU_DROPING",
                    fulfilledRefDocNo = "",
                    fulfilledAtIso = ""
                )
            }
            if (mappedNeeds.isNotEmpty()) {
                mappedNeeds
            } else {
                listOf(
                    TrcLogisticsFollowUpRequest(
                        requestId = "REQ-DEFAULT-1",
                        trcReportId = "INC-MMK-2026-01",
                        assignmentLetterNumber = latestSptNo.ifBlank { "000.1.5/SPT-TRC/BPBD-MMK/XII/2026" },
                        poskoId = "POSKO_UTAMA_MMK",
                        poskoCode = "TRC-001",
                        poskoName = "Posko Utama Pusdalops BPBD Mukomuko",
                        district = "Kota Mukomuko",
                        commodityCode = "LOG-SEMBAKO",
                        itemName = "Paket Sembako Darurat Bencana",
                        requestedQuantity = 50,
                        unit = "Paket",
                        priority = "MENDESAK",
                        notes = "Distribusi logistik rutin / cadangan siaga darurat",
                        kalaksaName = "RURI IRWANDI, ST, MT",
                        approvedAtIso = "2026-12-02 08:00 WIB",
                        status = "MENUNGGU_DROPING",
                        fulfilledRefDocNo = "",
                        fulfilledAtIso = ""
                    ),
                    TrcLogisticsFollowUpRequest(
                        requestId = "REQ-DEFAULT-2",
                        trcReportId = "INC-MMK-2026-01",
                        assignmentLetterNumber = latestSptNo.ifBlank { "000.1.5/SPT-TRC/BPBD-MMK/XII/2026" },
                        poskoId = "POSKO_UTAMA_MMK",
                        poskoCode = "TRC-001",
                        poskoName = "Posko Utama Pusdalops BPBD Mukomuko",
                        district = "Kota Mukomuko",
                        commodityCode = "LOG-AIR",
                        itemName = "Air Bersih / Mineral Galon & Dus",
                        requestedQuantity = 30,
                        unit = "Dus",
                        priority = "MENDESAK",
                        notes = "Kebutuhan air minum pengungsi posko utama",
                        kalaksaName = "RURI IRWANDI, ST, MT",
                        approvedAtIso = "2026-12-02 08:00 WIB",
                        status = "MENUNGGU_DROPING",
                        fulfilledRefDocNo = "",
                        fulfilledAtIso = ""
                    )
                )
            }
        }
    }

    var overrideWarehouseNip by rememberSaveable { mutableStateOf("") }
    var overrideCourierNip by rememberSaveable { mutableStateOf("") }
    var overrideCourierVolunteerId by rememberSaveable { mutableStateOf("") }
    var overridePoskoCoordNip by rememberSaveable { mutableStateOf("") }
    var overridePoskoCoordVolunteerId by rememberSaveable { mutableStateOf("") }
    var includeSkilledVolunteers by rememberSaveable { mutableStateOf(true) }
    var manualVolunteerIds by remember { mutableStateOf(emptySet<String>()) }
    var showTeamConfigDialog by rememberSaveable { mutableStateOf(false) }

    val activeOfficerName = remember(context) { OfficerAuthManager(context).getOfficerName() }

    val combinedResolvedTeam: LogisticsDistributionTeam? = remember(
        effectiveTrcRequests,
        activeOfficerName,
        volunteers,
        assignmentOrders,
        overrideWarehouseNip,
        overrideCourierNip,
        overrideCourierVolunteerId,
        overridePoskoCoordNip,
        overridePoskoCoordVolunteerId,
        includeSkilledVolunteers,
        manualVolunteerIds
    ) {
        if (effectiveTrcRequests.isEmpty()) null
        else PersonnelAutoSyncResolver.resolveLogisticsTeamFromContext(
            context = context,
            requests = effectiveTrcRequests,
            rawOfficerName = activeOfficerName,
            volunteersOverride = volunteers,
            overrideWarehouseNip = overrideWarehouseNip,
            overrideCourierNip = overrideCourierNip,
            overrideCourierVolunteerId = overrideCourierVolunteerId,
            overridePoskoCoordNip = overridePoskoCoordNip,
            overridePoskoCoordVolunteerId = overridePoskoCoordVolunteerId,
            includeSkilledVolunteers = includeSkilledVolunteers,
            manualVolunteerIds = manualVolunteerIds
        )
    }

    if (showTeamConfigDialog && effectiveTrcRequests.isNotEmpty()) {
        LogisticsTeamAssignmentDialog(
            requests = effectiveTrcRequests,
            asnRoster = asnRoster,
            volunteers = volunteers,
            currentWarehouseNip = overrideWarehouseNip,
            currentCourierNip = overrideCourierNip,
            currentCourierVolunteerId = overrideCourierVolunteerId,
            currentPoskoCoordNip = overridePoskoCoordNip,
            currentPoskoCoordVolunteerId = overridePoskoCoordVolunteerId,
            includeSkilledVolunteers = includeSkilledVolunteers,
            manualVolunteerIds = manualVolunteerIds,
            onDismiss = { showTeamConfigDialog = false },
            onResetAuto = {
                overrideWarehouseNip = ""
                overrideCourierNip = ""
                overrideCourierVolunteerId = ""
                overridePoskoCoordNip = ""
                overridePoskoCoordVolunteerId = ""
                includeSkilledVolunteers = true
                manualVolunteerIds = emptySet()
                showTeamConfigDialog = false
            },
            onSave = { whNip, courNip, courVolId, posNip, posVolId, includeVol, volIds ->
                overrideWarehouseNip = whNip
                overrideCourierNip = courNip
                overrideCourierVolunteerId = courVolId
                overridePoskoCoordNip = posNip
                overridePoskoCoordVolunteerId = posVolId
                includeSkilledVolunteers = includeVol
                manualVolunteerIds = volIds
                showTeamConfigDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_posko_warehouse_movements"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Antrean Tindak Lanjut Rekomendasi Kaji Cepat TRC (Eksekusi Mutlak Petugas Logistik/Gudang)
        // Selalu ditampilkan di bagian paling atas Tab 4 agar Cetak SPT Distribusi Logistik & Surat Jalan tidak pernah hilang.
        if (effectiveTrcRequests.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = WmsCardBg),
                    border = BorderStroke(1.2.dp, WmsOrange.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_wms_trc_followup_queue")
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
                                    imageVector = Icons.Default.LocalShipping,
                                    contentDescription = null,
                                    tint = WmsAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "TINDAK LANJUT REKOMENDASI TRC (OTORITAS GUDANG)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WmsAmber
                                )
                            }
                        }
                        Text(
                            text = "Daftar rekomendasi kebutuhan mendesak dari Kaji Cepat TRC. Nama & NIP petugas serta ID Relawan (bila ditunjuk sesuai keahlian) otomatis tersinkron pada Surat Jalan.",
                            fontSize = 11.sp,
                            color = Color(0xFFCBD5E1),
                            lineHeight = 15.sp
                        )

                        // Preview Tim Penyaluran Auto-Sinkron (Kewenangan & Pembagian Tugas)
                        combinedResolvedTeam?.let { team ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF0C1A2E),
                                border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_logistics_autosync_team_preview")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "AUTO-SINKRON PENUGASAN & PEMBAGIAN TUGAS",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = WmsCyan,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = { showTeamConfigDialog = true },
                                            border = BorderStroke(1.dp, WmsAmber),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("btn_customize_logistics_team")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Tune,
                                                contentDescription = "Sesuaikan Tim & Relawan",
                                                tint = WmsAmber,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Sesuaikan",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = WmsAmber,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    Text(
                                        text = "• Gudang (Penyerah): ${team.warehouseOfficer.fullName} (${team.warehouseOfficer.formattedIdLine()})",
                                        fontSize = 10.5.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "• Pengantar TRC: ${team.trcDeliveryOfficer.fullName} (${team.trcDeliveryOfficer.formattedIdLine()})",
                                        fontSize = 10.5.sp,
                                        color = Color(0xFFBAE6FD)
                                    )
                                    Text(
                                        text = "• Koord. Posko Penerima: ${team.poskoCoordinator.fullName} (${team.poskoCoordinator.formattedIdLine()})",
                                        fontSize = 10.5.sp,
                                        color = Color(0xFFA7F3D0)
                                    )
                                    if (team.appointedVolunteers.isNotEmpty()) {
                                        Text(
                                            text = "• Relawan Ditunjuk (${team.appointedVolunteers.size}): " +
                                                team.appointedVolunteers.joinToString("; ") {
                                                    "${it.fullName} [ID: ${it.volunteerId} • ${it.skillsLabel()}]"
                                                },
                                            fontSize = 10.sp,
                                            color = WmsAmber
                                        )
                                    } else {
                                        Text(
                                            text = "• Relawan Pendamping: Tidak ada relawan tambahan ditunjuk (Personil ASN penuh)",
                                            fontSize = 10.sp,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                            }
                        }

                        // Tombol Cetak SPT Petugas & Surat Jalan Distribusi Gabungan (Seluruh Daftar Barang)
                        Button(
                            onClick = {
                                val resolvedForPrint = PersonnelAutoSyncResolver.resolveLogisticsTeamFromContext(
                                    context = context,
                                    requests = effectiveTrcRequests,
                                    rawOfficerName = activeOfficerName,
                                    volunteersOverride = volunteers,
                                    overrideWarehouseNip = overrideWarehouseNip,
                                    overrideCourierNip = overrideCourierNip,
                                    overrideCourierVolunteerId = overrideCourierVolunteerId,
                                    overridePoskoCoordNip = overridePoskoCoordNip,
                                    overridePoskoCoordVolunteerId = overridePoskoCoordVolunteerId,
                                    includeSkilledVolunteers = includeSkilledVolunteers,
                                    manualVolunteerIds = manualVolunteerIds
                                )
                                TrcAssignmentPdfGenerator.generateAndDownloadLogisticsWaybillPdf(
                                    context = context,
                                    requests = effectiveTrcRequests,
                                    officerName = activeOfficerName,
                                    resolvedTeam = resolvedForPrint,
                                    launchShareIntent = true
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_print_combined_waybill_spt_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalShipping,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cetak SPT Petugas & Surat Jalan Distribusi (${effectiveTrcRequests.size} Barang)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        val firstReq = effectiveTrcRequests.firstOrNull()
                        val waybillRef = firstReq?.fulfilledRefDocNo?.ifBlank {
                            com.example.model.OfficialDocumentNumbering.buildLogisticsDocumentNumber(
                                docTag = "SJ-TRC-${firstReq.trcReportId.ifBlank { "MMK" }}"
                            )
                        } ?: com.example.model.OfficialDocumentNumbering.buildLogisticsDocumentNumber("SJ-TRC-MMK")
                        val resolvedTeamForTteSpec = remember(
                            effectiveTrcRequests,
                            activeOfficerName,
                            volunteers,
                            overrideWarehouseNip,
                            overrideCourierNip,
                            overrideCourierVolunteerId,
                            overridePoskoCoordNip,
                            overridePoskoCoordVolunteerId,
                            includeSkilledVolunteers,
                            manualVolunteerIds
                        ) {
                            PersonnelAutoSyncResolver.resolveLogisticsTeamFromContext(
                                context = context,
                                requests = effectiveTrcRequests,
                                rawOfficerName = activeOfficerName,
                                volunteersOverride = volunteers,
                                overrideWarehouseNip = overrideWarehouseNip,
                                overrideCourierNip = overrideCourierNip,
                                overrideCourierVolunteerId = overrideCourierVolunteerId,
                                overridePoskoCoordNip = overridePoskoCoordNip,
                                overridePoskoCoordVolunteerId = overridePoskoCoordVolunteerId,
                                includeSkilledVolunteers = includeSkilledVolunteers,
                                manualVolunteerIds = manualVolunteerIds
                            )
                        }
                        val waybillSignatoryTargets = remember(resolvedTeamForTteSpec) {
                            val settings = com.example.data.repository.DocumentSettingsRepository.getCachedOrDefaultSettings(context)
                            val pengawas = com.example.data.repository.DocumentSettingsRepository.resolveSignatories(context, settings)[com.example.model.DocumentSettings.SLOT_PENGAWAS]
                            listOf(
                                com.example.model.TteSignatoryTarget(
                                    slotKey = "otoritas_gudang",
                                    roleLabel = "Otoritas Gudang BPBD (Yang Menyerahkan)",
                                    fullName = resolvedTeamForTteSpec.warehouseOfficer.fullName,
                                    nip = com.example.model.SignatureRequestRecord.normalizeNip(resolvedTeamForTteSpec.warehouseOfficer.nip),
                                    role = resolvedTeamForTteSpec.warehouseOfficer.officialRole.ifBlank { "Koord. Administrasi" }
                                ),
                                com.example.model.TteSignatoryTarget(
                                    slotKey = "kurir_trc",
                                    roleLabel = "Tim Reaksi Cepat / Petugas Penyalur",
                                    fullName = resolvedTeamForTteSpec.trcDeliveryOfficer.fullName,
                                    nip = com.example.model.SignatureRequestRecord.normalizeNip(resolvedTeamForTteSpec.trcDeliveryOfficer.nip),
                                    role = resolvedTeamForTteSpec.trcDeliveryOfficer.officialRole.ifBlank { "Tim Reaksi Cepat (TRC)" }
                                ),
                                com.example.model.TteSignatoryTarget(
                                    slotKey = "koordinator_posko",
                                    roleLabel = "Koordinator Posko Penerima",
                                    fullName = resolvedTeamForTteSpec.poskoCoordinator.fullName,
                                    nip = com.example.model.SignatureRequestRecord.normalizeNip(resolvedTeamForTteSpec.poskoCoordinator.nip),
                                    role = resolvedTeamForTteSpec.poskoCoordinator.officialRole.ifBlank { "Petugas Posko & Logistik" }
                                ),
                                com.example.model.TteSignatoryTarget(
                                    slotKey = com.example.model.DocumentSettings.SLOT_PENGAWAS,
                                    roleLabel = "Kepala Pelaksana BPBD Kabupaten Mukomuko",
                                    fullName = pengawas?.formattedName ?: "RURI IRWANDI, ST, MT",
                                    nip = com.example.model.SignatureRequestRecord.normalizeNip(pengawas?.nipLine.orEmpty())
                                        .ifBlank { "197906072006041011" },
                                    role = "Pengawas"
                                )
                            )
                        }
                        val waybillTteSpec = com.example.model.TteDocumentDraftSpec(
                            documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                                com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
                                "${waybillRef}_${effectiveTrcRequests.size}"
                            ),
                            category = com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
                            nomorSurat = waybillRef,
                            docTitle = "SPT & Surat Jalan Logistik ($waybillRef)",
                            perihal = "Distribusi ${effectiveTrcRequests.size} item logistik ke ${firstReq?.poskoName ?: "Posko Lapangan"} (Kec. ${firstReq?.district ?: "Mukomuko"})",
                            pengirimTujuan = firstReq?.poskoName ?: "Posko Penerima BPBD Mukomuko",
                            signatoryTargets = waybillSignatoryTargets,
                            generateDraftPdfFile = {
                                val bytes = TrcAssignmentPdfGenerator.buildLogisticsWaybillPdfBytes(
                                    context = context,
                                    requests = effectiveTrcRequests,
                                    officerName = activeOfficerName,
                                    resolvedTeam = resolvedTeamForTteSpec
                                )
                                com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                    context = context,
                                    safeFileName = "Draft_Surat_Jalan_$waybillRef.pdf",
                                    pdfBytes = bytes
                                )
                            }
                        )
                        UniversalTteActionBar(
                            spec = waybillTteSpec,
                            darkSurface = true,
                            compact = true
                        )

                        effectiveTrcRequests.forEach { req ->
                            val isPending = req.isPending
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WmsSurfaceDark,
                                border = BorderStroke(1.dp, if (isPending) WmsAmber else WmsGreen),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${req.itemName} • ${req.requestedQuantity} ${req.unit}",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Tujuan: ${req.poskoName} (Kec. ${req.district})",
                                                fontSize = 11.sp,
                                                color = WmsCyan
                                            )
                                            if (req.notes.isNotBlank()) {
                                                Text(
                                                    text = req.notes,
                                                    fontSize = 10.5.sp,
                                                    color = Color(0xFF94A3B8)
                                                )
                                            }
                                            if (!isPending && req.fulfilledRefDocNo.isNotBlank()) {
                                                Text(
                                                    text = "Terkirim • Surat Jalan: ${req.fulfilledRefDocNo}",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF86EFAC)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        if (isPending) {
                                            Button(
                                                onClick = {
                                                    if (trcFollowUpRequests.isEmpty()) {
                                                        val latestSptNo = assignmentOrders.firstOrNull()?.letterNumber.orEmpty()
                                                        com.example.data.repository.PoskoLogisticsRepository.getInstance(context).syncTrcApprovedFindings(
                                                            report = currentTrcAssessment,
                                                            assignmentLetterNumber = latestSptNo
                                                        )
                                                    }
                                                    val res = onFulfillTrcRequest(req.requestId)
                                                    res.onSuccess { mov ->
                                                        Toast.makeText(
                                                            context,
                                                            "Droping Gudang ${mov.referenceDocNo} ke ${req.poskoName} berhasil dieksekusi!",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(
                                                            context,
                                                            err.message ?: "Gagal eksekusi droping",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = WmsOrange),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.heightIn(min = 42.dp)
                                            ) {
                                                Text(
                                                    text = "Proses Droping",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                            }
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFF052E16),
                                                border = BorderStroke(1.dp, WmsGreen)
                                            ) {
                                                Text(
                                                    text = "SELESAI",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF86EFAC),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Tombol Cetak SPT & Surat Jalan per Item / Posko Tujuan
                                    OutlinedButton(
                                        onClick = {
                                            val resolvedItemTeam = PersonnelAutoSyncResolver.resolveLogisticsTeamFromContext(
                                                context = context,
                                                requests = listOf(req),
                                                rawOfficerName = activeOfficerName,
                                                volunteersOverride = volunteers,
                                                overrideWarehouseNip = overrideWarehouseNip,
                                                overrideCourierNip = overrideCourierNip,
                                                overrideCourierVolunteerId = overrideCourierVolunteerId,
                                                overridePoskoCoordNip = overridePoskoCoordNip,
                                                overridePoskoCoordVolunteerId = overridePoskoCoordVolunteerId,
                                                includeSkilledVolunteers = includeSkilledVolunteers,
                                                manualVolunteerIds = manualVolunteerIds
                                            )
                                            TrcAssignmentPdfGenerator.generateAndDownloadLogisticsWaybillPdf(
                                                context = context,
                                                requests = listOf(req),
                                                officerName = activeOfficerName,
                                                resolvedTeam = resolvedItemTeam,
                                                launchShareIntent = true
                                            )
                                        },
                                        border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 40.dp)
                                            .testTag("btn_print_waybill_item_${req.requestId}")
                                    ) {
                                        Text(
                                            text = if (isPending) {
                                                "Cetak Draft SPT & Surat Jalan (${req.itemName})"
                                            } else {
                                                "Cetak SPT & Surat Jalan Droping (${req.fulfilledRefDocNo.ifBlank { req.itemName }})"
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WmsCyan
                                        )
                                    }

                                    val itemDocNo = req.fulfilledRefDocNo.ifBlank {
                                        com.example.model.OfficialDocumentNumbering.buildLogisticsDocumentNumber(
                                            docTag = "SJ-ITEM-${req.requestId.takeLast(6)}"
                                        )
                                    }
                                    val itemWaybillTteSpec = com.example.model.TteDocumentDraftSpec(
                                        documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                                            com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
                                            itemDocNo
                                        ),
                                        category = com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
                                        nomorSurat = itemDocNo,
                                        docTitle = "SPT & Surat Jalan Droping (${req.itemName})",
                                        perihal = "SPT & Surat Jalan Droping Logistik: ${req.itemName} (${req.requestedQuantity} ${req.unit}) -> ${req.poskoName}",
                                        pengirimTujuan = req.poskoName.ifBlank { "Posko Penerima BPBD Mukomuko" },
                                        signatoryTargets = waybillSignatoryTargets,
                                        generateDraftPdfFile = {
                                            val resolvedItemTeam = PersonnelAutoSyncResolver.resolveLogisticsTeamFromContext(
                                                context = context,
                                                requests = listOf(req),
                                                rawOfficerName = activeOfficerName,
                                                volunteersOverride = volunteers,
                                                overrideWarehouseNip = overrideWarehouseNip,
                                                overrideCourierNip = overrideCourierNip,
                                                overrideCourierVolunteerId = overrideCourierVolunteerId,
                                                overridePoskoCoordNip = overridePoskoCoordNip,
                                                overridePoskoCoordVolunteerId = overridePoskoCoordVolunteerId,
                                                includeSkilledVolunteers = includeSkilledVolunteers,
                                                manualVolunteerIds = manualVolunteerIds
                                            )
                                            val bytes = TrcAssignmentPdfGenerator.buildLogisticsWaybillPdfBytes(
                                                context = context,
                                                requests = listOf(req),
                                                officerName = activeOfficerName,
                                                resolvedTeam = resolvedItemTeam
                                            )
                                            com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                                context = context,
                                                safeFileName = "Draft_Surat_Jalan_$itemDocNo.pdf",
                                                pdfBytes = bytes
                                            )
                                        }
                                    )
                                    UniversalTteActionBar(
                                        spec = itemWaybillTteSpec,
                                        darkSurface = true,
                                        compact = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1. Rekomendasi Pengadaan Ulang (Reorder Point / ROP)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = WmsCardBg),
                border = BorderStroke(1.2.dp, WmsAmber.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_wms_reorder_recommendations")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = WmsAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "REKOMENDASI ISI ULANG / REORDER POINT (${reorderRecommendations.size} SKU)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WmsAmber
                        )
                    }

                    if (reorderRecommendations.isEmpty()) {
                        Text(
                            text = "Seluruh komoditas gudang berada di atas ambang Reorder Point (ROP) dan dalam kondisi layak pakai.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF86EFAC)
                        )
                    } else {
                        reorderRecommendations.forEach { rec ->
                            val badgeColor = if (rec.commodity.isCritical) WmsRed else WmsAmber
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WmsSurfaceDark,
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rec.commodity.name,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = badgeColor
                                        ) {
                                            Text(
                                                text = rec.urgencyLevel,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (badgeColor == WmsAmber) Color.Black else Color.White,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = rec.rationale,
                                        fontSize = 11.sp,
                                        color = Color(0xFFCBD5E1),
                                        lineHeight = 15.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Saran Order: +${rec.suggestedOrderQty} ${rec.commodity.unit} • ${rec.commodity.rackBinLocation}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WmsCyan,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        )
                                        OutlinedButton(
                                            onClick = { onQuickInbound(rec.commodity) },
                                            border = BorderStroke(1.dp, WmsGreen),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 40.dp)
                                        ) {
                                            Text(
                                                text = "+ Terima Stok",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF86EFAC),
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
            }
        }

        // 2. Antrean Picking FEFO Prioritas
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = WmsCardBg),
                border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_wms_fefo_queue")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = WmsCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ANTREAN PICKING FEFO (KELUAR PERTAMA)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WmsCyan
                        )
                    }
                    Text(
                        text = "Urutan pengambilan barang dari rak berdasarkan tanggal kedaluwarsa terdekat untuk mencegah limbah logistik.",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )

                    fefoQueue.take(5).forEachIndexed { idx, item ->
                        val isBlocked = item.isExpired || item.itemCondition == "KARANTINA_FEFO"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = WmsSurfaceDark,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isBlocked -> WmsRed
                                    item.isExpiringSoonFefo -> WmsAmber
                                    else -> WmsBorder
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${idx + 1} ${item.name}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${item.rackBinLocation} • Batch ${item.batchNumber} • Stok: ${item.currentStock} ${item.unit}",
                                        fontSize = 10.5.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = when {
                                            isBlocked -> "KARANTINA / EXP (${item.expiryDateIso ?: "-"}) — JANGAN DISTRIBUSIKAN"
                                            item.expiryDateIso != null -> "Exp: ${item.expiryDateIso} (${item.daysUntilExpiry ?: 0} hari lagi)"
                                            else -> "Non-Kedaluwarsa (Peralatan / Hunian)"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            isBlocked -> Color(0xFFF87171)
                                            item.isExpiringSoonFefo -> WmsAmber
                                            else -> Color(0xFF86EFAC)
                                        }
                                    )
                                }
                                if (!isBlocked && item.currentStock > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { onQuickDispatch(item) },
                                        border = BorderStroke(1.dp, WmsOrange),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    ) {
                                        Text(
                                            text = "Kirim",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WmsAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Filter & Buku Besar Mutasi Gudang
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "BUKU BESAR MUTASI GUDANG & RANTAI PASOK (${filteredMovements.size} LOG)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WmsCyan
                )
                val filterItems = listOf(
                    "SEMUA" to "Semua",
                    "INBOUND" to "Masuk",
                    "OUTBOUND_POSKO" to "Kirim Posko",
                    "ADJUSTMENT_OPNAME" to "Opname",
                    "DISTRIBUSI_NIK" to "Distribusi NIK",
                    "DISTRIBUSI_DARURAT" to "Darurat Non-KTP",
                    "DISTRIBUSI_DARURAT_NON_REG" to "Non-Register"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filterItems) { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = WmsSurfaceDark,
                                labelColor = Color(0xFFCBD5E1),
                                selectedContainerColor = WmsOrange,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        items(filteredMovements, key = { it.movementId }) { mov ->
            val typeColor = when (mov.movementType) {
                "INBOUND" -> WmsGreen
                "OUTBOUND_POSKO" -> WmsOrange
                "ADJUSTMENT_OPNAME" -> WmsCyan
                "DISTRIBUSI_DARURAT" -> WmsAmber
                "DISTRIBUSI_DARURAT_NON_REG" -> Color(0xFF0284C7)
                else -> Color(0xFFA855F7)
            }
            val typeLabel = when (mov.movementType) {
                "INBOUND" -> "MASUK GUDANG"
                "OUTBOUND_POSKO" -> "DROPING POSKO"
                "ADJUSTMENT_OPNAME" -> "OPNAME FISIK"
                "DISTRIBUSI_DARURAT" -> "DARURAT NON-KTP"
                "DISTRIBUSI_DARURAT_NON_REG" -> "DARURAT NON-REGISTER"
                else -> "DISTRIBUSI NIK"
            }
            val deltaText = when {
                mov.movementType == "DISTRIBUSI_DARURAT_NON_REG" -> "Non-SKU"
                mov.quantityDelta >= 0 -> "+${mov.quantityDelta}"
                else -> "${mov.quantityDelta}"
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = WmsCardBg),
                border = BorderStroke(1.dp, typeColor.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = typeColor,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = "$typeLabel • ${mov.referenceDocNo}",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = if (mov.movementType == "DISTRIBUSI_DARURAT_NON_REG") {
                                "Non-Register (${mov.unit})"
                            } else {
                                "$deltaText ${mov.unit}"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black,
                            color = when {
                                mov.movementType == "DISTRIBUSI_DARURAT_NON_REG" -> Color(0xFF7DD3FC)
                                mov.quantityDelta >= 0 -> Color(0xFF86EFAC)
                                else -> Color(0xFFFCA5A5)
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Text(
                        text = if (mov.movementType == "DISTRIBUSI_DARURAT_NON_REG") {
                            "${mov.commodityName} (Pengadaan/Bantuan Non-Register)"
                        } else {
                            "${mov.commodityName} (${mov.stockBefore} → ${mov.stockAfter} ${mov.unit})"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Lokasi: ${mov.rackBinLocation} • Batch: ${mov.batchNumber}",
                        fontSize = 11.sp,
                        color = WmsCyan
                    )
                    Text(
                        text = "Sumber/Tujuan: ${mov.sourceOrDestination}",
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    if (mov.notes.isNotBlank()) {
                        Text(
                            text = "Catatan: ${mov.notes}",
                            fontSize = 10.5.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Text(
                        text = "Petugas: ${mov.officerName} • ${mov.timestampIso}",
                        fontSize = 10.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
    }
}

// =================================================================================================
// DIALOG 1: PENERIMAAN BARANG MASUK GUDANG (INBOUND RECEIVING / PUT-AWAY)
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseInboundReceivingDialog(
    commodities: List<PoskoLogisticCommodity>,
    initialCommodity: PoskoLogisticCommodity?,
    onDismiss: () -> Unit,
    onConfirm: (
        commodityCode: String,
        quantity: Int,
        batchNumber: String,
        expiryDateIso: String?,
        warehouseZone: String,
        rackBinLocation: String,
        sourceFund: String,
        referenceDocNo: String,
        notes: String
    ) -> Result<WarehouseMovementRecord>
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(initialCommodity?.code ?: commodities.firstOrNull()?.code.orEmpty()) }
    val selectedItem = commodities.firstOrNull { it.code == selectedCode } ?: commodities.firstOrNull()

    var qtyInput by remember { mutableStateOf("20") }
    var batchInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.batchNumber ?: "BCH-2026-IN01") }
    var expiryInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.expiryDateIso.orEmpty()) }
    var zoneInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.warehouseZone ?: WarehouseStandards.ZONE_A_PANGAN) }
    var rackInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.rackBinLocation ?: "RAK-A1-01") }
    var sourceInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.sourceFund ?: WarehouseStandards.SOURCE_FUND_OPTIONS.first()) }
    var refDocInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    var skuExpanded by remember { mutableStateOf(false) }
    var zoneExpanded by remember { mutableStateOf(false) }
    var sourceExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WmsCardBg,
        titleContentColor = Color.White,
        title = {
            Column {
                Text("Penerimaan Barang Gudang (Inbound)", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("Put-away ke Zona, Rak/Bin, Nomor Batch & FEFO", fontSize = 11.sp, color = Color(0xFF86EFAC))
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = skuExpanded, onExpandedChange = { skuExpanded = !skuExpanded }) {
                    OutlinedTextField(
                        value = selectedItem?.let { "${it.name} (Stok: ${it.currentStock} ${it.unit})" } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Komoditas (SKU)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = skuExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = skuExpanded, onDismissRequest = { skuExpanded = false }) {
                        commodities.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.name} (${item.currentStock} ${item.unit})") },
                                onClick = {
                                    selectedCode = item.code
                                    skuExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Jumlah Masuk") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_wms_inbound_qty")
                    )
                    OutlinedTextField(
                        value = batchInput,
                        onValueChange = { batchInput = it },
                        label = { Text("No. Batch") },
                        singleLine = true,
                        colors = wmsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                ExposedDropdownMenuBox(expanded = zoneExpanded, onExpandedChange = { zoneExpanded = !zoneExpanded }) {
                    OutlinedTextField(
                        value = zoneInput,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Zona Penyimpanan Gudang") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = zoneExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = zoneExpanded, onDismissRequest = { zoneExpanded = false }) {
                        WarehouseStandards.ALL_ZONES.forEach { zone ->
                            DropdownMenuItem(
                                text = { Text(zone) },
                                onClick = {
                                    zoneInput = zone
                                    zoneExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rackInput,
                        onValueChange = { rackInput = it },
                        label = { Text("Lokasi Rak / Bin") },
                        placeholder = { Text("RAK-A1-02") },
                        singleLine = true,
                        colors = wmsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = expiryInput,
                        onValueChange = { expiryInput = it },
                        label = { Text("Exp FEFO (YYYY-MM-DD)") },
                        singleLine = true,
                        colors = wmsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                ExposedDropdownMenuBox(expanded = sourceExpanded, onExpandedChange = { sourceExpanded = !sourceExpanded }) {
                    OutlinedTextField(
                        value = sourceInput,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Sumber Pengadaan / Donatur") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = sourceExpanded, onDismissRequest = { sourceExpanded = false }) {
                        WarehouseStandards.SOURCE_FUND_OPTIONS.forEach { src ->
                            DropdownMenuItem(
                                text = { Text(src) },
                                onClick = {
                                    sourceInput = src
                                    sourceExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = refDocInput,
                    onValueChange = { refDocInput = it },
                    label = { Text("No. BAST / Surat Jalan (Opsional)") },
                    placeholder = { Text("Otomatis jika dikosongkan") },
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Catatan Penerimaan") },
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), fontSize = 11.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = onConfirm(
                        selectedCode,
                        qtyInput.toIntOrNull() ?: 0,
                        batchInput,
                        expiryInput.trim().ifBlank { null },
                        zoneInput,
                        rackInput,
                        sourceInput,
                        refDocInput,
                        notesInput
                    )
                    res.onSuccess { mov ->
                        Toast.makeText(
                            context,
                            "Inbound +${mov.quantityDelta} ${mov.unit} ${mov.commodityName} disimpan ke ${mov.rackBinLocation}!",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }.onFailure { err ->
                        errorMsg = err.message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WmsGreen),
                modifier = Modifier.testTag("btn_confirm_wms_inbound")
            ) {
                Text("Simpan Penerimaan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = Color(0xFF94A3B8))
            }
        }
    )
}

// =================================================================================================
// DIALOG 2: PENGIRIMAN / DROPING LOGISTIK KE SALAH SATU DARI 15+ POSKO (OUTBOUND DISPATCH)
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseOutboundDispatchDialog(
    commodities: List<PoskoLogisticCommodity>,
    poskoUnits: List<PoskoRefugeeUnit>,
    initialCommodity: PoskoLogisticCommodity?,
    onDismiss: () -> Unit,
    onConfirm: (
        commodityCode: String,
        quantity: Int,
        destinationPoskoCode: String,
        destinationPoskoName: String,
        notes: String
    ) -> Result<WarehouseMovementRecord>
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(initialCommodity?.code ?: commodities.firstOrNull()?.code.orEmpty()) }
    val selectedItem = commodities.firstOrNull { it.code == selectedCode } ?: commodities.firstOrNull()

    var selectedPoskoId by remember { mutableStateOf(poskoUnits.firstOrNull()?.poskoId.orEmpty()) }
    val selectedPosko = poskoUnits.firstOrNull { it.poskoId == selectedPoskoId } ?: poskoUnits.firstOrNull()

    var qtyInput by remember { mutableStateOf("5") }
    var notesInput by remember { mutableStateOf("") }
    var skuExpanded by remember { mutableStateOf(false) }
    var poskoExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WmsCardBg,
        titleContentColor = Color.White,
        title = {
            Column {
                Text("Kirim / Droping Logistik ke Posko", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("Cetak otomatis Nomor Surat Jalan & Potong Stok Gudang", fontSize = 11.sp, color = WmsAmber)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = skuExpanded, onExpandedChange = { skuExpanded = !skuExpanded }) {
                    OutlinedTextField(
                        value = selectedItem?.let {
                            "${it.name} (Sisa: ${it.currentStock} ${it.unit} • ${it.rackBinLocation})"
                        } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Komoditas yang Dikirim (Prioritas FEFO)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = skuExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = skuExpanded, onDismissRequest = { skuExpanded = false }) {
                        commodities.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Text("${item.name} • Sisa ${item.currentStock} ${item.unit} (${item.rackBinLocation})")
                                },
                                onClick = {
                                    selectedCode = item.code
                                    skuExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = poskoExpanded, onExpandedChange = { poskoExpanded = !poskoExpanded }) {
                    OutlinedTextField(
                        value = selectedPosko?.let {
                            "${it.poskoCode} • ${it.district} (${it.totalJiwa} Jiwa)"
                        } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Posko Tujuan (${poskoUnits.size} Posko Tersedia)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = poskoExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = poskoExpanded, onDismissRequest = { poskoExpanded = false }) {
                        poskoUnits.forEach { posko ->
                            DropdownMenuItem(
                                text = {
                                    Text("${posko.poskoCode} • ${posko.poskoName} (${posko.totalJiwa} Jiwa)")
                                },
                                onClick = {
                                    selectedPoskoId = posko.poskoId
                                    poskoExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Jumlah Kirim (${selectedItem?.unit ?: "Unit"})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_wms_outbound_qty")
                )

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Keterangan Pengiriman / Armada") },
                    placeholder = { Text("Misal: Armada Truk Logistik BPBD 01") },
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), fontSize = 11.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dest = selectedPosko
                    val res = onConfirm(
                        selectedCode,
                        qtyInput.toIntOrNull() ?: 0,
                        dest?.poskoCode ?: "POSKO-MM-001",
                        dest?.poskoName ?: "Posko Utama",
                        notesInput
                    )
                    res.onSuccess { mov ->
                        Toast.makeText(
                            context,
                            "Surat Jalan ${mov.referenceDocNo}: ${-mov.quantityDelta} ${mov.unit} dikirim ke ${dest?.district ?: mov.sourceOrDestination}!",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }.onFailure { err ->
                        errorMsg = err.message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WmsOrange),
                modifier = Modifier.testTag("btn_confirm_wms_outbound")
            ) {
                Text("Kirim Sekarang", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = Color(0xFF94A3B8))
            }
        }
    )
}

// =================================================================================================
// DIALOG 3: STOCK OPNAME FISIK & REKONSILIASI SELISIH GUDANG (CYCLE COUNT)
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseStockOpnameDialog(
    commodities: List<PoskoLogisticCommodity>,
    initialCommodity: PoskoLogisticCommodity?,
    onDismiss: () -> Unit,
    onConfirm: (
        commodityCode: String,
        physicalCount: Int,
        itemCondition: String,
        reasonNotes: String
    ) -> Result<WarehouseMovementRecord>
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(initialCommodity?.code ?: commodities.firstOrNull()?.code.orEmpty()) }
    val selectedItem = commodities.firstOrNull { it.code == selectedCode } ?: commodities.firstOrNull()

    var physicalInput by remember(selectedItem?.code) { mutableStateOf((selectedItem?.currentStock ?: 0).toString()) }
    var conditionInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.itemCondition ?: "BAIK") }
    var reasonInput by remember { mutableStateOf("") }
    var skuExpanded by remember { mutableStateOf(false) }
    var condExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val systemStock = selectedItem?.currentStock ?: 0
    val parsedPhysical = physicalInput.toIntOrNull() ?: systemStock
    val variance = parsedPhysical - systemStock

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WmsCardBg,
        titleContentColor = Color.White,
        title = {
            Column {
                Text("Stock Opname Fisik & Rekonsiliasi", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("Cocokkan stok sistem dengan hasil hitung fisik rak gudang", fontSize = 11.sp, color = WmsCyan)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = skuExpanded, onExpandedChange = { skuExpanded = !skuExpanded }) {
                    OutlinedTextField(
                        value = selectedItem?.let {
                            "${it.name} • Sistem: ${it.currentStock} ${it.unit}"
                        } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Komoditas untuk Opname") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = skuExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = skuExpanded, onDismissRequest = { skuExpanded = false }) {
                        commodities.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.name} • ${item.rackBinLocation} (${item.currentStock} ${item.unit})") },
                                onClick = {
                                    selectedCode = item.code
                                    skuExpanded = false
                                }
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WmsSurfaceDark,
                    border = BorderStroke(1.dp, WmsBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Lokasi Rak: ${selectedItem?.rackBinLocation ?: "-"} • Batch: ${selectedItem?.batchNumber ?: "-"}",
                            fontSize = 11.sp,
                            color = WmsCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Stok Tercatat di Sistem: $systemStock ${selectedItem?.unit ?: "Unit"}",
                            fontSize = 11.5.sp,
                            color = Color.White
                        )
                        val varianceStr = when {
                            variance > 0 -> "Selisih Lebih: +$variance ${selectedItem?.unit ?: ""}"
                            variance < 0 -> "Selisih Kurang: $variance ${selectedItem?.unit ?: ""}"
                            else -> "Cocok 100% (Selisih 0)"
                        }
                        Text(
                            text = varianceStr,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                variance == 0 -> Color(0xFF86EFAC)
                                variance > 0 -> WmsCyan
                                else -> Color(0xFFFCA5A5)
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = physicalInput,
                    onValueChange = { physicalInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Hasil Hitung Fisik Aktual (${selectedItem?.unit ?: "Unit"})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_wms_opname_physical")
                )

                ExposedDropdownMenuBox(expanded = condExpanded, onExpandedChange = { condExpanded = !condExpanded }) {
                    OutlinedTextField(
                        value = conditionInput,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kondisi Fisik Barang") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = condExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = condExpanded, onDismissRequest = { condExpanded = false }) {
                        WarehouseStandards.ITEM_CONDITIONS.forEach { cond ->
                            DropdownMenuItem(
                                text = { Text(cond) },
                                onClick = {
                                    conditionInput = cond
                                    condExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reasonInput,
                    onValueChange = { reasonInput = it },
                    label = { Text("Catatan Berita Acara Opname") },
                    placeholder = { Text("Misal: Hasil hitung fisik berkala gudang BPBD") },
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), fontSize = 11.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = onConfirm(
                        selectedCode,
                        physicalInput.toIntOrNull() ?: 0,
                        conditionInput,
                        reasonInput
                    )
                    res.onSuccess { mov ->
                        Toast.makeText(
                            context,
                            "BA Opname ${mov.referenceDocNo} tersimpan! Stok aktual: ${mov.stockAfter} ${mov.unit}.",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }.onFailure { err ->
                        errorMsg = err.message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                modifier = Modifier.testTag("btn_confirm_wms_opname")
            ) {
                Text("Simpan Opname", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = Color(0xFF94A3B8))
            }
        }
    )
}

@Composable
private fun wmsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = WmsCyan,
    unfocusedLabelColor = Color(0xFF94A3B8)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogisticsTeamAssignmentDialog(
    requests: List<TrcLogisticsFollowUpRequest>,
    asnRoster: List<com.example.data.repository.TrcAsnMember>,
    volunteers: List<VolunteerEntity>,
    currentWarehouseNip: String,
    currentCourierNip: String,
    currentCourierVolunteerId: String,
    currentPoskoCoordNip: String,
    currentPoskoCoordVolunteerId: String,
    includeSkilledVolunteers: Boolean,
    manualVolunteerIds: Set<String>,
    onDismiss: () -> Unit,
    onResetAuto: () -> Unit,
    onSave: (
        warehouseNip: String,
        courierNip: String,
        courierVolunteerId: String,
        poskoCoordNip: String,
        poskoCoordVolunteerId: String,
        includeSkilledVolunteers: Boolean,
        manualVolunteerIds: Set<String>
    ) -> Unit
) {
    val primary = requests.firstOrNull()
    val requiredSkills = remember(requests) {
        PersonnelAutoSyncResolver.inferRequiredSkills(
            notes = requests.joinToString(" ") { "${it.itemName} ${it.notes}" },
            requests = requests
        )
    }
    val rankedVolunteers = remember(volunteers, primary, requiredSkills) {
        PersonnelAutoSyncResolver.rankVolunteersForDeployment(
            volunteers = volunteers,
            targetDistrict = primary?.district.orEmpty().ifBlank { "Kota Mukomuko" },
            targetPoskoName = primary?.poskoName.orEmpty(),
            requiredSkills = requiredSkills
        )
    }

    var whNip by remember { mutableStateOf(currentWarehouseNip) }
    var courNip by remember { mutableStateOf(currentCourierNip) }
    var courVolId by remember { mutableStateOf(currentCourierVolunteerId) }
    var posNip by remember { mutableStateOf(currentPoskoCoordNip) }
    var posVolId by remember { mutableStateOf(currentPoskoCoordVolunteerId) }
    var includeVol by remember { mutableStateOf(includeSkilledVolunteers) }
    var selectedVolIds by remember { mutableStateOf(manualVolunteerIds) }

    var whExpanded by remember { mutableStateOf(false) }
    var courExpanded by remember { mutableStateOf(false) }
    var posExpanded by remember { mutableStateOf(false) }

    fun displayAsnLabel(nip: String, autoLabel: String): String {
        if (nip.isBlank()) return autoLabel
        val found = asnRoster.firstOrNull { it.nip.equals(nip, ignoreCase = true) }
        return if (found != null) "${found.fullName} (NIP. ${found.nip})" else nip
    }

    fun displayMixedLabel(nip: String, volId: String, autoLabel: String): String {
        if (volId.isNotBlank()) {
            val v = volunteers.firstOrNull { it.id.equals(volId, ignoreCase = true) }
            if (v != null) return "${v.fullName} (ID Relawan: ${v.id})"
        }
        return displayAsnLabel(nip, autoLabel)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WmsCardBg,
        titleContentColor = Color.White,
        title = {
            Text(
                text = "Sesuaikan Tim & Penunjukan Relawan",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WmsAmber
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Keahlian Acuan Komoditas: ${requiredSkills.joinToString(", ")}. Secara bawaan sistem memisahkan tugas Gudang, Pengantar TRC, dan Koordinator Posko.",
                    fontSize = 11.sp,
                    color = Color(0xFFCBD5E1)
                )

                // 1. Otoritas Gudang
                ExposedDropdownMenuBox(expanded = whExpanded, onExpandedChange = { whExpanded = it }) {
                    OutlinedTextField(
                        value = displayAsnLabel(whNip, "Auto-Sinkron (Petugas Aktif / Koord. Admin)"),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("1. Otoritas Gudang (Yang Menyerahkan)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = whExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = whExpanded, onDismissRequest = { whExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Auto-Sinkron Otomatis (Sesuai Kewenangan)") },
                            onClick = { whNip = ""; whExpanded = false }
                        )
                        asnRoster.filter { !it.officialRole.contains("Pengawas", ignoreCase = true) }.forEach { asn ->
                            DropdownMenuItem(
                                text = { Text("${asn.fullName} • NIP. ${asn.nip} (${asn.officialRole})", fontSize = 12.sp) },
                                onClick = { whNip = asn.nip; whExpanded = false }
                            )
                        }
                    }
                }

                // 2. Pengantar TRC
                ExposedDropdownMenuBox(expanded = courExpanded, onExpandedChange = { courExpanded = it }) {
                    OutlinedTextField(
                        value = displayMixedLabel(courNip, courVolId, "Auto-Sinkron (TRC Lapangan / SPT Aktif)"),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("2. Petugas Penyalur / Pengantar TRC") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = courExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = courExpanded, onDismissRequest = { courExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Auto-Sinkron Otomatis (TRC Lapangan)") },
                            onClick = { courNip = ""; courVolId = ""; courExpanded = false }
                        )
                        asnRoster.filter { !it.officialRole.contains("Pengawas", ignoreCase = true) }.forEach { asn ->
                            DropdownMenuItem(
                                text = { Text("ASN: ${asn.fullName} • NIP. ${asn.nip}", fontSize = 12.sp) },
                                onClick = { courNip = asn.nip; courVolId = ""; courExpanded = false }
                            )
                        }
                        rankedVolunteers.filter { it.eligible }.forEach { assess ->
                            val v = assess.volunteer
                            DropdownMenuItem(
                                text = { Text("Relawan: ${v.fullName} [${v.id}] • ${v.skillsList().joinToString(", ")}", fontSize = 12.sp) },
                                onClick = { courVolId = v.id; courNip = ""; courExpanded = false }
                            )
                        }
                    }
                }

                // 3. Koordinator Posko Penerima
                ExposedDropdownMenuBox(expanded = posExpanded, onExpandedChange = { posExpanded = it }) {
                    OutlinedTextField(
                        value = displayMixedLabel(posNip, posVolId, "Auto-Sinkron (Koord. Posko Penerima)"),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("3. Koordinator Posko Penerima (Di Lokasi)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = posExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = posExpanded, onDismissRequest = { posExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Auto-Sinkron Otomatis (Koordinator Posko)") },
                            onClick = { posNip = ""; posVolId = ""; posExpanded = false }
                        )
                        asnRoster.filter { !it.officialRole.contains("Pengawas", ignoreCase = true) }.forEach { asn ->
                            DropdownMenuItem(
                                text = { Text("ASN: ${asn.fullName} • NIP. ${asn.nip}", fontSize = 12.sp) },
                                onClick = { posNip = asn.nip; posVolId = ""; posExpanded = false }
                            )
                        }
                        rankedVolunteers.filter { it.eligible }.forEach { assess ->
                            val v = assess.volunteer
                            DropdownMenuItem(
                                text = { Text("Relawan: ${v.fullName} [${v.id}] • ${v.effectivePoskoName()}", fontSize = 12.sp) },
                                onClick = { posVolId = v.id; posNip = ""; posExpanded = false }
                            )
                        }
                    }
                }

                HorizontalDivider(color = WmsBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sertakan Relawan Pendamping (ID Relawan)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = includeVol,
                        onCheckedChange = { includeVol = it }
                    )
                }

                if (includeVol) {
                    Text(
                        text = "Opsional: pilih manual Relawan di bawah atau biarkan kosong untuk pemilihan otomatis berdasar keahlian & Posko.",
                        fontSize = 10.5.sp,
                        color = Color(0xFF94A3B8)
                    )
                    rankedVolunteers.forEach { assess ->
                        val v = assess.volunteer
                        val checked = v.id in selectedVolIds
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (checked) Color(0xFF064E3B) else WmsSurfaceDark,
                            border = BorderStroke(1.dp, if (assess.eligible) WmsBorder else WmsRed.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = assess.eligible) {
                                    selectedVolIds = if (checked) selectedVolIds - v.id else selectedVolIds + v.id
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    enabled = assess.eligible,
                                    onCheckedChange = {
                                        selectedVolIds = if (checked) selectedVolIds - v.id else selectedVolIds + v.id
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${v.fullName} (${v.id})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (assess.eligible) Color.White else Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = "Keahlian: ${v.skillsList().joinToString(", ")} • ${v.effectivePoskoDistrict()}",
                                        fontSize = 10.sp,
                                        color = WmsCyan
                                    )
                                    Text(
                                        text = if (assess.eligible) {
                                            assess.reasons.joinToString(" • ").ifBlank { "Siap tugas" }
                                        } else {
                                            "Dikecualikan: ${assess.exclusionReason}"
                                        },
                                        fontSize = 9.5.sp,
                                        color = if (assess.eligible) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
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
                    onSave(whNip, courNip, courVolId, posNip, posVolId, includeVol, selectedVolIds)
                },
                colors = ButtonDefaults.buttonColors(containerColor = WmsGreen)
            ) {
                Text("Terapkan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onResetAuto) {
                    Text("Reset Auto", color = WmsCyan)
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = Color(0xFF94A3B8))
                }
            }
        }
    )
}

