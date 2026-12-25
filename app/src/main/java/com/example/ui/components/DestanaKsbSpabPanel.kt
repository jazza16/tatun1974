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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CommunityDrillLogEntity
import com.example.data.local.DestanaAssessmentEntity
import com.example.data.local.KsbSpabUnitEntity
import com.example.data.repository.DestanaKsbSpabManager
import com.example.model.CommunityProgramType
import com.example.model.DestanaIndicatorCatalog
import com.example.model.DestanaIndicatorCategory
import com.example.model.DestanaKsbSpabEvaluator
import com.example.model.DestanaKsbSpabLegalBasisCatalog
import com.example.model.DestanaTier
import com.example.model.DrillStatus
import com.example.model.MukomukoDistricts
import kotlinx.coroutines.launch

private val DksBg = Color(0xFF09111E)
private val DksCard = Color(0xFF132033)
private val DksBorder = Color(0xFF334155)
private val DksTeal = Color(0xFF14B8A6)
private val DksCyan = Color(0xFF38BDF8)
private val DksGreen = Color(0xFF22C55E)
private val DksAmber = Color(0xFFFBBF24)
private val DksOrange = Color(0xFFFB923C)

/**
 * Panel Tactical Dark HUD untuk **Manajemen Operasional Destana (20 Indikator Perka BNPB 1/2012),
 * Kampung Siaga Bencana (KSB — Permensos 128/2011) & Satuan Pendidikan Aman Bencana (SPAB — Permendikbud 33/2019)**.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DestanaKsbSpabPanel(
    officerName: String,
    officerRole: String,
    modifier: Modifier = Modifier,
    officerNip: String = ""
) {
    val context = LocalContext.current
    val effectiveOfficerNip = remember(officerNip, context) {
        officerNip.ifBlank { com.example.data.local.OfficerAuthManager(context).getOfficerBadgeId() }
    }
    val scope = rememberCoroutineScope()
    val manager = remember(context) { DestanaKsbSpabManager.createDefault(context) }

    val destanaList by manager.observeDestanaAssessments().collectAsStateWithLifecycle(initialValue = emptyList())
    val units by manager.observeKsbSpabUnits().collectAsStateWithLifecycle(initialValue = emptyList())
    val drills by manager.observeDrillLogs().collectAsStateWithLifecycle(initialValue = emptyList())

    val canManage = remember(officerRole) { DestanaKsbSpabEvaluator.canManageCommunityResilience(officerRole) }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: Destana, 1: KSB & SPAB, 2: Gladi, 3: Dasar Hukum
    var isSyncing by remember { mutableStateOf(false) }

    val pratamaCount = remember(destanaList) { destanaList.count { it.tierCode == DestanaTier.PRATAMA.code } }
    val madyaCount = remember(destanaList) { destanaList.count { it.tierCode == DestanaTier.MADYA.code } }
    val utamaCount = remember(destanaList) { destanaList.count { it.tierCode == DestanaTier.UTAMA.code } }
    val totalVolunteers = remember(destanaList) { destanaList.sumOf { it.volunteerCount } }
    val ksbUnits = remember(units) { units.filter { it.programTypeCode == CommunityProgramType.KSB.code } }
    val spabUnits = remember(units) { units.filter { it.programTypeCode == CommunityProgramType.SPAB.code } }
    val ksbBarnCount = remember(ksbUnits) { ksbUnits.count { it.hasEmergencyBarnOrKit } }
    val spabFullCount = remember(spabUnits) {
        spabUnits.count { it.pilar1SafeFacility && it.pilar2DisasterMgmt && it.pilar3RiskEducation }
    }
    val drillDoneCount = remember(drills) { drills.count { it.statusCode == DrillStatus.SELESAI_TERVERIFIKASI.code } }
    val drillSchedCount = remember(drills) { drills.count { it.statusCode == DrillStatus.DIJADWALKAN.code } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(DksBg)
            .testTag("panel_destana_ksb_spab"),
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DksCard),
                border = BorderStroke(1.dp, DksTeal.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = DksTeal.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Shield, contentDescription = "Destana KSB dan SPAB", tint = DksTeal, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DESTANA, KSB & SPAB",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Perka BNPB 1/2012 • SNI 8357 • Permensos 128/2011 • Permendikbud 33/2019",
                                color = DksTeal,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                if (!isSyncing) {
                                    isSyncing = true
                                    scope.launch {
                                        val synced = runCatching { manager.syncPendingToFirestore() }.getOrDefault(0)
                                        isSyncing = false
                                        Toast.makeText(context, "Sinkron cloud Destana/KSB/SPAB: $synced data terkirim.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("btn_destana_sync")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "Sinkronisasi ke cloud", tint = DksCyan, modifier = Modifier.size(22.dp))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DksMetricTile("DESTANA", "${destanaList.size} Desa", "U:$utamaCount M:$madyaCount P:$pratamaCount", DksTeal, Modifier.weight(1f).fillMaxHeight())
                        DksMetricTile("KSB", "${ksbUnits.size} Unit", "Lumbung: $ksbBarnCount", DksOrange, Modifier.weight(1f).fillMaxHeight())
                        DksMetricTile("SPAB", "${spabUnits.size} Sekolah", "3 Pilar: $spabFullCount", DksCyan, Modifier.weight(1f).fillMaxHeight())
                        DksMetricTile("GLADI", "$drillDoneCount BA", "Jadwal: $drillSchedCount", DksGreen, Modifier.weight(1f).fillMaxHeight())
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (canManage) "Akses Petugas Aktif • Terhubung ke Laporan Harian Pusdalops" else "Mode Baca (RBAC)",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.5.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                val text = DestanaKsbSpabEvaluator.buildNonPiiSummaryShareText(
                                    destanaCount = destanaList.size,
                                    pratamaCount = pratamaCount,
                                    madyaCount = madyaCount,
                                    utamaCount = utamaCount,
                                    totalVolunteers = totalVolunteers,
                                    ksbCount = ksbUnits.size,
                                    ksbWithBarnCount = ksbBarnCount,
                                    spabCount = spabUnits.size,
                                    spabFullPillarCount = spabFullCount,
                                    drillCompletedCount = drillDoneCount,
                                    drillScheduledCount = drillSchedCount
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(intent, "Bagikan Ringkasan Destana/KSB/SPAB"))
                            },
                            border = BorderStroke(1.dp, DksCyan.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_destana_share")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Bagikan ringkasan non-PII", tint = DksCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", color = DksCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    0 to "Destana (20 Ind.)",
                    1 to "KSB & SPAB",
                    2 to "Jadwal & Gladi",
                    3 to "Dasar Hukum"
                )
                tabs.forEach { (idx, label) ->
                    val selected = activeSubTab == idx
                    FilterChip(
                        selected = selected,
                        onClick = { activeSubTab = idx },
                        label = { Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = DksCard,
                            selectedContainerColor = DksTeal.copy(alpha = 0.22f),
                            labelColor = Color(0xFFCBD5E1),
                            selectedLabelColor = DksTeal
                        ),
                        border = BorderStroke(1.dp, if (selected) DksTeal else DksBorder),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_destana_tab_$idx")
                    )
                }
            }
        }

        when (activeSubTab) {
            0 -> {
                if (canManage) {
                    item {
                        DestanaAssessmentFormCard(
                            officerName = officerName,
                            officerNip = effectiveOfficerNip,
                            officerRole = officerRole,
                            manager = manager
                        )
                    }
                }
                if (destanaList.isEmpty()) {
                    item { DksEmptyHint("Belum ada asesmen Destana tersimpan. Isi 20 indikator Perka BNPB 1/2012 di atas.") }
                } else {
                    items(destanaList, key = { it.assessmentId }) { item ->
                        DestanaAssessmentRowCard(item)
                    }
                }
            }

            1 -> {
                if (canManage) {
                    item {
                        KsbSpabUnitFormCard(
                            officerName = officerName,
                            officerNip = effectiveOfficerNip,
                            officerRole = officerRole,
                            manager = manager
                        )
                    }
                }
                if (units.isEmpty()) {
                    item { DksEmptyHint("Belum ada unit KSB atau sekolah SPAB terdaftar.") }
                } else {
                    items(units, key = { it.unitId }) { unit ->
                        KsbSpabUnitRowCard(unit)
                    }
                }
            }

            2 -> {
                if (canManage) {
                    item {
                        CommunityDrillFormCard(
                            officerName = officerName,
                            officerNip = effectiveOfficerNip,
                            officerRole = officerRole,
                            manager = manager
                        )
                    }
                }
                if (drills.isEmpty()) {
                    item { DksEmptyHint("Belum ada jadwal atau berita acara gladi evakuasi.") }
                } else {
                    items(drills, key = { it.drillId }) { drill ->
                        CommunityDrillRowCard(
                            drill = drill,
                            canManage = canManage,
                            onMarkCompleted = {
                                scope.launch {
                                    manager.updateDrillStatus(drill.drillId, DrillStatus.SELESAI_TERVERIFIKASI, officerRole, context)
                                        .onSuccess { Toast.makeText(context, "Status gladi ditandai Selesai / BA.", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                }
                            }
                        )
                    }
                }
            }

            else -> {
                items(DestanaKsbSpabLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DksCard),
                        border = BorderStroke(1.dp, DksBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = DksAmber, modifier = Modifier.size(16.dp))
                                Text(reg.regulationNumber, color = DksAmber, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(reg.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(reg.keyProvision, color = Color(0xFFCBD5E1), fontSize = 11.5.sp, lineHeight = 16.sp)
                            Text("Penerapan: ${reg.operationalImpact}", color = DksTeal, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DestanaAssessmentFormCard(
    officerName: String,
    officerNip: String,
    officerRole: String,
    manager: DestanaKsbSpabManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val districts = remember { MukomukoDistricts.list.map { it.name } }

    var expandedDistrict by remember { mutableStateOf(false) }
    var district by rememberSaveable { mutableStateOf(districts.firstOrNull() ?: "Kota Mukomuko") }
    var villageName by rememberSaveable { mutableStateOf("") }
    var skNumber by rememberSaveable { mutableStateOf("") }
    var volunteerText by rememberSaveable { mutableStateOf("20") }
    var femaleVolText by rememberSaveable { mutableStateOf("8") }
    var assemblyText by rememberSaveable { mutableStateOf("2") }
    var signageText by rememberSaveable { mutableStateOf("6") }
    var notes by rememberSaveable { mutableStateOf("") }
    var showIndicators by rememberSaveable { mutableStateOf(true) }

    val scores = remember {
        mutableStateListOf<Int>().apply { addAll(DestanaKsbSpabEvaluator.defaultScores()) }
    }
    val evaluation = DestanaKsbSpabEvaluator.evaluateDestana(scores.toList())
    val tierColor = when (evaluation.tier) {
        DestanaTier.UTAMA -> DksGreen
        DestanaTier.MADYA -> DksCyan
        DestanaTier.PRATAMA -> DksAmber
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DksCard),
        border = BorderStroke(1.dp, DksTeal.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Penilaian Destana (20 Indikator Perka 1/2012)", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)

            Surface(
                color = tierColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, tierColor.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${evaluation.tier.label} (${evaluation.tier.rangeLabel})",
                            color = tierColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Skor ${evaluation.totalScore}/60",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (evaluation.percent / 100f).coerceIn(0f, 1f) },
                        color = tierColor,
                        trackColor = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = if (evaluation.weakIndicatorNumbers.isEmpty()) "Seluruh indikator sudah minimal Berkembang (≥2)."
                        else "Prioritas perbaikan (skor 1): #${evaluation.weakIndicatorNumbers.joinToString(", #")}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 10.5.sp
                    )
                }
            }

            ExposedDropdownMenuBox(
                expanded = expandedDistrict,
                onExpandedChange = { expandedDistrict = !expandedDistrict }
            ) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDistrict) },
                    colors = dksTextFieldColors(),
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = expandedDistrict, onDismissRequest = { expandedDistrict = false }) {
                    districts.forEach { name ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = { district = name; expandedDistrict = false }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = villageName,
                onValueChange = { villageName = it },
                label = { Text("Nama Desa / Kelurahan *") },
                singleLine = true,
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_destana_village")
            )
            OutlinedTextField(
                value = skNumber,
                onValueChange = { skNumber = it },
                label = { Text("Nomor SK / Perdes Destana (opsional)") },
                singleLine = true,
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = volunteerText,
                    onValueChange = { volunteerText = it.filter(Char::isDigit) },
                    label = { Text("Relawan") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = dksTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = femaleVolText,
                    onValueChange = { femaleVolText = it.filter(Char::isDigit) },
                    label = { Text("Perempuan") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = dksTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = assemblyText,
                    onValueChange = { assemblyText = it.filter(Char::isDigit) },
                    label = { Text("Titik Kumpul") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = dksTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = signageText,
                    onValueChange = { signageText = it.filter(Char::isDigit) },
                    label = { Text("Rambu Jalur") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = dksTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedButton(
                onClick = { showIndicators = !showIndicators },
                border = BorderStroke(1.dp, DksBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(
                    if (showIndicators) "Sembunyikan 20 Indikator Penilaian" else "Tampilkan 20 Indikator Penilaian (Skor ${evaluation.totalScore}/60)",
                    color = DksCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (showIndicators) {
                Text(
                    "Skor: 1 = Belum/Rintisan • 2 = Berkembang • 3 = Melembaga/Optimal",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp
                )
                DestanaIndicatorCategory.entries.forEach { cat ->
                    val itemsInCat = DestanaIndicatorCatalog.TWENTY_INDICATORS.filter { it.category == cat }
                    Text(cat.label, color = DksAmber, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    itemsInCat.forEach { ind ->
                        val idx = ind.number - 1
                        val currentScore = scores[idx]
                        Surface(
                            color = Color(0xFF0E1828),
                            border = BorderStroke(1.dp, DksBorder.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${ind.number}. ${ind.shortTitle}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(ind.criteriaHint, color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(1 to "1 Rintisan", 2 to "2 Berkembang", 3 to "3 Optimal").forEach { (valScore, lbl) ->
                                        val selected = currentScore == valScore
                                        FilterChip(
                                            selected = selected,
                                            onClick = { scores[idx] = valScore },
                                            label = { Text(lbl, fontSize = 11.sp, softWrap = false) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = DksCard,
                                                selectedContainerColor = when (valScore) {
                                                    3 -> DksGreen.copy(alpha = 0.25f)
                                                    2 -> DksCyan.copy(alpha = 0.25f)
                                                    else -> DksAmber.copy(alpha = 0.22f)
                                                },
                                                labelColor = Color(0xFFCBD5E1),
                                                selectedLabelColor = Color.White
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Tindak Lanjut / Dana Desa") },
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    scope.launch {
                        manager.saveDestanaAssessment(
                            villageName = villageName,
                            district = district,
                            skDestanaNumber = skNumber,
                            indicatorScores = scores.toList(),
                            volunteerCount = volunteerText.toIntOrNull() ?: 0,
                            femaleVolunteerCount = femaleVolText.toIntOrNull() ?: 0,
                            assemblyPointCount = assemblyText.toIntOrNull() ?: 0,
                            signageCount = signageText.toIntOrNull() ?: 0,
                            notes = notes,
                            officerName = officerName,
                            officerRole = officerRole,
                            context = context,
                            officerNip = officerNip
                        ).onSuccess {
                            villageName = ""; skNumber = ""; notes = ""
                            Toast.makeText(context, "Asesmen Destana tersimpan (${it.totalScore}/60 • ${it.tierCode}).", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, it.message, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DksTeal, contentColor = Color(0xFF042F2E)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_destana")
            ) {
                Text("Simpan Asesmen Destana (${evaluation.totalScore}/60)", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KsbSpabUnitFormCard(
    officerName: String,
    officerNip: String,
    officerRole: String,
    manager: DestanaKsbSpabManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val districts = remember { MukomukoDistricts.list.map { it.name } }

    var programType by rememberSaveable { mutableStateOf(CommunityProgramType.KSB.code) }
    var unitName by rememberSaveable { mutableStateOf("") }
    var expandedDistrict by remember { mutableStateOf(false) }
    var district by rememberSaveable { mutableStateOf(districts.firstOrNull() ?: "Kota Mukomuko") }
    var villageName by rememberSaveable { mutableStateOf("") }
    var membersText by rememberSaveable { mutableStateOf("25") }
    var femaleText by rememberSaveable { mutableStateOf("10") }
    var hasBarnOrKit by rememberSaveable { mutableStateOf(true) }
    var pilar1 by rememberSaveable { mutableStateOf(true) }
    var pilar2 by rememberSaveable { mutableStateOf(true) }
    var pilar3 by rememberSaveable { mutableStateOf(false) }
    var assemblyDesc by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    val isSpab = programType == CommunityProgramType.SPAB.code

    Card(
        colors = CardDefaults.cardColors(containerColor = DksCard),
        border = BorderStroke(1.dp, (if (isSpab) DksCyan else DksOrange).copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Registrasi Unit KSB & SPAB", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(CommunityProgramType.KSB, CommunityProgramType.SPAB).forEach { type ->
                    val selected = programType == type.code
                    FilterChip(
                        selected = selected,
                        onClick = { programType = type.code },
                        label = { Text(type.label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        leadingIcon = {
                            Icon(
                                if (type == CommunityProgramType.SPAB) Icons.Default.School else Icons.Default.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = HudFilterChipDefaults.colors(accent = if (type == CommunityProgramType.SPAB) DksCyan else DksOrange),
                        border = HudFilterChipDefaults.border(selected = selected, accent = if (type == CommunityProgramType.SPAB) DksCyan else DksOrange),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = unitName,
                onValueChange = { unitName = it },
                label = { Text(if (isSpab) "Nama Sekolah / Madrasah *" else "Nama KSB *") },
                singleLine = true,
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_ksb_spab_name")
            )

            ExposedDropdownMenuBox(expanded = expandedDistrict, onExpandedChange = { expandedDistrict = !expandedDistrict }) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDistrict) },
                    colors = dksTextFieldColors(),
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = expandedDistrict, onDismissRequest = { expandedDistrict = false }) {
                    districts.forEach { name ->
                        DropdownMenuItem(text = { Text(name) }, onClick = { district = name; expandedDistrict = false })
                    }
                }
            }

            OutlinedTextField(
                value = villageName,
                onValueChange = { villageName = it },
                label = { Text("Desa / Kelurahan") },
                singleLine = true,
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = membersText,
                    onValueChange = { membersText = it.filter(Char::isDigit) },
                    label = { Text(if (isSpab) "Tim Siaga/Guru" else "Anggota KSB") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = dksTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = femaleText,
                    onValueChange = { femaleText = it.filter(Char::isDigit) },
                    label = { Text("Perempuan") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = dksTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            DksCheckRow(
                checked = hasBarnOrKit,
                onCheckedChange = { hasBarnOrKit = it },
                label = if (isSpab) "Tersedia Tas Siaga / Perlengkapan P3K Sekolah" else "Tersedia Lumbung Sosial / Gardu Sosial KSB"
            )

            if (isSpab) {
                Text("3 Pilar SPAB (Permendikbud No. 33/2019)", color = DksCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                DksCheckRow(pilar1, { pilar1 = it }, "Pilar 1: Fasilitas Sekolah Aman")
                DksCheckRow(pilar2, { pilar2 = it }, "Pilar 2: Manajemen Bencana Sekolah & SOP")
                DksCheckRow(pilar3, { pilar3 = it }, "Pilar 3: Pendidikan Pencegahan & PRB")
            }

            OutlinedTextField(
                value = assemblyDesc,
                onValueChange = { assemblyDesc = it },
                label = { Text("Titik Kumpul & Jalur Evakuasi Mikro") },
                singleLine = true,
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Koordinasi Dinsos/Disdik") },
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    scope.launch {
                        manager.saveKsbSpabUnit(
                            programType = CommunityProgramType.fromCode(programType),
                            unitName = unitName,
                            district = district,
                            villageName = villageName,
                            activeMembersCount = membersText.toIntOrNull() ?: 0,
                            femaleMembersCount = femaleText.toIntOrNull() ?: 0,
                            hasEmergencyBarnOrKit = hasBarnOrKit,
                            pilar1SafeFacility = if (isSpab) pilar1 else false,
                            pilar2DisasterMgmt = if (isSpab) pilar2 else false,
                            pilar3RiskEducation = if (isSpab) pilar3 else false,
                            assemblyPointDesc = assemblyDesc,
                            notes = notes,
                            officerName = officerName,
                            officerRole = officerRole,
                            context = context,
                            officerNip = officerNip
                        ).onSuccess {
                            unitName = ""; assemblyDesc = ""; notes = ""
                            Toast.makeText(context, "Unit ${it.programTypeCode} tersimpan.", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, it.message, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = if (isSpab) DksCyan else DksOrange, contentColor = Color(0xFF0F172A)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_ksb_spab")
            ) {
                Text("Simpan Data ${if (isSpab) "SPAB" else "KSB"}", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommunityDrillFormCard(
    officerName: String,
    officerNip: String,
    officerRole: String,
    manager: DestanaKsbSpabManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val districts = remember { MukomukoDistricts.list.map { it.name } }

    var programType by rememberSaveable { mutableStateOf(CommunityProgramType.DESTANA.code) }
    var locationName by rememberSaveable { mutableStateOf("") }
    var expandedDistrict by remember { mutableStateOf(false) }
    var district by rememberSaveable { mutableStateOf(districts.firstOrNull() ?: "Kota Mukomuko") }
    var hazardScenario by rememberSaveable { mutableStateOf("Gempa Bumi & Evakuasi") }
    var dateLabel by rememberSaveable { mutableStateOf("") }
    var participantsText by rememberSaveable { mutableStateOf("100") }
    var minutesText by rememberSaveable { mutableStateOf("12") }
    var status by rememberSaveable { mutableStateOf(DrillStatus.DIJADWALKAN.code) }
    var baSummary by rememberSaveable { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = DksCard),
        border = BorderStroke(1.dp, DksGreen.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Jadwal & Berita Acara Gladi Evakuasi", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CommunityProgramType.entries.forEach { t ->
                    FilterChip(
                        selected = programType == t.code,
                        onClick = { programType = t.code },
                        label = { Text(t.label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                        colors = HudFilterChipDefaults.colors(accent = DksGreen),
                        border = HudFilterChipDefaults.border(selected = programType == t.code, accent = DksGreen),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = locationName,
                onValueChange = { locationName = it },
                label = { Text("Desa / KSB / Nama Sekolah *") },
                singleLine = true,
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("input_drill_location")
            )

            ExposedDropdownMenuBox(expanded = expandedDistrict, onExpandedChange = { expandedDistrict = !expandedDistrict }) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDistrict) },
                    colors = dksTextFieldColors(),
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = expandedDistrict, onDismissRequest = { expandedDistrict = false }) {
                    districts.forEach { name ->
                        DropdownMenuItem(text = { Text(name) }, onClick = { district = name; expandedDistrict = false })
                    }
                }
            }

            OutlinedTextField(
                value = hazardScenario,
                onValueChange = { hazardScenario = it },
                label = { Text("Skenario Ancaman (Gempa/Tsunami/Banjir/Longsor)") },
                singleLine = true,
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = dateLabel,
                onValueChange = { dateLabel = it },
                label = { Text("Tanggal Pelaksanaan (cth: 22/12/2026)") },
                singleLine = true,
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = participantsText,
                    onValueChange = { participantsText = it.filter(Char::isDigit) },
                    label = { Text("Peserta") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = dksTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter(Char::isDigit) },
                    label = { Text("Evakuasi (mnt)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = dksTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DrillStatus.entries.forEach { s ->
                    FilterChip(
                        selected = status == s.code,
                        onClick = { status = s.code },
                        label = { Text(s.label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                        colors = HudFilterChipDefaults.colors(accent = DksGreen),
                        border = HudFilterChipDefaults.border(selected = status == s.code, accent = DksGreen),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = baSummary,
                onValueChange = { baSummary = it },
                label = { Text("Ringkasan Berita Acara / Evaluasi Gladi") },
                colors = dksTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    scope.launch {
                        manager.saveDrillLog(
                            programType = CommunityProgramType.fromCode(programType),
                            locationName = locationName,
                            district = district,
                            hazardScenario = hazardScenario,
                            drillDateLabel = dateLabel,
                            participantsCount = participantsText.toIntOrNull() ?: 0,
                            evacuationMinutes = minutesText.toIntOrNull() ?: 0,
                            status = DrillStatus.fromCode(status),
                            reportMinutesSummary = baSummary,
                            officerName = officerName,
                            officerRole = officerRole,
                            context = context,
                            officerNip = officerNip
                        ).onSuccess {
                            locationName = ""; baSummary = ""
                            Toast.makeText(context, "Jadwal/BA gladi tersimpan.", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, it.message, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DksGreen, contentColor = Color(0xFF052E16)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_drill")
            ) {
                Text("Simpan Jadwal / BA Gladi", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun DestanaAssessmentRowCard(item: DestanaAssessmentEntity) {
    val tier = DestanaTier.fromCode(item.tierCode)
    val accent = when (tier) {
        DestanaTier.UTAMA -> DksGreen
        DestanaTier.MADYA -> DksCyan
        DestanaTier.PRATAMA -> DksAmber
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = DksCard),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${item.villageName} • ${item.district}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Surface(color = accent.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                    Text("${tier.code} ${item.totalScore}/60", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            Text(
                "Relawan: ${item.volunteerCount} (Perempuan: ${item.femaleVolunteerCount}) • Titik Kumpul: ${item.assemblyPointCount} • Rambu: ${item.signageCount}",
                color = Color(0xFFCBD5E1), fontSize = 11.5.sp
            )
            if (item.skDestanaNumber.isNotBlank()) {
                Text("SK/Perdes: ${item.skDestanaNumber}", color = DksTeal, fontSize = 11.sp)
            }
            if (item.notes.isNotBlank()) {
                Text(item.notes, color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
            Text("Sync: ${item.syncStatus} • ${item.recordedByName}", color = Color(0xFF64748B), fontSize = 10.sp)
        }
    }
}

@Composable
private fun KsbSpabUnitRowCard(unit: KsbSpabUnitEntity) {
    val isSpab = unit.programTypeCode == CommunityProgramType.SPAB.code
    val accent = if (isSpab) DksCyan else DksOrange
    val (pilarCount, pilarLabel) = DestanaKsbSpabEvaluator.evaluateSpabReadiness(
        unit.pilar1SafeFacility, unit.pilar2DisasterMgmt, unit.pilar3RiskEducation
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = DksCard),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(unit.unitName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Surface(color = accent.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        if (isSpab) "SPAB • $pilarCount/3 Pilar" else "KSB",
                        color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text("${unit.villageName.ifBlank { "-" }} • Kec. ${unit.district}", color = Color(0xFFCBD5E1), fontSize = 11.5.sp)
            Text(
                "Anggota: ${unit.activeMembersCount} (Perempuan: ${unit.femaleMembersCount}) • " +
                    if (isSpab) "$pilarLabel • Tas Siaga: ${if (unit.hasEmergencyBarnOrKit) "Ada" else "Belum"}"
                    else "Lumbung Sosial: ${if (unit.hasEmergencyBarnOrKit) "Ada" else "Belum"}",
                color = Color(0xFF94A3B8), fontSize = 11.sp
            )
            if (unit.assemblyPointDesc.isNotBlank()) {
                Text("Titik Kumpul: ${unit.assemblyPointDesc}", color = DksTeal, fontSize = 11.sp)
            }
            Text("Sync: ${unit.syncStatus} • ${unit.recordedByName}", color = Color(0xFF64748B), fontSize = 10.sp)
        }
    }
}

@Composable
private fun CommunityDrillRowCard(
    drill: CommunityDrillLogEntity,
    canManage: Boolean,
    onMarkCompleted: () -> Unit
) {
    val st = DrillStatus.fromCode(drill.statusCode)
    val accent = when (st) {
        DrillStatus.SELESAI_TERVERIFIKASI -> DksGreen
        DrillStatus.DIJADWALKAN -> DksCyan
        DrillStatus.DITUNDA -> DksAmber
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = DksCard),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${drill.programTypeCode} • ${drill.locationName}", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
                Surface(color = accent.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                    Text(st.label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                }
            }
            Text("Skenario: ${drill.hazardScenario} • Kec. ${drill.district} • Tgl: ${drill.drillDateLabel}", color = Color(0xFFCBD5E1), fontSize = 11.5.sp)
            Text("Peserta: ${drill.participantsCount} orang • Waktu evakuasi: ${drill.evacuationMinutes} menit", color = Color(0xFF94A3B8), fontSize = 11.sp)
            if (drill.reportMinutesSummary.isNotBlank()) {
                Text("BA: ${drill.reportMinutesSummary}", color = DksTeal, fontSize = 11.sp)
            }
            if (canManage && st != DrillStatus.SELESAI_TERVERIFIKASI) {
                OutlinedButton(
                    onClick = onMarkCompleted,
                    border = BorderStroke(1.dp, DksGreen),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = DksGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tandai Selesai / BA", color = DksGreen, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DksMetricTile(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF0E1828),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color(0xFF94A3B8), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Color(0xFFCBD5E1), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DksCheckRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = DksTeal, uncheckedColor = Color(0xFF64748B))
        )
        Text(label, color = Color(0xFFE2E8F0), fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DksEmptyHint(message: String) {
    Surface(
        color = DksCard,
        border = BorderStroke(1.dp, DksBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(message, color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun dksTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = DksTeal,
    unfocusedBorderColor = DksBorder,
    focusedLabelColor = DksTeal,
    unfocusedLabelColor = Color(0xFF94A3B8),
    cursorColor = DksTeal
)
