package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessible
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.local.DisabilityAidNeedEntity
import com.example.data.local.GbvProtectionReportEntity
import com.example.data.local.HuntaraUnitEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.HuntaraGedsiManager
import com.example.data.sop.SopGbvAuditLogger
import com.example.data.sop.SopGbvPrefs
import com.example.ui.sop.SopGate
import com.example.ui.sop.SopInfoIcon
import com.example.model.AidFulfillmentStatus
import com.example.model.DisabilityAidType
import com.example.model.GbvCaseStatus
import com.example.model.GbvIncidentCategory
import com.example.model.GbvReferralAgency
import com.example.model.HuntaraComplianceLevel
import com.example.model.HuntaraGedsiEvaluator
import com.example.model.HuntaraGedsiLegalBasisCatalog
import com.example.model.HuntaraUnitStatus
import com.example.model.MukomukoDistricts
import kotlinx.coroutines.launch
import java.util.Locale

private val HntBg = Color(0xFF09111E)
private val HntCard = Color(0xFF132033)
private val HntBorder = Color(0xFF334155)
private val HntCyan = Color(0xFF38BDF8)
private val HntAmber = Color(0xFFFBBF24)
private val HntGreen = Color(0xFF16A34A)
private val HntRed = Color(0xFFDC2626)
private val HntPurple = Color(0xFFA78BFA)

/**
 * Panel Tactical Dark HUD untuk Tahap 4 Master PRD:
 * **Manajemen Huntara & Perlindungan Rentan (GEDSI, Disabilitas, GBV/TPKS & Ruang Ramah Anak/CFS)**.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HuntaraGedsiProtectionPanel(
    officerName: String,
    officerRole: String,
    incidentId: String,
    incidentName: String,
    modifier: Modifier = Modifier,
    officerNip: String = ""
) {
    val context = LocalContext.current
    val effectiveOfficerNip = remember(officerNip, context) {
        officerNip.ifBlank { OfficerAuthManager(context).getOfficerBadgeId() }
    }
    val scope = rememberCoroutineScope()
    val manager = remember(context) { HuntaraGedsiManager.createDefault(context) }

    val units by manager.observeUnits().collectAsStateWithLifecycle(initialValue = emptyList())
    val aids by manager.observeAids().collectAsStateWithLifecycle(initialValue = emptyList())
    val gbvReports by manager.observeGbvReports().collectAsStateWithLifecycle(initialValue = emptyList())

    val canManage = remember(officerRole) { HuntaraGedsiEvaluator.canManageHuntaraAndAids(officerRole) }
    val canReadFullGbv = remember(officerRole) { HuntaraGedsiEvaluator.canReadFullGbvCase(officerRole) }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: Huntara, 1: Disabilitas/CFS, 2: GBV, 3: Dasar Hukum
    var isSyncing by remember { mutableStateOf(false) }

    // State SOP TPKS/GBV in-app (offline-first, khusus sub-tab Kanal Aman GBV)
    var showSopOnboardingDialog by remember { mutableStateOf(false) }
    var showSopSheet by remember { mutableStateOf(false) }
    var sopSheetIsOnboarding by remember { mutableStateOf(false) }
    var sopSheetIsQuickMode by remember { mutableStateOf(false) }

    val openSopSheet: (String, Boolean, Boolean) -> Unit = { konteks, onboarding, quickMode ->
        sopSheetIsOnboarding = onboarding
        sopSheetIsQuickMode = quickMode
        showSopSheet = true
        SopGbvAuditLogger.logOpen(
            context = context,
            scope = scope,
            nip = effectiveOfficerNip,
            officerName = officerName,
            officerRole = officerRole,
            konteks = konteks
        )
    }

    // Onboarding/ACK SOP_GBV kini dikelola terpusat oleh SopGate (versioned, offline-first).

    val compliantUnits = remember(units) {
        units.count {
            HuntaraGedsiEvaluator.evaluateUnitCompliance(
                it.floorAreaSqm,
                it.occupantCount,
                it.hasPrivacyPartition,
                it.hasVentilationLight
            ).level == HuntaraComplianceLevel.LAYAK_STANDAR
        }
    }
    val rampUnits = remember(units) { units.count { it.hasDisabilityRamp } }
    val cfsUnits = remember(units) { units.count { it.hasChildFriendlyAccess } }
    val aidsNeeded = remember(aids) { aids.filter { it.fulfillmentStatus != AidFulfillmentStatus.TERPENUHI.code }.sumOf { it.quantity } }
    val aidsFulfilled = remember(aids) { aids.filter { it.fulfillmentStatus == AidFulfillmentStatus.TERPENUHI.code }.sumOf { it.quantity } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(HntBg)
            .testTag("panel_huntara_gedsi"),
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // HEADER TACTICAL HUD
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HntCard),
                border = BorderStroke(1.dp, HntCyan.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = HntCyan.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.HomeWork,
                                    contentDescription = "Manajemen Huntara dan Perlindungan Rentan",
                                    tint = HntCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "HUNTARA & PERLINDUNGAN RENTAN",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Perka BNPB 3/2023 • UU 8/2016 • PP 42/2020 • UU TPKS 12/2022",
                                color = HntCyan,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        IconButton(
                            onClick = {
                                if (!isSyncing) {
                                    isSyncing = true
                                    scope.launch {
                                        val synced = runCatching { manager.syncPendingToFirestore() }.getOrDefault(0)
                                        isSyncing = false
                                        Toast.makeText(
                                            context,
                                            if (synced > 0) "$synced catatan tersinkron ke cloud." else "Data lokal aman; tidak ada antrean cloud tertunda.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("btn_sync_huntara_gedsi")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sinkronisasi data Huntara dan GEDSI",
                                tint = if (isSyncing) HntAmber else HntGreen
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HntBadge(
                            text = if (canManage) "PETUGAS_TEROTORISASI" else "LIHAT_SAJA",
                            color = if (canManage) HntGreen else HntAmber
                        )
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                val text = HuntaraGedsiEvaluator.buildNonPiiSummaryShareText(
                                    incidentName = incidentName,
                                    totalUnits = units.size,
                                    compliantUnits = compliantUnits,
                                    rampAccessibleUnits = rampUnits,
                                    cfsReadyUnits = cfsUnits,
                                    aidsNeeded = aidsNeeded,
                                    aidsFulfilled = aidsFulfilled,
                                    totalGbvAggregateOnly = gbvReports.size
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Ringkasan Agregat Huntara & GEDSI")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Bagikan Ringkasan Non-PII"))
                                }.onFailure {
                                    Toast.makeText(context, "Tidak ada aplikasi berbagi tersedia.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            border = BorderStroke(1.dp, HntCyan.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_huntara_summary")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = HntCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Non-PII", color = HntCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, softWrap = false)
                        }
                    }

                    // 4 KPI MONOSPACE BOXES
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HntKpiBox("BILIK HUNTARA", "${units.size}", HntCyan, Modifier.weight(1f).fillMaxHeight())
                        HntKpiBox("LAYAK ≥3,5m²", "$compliantUnits/${units.size}", if (units.isNotEmpty() && compliantUnits == units.size) HntGreen else HntAmber, Modifier.weight(1f).fillMaxHeight())
                        HntKpiBox("ALAT BANTU", "$aidsFulfilled/${aidsFulfilled + aidsNeeded}", HntPurple, Modifier.weight(1f).fillMaxHeight())
                        HntKpiBox("CFS & RAMP", "$cfsUnits/$rampUnits", HntGreen, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }

        // SUB-TAB FILTER CHIPS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(0, "Bilik Huntara", "subtab_huntara_units"),
                    Triple(1, "Disabilitas & CFS", "subtab_disability_cfs"),
                    Triple(2, "Kanal Aman GBV", "subtab_gbv_safe_channel"),
                    Triple(3, "Dasar Hukum", "subtab_huntara_legal")
                ).forEach { (idx, label, tag) ->
                    val selected = activeSubTab == idx
                    FilterChip(
                        selected = selected,
                        onClick = { activeSubTab = idx },
                        label = {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = HntCard,
                            selectedContainerColor = if (idx == 2) HntPurple.copy(alpha = 0.25f) else HntCyan.copy(alpha = 0.22f),
                            labelColor = Color(0xFF94A3B8),
                            selectedLabelColor = if (idx == 2) HntPurple else HntCyan
                        ),
                        border = BorderStroke(1.dp, if (selected) (if (idx == 2) HntPurple else HntCyan) else HntBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(tag)
                    )
                }
            }
        }

        // SUB-TAB CONTENT
        when (activeSubTab) {
            0 -> {
                item {
                    HuntaraUnitFormCard(
                        canManage = canManage,
                        onSave = { site, district, block, kk, occupants, area, priv, vent, ramp, cfs, status, notes ->
                            scope.launch {
                                val res = manager.saveUnit(
                                    incidentId = incidentId,
                                    siteName = site,
                                    district = district,
                                    blockCode = block,
                                    familyKkCount = kk,
                                    occupantCount = occupants,
                                    floorAreaSqm = area,
                                    hasPrivacyPartition = priv,
                                    hasVentilationLight = vent,
                                    hasDisabilityRamp = ramp,
                                    hasChildFriendlyAccess = cfs,
                                    status = status,
                                    notes = notes,
                                    officerName = officerName,
                                    officerRole = officerRole,
                                    context = context,
                                    officerNip = effectiveOfficerNip
                                )
                                Toast.makeText(
                                    context,
                                    res.fold(
                                        onSuccess = { "Bilik ${it.blockCode} tersimpan." },
                                        onFailure = { it.message ?: "Gagal menyimpan bilik." }
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
                if (units.isEmpty()) {
                    item { HntEmptyCard("Belum ada bilik Huntara tercatat. Tambahkan lokasi bilik sesuai Perka BNPB 3/2023.") }
                } else {
                    items(units, key = { it.unitId }) { unit ->
                        HuntaraUnitItemCard(unit)
                    }
                }
            }

            1 -> {
                item {
                    CfsAndRampReadinessCard(
                        totalUnits = units.size,
                        rampUnits = rampUnits,
                        cfsUnits = cfsUnits
                    )
                }
                item {
                    DisabilityAidFormCard(
                        canManage = canManage,
                        units = units,
                        onSave = { unitId, code, ageGroup, gender, aidType, qty, notes ->
                            scope.launch {
                                val res = manager.saveAidNeed(
                                    incidentId = incidentId,
                                    huntaraUnitId = unitId,
                                    beneficiaryCode = code,
                                    ageGroup = ageGroup,
                                    gender = gender,
                                    aidType = aidType,
                                    quantity = qty,
                                    notes = notes,
                                    officerName = officerName,
                                    officerRole = officerRole,
                                    context = context,
                                    officerNip = effectiveOfficerNip
                                )
                                Toast.makeText(
                                    context,
                                    res.fold(
                                        onSuccess = { "Kebutuhan alat bantu tercatat." },
                                        onFailure = { it.message ?: "Gagal menyimpan kebutuhan." }
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
                if (aids.isEmpty()) {
                    item { HntEmptyCard("Belum ada permintaan alat bantu disabilitas (ULD-PB).") }
                } else {
                    items(aids, key = { it.aidId }) { aid ->
                        DisabilityAidItemCard(
                            aid = aid,
                            canManage = canManage,
                            onChangeStatus = { newStatus ->
                                scope.launch {
                                    manager.updateAidStatus(aid.aidId, newStatus, officerRole, context)
                                }
                            }
                        )
                    }
                }
            }

            2 -> {
                item(key = "gbv_sop_gate_container") {
                    SopGate(
                        sopId = "SOP_GBV",
                        officerNip = effectiveOfficerNip,
                        officerName = officerName,
                        officerRole = officerRole
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (canReadFullGbv && gbvReports.any { isCriticalGbvCase(it) }) {
                                SopGbvCriticalBanner(
                                    onOpenSop = { openSopSheet("dari kasus", false, false) }
                                )
                            }
                            GbvSafeChannelFormCard(
                                officerNip = effectiveOfficerNip,
                                officerName = officerName,
                                officerRole = officerRole,
                                onSubmit = { loc, district, category, alias, minor, summary, action, agency, consent ->
                                    scope.launch {
                                        val res = manager.submitGbvReport(
                                            incidentId = incidentId,
                                            huntaraOrPosko = loc,
                                            district = district,
                                            category = category,
                                            victimAliasInput = alias,
                                            isMinorUnder18 = minor,
                                            incidentSummary = summary,
                                            immediateSafetyAction = action,
                                            referralAgency = agency,
                                            confidentialityConsent = consent,
                                            reporterRole = officerRole,
                                            context = context,
                                            officerNip = effectiveOfficerNip
                                        )
                                        Toast.makeText(
                                            context,
                                            res.fold(
                                                onSuccess = { "Laporan rahasia ${it.reportId} diterima." },
                                                onFailure = { it.message ?: "Gagal mengirim laporan aman." }
                                            ),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            )
                            if (!canReadFullGbv) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1F1633)),
                                    border = BorderStroke(1.dp, HntPurple.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("card_gbv_rbac_locked")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = "Akses detail dibatasi", tint = HntPurple)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Akses Detail Dilindungi (UU TPKS Ps. 68)",
                                                color = HntPurple,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = "Terdapat ${gbvReports.size} laporan agregat anonim. Rincian kasus hanya dapat dibaca Pimpinan, Pengawas/Sekretaris, Koord. Administrasi, Tenaga Kesehatan/Psikolog, & Petugas PPA/Dinsos.",
                                                color = Color(0xFFCBD5E1),
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            } else if (gbvReports.isEmpty()) {
                                HntEmptyCard("Tidak ada laporan pada Kanal Aman GBV/TPKS.")
                            } else {
                                gbvReports.forEach { report ->
                                    GbvReportItemCard(
                                        report = report,
                                        onOpenQuickSop = { openSopSheet("dari kasus", false, true) },
                                        onUpdateStatus = { newStatus, agency ->
                                            scope.launch {
                                                val res = manager.updateGbvProgress(report.reportId, newStatus, agency, officerRole, context)
                                                res.onFailure {
                                                    Toast.makeText(context, it.message ?: "Gagal memperbarui status.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                items(HuntaraGedsiLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HntCard),
                        border = BorderStroke(1.dp, HntBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = HntAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = reg.regulationNumber,
                                    color = HntAmber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(reg.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text(reg.keyProvision, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                            Surface(color = HntCyan.copy(alpha = 0.1f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "Penerapan Sistem: ${reg.operationalImpact}",
                                    color = HntCyan,
                                    fontSize = 10.5.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSopOnboardingDialog) {
        SopGbvOnboardingDialog(
            onOpenSop = {
                showSopOnboardingDialog = false
                openSopSheet("dari onboarding", true, false)
            },
            onDismiss = { showSopOnboardingDialog = false }
        )
    }

    if (showSopSheet) {
        SopGbvSheet(
            isOnboarding = sopSheetIsOnboarding,
            isQuickMode = sopSheetIsQuickMode,
            onAcknowledge = {
                SopGbvPrefs.markAcknowledged(context, effectiveOfficerNip)
                SopGbvAuditLogger.logAck(
                    context = context,
                    scope = scope,
                    nip = effectiveOfficerNip,
                    officerName = officerName,
                    officerRole = officerRole
                )
                showSopSheet = false
                Toast.makeText(context, "SOP TPKS/GBV telah dibaca & disetujui.", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showSopSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HuntaraUnitFormCard(
    canManage: Boolean,
    onSave: (String, String, String, Int, Int, Double, Boolean, Boolean, Boolean, Boolean, HuntaraUnitStatus, String) -> Unit
) {
    val districts = remember { MukomukoDistricts.list.map { it.name } }
    var siteName by remember { mutableStateOf("") }
    var district by remember { mutableStateOf(districts.firstOrNull() ?: "Kota Mukomuko") }
    var districtExpanded by remember { mutableStateOf(false) }
    var blockCode by remember { mutableStateOf("") }
    var kkText by remember { mutableStateOf("1") }
    var occupantText by remember { mutableStateOf("4") }
    var areaText by remember { mutableStateOf("18") }
    var hasPrivacy by remember { mutableStateOf(true) }
    var hasVent by remember { mutableStateOf(true) }
    var hasRamp by remember { mutableStateOf(false) }
    var hasCfs by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(HuntaraUnitStatus.TERISI) }
    var notes by remember { mutableStateOf("") }

    val parsedArea = areaText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val parsedOcc = occupantText.toIntOrNull() ?: 0
    val preview = remember(parsedArea, parsedOcc, hasPrivacy, hasVent) {
        HuntaraGedsiEvaluator.evaluateUnitCompliance(parsedArea, parsedOcc, hasPrivacy, hasVent)
    }
    val previewColor = when (preview.level) {
        HuntaraComplianceLevel.LAYAK_STANDAR -> HntGreen
        HuntaraComplianceLevel.PADAT_KRITIS -> HntRed
        HuntaraComplianceLevel.PERLU_PRIVASI_AKSES -> HntAmber
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = HntCard),
        border = BorderStroke(1.dp, HntBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tambah Bilik Huntara", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                HntBadge(preview.level.label, previewColor)
            }
            Text(
                text = String.format(Locale.forLanguageTag("id-ID"), "Rasio ruang: %.2f m²/jiwa • %s", preview.areaPerPersonSqm, preview.note),
                color = previewColor,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace
            )

            OutlinedTextField(
                value = siteName,
                onValueChange = { siteName = it },
                label = { Text("Lokasi / Klaster Huntara") },
                singleLine = true,
                colors = hntFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_huntara_site")
            )

            ExposedDropdownMenuBox(expanded = districtExpanded, onExpandedChange = { districtExpanded = !districtExpanded }) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(districtExpanded) },
                    colors = hntFieldColors(),
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = districtExpanded, onDismissRequest = { districtExpanded = false }) {
                    districts.forEach { d ->
                        DropdownMenuItem(text = { Text(d) }, onClick = { district = d; districtExpanded = false })
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = blockCode,
                    onValueChange = { blockCode = it },
                    label = { Text("Kode Bilik") },
                    placeholder = { Text("A-01") },
                    singleLine = true,
                    colors = hntFieldColors(),
                    modifier = Modifier.weight(1f).testTag("input_huntara_block")
                )
                OutlinedTextField(
                    value = kkText,
                    onValueChange = { kkText = it.filter(Char::isDigit) },
                    label = { Text("KK") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = hntFieldColors(),
                    modifier = Modifier.weight(0.7f)
                )
                OutlinedTextField(
                    value = occupantText,
                    onValueChange = { occupantText = it.filter(Char::isDigit) },
                    label = { Text("Jiwa") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = hntFieldColors(),
                    modifier = Modifier.weight(0.7f)
                )
                OutlinedTextField(
                    value = areaText,
                    onValueChange = { areaText = it },
                    label = { Text("Luas m²") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = hntFieldColors(),
                    modifier = Modifier.weight(0.9f)
                )
            }

            HntCheckRow("Sekat privasi antarjenis kelamin & usia (Perka 13/2014)", hasPrivacy) { hasPrivacy = it }
            HntCheckRow("Ventilasi & pencahayaan sehat (Perka 3/2023)", hasVent) { hasVent = it }
            HntCheckRow("Jalur akses kursi roda / ramp disabilitas (PP 42/2020)", hasRamp) { hasRamp = it }
            HntCheckRow("Terhubung Ruang Ramah Anak / CFS (PP 78/2021)", hasCfs) { hasCfs = it }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HuntaraUnitStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.shortLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                        colors = HudFilterChipDefaults.colors(accent = HntCyan),
                        border = HudFilterChipDefaults.border(selected = status == st, accent = HntCyan),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan teknis / sanitasi") },
                colors = hntFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(
                        siteName, district, blockCode,
                        kkText.toIntOrNull() ?: 1,
                        parsedOcc,
                        parsedArea,
                        hasPrivacy, hasVent, hasRamp, hasCfs,
                        status, notes
                    )
                    blockCode = ""
                    notes = ""
                },
                enabled = canManage,
                colors = ButtonDefaults.buttonColors(containerColor = HntCyan, contentColor = Color(0xFF06131F)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_huntara_unit")
            ) {
                Text("Simpan Bilik Huntara", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun HuntaraUnitItemCard(unit: HuntaraUnitEntity) {
    val compliance = HuntaraGedsiEvaluator.evaluateUnitCompliance(
        unit.floorAreaSqm, unit.occupantCount, unit.hasPrivacyPartition, unit.hasVentilationLight
    )
    val badgeColor = when (compliance.level) {
        HuntaraComplianceLevel.LAYAK_STANDAR -> HntGreen
        HuntaraComplianceLevel.PADAT_KRITIS -> HntRed
        HuntaraComplianceLevel.PERLU_PRIVASI_AKSES -> HntAmber
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = HntCard),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${unit.blockCode} • ${unit.siteName}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                HntBadge(compliance.level.label, badgeColor)
            }
            Text(
                text = String.format(
                    Locale.forLanguageTag("id-ID"),
                    "Kec. %s • %d KK / %d Jiwa • %.1f m² (%.2f m²/jiwa)",
                    unit.district, unit.familyKkCount, unit.occupantCount, unit.floorAreaSqm, compliance.areaPerPersonSqm
                ),
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HntBadge(HuntaraUnitStatus.fromCode(unit.status).shortLabel, HntCyan)
                if (unit.hasDisabilityRamp) HntBadge("RAMP_DISABILITAS", HntGreen)
                if (unit.hasChildFriendlyAccess) HntBadge("CFS_AKTIF", HntPurple)
                HntBadge(if (unit.syncStatus == HuntaraGedsiManager.STATUS_SENT_CLOUD) "CLOUD" else "LOKAL", HntAmber)
            }
            if (unit.notes.isNotBlank()) {
                Text(unit.notes, color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun CfsAndRampReadinessCard(totalUnits: Int, rampUnits: Int, cfsUnits: Int) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HntCard),
        border = BorderStroke(1.dp, HntPurple.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.ChildCare, contentDescription = null, tint = HntPurple, modifier = Modifier.size(28.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Kesiapan Inklusif & Ruang Ramah Anak (CFS)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                Text(
                    text = "Akses Ramp Disabilitas: $rampUnits/$totalUnits bilik • Terhubung CFS: $cfsUnits/$totalUnits bilik (PP 42/2020 & PP 78/2021).",
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DisabilityAidFormCard(
    canManage: Boolean,
    units: List<HuntaraUnitEntity>,
    onSave: (String, String, String, String, DisabilityAidType, Int, String) -> Unit
) {
    var selectedUnitId by remember { mutableStateOf(units.firstOrNull()?.unitId.orEmpty()) }
    var beneficiaryCode by remember { mutableStateOf("") }
    var ageGroup by remember { mutableStateOf("Lansia") }
    var gender by remember { mutableStateOf("P") }
    var aidType by remember { mutableStateOf(DisabilityAidType.KURSI_RODA) }
    var aidExpanded by remember { mutableStateOf(false) }
    var qtyText by remember { mutableStateOf("1") }
    var notes by remember { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = HntCard),
        border = BorderStroke(1.dp, HntBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Accessible, contentDescription = null, tint = HntCyan, modifier = Modifier.size(18.dp))
                Text("Catat Kebutuhan Alat Bantu (ULD-PB)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            OutlinedTextField(
                value = beneficiaryCode,
                onValueChange = { beneficiaryCode = it },
                label = { Text("Kode Penerima / Bilik (Non-PII, mis. A01-L1)") },
                singleLine = true,
                colors = hntFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_aid_beneficiary_code")
            )
            ExposedDropdownMenuBox(expanded = aidExpanded, onExpandedChange = { aidExpanded = !aidExpanded }) {
                OutlinedTextField(
                    value = aidType.shortLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Jenis Alat Bantu / Layanan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(aidExpanded) },
                    colors = hntFieldColors(),
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = aidExpanded, onDismissRequest = { aidExpanded = false }) {
                    DisabilityAidType.entries.forEach { t ->
                        DropdownMenuItem(text = { Text(t.shortLabel) }, onClick = { aidType = t; aidExpanded = false })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter(Char::isDigit) },
                    label = { Text("Jumlah") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = hntFieldColors(),
                    modifier = Modifier.weight(0.8f)
                )
                OutlinedTextField(
                    value = selectedUnitId,
                    onValueChange = { selectedUnitId = it },
                    label = { Text("ID Bilik (opsional)") },
                    singleLine = true,
                    colors = hntFieldColors(),
                    modifier = Modifier.weight(1.2f)
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Anak", "Dewasa", "Lansia").forEach { ag ->
                    FilterChip(
                        selected = ageGroup == ag,
                        onClick = { ageGroup = ag },
                        label = { Text(ag, fontWeight = FontWeight.SemiBold, softWrap = false) },
                        colors = HudFilterChipDefaults.colors(accent = HntPurple),
                        border = HudFilterChipDefaults.border(selected = ageGroup == ag, accent = HntPurple),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                listOf("L", "P").forEach { g ->
                    FilterChip(
                        selected = gender == g,
                        onClick = { gender = g },
                        label = { Text(if (g == "L") "Laki-laki" else "Perempuan", fontWeight = FontWeight.SemiBold, softWrap = false) },
                        colors = HudFilterChipDefaults.colors(accent = HntCyan),
                        border = HudFilterChipDefaults.border(selected = gender == g, accent = HntCyan),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Spesifikasi / catatan medis ringkas") },
                colors = hntFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSave(selectedUnitId, beneficiaryCode, ageGroup, gender, aidType, qtyText.toIntOrNull() ?: 1, notes)
                    beneficiaryCode = ""
                    notes = ""
                },
                enabled = canManage,
                colors = ButtonDefaults.buttonColors(containerColor = HntPurple, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_disability_aid")
            ) {
                Text("Simpan Kebutuhan Alat Bantu", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DisabilityAidItemCard(
    aid: DisabilityAidNeedEntity,
    canManage: Boolean,
    onChangeStatus: (AidFulfillmentStatus) -> Unit
) {
    val st = AidFulfillmentStatus.fromCode(aid.fulfillmentStatus)
    val stColor = when (st) {
        AidFulfillmentStatus.DIBUTUHKAN -> HntRed
        AidFulfillmentStatus.DALAM_PROSES -> HntAmber
        AidFulfillmentStatus.TERPENUHI -> HntGreen
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = HntCard),
        border = BorderStroke(1.dp, stColor.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${DisabilityAidType.fromCode(aid.aidType).shortLabel} (×${aid.quantity})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                HntBadge(st.shortLabel, stColor)
            }
            Text("Kode: ${aid.beneficiaryCode} • ${aid.ageGroup} / ${aid.gender}", color = Color(0xFFCBD5E1), fontSize = 11.sp)
            if (aid.notes.isNotBlank()) Text(aid.notes, color = Color(0xFF94A3B8), fontSize = 11.sp)
            if (canManage) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AidFulfillmentStatus.entries.forEach { target ->
                        FilterChip(
                            selected = st == target,
                            onClick = { onChangeStatus(target) },
                            label = { Text(target.shortLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                            colors = HudFilterChipDefaults.colors(accent = HntPurple),
                            border = HudFilterChipDefaults.border(selected = st == target, accent = HntPurple),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GbvSafeChannelFormCard(
    officerNip: String = "",
    officerName: String = "",
    officerRole: String = "",
    onSubmit: (String, String, GbvIncidentCategory, String, Boolean, String, String, GbvReferralAgency, Boolean) -> Unit
) {
    val districts = remember { MukomukoDistricts.list.map { it.name } }
    var location by remember { mutableStateOf("") }
    var district by remember { mutableStateOf(districts.firstOrNull() ?: "Kota Mukomuko") }
    var districtExpanded by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf(GbvIncidentCategory.RISIKO_KEAMANAN_LOKASI) }
    var catExpanded by remember { mutableStateOf(false) }
    var alias by remember { mutableStateOf("") }
    var isMinor by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf("") }
    var action by remember { mutableStateOf("") }
    var referral by remember { mutableStateOf(GbvReferralAgency.UPTD_PPA) }
    var refExpanded by remember { mutableStateOf(false) }
    var consent by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1429)),
        border = BorderStroke(1.dp, HntPurple.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = HntPurple, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Kanal Aman Pelaporan GBV / TPKS", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    Text("Anonim/alias • Tanpa nama lengkap & HP korban (UU TPKS Ps. 68)", color = HntPurple, fontSize = 10.sp)
                }
                SopInfoIcon(
                    sopId = "SOP_GBV",
                    officerNip = officerNip,
                    officerName = officerName,
                    officerRole = officerRole,
                    tint = HntCyan,
                    contentDescription = "Buka SOP Pelaporan TPKS/GBV"
                )
            }
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Lokasi Huntara / Posko") },
                singleLine = true,
                colors = hntFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_gbv_location")
            )
            ExposedDropdownMenuBox(expanded = districtExpanded, onExpandedChange = { districtExpanded = !districtExpanded }) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(districtExpanded) },
                    colors = hntFieldColors(),
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = districtExpanded, onDismissRequest = { districtExpanded = false }) {
                    districts.forEach { d -> DropdownMenuItem(text = { Text(d) }, onClick = { district = d; districtExpanded = false }) }
                }
            }
            ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                OutlinedTextField(
                    value = category.displayLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kategori Risiko / Dugaan Insiden") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                    colors = hntFieldColors(),
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                    GbvIncidentCategory.entries.forEach { c -> DropdownMenuItem(text = { Text(c.displayLabel) }, onClick = { category = c; catExpanded = false }) }
                }
            }
            OutlinedTextField(
                value = alias,
                onValueChange = { alias = it },
                label = { Text("Kode Alias (opsional — JANGAN isi nama asli)") },
                singleLine = true,
                colors = hntFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            HntCheckRow("Melibatkan anak (< 18 tahun — UU 35/2014 & PP 78/2021)", isMinor) { isMinor = it }
            OutlinedTextField(
                value = summary,
                onValueChange = { summary = it },
                label = { Text("Uraian risiko / kejadian (tanpa PII korban)") },
                minLines = 2,
                colors = hntFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_gbv_summary")
            )
            OutlinedTextField(
                value = action,
                onValueChange = { action = it },
                label = { Text("Tindakan pengamanan segera di lokasi") },
                colors = hntFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            ExposedDropdownMenuBox(expanded = refExpanded, onExpandedChange = { refExpanded = !refExpanded }) {
                OutlinedTextField(
                    value = referral.label,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Instansi Rujukan Resmi") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(refExpanded) },
                    colors = hntFieldColors(),
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = refExpanded, onDismissRequest = { refExpanded = false }) {
                    GbvReferralAgency.entries.forEach { r -> DropdownMenuItem(text = { Text(r.label) }, onClick = { referral = r; refExpanded = false }) }
                }
            }
            HntCheckRow("Komitmen kerahasiaan identitas korban (UU 12/2022 Ps. 68)", consent) { consent = it }
            Button(
                onClick = {
                    onSubmit(location, district, category, alias, isMinor, summary, action, referral, consent)
                    summary = ""
                    action = ""
                    alias = ""
                    consent = false
                },
                colors = ButtonDefaults.buttonColors(containerColor = HntPurple, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_submit_gbv_report")
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kirim Laporan Aman (Rahasia)", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

private fun isCriticalGbvCase(report: GbvProtectionReportEntity): Boolean {
    val statusUpper = report.caseStatus.trim().uppercase(Locale.ROOT)
    if (statusUpper.contains("KRITIS")) return true
    val isResolved = statusUpper == GbvCaseStatus.SELESAI_AMAN.code
    return !isResolved && (
        report.isMinorUnder18 ||
            report.category.equals(GbvIncidentCategory.KEKERASAN_SEKSUAL_TPKS.code, ignoreCase = true) ||
            report.category.equals(GbvIncidentCategory.EKSPLOITASI_PENELANTARAN_ANAK.code, ignoreCase = true)
        )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GbvReportItemCard(
    report: GbvProtectionReportEntity,
    onOpenQuickSop: () -> Unit = {},
    onUpdateStatus: (GbvCaseStatus, GbvReferralAgency) -> Unit
) {
    val status = GbvCaseStatus.fromCode(report.caseStatus)
    val agency = GbvReferralAgency.fromCode(report.referralAgency)
    val isCritical = isCriticalGbvCase(report)
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1429)),
        border = BorderStroke(1.dp, if (isCritical) HntRed.copy(alpha = 0.85f) else HntPurple.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${report.reportId} • ${GbvIncidentCategory.fromCode(report.category).shortLabel}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f)
                )
                HntBadge(status.shortLabel, if (isCritical) HntRed else HntPurple)
            }
            if (isCritical) {
                SopGbvCriticalBanner(onOpenSop = onOpenQuickSop)
            }
            Text("Alias: ${report.victimAliasCode} • ${report.huntaraOrPosko} (${report.district})", color = Color(0xFFCBD5E1), fontSize = 11.sp)
            if (report.isMinorUnder18) HntBadge("PERLINDUNGAN_ANAK_<18", HntRed)
            Text(report.incidentSummary, color = Color(0xFFE2E8F0), fontSize = 11.5.sp)
            if (report.immediateSafetyAction.isNotBlank()) {
                Text("Pengamanan: ${report.immediateSafetyAction}", color = HntAmber, fontSize = 11.sp)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Rujukan: ${agency.label} • ${HuntaraGedsiEvaluator.formatTimestampWib(report.createdAt)}",
                    color = HntCyan,
                    fontSize = 10.5.sp,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onOpenQuickSop,
                    border = BorderStroke(1.dp, HntCyan.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_gbv_sop_cepat_${report.reportId}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Buka SOP Cepat",
                        tint = HntCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("SOP Cepat", color = HntCyan, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, softWrap = false)
                }
            }
            HorizontalDivider(color = HntBorder)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GbvCaseStatus.entries.forEach { target ->
                    FilterChip(
                        selected = status == target,
                        onClick = { onUpdateStatus(target, agency) },
                        label = { Text(target.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                        colors = HudFilterChipDefaults.colors(accent = HntPurple),
                        border = HudFilterChipDefaults.border(selected = status == target, accent = HntPurple),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HntKpiBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = color.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = color, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, fontFamily = FontFamily.Monospace, softWrap = false)
            Text(label, color = Color(0xFF94A3B8), fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HntBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun HntCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = HntCyan, checkmarkColor = Color(0xFF06131F))
        )
        Text(label, color = Color(0xFFE2E8F0), fontSize = 11.5.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun HntEmptyCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HntCard),
        border = BorderStroke(1.dp, HntBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(message, color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun hntFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = HntCyan,
    unfocusedBorderColor = HntBorder,
    focusedLabelColor = HntCyan,
    unfocusedLabelColor = Color(0xFF94A3B8),
    cursorColor = HntCyan
)
