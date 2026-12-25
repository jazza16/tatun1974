package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.R3pHuntapManager
import com.example.model.JitupasnaEvaluator
import com.example.model.R3pFundingSource
import com.example.model.R3pFundingSummary
import com.example.model.R3pHuntapEvaluator
import com.example.model.R3pLegalBasisCatalog
import kotlinx.coroutines.launch

private val RpBg = Color(0xFF09111E)
private val RpCard = Color(0xFF132033)
private val RpCardSub = Color(0xFF0F1929)
private val RpBorder = Color(0xFF334155)
private val RpTeal = Color(0xFF2DD4BF)
private val RpCyan = Color(0xFF38BDF8)
private val RpAmber = Color(0xFFFBBF24)
private val RpIndigo = Color(0xFF818CF8)
private val RpGreen = Color(0xFF22C55E)

/**
 * Panel Tactical Dark HUD **Dokumen R3P Multi-Pendanaan & Pemantauan Huntap / Relokasi KRB**
 * (Peraturan BNPB No. 5 Tahun 2017 & No. 6 Tahun 2017).
 */
@Composable
fun R3pHuntapPanel(
    officerName: String,
    officerRole: String,
    officerNip: String = "",
    incidentId: String = R3pHuntapManager.DEFAULT_INCIDENT_ID,
    incidentName: String = "",
    onJumpToTab: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val effectiveNip = remember(officerNip, context) {
        officerNip.ifBlank { OfficerAuthManager(context).getOfficerBadgeId() }
    }
    val scope = rememberCoroutineScope()
    val manager = remember(context) { R3pHuntapManager.createDefault(context) }

    val programs by manager.observePrograms().collectAsStateWithLifecycle(initialValue = emptyList())
    val huntaps by manager.observeHuntaps().collectAsStateWithLifecycle(initialValue = emptyList())

    val canManage = remember(officerRole) { R3pHuntapEvaluator.canManageR3pHuntap(officerRole) }
    val canValidate = remember(officerRole) { R3pHuntapEvaluator.canValidateOrApproveR3p(officerRole) }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    val summary = remember(programs, huntaps) {
        R3pHuntapEvaluator.computeGlobalSummary(
            programs = programs.map {
                R3pHuntapEvaluator.ProgramMetrics(
                    fundingSourceCode = it.fundingSourceCode,
                    paguRupiah = it.budgetPaguRupiah,
                    realizationRupiah = it.realizationRupiah,
                    physicalProgressPercent = it.physicalProgressPercent,
                    statusCode = it.statusCode
                )
            },
            huntaps = huntaps.map {
                R3pHuntapEvaluator.HuntapMetrics(
                    targetUnits = it.targetUnits,
                    completedUnits = it.completedUnits,
                    progressPercent = it.progressPercent,
                    isRelocationSafeKrb = it.isRelocationSafeKrb
                )
            }
        )
    }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: Matriks Dana, 1: Program R3P, 2: Huntap KRB, 3: Dasar Hukum
    var selectedFundingFilter by rememberSaveable { mutableStateOf("ALL") }
    var isSyncing by remember { mutableStateOf(false) }

    val filteredPrograms = remember(programs, selectedFundingFilter) {
        if (selectedFundingFilter == "ALL") programs else programs.filter { it.fundingSourceCode == selectedFundingFilter }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(RpBg)
            .testTag("panel_r3p_huntap_tracker"),
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RpCard),
                border = BorderStroke(1.dp, RpTeal.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RpTeal.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = "Dokumen R3P dan Huntap",
                                tint = RpTeal,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "R3P MULTI-PENDANAAN & HUNTAP",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Perban BNPB 5/2017 (R3P) • Perban 6/2017 • Relokasi Aman KRB",
                                color = RpTeal,
                                fontSize = 10.sp
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isSyncing) return@IconButton
                                isSyncing = true
                                scope.launch {
                                    val synced = runCatching { manager.syncPendingToFirestore() }.getOrDefault(0)
                                    isSyncing = false
                                    Toast.makeText(
                                        context,
                                        if (synced > 0) "Sinkron Cloud R3P & Huntap berhasil ($synced data)." else "Seluruh data R3P & Huntap sudah mutakhir.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.testTag("btn_sync_r3p_huntap")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sinkron Cloud R3P Huntap",
                                tint = if (isSyncing) RpAmber else RpGreen
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RhMetricBox(
                            label = "Pagu R3P (${summary.totalPrograms} Prog)",
                            value = JitupasnaEvaluator.formatRupiah(summary.totalPaguRupiah),
                            sub = "Selesai: ${summary.completedPrograms} kegiatan",
                            accent = RpTeal,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        RhMetricBox(
                            label = "Realisasi (${summary.financialAbsorptionPercent}%)",
                            value = JitupasnaEvaluator.formatRupiah(summary.totalRealizationRupiah),
                            sub = "Rerata fisik: ${summary.avgPhysicalProgressPercent}%",
                            accent = RpAmber,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RhMetricBox(
                            label = "Unit Huntap Relokasi",
                            value = "${summary.totalHuntapCompletedUnits}/${summary.totalHuntapTargetUnits} Unit",
                            sub = "${summary.totalHuntapSites} tapak (${summary.avgHuntapProgressPercent}%)",
                            accent = RpCyan,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        RhMetricBox(
                            label = "Verifikasi Bebas KRB",
                            value = "${summary.krbSafeRelocationSites}/${summary.totalHuntapSites} Tapak",
                            sub = "Sesuai RTRW 12/2025",
                            accent = RpGreen,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val text = R3pHuntapEvaluator.buildR3pShareReport(incidentName, summary)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Rekap R3P & Huntap Kab. Mukomuko")
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(intent, "Bagikan Rekap R3P & Huntap"))
                        },
                        border = BorderStroke(1.dp, RpCyan),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_share_r3p_report")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = RpCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bagikan Rekap R3P & Huntap (Non-PII)", fontSize = 11.5.sp, color = RpCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Jembatan JITUPASNA & Rehab Rumah
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RpCardSub),
                border = BorderStroke(1.dp, RpBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "INTEGRASI LINTAS PASCA-BENCANA (JITUPASNA -> R3P -> REHAB)",
                        color = RpIndigo,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Tarik item Damage/Loss JITUPASNA yang berstatus Terverif DALA / Masuk R3P ke matriks rencana pemulihan lintas pendanaan.",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = canManage,
                            onClick = {
                                scope.launch {
                                    manager.importQualifiedJitupasnaItems(
                                        incidentId = incidentId,
                                        fiscalYear = 2026,
                                        officerName = officerName,
                                        officerRole = officerRole,
                                        officerNip = effectiveNip,
                                        context = context
                                    ).onSuccess { count ->
                                        Toast.makeText(context, "$count item JITUPASNA diimpor ke matriks R3P.", Toast.LENGTH_SHORT).show()
                                        activeSubTab = 1
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Belum ada item JITUPASNA siap R3P.", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_import_jitupasna_to_r3p")
                        ) {
                            Text("Tarik Item JITUPASNA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        if (onJumpToTab != null) {
                            OutlinedButton(
                                onClick = { onJumpToTab(24) },
                                border = BorderStroke(1.dp, RpIndigo),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_jump_jitupasna_from_r3p")
                            ) {
                                Text("Buka JITUPASNA", fontSize = 11.sp, color = Color(0xFFA5B4FC), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tab Selector
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "Matriks Dana", "tab_r3p_funding_matrix"),
                    Triple(1, "Program R3P (${programs.size})", "tab_r3p_programs"),
                    Triple(2, "Huntap (${huntaps.size})", "tab_r3p_huntap"),
                    Triple(3, "Dasar Hukum", "tab_r3p_legal")
                )
                tabs.forEach { (idx, label, tag) ->
                    FilterChip(
                        selected = activeSubTab == idx,
                        onClick = { activeSubTab = idx },
                        label = { Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RpTeal.copy(alpha = 0.25f),
                            selectedLabelColor = Color.White,
                            containerColor = RpCard,
                            labelColor = Color(0xFF94A3B8)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(tag)
                    )
                }
            }
        }

        when (activeSubTab) {
            0 -> {
                items(summary.fundingSummaries, key = { it.fundingSource.code }) { fSummary ->
                    R3pFundingMatrixCard(
                        fundingSummary = fSummary,
                        onFilterPrograms = {
                            selectedFundingFilter = fSummary.fundingSource.code
                            activeSubTab = 1
                        }
                    )
                }
            }

            1 -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedFundingFilter == "ALL",
                            onClick = { selectedFundingFilter = "ALL" },
                            label = { Text("Semua Sumber", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
                            colors = HudFilterChipDefaults.colors(accent = RpCyan),
                            border = HudFilterChipDefaults.border(selected = selectedFundingFilter == "ALL", accent = RpCyan),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        R3pFundingSource.entries.forEach { src ->
                            FilterChip(
                                selected = selectedFundingFilter == src.code,
                                onClick = { selectedFundingFilter = src.code },
                                label = { Text(src.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
                                colors = HudFilterChipDefaults.colors(accent = RpCyan),
                                border = HudFilterChipDefaults.border(selected = selectedFundingFilter == src.code, accent = RpCyan),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                item {
                    R3pProgramInputCard(
                        canManage = canManage,
                        onSubmit = { sector, activityTitle, fundingSource, fiscalYear, district, paguRupiah, realizationRupiah, physicalPercent, picAgency, notes ->
                            scope.launch {
                                manager.recordProgram(
                                    incidentId = incidentId,
                                    sector = sector,
                                    activityTitle = activityTitle,
                                    fundingSource = fundingSource,
                                    fiscalYear = fiscalYear,
                                    targetDistrict = district,
                                    budgetPaguRupiah = paguRupiah,
                                    realizationRupiah = realizationRupiah,
                                    physicalProgressPercent = physicalPercent,
                                    picAgency = picAgency,
                                    notes = notes,
                                    officerName = officerName,
                                    officerRole = officerRole,
                                    officerNip = effectiveNip,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Program R3P berhasil disimpan.", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal menyimpan program R3P.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
                items(filteredPrograms, key = { it.programId }) { item ->
                    R3pProgramItemCard(
                        item = item,
                        canValidate = canValidate,
                        onAdvanceStatus = { targetStatus ->
                            scope.launch {
                                manager.advanceProgramStatus(
                                    programId = item.programId,
                                    targetStatus = targetStatus,
                                    approverName = officerName,
                                    approverRole = officerRole,
                                    approverNip = effectiveNip,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Status R3P: ${targetStatus.shortLabel}", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal memperbarui status R3P.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            }

            2 -> {
                item {
                    HuntapSiteInputCard(
                        canManage = canManage,
                        onSubmit = { siteName, district, originHazardZone, isSafeKrb, targetUnits, completedUnits, stage, hasWater, hasPower, hasRamp, photoUri, notes ->
                            scope.launch {
                                manager.recordHuntapSite(
                                    incidentId = incidentId,
                                    siteName = siteName,
                                    district = district,
                                    originHazardZone = originHazardZone,
                                    isRelocationSafeKrb = isSafeKrb,
                                    targetUnits = targetUnits,
                                    completedUnits = completedUnits,
                                    stage = stage,
                                    hasCleanWaterPsu = hasWater,
                                    hasElectricityAccess = hasPower,
                                    hasDisabilityRamp = hasRamp,
                                    photoUri = photoUri,
                                    notes = notes,
                                    officerName = officerName,
                                    officerRole = officerRole,
                                    officerNip = effectiveNip,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Tapak Huntap relokasi tersimpan.", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal menyimpan Huntap.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
                items(huntaps, key = { it.huntapId }) { item ->
                    HuntapSiteItemCard(
                        item = item,
                        canManage = canManage,
                        onAdvanceStage = { nextStage ->
                            scope.launch {
                                manager.advanceHuntapStage(
                                    huntapId = item.huntapId,
                                    nextStage = nextStage,
                                    officerRole = officerRole,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Tahap Huntap: ${nextStage.shortLabel}", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal memperbarui tahap Huntap.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            }

            3 -> {
                items(R3pLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RpCard),
                        border = BorderStroke(1.dp, RpBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = RpTeal, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(reg.regulationNumber, color = RpTeal, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(reg.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text(reg.keyProvision, color = Color(0xFFCBD5E1), fontSize = 11.sp, lineHeight = 15.sp)
                            Text("Implementasi: ${reg.operationalImpact}", color = RpCyan, fontSize = 10.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RhMetricBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = RpCardSub,
        border = BorderStroke(1.dp, RpBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Color(0xFFCBD5E1), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun R3pFundingMatrixCard(
    fundingSummary: R3pFundingSummary,
    onFilterPrograms: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RpCard),
        border = BorderStroke(1.dp, RpBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = fundingSummary.fundingSource.displayLabel,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "${fundingSummary.programCount} Program • Pagu ${JitupasnaEvaluator.formatRupiah(fundingSummary.totalPaguRupiah)} • Realisasi ${JitupasnaEvaluator.formatRupiah(fundingSummary.totalRealizationRupiah)}",
                color = RpTeal,
                fontSize = 11.sp
            )
            OutlinedButton(
                onClick = onFilterPrograms,
                border = BorderStroke(1.dp, RpTeal.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Lihat Daftar Program ${fundingSummary.fundingSource.shortLabel}", color = RpTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
