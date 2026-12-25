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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Download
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
import com.example.data.repository.IncidentSummaryData
import com.example.data.repository.JitupasnaManager
import com.example.model.JitupasnaEvaluator
import com.example.model.JitupasnaLegalBasisCatalog
import com.example.model.JitupasnaSector
import com.example.model.JitupasnaSectorSummary
import kotlinx.coroutines.launch

private val JtpBg = Color(0xFF09111E)
private val JtpCard = Color(0xFF132033)
private val JtpCardSub = Color(0xFF0F1929)
private val JtpBorder = Color(0xFF334155)
private val JtpIndigo = Color(0xFF818CF8)
private val JtpRose = Color(0xFFF43F5E)
private val JtpAmber = Color(0xFFFBBF24)
private val JtpCyan = Color(0xFF38BDF8)
private val JtpGreen = Color(0xFF22C55E)

/**
 * Panel Tactical Dark HUD **JITUPASNA 5 Sektor Penuh** (Perka BNPB No. 15 Tahun 2011).
 * Memisahkan Kerusakan Fisik (Damage) vs Kerugian Ekonomi (Loss) secara ketat lintas 5 sektor.
 */
@Composable
fun JitupasnaFiveSectorPanel(
    officerName: String,
    officerRole: String,
    officerNip: String = "",
    incidentId: String = JitupasnaManager.DEFAULT_INCIDENT_ID,
    incidentName: String = "",
    incidentSummary: IncidentSummaryData = IncidentSummaryData(),
    onOpenDalaModule: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val effectiveNip = remember(officerNip, context) {
        officerNip.ifBlank { OfficerAuthManager(context).getOfficerBadgeId() }
    }
    val scope = rememberCoroutineScope()
    val manager = remember(context) { JitupasnaManager.createDefault(context) }

    val damages by manager.observeDamages().collectAsStateWithLifecycle(initialValue = emptyList())
    val losses by manager.observeLosses().collectAsStateWithLifecycle(initialValue = emptyList())

    val canManage = remember(officerRole) { JitupasnaEvaluator.canManageJitupasna(officerRole) }
    val canVerify = remember(officerRole) { JitupasnaEvaluator.canVerifyDalaOrApproveR3p(officerRole) }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    val summary = remember(damages, losses) {
        JitupasnaEvaluator.computeGlobalSummary(
            damageItems = damages.map { Triple(it.sectorCode, it.damageValueRupiah, it.recoveryNeedRupiah to it.statusCode) },
            lossItems = losses.map { Triple(it.sectorCode, it.lossValueRupiah, it.statusCode) }
        )
    }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: 5 Sektor, 1: Damage, 2: Loss, 3: Dasar Hukum
    var selectedSectorFilter by rememberSaveable { mutableStateOf("ALL") }
    var isSyncing by remember { mutableStateOf(false) }

    val filteredDamages = remember(damages, selectedSectorFilter) {
        if (selectedSectorFilter == "ALL") damages else damages.filter { it.sectorCode == selectedSectorFilter }
    }
    val filteredLosses = remember(losses, selectedSectorFilter) {
        if (selectedSectorFilter == "ALL") losses else losses.filter { it.sectorCode == selectedSectorFilter }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(JtpBg)
            .testTag("panel_jitupasna_five_sector"),
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = JtpCard),
                border = BorderStroke(1.dp, JtpIndigo.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(JtpIndigo.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = "JITUPASNA 5 Sektor",
                                tint = JtpIndigo,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "JITUPASNA 5 SEKTOR PENUH",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Perka BNPB 15/2011 • Damage vs Loss • Perban 5/2017 (R3P)",
                                color = Color(0xFFA5B4FC),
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
                                        if (synced > 0) "Sinkron Cloud berhasil ($synced data)." else "Seluruh data JITUPASNA sudah mutakhir.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.testTag("btn_sync_jitupasna")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sinkron Cloud JITUPASNA",
                                tint = if (isSyncing) JtpAmber else JtpGreen
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JtpMetricBox(
                            label = "Kerusakan (Damage)",
                            value = JitupasnaEvaluator.formatRupiah(summary.totalDamageRupiah),
                            sub = "${summary.totalDamageItems} objek fisik",
                            accent = JtpRose,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        JtpMetricBox(
                            label = "Kerugian (Loss)",
                            value = JitupasnaEvaluator.formatRupiah(summary.totalLossRupiah),
                            sub = "${summary.totalLossItems} arus ekonomi",
                            accent = JtpAmber,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JtpMetricBox(
                            label = "Total Akibat (D + L)",
                            value = JitupasnaEvaluator.formatRupiah(summary.grandTotalRupiah),
                            sub = "Pemulihan: ${JitupasnaEvaluator.formatRupiah(summary.totalRecoveryNeedRupiah)}",
                            accent = JtpIndigo,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        JtpMetricBox(
                            label = "Verif DALA → R3P",
                            value = "${summary.verifiedPercent}%",
                            sub = "${summary.verifiedItemsCount}/${summary.totalDamageItems + summary.totalLossItems} item",
                            accent = JtpGreen,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val text = JitupasnaEvaluator.buildBnpbExportReportText(incidentName, summary)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Rekap JITUPASNA 5 Sektor Kab. Mukomuko")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(intent, "Kirim Rekap BNPB"))
                            },
                            border = BorderStroke(1.dp, JtpCyan),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_jitupasna_report")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = JtpCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor BNPB", fontSize = 11.sp, color = JtpCyan, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                val csv = JitupasnaEvaluator.buildBnpbCsvExport(summary)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_SUBJECT, "CSV JITUPASNA 5 Sektor Mukomuko")
                                    putExtra(Intent.EXTRA_TEXT, csv)
                                }
                                context.startActivity(Intent.createChooser(intent, "Bagikan CSV 5 Sektor"))
                            },
                            border = BorderStroke(1.dp, JtpIndigo),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_jitupasna_csv")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = JtpIndigo, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor CSV", fontSize = 11.sp, color = JtpIndigo, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Jembatan SSOT DALA
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = JtpCardSub),
                border = BorderStroke(1.dp, JtpBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "JEMBATAN BASELINE SSOT DALA (${incidentSummary.totalRumahRusak} Rumah Rusak)",
                        color = Color(0xFFA5B4FC),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "RB ${incidentSummary.houseHeavyDamaged} • RS ${incidentSummary.houseModerateDamaged} • RR ${incidentSummary.houseLightDamaged} di Kec. ${incidentSummary.primaryDistrict}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = canManage,
                            onClick = {
                                scope.launch {
                                    manager.seedPermukimanFromSsotDala(
                                        incidentId = incidentId,
                                        district = incidentSummary.primaryDistrict,
                                        houseHeavyDamaged = incidentSummary.houseHeavyDamaged,
                                        houseModerateDamaged = incidentSummary.houseModerateDamaged,
                                        houseLightDamaged = incidentSummary.houseLightDamaged,
                                        officerName = officerName,
                                        officerRole = officerRole,
                                        officerNip = effectiveNip,
                                        context = context
                                    ).onSuccess { count ->
                                        Toast.makeText(context, "$count tier rumah SSOT DALA ditarik ke Sektor Permukiman.", Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Gagal menarik baseline DALA.", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_seed_jitupasna_dala")
                        ) {
                            Text("Tarik Baseline DALA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        if (onOpenDalaModule != null) {
                            OutlinedButton(
                                onClick = onOpenDalaModule,
                                border = BorderStroke(1.dp, JtpIndigo),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_open_dala_from_jitupasna")
                            ) {
                                Text("Buka Form DALA", fontSize = 11.sp, color = Color(0xFFA5B4FC), fontWeight = FontWeight.Bold)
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
                    Triple(0, "5 Sektor", "tab_jitupasna_overview"),
                    Triple(1, "Damage (${damages.size})", "tab_jitupasna_damage"),
                    Triple(2, "Loss (${losses.size})", "tab_jitupasna_loss"),
                    Triple(3, "Dasar Hukum", "tab_jitupasna_legal")
                )
                tabs.forEach { (idx, label, tag) ->
                    FilterChip(
                        selected = activeSubTab == idx,
                        onClick = { activeSubTab = idx },
                        label = { Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = JtpIndigo.copy(alpha = 0.25f),
                            selectedLabelColor = Color.White,
                            containerColor = JtpCard,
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
                items(summary.sectorSummaries, key = { it.sector.code }) { secSummary ->
                    JitupasnaSectorOverviewCard(
                        sectorSummary = secSummary,
                        onInspectDamage = {
                            selectedSectorFilter = secSummary.sector.code
                            activeSubTab = 1
                        },
                        onInspectLoss = {
                            selectedSectorFilter = secSummary.sector.code
                            activeSubTab = 2
                        }
                    )
                }
            }

            1 -> {
                item {
                    JitupasnaSectorFilterRow(
                        selectedCode = selectedSectorFilter,
                        onSelect = { selectedSectorFilter = it }
                    )
                }
                item {
                    JitupasnaDamageInputCard(
                        canManage = canManage,
                        initialSector = if (selectedSectorFilter == "ALL") JitupasnaSector.PERMUKIMAN else JitupasnaSector.fromCode(selectedSectorFilter),
                        onSubmit = { sector, subSector, level, district, locationDetail, volume, unitLabel, unitCost, recoveryNeed, photoUri, notes ->
                            scope.launch {
                                manager.recordDamage(
                                    incidentId = incidentId,
                                    sector = sector,
                                    subSector = subSector,
                                    damageLevel = level,
                                    district = district,
                                    locationDetail = locationDetail,
                                    volume = volume,
                                    unitLabel = unitLabel,
                                    unitCostRupiah = unitCost,
                                    recoveryNeedRupiah = recoveryNeed,
                                    photoUri = photoUri,
                                    notes = notes,
                                    officerName = officerName,
                                    officerRole = officerRole,
                                    officerNip = effectiveNip,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Kerusakan (Damage) ${sector.shortLabel} tersimpan.", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal menyimpan Damage.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
                items(filteredDamages, key = { it.damageId }) { item ->
                    JitupasnaDamageItemCard(
                        item = item,
                        canVerify = canVerify,
                        onAdvanceStatus = { targetStatus ->
                            scope.launch {
                                manager.advanceDamageStatus(
                                    damageId = item.damageId,
                                    targetStatus = targetStatus,
                                    verifierName = officerName,
                                    verifierRole = officerRole,
                                    verifierNip = effectiveNip,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Status diperbarui: ${targetStatus.shortLabel}", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal memperbarui status.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            }

            2 -> {
                item {
                    JitupasnaSectorFilterRow(
                        selectedCode = selectedSectorFilter,
                        onSelect = { selectedSectorFilter = it }
                    )
                }
                item {
                    JitupasnaLossInputCard(
                        canManage = canManage,
                        initialSector = if (selectedSectorFilter == "ALL") JitupasnaSector.EKONOMI_PRODUKTIF else JitupasnaSector.fromCode(selectedSectorFilter),
                        onSubmit = { sector, lossType, district, affectedUnits, durationDays, dailyLoss, overrideTotal, notes ->
                            scope.launch {
                                manager.recordLoss(
                                    incidentId = incidentId,
                                    sector = sector,
                                    lossType = lossType,
                                    district = district,
                                    affectedUnitsOrHouseholds = affectedUnits,
                                    durationDays = durationDays,
                                    dailyLossRupiah = dailyLoss,
                                    overrideTotalLossRupiah = overrideTotal,
                                    notes = notes,
                                    officerName = officerName,
                                    officerRole = officerRole,
                                    officerNip = effectiveNip,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Kerugian (Loss) ${sector.shortLabel} tersimpan.", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal menyimpan Loss.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
                items(filteredLosses, key = { it.lossId }) { item ->
                    JitupasnaLossItemCard(
                        item = item,
                        canVerify = canVerify,
                        onAdvanceStatus = { targetStatus ->
                            scope.launch {
                                manager.advanceLossStatus(
                                    lossId = item.lossId,
                                    targetStatus = targetStatus,
                                    verifierName = officerName,
                                    verifierRole = officerRole,
                                    verifierNip = effectiveNip,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Status diperbarui: ${targetStatus.shortLabel}", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal memperbarui status.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            }

            3 -> {
                items(JitupasnaLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = JtpCard),
                        border = BorderStroke(1.dp, JtpBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = JtpIndigo, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(reg.regulationNumber, color = JtpIndigo, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(reg.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text(reg.keyProvision, color = Color(0xFFCBD5E1), fontSize = 11.sp, lineHeight = 15.sp)
                            Text("Implementasi: ${reg.operationalImpact}", color = JtpCyan, fontSize = 10.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JtpMetricBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = JtpCardSub,
        border = BorderStroke(1.dp, JtpBorder),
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
private fun JitupasnaSectorFilterRow(
    selectedCode: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = selectedCode == "ALL",
            onClick = { onSelect("ALL") },
            label = { Text("Semua Sektor", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
            colors = HudFilterChipDefaults.colors(accent = JtpCyan),
            border = HudFilterChipDefaults.border(selected = selectedCode == "ALL", accent = JtpCyan),
            modifier = Modifier.heightIn(min = 48.dp)
        )
        JitupasnaSector.entries.forEach { sector ->
            FilterChip(
                selected = selectedCode == sector.code,
                onClick = { onSelect(sector.code) },
                label = { Text(sector.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
                colors = HudFilterChipDefaults.colors(accent = JtpCyan),
                border = HudFilterChipDefaults.border(selected = selectedCode == sector.code, accent = JtpCyan),
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
    }
}

@Composable
private fun JitupasnaSectorOverviewCard(
    sectorSummary: JitupasnaSectorSummary,
    onInspectDamage: () -> Unit,
    onInspectLoss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = JtpCard),
        border = BorderStroke(1.dp, JtpBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sectorSummary.sector.displayLabel,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Total Akibat (D + L): ${JitupasnaEvaluator.formatRupiah(sectorSummary.combinedTotalRupiah)} • Pemulihan: ${JitupasnaEvaluator.formatRupiah(sectorSummary.recoveryNeedRupiah)}",
                        color = Color(0xFFA5B4FC),
                        fontSize = 10.5.sp
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JtpMetricBox(
                    label = "Damage (${sectorSummary.damageCount})",
                    value = JitupasnaEvaluator.formatRupiah(sectorSummary.damageTotalRupiah),
                    sub = "Terverif: ${sectorSummary.verifiedCount}",
                    accent = JtpRose,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                JtpMetricBox(
                    label = "Loss (${sectorSummary.lossCount})",
                    value = JitupasnaEvaluator.formatRupiah(sectorSummary.lossTotalRupiah),
                    sub = "Arus ekonomi",
                    accent = JtpAmber,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onInspectDamage,
                    border = BorderStroke(1.dp, JtpRose.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Kelola Damage", color = JtpRose, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onInspectLoss,
                    border = BorderStroke(1.dp, JtpAmber.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Kelola Loss", color = JtpAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
