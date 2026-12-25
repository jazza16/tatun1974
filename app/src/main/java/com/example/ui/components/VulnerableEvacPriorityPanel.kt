package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessible
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.VulnerableEvacPriorityEntity
import com.example.data.repository.VulnerableEvacPriorityManager
import com.example.model.EvacDataSource
import com.example.model.EvacHazardZone
import com.example.model.EvacPriorityTier
import com.example.model.EvacReadinessStatus
import com.example.model.MukomukoDistricts
import com.example.model.RoadAccessLevel
import com.example.model.VulnerableEvacLegalBasisCatalog
import com.example.model.VulnerableEvacPriorityEvaluator
import com.example.model.EvacVulnerableCategory
import kotlinx.coroutines.launch

private val VepBg = Color(0xFF09111E)
private val VepCard = Color(0xFF132033)
private val VepCardSub = Color(0xFF0F1929)
private val VepBorder = Color(0xFF334155)
private val VepRed = Color(0xFFEF4444)
private val VepOrange = Color(0xFFFB923C)
private val VepAmber = Color(0xFFFBBF24)
private val VepCyan = Color(0xFF38BDF8)
private val VepGreen = Color(0xFF22C55E)
private val VepRose = Color(0xFFF43F5E)

/**
 * Panel Tactical Dark HUD untuk **Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana (By-Name By-Address)**.
 * Patuh UU 24/2007 Ps. 55, Perka BNPB 14/2014, Perban 9/2023, UU 8/2016, PP 42/2020, & UU PDP 27/2022.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VulnerableEvacPriorityPanel(
    officerName: String,
    officerRole: String,
    onJumpToTab: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
    officerNip: String = ""
) {
    val context = LocalContext.current
    val effectiveOfficerNip = remember(officerNip, context) {
        officerNip.ifBlank { com.example.data.local.OfficerAuthManager(context).getOfficerBadgeId() }
    }
    val scope = rememberCoroutineScope()
    val manager = remember(context) { VulnerableEvacPriorityManager.createDefault(context) }

    val records by manager.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val canAccess = remember(officerRole) { VulnerableEvacPriorityEvaluator.canAccessBnba(officerRole) }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: Prioritas, 1: Input BNBA, 2: Rekap Desa, 3: Dasar Hukum
    var isMaskingEnabled by rememberSaveable { mutableStateOf(true) } // Default MASKED sesuai UU PDP!
    var selectedTierFilter by rememberSaveable { mutableStateOf("ALL") }
    var selectedZoneFilter by rememberSaveable { mutableStateOf("ALL") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSyncing by remember { mutableStateOf(false) }

    val p1Count = remember(records) { records.count { it.priorityTierCode == EvacPriorityTier.P1_MERAH.code } }
    val p2Count = remember(records) { records.count { it.priorityTierCode == EvacPriorityTier.P2_ORANYE.code } }
    val p3Count = remember(records) { records.count { it.priorityTierCode == EvacPriorityTier.P3_KUNING.code } }
    val medicalDeviceCount = remember(records) { records.count { it.needsMedicalDevice } }
    val ambulanceNeedCount = remember(records) { records.count { it.needsAmbulanceOrStretcher } }
    val boatNeedCount = remember(records) { records.count { it.needsRubberBoat } }
    val evacuatedSafeCount = remember(records) { records.count { it.evacStatusCode == EvacReadinessStatus.TEREVAKUASI_AMAN.code } }

    val filteredRecords = remember(records, selectedTierFilter, selectedZoneFilter, searchQuery, isMaskingEnabled) {
        val q = searchQuery.trim().lowercase()
        records.filter { rec ->
            val matchTier = selectedTierFilter == "ALL" || rec.priorityTierCode == selectedTierFilter
            val matchZone = selectedZoneFilter == "ALL" || rec.hazardZoneCode == selectedZoneFilter
            val matchQuery = q.isBlank() ||
                rec.villageName.lowercase().contains(q) ||
                rec.district.lowercase().contains(q) ||
                rec.maskedName.lowercase().contains(q) ||
                (!isMaskingEnabled && rec.fullName.lowercase().contains(q))
            matchTier && matchZone && matchQuery
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(VepBg)
            .testTag("panel_vulnerable_evac_priority"),
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Hero Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VepCard),
                border = BorderStroke(1.dp, VepRose.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(VepRose.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Accessible,
                                contentDescription = "Prioritas evakuasi warga rentan",
                                tint = VepRose,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PRIORITAS EVAKUASI WARGA RENTAN",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pra-Bencana BNBA • UU 24/2007 Ps. 55 • Perka 14/2014 • UU PDP 27/2022",
                                color = VepAmber,
                                fontSize = 10.sp,
                                lineHeight = 13.sp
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
                                        if (synced > 0) "Berhasil menyinkronkan $synced data prioritas ke Cloud." else "Seluruh data sudah mutakhir di perangkat/Cloud.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.testTag("btn_sync_vulnerable_evac")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sinkron Cloud",
                                tint = if (isSyncing) VepAmber else VepGreen
                            )
                        }
                    }

                    // Metrik ringkas 2x2
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VepMetricTile("P1 KRITIS (MERAH)", "$p1Count jiwa", VepRed, Modifier.weight(1f).fillMaxHeight())
                        VepMetricTile("P2 TINGGI (ORANYE)", "$p2Count jiwa", VepOrange, Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VepMetricTile("ALAT MEDIS / O2", "$medicalDeviceCount jiwa", VepCyan, Modifier.weight(1f).fillMaxHeight())
                        VepMetricTile("TEREVAKUASI AMAN", "$evacuatedSafeCount / ${records.size}", VepGreen, Modifier.weight(1f).fillMaxHeight())
                    }

                    // Bar Aksi Masking PDP & Share Non-PII
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { isMaskingEnabled = !isMaskingEnabled },
                            border = BorderStroke(1.dp, if (isMaskingEnabled) VepGreen else VepAmber),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_toggle_pdp_masking")
                        ) {
                            Icon(
                                imageVector = if (isMaskingEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = if (isMaskingEnabled) VepGreen else VepAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isMaskingEnabled) "Masking PDP: AKTIF" else "Detail BNBA Terbuka",
                                color = if (isMaskingEnabled) VepGreen else VepAmber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val text = VulnerableEvacPriorityEvaluator.buildNonPiiSummaryShareText(
                                    totalCount = records.size,
                                    p1Count = p1Count,
                                    p2Count = p2Count,
                                    p3Count = p3Count,
                                    medicalDeviceCount = medicalDeviceCount,
                                    ambulanceNeedCount = ambulanceNeedCount,
                                    boatNeedCount = boatNeedCount,
                                    evacuatedSafeCount = evacuatedSafeCount
                                )
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Bagikan Rekap Non-PII Evakuasi Rentan"))
                                }.onFailure {
                                    Toast.makeText(context, "Tidak ada aplikasi berbagi.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            border = BorderStroke(1.dp, VepCyan),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_non_pii_evac")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = VepCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Non-PII", color = VepCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Navigasi koordinasi cepat lintas modul terkait
                    if (onJumpToTab != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VepCrossJumpChip("Medis Posko (7)") { onJumpToTab(7) }
                            VepCrossJumpChip("Shelter (8)") { onJumpToTab(8) }
                            VepCrossJumpChip("RFL/Anak (17)") { onJumpToTab(17) }
                            VepCrossJumpChip("Huntara/GEDSI (19)") { onJumpToTab(19) }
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    0 to "Prioritas (${records.size})",
                    1 to "+ Input BNBA",
                    2 to "Rekap Desa",
                    3 to "Dasar Hukum"
                )
                tabs.forEach { (idx, label) ->
                    val selected = activeSubTab == idx
                    FilterChip(
                        selected = selected,
                        onClick = { activeSubTab = idx },
                        label = {
                            Text(
                                label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = VepCard,
                            selectedContainerColor = VepRose.copy(alpha = 0.25f),
                            labelColor = Color(0xFFCBD5E1),
                            selectedLabelColor = VepRose
                        ),
                        border = BorderStroke(1.dp, if (selected) VepRose else VepBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vep_subtab_$idx")
                    )
                }
            }
        }

        when (activeSubTab) {
            0 -> {
                // Filter & Search bar
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = VepCardSub),
                        border = BorderStroke(1.dp, VepBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Cari desa, kecamatan, atau inisial...", fontSize = 12.sp, color = Color(0xFF64748B)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VepCyan, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                colors = vepFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_search_vulnerable_evac")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val tierOpts = listOf(
                                    "ALL" to "Semua",
                                    EvacPriorityTier.P1_MERAH.code to "P1 Merah",
                                    EvacPriorityTier.P2_ORANYE.code to "P2 Oranye",
                                    EvacPriorityTier.P3_KUNING.code to "P3 Kuning"
                                )
                                tierOpts.forEach { (code, label) ->
                                    val selected = selectedTierFilter == code
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedTierFilter = code },
                                        label = { Text(label, fontSize = 10.5.sp, softWrap = false) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = VepCard,
                                            selectedContainerColor = VepCyan.copy(alpha = 0.22f),
                                            labelColor = Color(0xFFCBD5E1),
                                            selectedLabelColor = VepCyan
                                        ),
                                        border = BorderStroke(1.dp, if (selected) VepCyan else VepBorder),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val zoneOpts = listOf("ALL" to "Semua Zona") +
                                    EvacHazardZone.entries.map { it.code to it.label }
                                zoneOpts.forEach { (code, label) ->
                                    val selected = selectedZoneFilter == code
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedZoneFilter = code },
                                        label = { Text(label, fontSize = 10.sp, softWrap = false) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = VepCard,
                                            selectedContainerColor = VepAmber.copy(alpha = 0.2f),
                                            labelColor = Color(0xFF94A3B8),
                                            selectedLabelColor = VepAmber
                                        ),
                                        border = BorderStroke(1.dp, if (selected) VepAmber else VepBorder),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredRecords.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = VepCard),
                            border = BorderStroke(1.dp, VepBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Accessible, contentDescription = null, tint = VepCyan, modifier = Modifier.size(34.dp))
                                Text(
                                    text = if (records.isEmpty()) "Belum ada data prioritas evakuasi warga rentan." else "Tidak ada data sesuai filter.",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Gunakan tab '+ Input BNBA' bersama Perangkat Desa / Puskesmas untuk memetakan lansia lumpuh, pasien alat medis, dan warga zona merah sebelum bencana terjadi.",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                                if (canAccess) {
                                    Button(
                                        onClick = { activeSubTab = 1 },
                                        colors = ButtonDefaults.buttonColors(containerColor = VepRose),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Tambah Warga Rentan", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredRecords, key = { it.recordId }) { record ->
                        VulnerablePriorityRecordCard(
                            record = record,
                            isMaskingEnabled = isMaskingEnabled,
                            canManage = canAccess,
                            onStatusChange = { newStatus ->
                                scope.launch {
                                    manager.updateEvacStatus(record.recordId, newStatus, officerRole, context)
                                        .onSuccess {
                                            Toast.makeText(context, "Status diperbarui: ${newStatus.label}", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, it.message ?: "Gagal memperbarui status.", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            onVerify = {
                                scope.launch {
                                    manager.markVerifiedNow(record.recordId, officerName, officerRole, context, effectiveOfficerNip)
                                        .onSuccess {
                                            Toast.makeText(context, "Verifikasi ulang tercatat.", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, it.message ?: "Gagal memverifikasi.", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            onOpenMaps = {
                                val lat = record.latitude
                                val lng = record.longitude
                                if (lat != null && lng != null) {
                                    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(record.villageName)})")
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }.onFailure {
                                        Toast.makeText(context, "Aplikasi peta tidak tersedia.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            1 -> {
                item {
                    VulnerableEvacInputForm(
                        canManage = canAccess,
                        officerName = officerName,
                        officerNip = effectiveOfficerNip,
                        officerRole = officerRole,
                        manager = manager,
                        onSaved = { activeSubTab = 0 }
                    )
                }
            }

            2 -> {
                val grouped = records.groupBy { "${it.district} — ${it.villageName}" }.entries.sortedByDescending {
                    it.value.count { r -> r.priorityTierCode == EvacPriorityTier.P1_MERAH.code }
                }
                if (grouped.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = VepCard),
                            border = BorderStroke(1.dp, VepBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Belum ada rekap desa. Tambahkan data warga rentan terlebih dahulu.",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(grouped, key = { it.key }) { (areaLabel, list) ->
                        val p1 = list.count { it.priorityTierCode == EvacPriorityTier.P1_MERAH.code }
                        val p2 = list.count { it.priorityTierCode == EvacPriorityTier.P2_ORANYE.code }
                        val p3 = list.count { it.priorityTierCode == EvacPriorityTier.P3_KUNING.code }
                        val med = list.count { it.needsMedicalDevice }
                        val amb = list.count { it.needsAmbulanceOrStretcher }
                        val boat = list.count { it.needsRubberBoat }
                        val safe = list.count { it.evacStatusCode == EvacReadinessStatus.TEREVAKUASI_AMAN.code }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = VepCard),
                            border = BorderStroke(1.dp, if (p1 > 0) VepRed.copy(alpha = 0.55f) else VepBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(areaLabel, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text("${list.size} jiwa", color = VepCyan, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    VepTinyBadge("P1: $p1", VepRed)
                                    VepTinyBadge("P2: $p2", VepOrange)
                                    VepTinyBadge("P3: $p3", VepAmber)
                                    if (med > 0) VepTinyBadge("Alat Medis: $med", VepCyan)
                                    if (amb > 0) VepTinyBadge("Ambulans: $amb", VepRose)
                                    if (boat > 0) VepTinyBadge("Perahu: $boat", Color(0xFF60A5FA))
                                    VepTinyBadge("Aman: $safe/${list.size}", VepGreen)
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                items(VulnerableEvacLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = VepCard),
                        border = BorderStroke(1.dp, VepCyan.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = VepAmber, modifier = Modifier.size(16.dp))
                                Text(reg.regulationNumber, color = VepAmber, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(reg.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text(reg.keyProvision, color = Color(0xFFCBD5E1), fontSize = 11.sp, lineHeight = 15.sp)
                            Text("Dampak Sistem: ${reg.operationalImpact}", color = VepCyan, fontSize = 10.5.sp, lineHeight = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VulnerablePriorityRecordCard(
    record: VulnerableEvacPriorityEntity,
    isMaskingEnabled: Boolean,
    canManage: Boolean,
    onStatusChange: (EvacReadinessStatus) -> Unit,
    onVerify: () -> Unit,
    onOpenMaps: () -> Unit
) {
    val tier = EvacPriorityTier.fromCode(record.priorityTierCode)
    val category = EvacVulnerableCategory.fromCode(record.categoryCode)
    val zone = EvacHazardZone.fromCode(record.hazardZoneCode)
    val access = RoadAccessLevel.fromCode(record.roadAccessCode)
    val status = EvacReadinessStatus.fromCode(record.evacStatusCode)
    val source = EvacDataSource.fromCode(record.dataSourceCode)

    val accent = when (tier) {
        EvacPriorityTier.P1_MERAH -> VepRed
        EvacPriorityTier.P2_ORANYE -> VepOrange
        EvacPriorityTier.P3_KUNING -> VepAmber
    }
    val displayName = if (isMaskingEnabled) record.maskedName else record.fullName
    val displayAddress = if (isMaskingEnabled) {
        VulnerableEvacPriorityEvaluator.maskAddress(record.addressDetail, record.villageName, record.district)
    } else {
        "${record.addressDetail} — ${record.villageName}, Kec. ${record.district}"
    }
    val displayPhone = if (isMaskingEnabled) {
        VulnerableEvacPriorityEvaluator.maskPhone(record.caregiverPhone)
    } else {
        record.caregiverPhone.ifBlank { "-" }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = VepCard),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_vep_${record.recordId}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = accent.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, accent),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${tier.label} • ${record.priorityScore}",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (record.syncStatus == VulnerableEvacPriorityManager.STATUS_SENT_CLOUD) "Cloud" else "Lokal",
                    color = if (record.syncStatus == VulnerableEvacPriorityManager.STATUS_SENT_CLOUD) VepGreen else VepAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$displayName (${record.ageYears} th)",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${category.label} • ${zone.label}",
                    color = VepCyan,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = displayAddress,
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp
                )
                Text(
                    text = "Akses: ${access.label} • Pendamping: ${if (isMaskingEnabled) "Terlindung" else record.caregiverName.ifBlank { "-" }} ($displayPhone) • Sumber: ${source.label}",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp
                )
                AnimatedVisibility(visible = !isMaskingEnabled && record.medicalNotes.isNotBlank()) {
                    Text(
                        text = "Catatan Medis: ${record.medicalNotes}",
                        color = VepAmber,
                        fontSize = 10.5.sp
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (record.needsMedicalDevice) VepTinyBadge("Alat Medis/O2", VepCyan)
                if (record.needsAmbulanceOrStretcher) VepTinyBadge("Ambulans/Tandu", VepRose)
                if (record.needsWheelchair) VepTinyBadge("Kursi Roda", Color(0xFFA78BFA))
                if (record.needsSpecialEscort) VepTinyBadge("Pendamping Khusus", VepAmber)
                if (record.needsRubberBoat) VepTinyBadge("Perahu Karet", Color(0xFF60A5FA))
                if (record.livesAloneNoCaregiver) VepTinyBadge("Tinggal Sendiri", VepRed)
            }

            Text(
                text = "Status: ${status.label} • Verifikasi: ${VulnerableEvacPriorityEvaluator.formatTimestampWib(record.lastVerifiedAt)} (${record.recordedByRole})",
                color = when (status) {
                    EvacReadinessStatus.TEREVAKUASI_AMAN -> VepGreen
                    EvacReadinessStatus.DALAM_PENJEMPUTAN -> VepCyan
                    EvacReadinessStatus.PERLU_BANTUAN_MEDIS -> VepRed
                    else -> Color(0xFF94A3B8)
                },
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (canManage) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EvacReadinessStatus.entries.forEach { st ->
                        val active = status == st
                        OutlinedButton(
                            onClick = { onStatusChange(st) },
                            border = BorderStroke(1.dp, if (active) VepGreen else VepBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = st.label,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (active) VepGreen else Color(0xFFCBD5E1),
                                softWrap = false
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onVerify,
                        border = BorderStroke(1.dp, VepCyan),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = VepCyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Verifikasi", color = VepCyan, fontSize = 10.sp, softWrap = false)
                    }
                    if (!isMaskingEnabled && record.latitude != null && record.longitude != null) {
                        OutlinedButton(
                            onClick = onOpenMaps,
                            border = BorderStroke(1.dp, VepAmber),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, tint = VepAmber, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rute", color = VepAmber, fontSize = 10.sp, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun VulnerableEvacInputForm(
    canManage: Boolean,
    officerName: String,
    officerNip: String,
    officerRole: String,
    manager: VulnerableEvacPriorityManager,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by rememberSaveable { mutableStateOf("") }
    var ageText by rememberSaveable { mutableStateOf("65") }
    val districtNames = remember { MukomukoDistricts.list.map { it.name } }
    var selectedCategory by rememberSaveable { mutableStateOf(EvacVulnerableCategory.BEDRIDDEN_LUMPUH) }
    var selectedDistrict by rememberSaveable { mutableStateOf(districtNames.firstOrNull() ?: "Kota Mukomuko") }
    var villageName by rememberSaveable { mutableStateOf("") }
    var addressDetail by rememberSaveable { mutableStateOf("") }
    var latText by rememberSaveable { mutableStateOf("") }
    var lngText by rememberSaveable { mutableStateOf("") }
    var selectedZone by rememberSaveable { mutableStateOf(EvacHazardZone.TSUNAMI_MERAH) }
    var selectedAccess by rememberSaveable { mutableStateOf(RoadAccessLevel.RODA_4) }
    var needsMedicalDevice by rememberSaveable { mutableStateOf(false) }
    var needsAmbulance by rememberSaveable { mutableStateOf(true) }
    var needsWheelchair by rememberSaveable { mutableStateOf(false) }
    var needsSpecialEscort by rememberSaveable { mutableStateOf(false) }
    var needsRubberBoat by rememberSaveable { mutableStateOf(false) }
    var livesAlone by rememberSaveable { mutableStateOf(false) }
    var medicalNotes by rememberSaveable { mutableStateOf("") }
    var caregiverName by rememberSaveable { mutableStateOf("") }
    var caregiverPhone by rememberSaveable { mutableStateOf("") }
    var selectedSource by rememberSaveable { mutableStateOf(EvacDataSource.PERANGKAT_DESA) }
    var pdpConsent by rememberSaveable { mutableStateOf(false) }
    var districtExpanded by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val previewEval = VulnerableEvacPriorityEvaluator.evaluatePriority(
        category = selectedCategory,
        hazardZone = selectedZone,
        roadAccess = selectedAccess,
        needsMedicalDevice = needsMedicalDevice || selectedCategory == EvacVulnerableCategory.ALAT_MEDIS_KRITIS,
        needsAmbulanceOrStretcher = needsAmbulance || selectedCategory == EvacVulnerableCategory.BEDRIDDEN_LUMPUH,
        livesAloneNoCaregiver = livesAlone
    )
    val previewAccent = when (previewEval.tier) {
        EvacPriorityTier.P1_MERAH -> VepRed
        EvacPriorityTier.P2_ORANYE -> VepOrange
        EvacPriorityTier.P3_KUNING -> VepAmber
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = VepCard),
        border = BorderStroke(1.dp, previewAccent.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(previewAccent.copy(alpha = 0.16f))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Estimasi Otomatis: ${previewEval.tier.label}",
                        color = previewAccent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = previewEval.tier.dispatchWave,
                        color = Color(0xFFE2E8F0),
                        fontSize = 10.5.sp
                    )
                }
                Text(
                    text = "${previewEval.score}",
                    color = previewAccent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (!canManage) {
                Text(
                    text = "Akses baca terbatas: peran '$officerRole' tidak berwenang menambah data BNBA warga rentan.",
                    color = VepRed,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Nama Lengkap Warga*") },
                    singleLine = true,
                    colors = vepFieldColors(),
                    modifier = Modifier.weight(1f).testTag("input_vep_name")
                )
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Usia*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = vepFieldColors(),
                    modifier = Modifier.width(86.dp)
                )
            }

            Text("Kelompok Kerentanan", color = Color(0xFFCBD5E1), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EvacVulnerableCategory.entries.forEach { cat ->
                    val selected = selectedCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label, fontSize = 10.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = VepCardSub,
                            selectedContainerColor = VepRose.copy(alpha = 0.25f),
                            labelColor = Color(0xFFCBD5E1),
                            selectedLabelColor = VepRose
                        ),
                        border = BorderStroke(1.dp, if (selected) VepRose else VepBorder),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            ExposedDropdownMenuBox(
                expanded = districtExpanded,
                onExpandedChange = { districtExpanded = !districtExpanded }
            ) {
                OutlinedTextField(
                    value = selectedDistrict,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan (15 Kec. Mukomuko)") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
                    colors = vepFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = districtExpanded,
                    onDismissRequest = { districtExpanded = false }
                ) {
                    districtNames.forEach { dist ->
                        DropdownMenuItem(
                            text = { Text(dist) },
                            onClick = {
                                selectedDistrict = dist
                                districtExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = villageName,
                onValueChange = { villageName = it },
                label = { Text("Desa / Kelurahan*") },
                singleLine = true,
                colors = vepFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_vep_village")
            )
            OutlinedTextField(
                value = addressDetail,
                onValueChange = { addressDetail = it },
                label = { Text("RT/RW & Patokan Rumah Jemput*") },
                colors = vepFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_vep_address")
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text("Latitude (opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = vepFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = lngText,
                    onValueChange = { lngText = it },
                    label = { Text("Longitude (opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = vepFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Zona Bahaya KRB", color = Color(0xFFCBD5E1), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EvacHazardZone.entries.forEach { zone ->
                    val selected = selectedZone == zone
                    FilterChip(
                        selected = selected,
                        onClick = { selectedZone = zone },
                        label = { Text(zone.label, fontSize = 10.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = VepCardSub,
                            selectedContainerColor = VepAmber.copy(alpha = 0.22f),
                            labelColor = Color(0xFFCBD5E1),
                            selectedLabelColor = VepAmber
                        ),
                        border = BorderStroke(1.dp, if (selected) VepAmber else VepBorder),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Text("Akses Jalan Menuju Rumah", color = Color(0xFFCBD5E1), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RoadAccessLevel.entries.forEach { access ->
                    val selected = selectedAccess == access
                    FilterChip(
                        selected = selected,
                        onClick = { selectedAccess = access },
                        label = { Text(access.label, fontSize = 10.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = VepCardSub,
                            selectedContainerColor = VepCyan.copy(alpha = 0.22f),
                            labelColor = Color(0xFFCBD5E1),
                            selectedLabelColor = VepCyan
                        ),
                        border = BorderStroke(1.dp, if (selected) VepCyan else VepBorder),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Text("Kebutuhan Evakuasi Khusus TRC", color = Color(0xFFCBD5E1), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            VepCheckRow("Butuh Oksigen / Alat Medis / Listrik", needsMedicalDevice, onCheckedChange = { needsMedicalDevice = it })
            VepCheckRow("Butuh Ambulans / Tandu Evakuasi", needsAmbulance, onCheckedChange = { needsAmbulance = it })
            VepCheckRow("Butuh Kursi Roda / Alat Bantu Mobilitas", needsWheelchair, onCheckedChange = { needsWheelchair = it })
            VepCheckRow("Butuh Pendamping Khusus / Bahasa Isyarat", needsSpecialEscort, onCheckedChange = { needsSpecialEscort = it })
            VepCheckRow("Butuh Perahu Karet / Akses Air", needsRubberBoat, onCheckedChange = { needsRubberBoat = it })
            VepCheckRow("Tinggal Sendiri Tanpa Pendamping Harian", livesAlone, onCheckedChange = { livesAlone = it })

            OutlinedTextField(
                value = medicalNotes,
                onValueChange = { medicalNotes = it },
                label = { Text("Catatan Medis / Obat Wajib (Dirahasiakan UU PDP)") },
                colors = vepFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = caregiverName,
                    onValueChange = { caregiverName = it },
                    label = { Text("Nama Keluarga/Pendamping") },
                    singleLine = true,
                    colors = vepFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = caregiverPhone,
                    onValueChange = { caregiverPhone = it },
                    label = { Text("No. HP Pendamping") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = vepFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Sumber Pendataan", color = Color(0xFFCBD5E1), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EvacDataSource.entries.forEach { src ->
                    val selected = selectedSource == src
                    FilterChip(
                        selected = selected,
                        onClick = { selectedSource = src },
                        label = { Text(src.label, fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = VepCardSub,
                            selectedContainerColor = VepGreen.copy(alpha = 0.22f),
                            labelColor = Color(0xFFCBD5E1),
                            selectedLabelColor = VepGreen
                        ),
                        border = BorderStroke(1.dp, if (selected) VepGreen else VepBorder),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Surface(
                color = VepCardSub,
                border = BorderStroke(1.dp, if (pdpConsent) VepGreen else VepAmber),
                shape = RoundedCornerShape(10.dp)
            ) {
                VepCheckRow(
                    label = "Persetujuan UU PDP 27/2022: Warga/keluarga telah menyetujui pendataan khusus penyelamatan & data hanya dibuka bagi petugas resmi berwenang.",
                    checked = pdpConsent,
                    onCheckedChange = { pdpConsent = it },
                    modifier = Modifier.padding(6.dp).testTag("chk_vep_pdp_consent")
                )
            }

            Button(
                onClick = {
                    if (isSaving) return@Button
                    val age = ageText.toIntOrNull() ?: -1
                    val lat = latText.trim().takeIf { it.isNotBlank() }?.toDoubleOrNull()
                    val lng = lngText.trim().takeIf { it.isNotBlank() }?.toDoubleOrNull()
                    isSaving = true
                    scope.launch {
                        manager.saveRecord(
                            fullName = fullName,
                            ageYears = age,
                            category = selectedCategory,
                            district = selectedDistrict,
                            villageName = villageName,
                            addressDetail = addressDetail,
                            latitude = lat,
                            longitude = lng,
                            hazardZone = selectedZone,
                            roadAccess = selectedAccess,
                            needsMedicalDevice = needsMedicalDevice,
                            needsAmbulanceOrStretcher = needsAmbulance,
                            needsWheelchair = needsWheelchair,
                            needsSpecialEscort = needsSpecialEscort,
                            needsRubberBoat = needsRubberBoat,
                            livesAloneNoCaregiver = livesAlone,
                            medicalNotes = medicalNotes,
                            caregiverName = caregiverName,
                            caregiverPhone = caregiverPhone,
                            dataSource = selectedSource,
                            pdpConsentConfirmed = pdpConsent,
                            officerName = officerName,
                            officerRole = officerRole,
                            context = context,
                            officerNip = officerNip
                        ).onSuccess { saved ->
                            Toast.makeText(
                                context,
                                "Tersimpan: ${saved.maskedName} (${EvacPriorityTier.fromCode(saved.priorityTierCode).label})",
                                Toast.LENGTH_LONG
                            ).show()
                            fullName = ""
                            villageName = ""
                            addressDetail = ""
                            latText = ""
                            lngText = ""
                            medicalNotes = ""
                            caregiverName = ""
                            caregiverPhone = ""
                            pdpConsent = false
                            isSaving = false
                            onSaved()
                        }.onFailure { err ->
                            isSaving = false
                            Toast.makeText(context, err.message ?: "Gagal menyimpan data.", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                enabled = canManage && !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = VepRose),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_save_vulnerable_evac")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isSaving) "Menyimpan..." else "Simpan Data Prioritas Evakuasi", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun VepMetricTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = VepCardSub,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = accent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun VepTinyBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(text, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

@Composable
private fun VepCrossJumpChip(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, VepCyan.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Text(label, color = VepCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, softWrap = false)
    }
}

@Composable
private fun VepCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = VepGreen, uncheckedColor = Color(0xFF64748B))
        )
        Text(label, color = Color(0xFFE2E8F0), fontSize = 11.5.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun vepFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VepCyan,
    unfocusedBorderColor = VepBorder,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = VepCyan,
    unfocusedLabelColor = Color(0xFF94A3B8),
    cursorColor = VepCyan
)
