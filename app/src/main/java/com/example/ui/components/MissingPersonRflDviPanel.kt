package com.example.ui.components

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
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
import com.example.data.local.MissingPersonRflDviEntity
import com.example.data.repository.MissingPersonRflDviManager
import com.example.model.AntemortemReadinessLevel
import com.example.model.DviReconciliationStage
import com.example.model.GenderCategory
import com.example.model.MissingCaseCategory
import com.example.model.MissingCaseStatus
import com.example.model.MukomukoDistricts
import com.example.model.ReferralAgency
import com.example.model.RflDviEvaluator
import com.example.model.RflDviLegalBasisCatalog
import com.example.model.RflReportInput
import com.example.ui.sop.SopGate
import com.example.ui.sop.SopInfoIcon
import kotlinx.coroutines.launch

private val RflBg = Color(0xFF09111E)
private val RflCardBg = Color(0xFF132033)
private val RflBorder = Color(0xFF334155)
private val RflCyan = Color(0xFF38BDF8)
private val RflAmber = Color(0xFFFBBF24)
private val RflGreen = Color(0xFF16A34A)
private val RflRed = Color(0xFFDC2626)
private val RflOrange = Color(0xFFEA580C)
private val RflPink = Color(0xFFF472B6)

/**
 * Panel Tactical Dark HUD untuk Tahap 2 Master PRD:
 * **Pelacakan Korban Hilang, Reuni Keluarga (RFL/PHK), & Antemortem DVI**.
 *
 * Dasar hukum:
 * - UU No. 29 Tahun 2014 (Pasal 34 — batas optimal SAR 7 hari)
 * - UU No. 1 Tahun 2018 & PP No. 7 Tahun 2019 (Layanan RFL/PHK PMI)
 * - Perkap No. 12 Tahun 2011 & Perkap No. 5 Tahun 2014 (DVI 5 fase & Form Ante-Mortem Merah/Pink)
 * - UU No. 27 Tahun 2022 (UU PDP Pasal 4 ayat 2 — Data Spesifik anak, kesehatan, biometrik)
 * - UU No. 35 Tahun 2014 (Pasal 59–60) & PP No. 78 Tahun 2021 (Perlindungan Khusus Anak)
 * - Peraturan BNPB No. 9 Tahun 2023 & No. 1 Tahun 2023 (Data Pengungsi Terpilah)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MissingPersonRflDviPanel(
    officerName: String,
    officerNip: String,
    officerRole: String,
    incidentId: String,
    incidentName: String,
    availablePoskos: List<Pair<String, String>> = emptyList(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { MissingPersonRflDviManager.createDefault(context) }
    val allCases by manager.observeAllCases().collectAsStateWithLifecycle(initialValue = emptyList())
    val canManage = remember(officerRole) { RflDviEvaluator.canManageFullRflDvi(officerRole) }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose {
            manager.unregisterConnectivityObserver(context)
        }
    }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: Lapor & Kasus, 1: Cari Keluarga (RFL), 2: Antemortem DVI, 3: Dasar Hukum
    var isSyncing by remember { mutableStateOf(false) }

    val activeMissingCount = remember(allCases) {
        allCases.count {
            it.status == MissingCaseStatus.PENCARIAN_AKTIF.code ||
                it.status == MissingCaseStatus.RUJUK_BASARNAS_SAR.code
        }
    }
    val separatedChildrenCount = remember(allCases) {
        allCases.count { it.isChildUnder18 && it.status != MissingCaseStatus.REUNI_SELESAI.code }
    }
    val antemortemReadyCount = remember(allCases) {
        MissingPersonRflDviManager.countAntemortemReady(allCases)
    }
    val reunitedCount = remember(allCases) {
        allCases.count { it.status == MissingCaseStatus.REUNI_SELESAI.code }
    }
    val dviReferredCount = remember(allCases) {
        allCases.count {
            it.referralAgency == ReferralAgency.DVI_POLRI.code ||
                it.status == MissingCaseStatus.RUJUK_DVI_POLRI.code
        }
    }

    val shareText = { text: String, subject: String ->
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, subject))
        }.onFailure {
            Toast.makeText(context, "Tidak ada aplikasi berbagi tersedia.", Toast.LENGTH_SHORT).show()
        }
    }

    SopGate(
        sopId = "SOP_RFL",
        officerNip = officerNip,
        officerName = officerName,
        officerRole = officerRole
    ) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RflBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 104.dp)
            .testTag("panel_rfl_dvi_scrollable"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // HEADER TACTICAL HUD
        Card(
            colors = CardDefaults.cardColors(containerColor = RflCardBg),
            border = BorderStroke(1.dp, RflCyan.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = RflCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PersonSearch,
                                contentDescription = "Pelacakan Korban Hilang, RFL & DVI",
                                tint = RflCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PELACAKAN KORBAN HILANG, RFL & DVI",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "UU 29/2014 • UU 1/2018 • Perkap 12/2011 • UU PDP 27/2022",
                            color = RflCyan,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    SopInfoIcon(
                        sopId = "SOP_RFL",
                        officerNip = officerNip,
                        officerName = officerName,
                        officerRole = officerRole,
                        tint = RflCyan
                    )
                    IconButton(
                        onClick = {
                            if (!isSyncing) {
                                isSyncing = true
                                scope.launch {
                                    val synced = manager.syncPendingToFirestore()
                                    isSyncing = false
                                    Toast.makeText(
                                        context,
                                        if (synced > 0) "$synced kasus RFL/DVI tersinkron ke cloud." else "Tidak ada antrean tertunda / offline aman.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.testTag("rfl_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sinkronkan data RFL & DVI",
                            tint = if (isSyncing) RflAmber else RflGreen
                        )
                    }
                }

                // Privacy & Share Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = RflGreen.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, RflGreen.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.PrivacyTip,
                                contentDescription = null,
                                tint = RflGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "UU PDP 27/2022: Pencarian publik disamarkan",
                                color = Color(0xFFBBF7D0),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val summary = RflDviEvaluator.buildRflSummaryShareText(
                                incidentName = incidentName,
                                totalCases = allCases.size,
                                activeMissing = activeMissingCount,
                                separatedChildren = separatedChildrenCount,
                                antemortemReady = antemortemReadyCount,
                                reunitedCount = reunitedCount,
                                dviReferredCount = dviReferredCount
                            )
                            shareText(summary, "Ringkasan RFL & DVI BPBD Mukomuko")
                        },
                        border = BorderStroke(1.dp, RflCyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("rfl_share_summary_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = RflCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", color = RflCyan, fontSize = 11.sp, softWrap = false, maxLines = 1)
                    }
                }
            }
        }

        // KPI STRIP (Monospace)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RflKpiBox("HILANG AKTIF", activeMissingCount.toString(), RflRed, Modifier.weight(1f).fillMaxHeight())
            RflKpiBox("ANAK <18 TH", separatedChildrenCount.toString(), RflAmber, Modifier.weight(1f).fillMaxHeight())
            RflKpiBox("SIAP AM-DVI", antemortemReadyCount.toString(), RflPink, Modifier.weight(1f).fillMaxHeight())
            RflKpiBox("REUNI", reunitedCount.toString(), RflGreen, Modifier.weight(1f).fillMaxHeight())
        }

        // SUB-TAB CHIPS (Min 48.dp touch target)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(0, "Lapor & Kasus", "rfl_tab_cases"),
                Triple(1, "Cari Keluarga (RFL)", "rfl_tab_public_search"),
                Triple(2, "Antemortem DVI", "rfl_tab_antemortem"),
                Triple(3, "Dasar Hukum", "rfl_tab_legal")
            ).forEach { (idx, label, tag) ->
                val selected = activeSubTab == idx
                FilterChip(
                    selected = selected,
                    onClick = { activeSubTab = idx },
                    label = {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            softWrap = false,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RflCyan.copy(alpha = 0.22f),
                        selectedLabelColor = RflCyan,
                        labelColor = Color(0xFFCBD5E1)
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = RflBorder,
                        selectedBorderColor = RflCyan
                    ),
                    modifier = Modifier.testTag(tag)
                )
            }
        }

        if (!canManage) {
            Surface(
                color = RflAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, RflAmber.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = RflAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Mode baca terbatas (RBAC / UU PDP): Penginputan dan akses data penuh hanya untuk petugas resmi BPBD, TRC, Posko, PMI, atau SAR.",
                        color = Color(0xFFFEF3C7),
                        fontSize = 11.sp
                    )
                }
            }
        }

        when (activeSubTab) {
            0 -> RflCasesAndFormSection(
                cases = allCases,
                canManage = canManage,
                incidentId = incidentId,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole,
                availablePoskos = availablePoskos,
                manager = manager,
                onShareDvi = { rec ->
                    shareText(
                        MissingPersonRflDviManager.buildAntemortemHandoverText(rec),
                        "Formulir Ante-Mortem Awal ${rec.caseId}"
                    )
                }
            )
            1 -> RflPublicSafeSearchSection(cases = allCases)
            2 -> RflAntemortemDviSection(
                cases = allCases,
                canManage = canManage,
                onShareDvi = { rec ->
                    shareText(
                        MissingPersonRflDviManager.buildAntemortemHandoverText(rec),
                        "Formulir Ante-Mortem Awal ${rec.caseId}"
                    )
                }
            )
            3 -> RflLegalBasisSection()
        }
    }
    }
}

@Composable
private fun RflKpiBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = RflCardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = label,
                color = Color(0xFF94A3B8),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RflCasesAndFormSection(
    cases: List<MissingPersonRflDviEntity>,
    canManage: Boolean,
    incidentId: String,
    officerName: String,
    officerNip: String,
    officerRole: String,
    availablePoskos: List<Pair<String, String>>,
    manager: MissingPersonRflDviManager,
    onShareDvi: (MissingPersonRflDviEntity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val districts = remember { MukomukoDistricts.list.map { it.name } }

    var showForm by rememberSaveable { mutableStateOf(true) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var ageText by rememberSaveable { mutableStateOf("") }
    var selectedGender by rememberSaveable { mutableStateOf(GenderCategory.LAKI_LAKI) }
    var selectedCategory by rememberSaveable { mutableStateOf(MissingCaseCategory.TERPISAH_KELUARGA) }
    var selectedDistrict by rememberSaveable { mutableStateOf(districts.firstOrNull() ?: "Kota Mukomuko") }
    var districtMenuOpen by remember { mutableStateOf(false) }
    var villageOrPosko by rememberSaveable { mutableStateOf("") }
    var lastSeenLocation by rememberSaveable { mutableStateOf("") }
    var reporterName by rememberSaveable { mutableStateOf("") }
    var reporterRelation by rememberSaveable { mutableStateOf("Keluarga Inti") }
    var reporterPhone by rememberSaveable { mutableStateOf("") }
    var pdpConsent by rememberSaveable { mutableStateOf(false) }

    // Collapsible Antemortem Awal (Form Merah/Pink Perkap 12/2011)
    var showAmFields by rememberSaveable { mutableStateOf(false) }
    var amFingerprint by rememberSaveable { mutableStateOf(false) }
    var amDental by rememberSaveable { mutableStateOf(false) }
    var amDna by rememberSaveable { mutableStateOf(false) }
    var amBloodType by rememberSaveable { mutableStateOf("TIDAK_TAHU") }
    var amPhysicalMarks by rememberSaveable { mutableStateOf("") }
    var amClothing by rememberSaveable { mutableStateOf("") }
    var amMedical by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    var saving by remember { mutableStateOf(false) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = RflCyan,
        unfocusedBorderColor = RflBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = RflCyan,
        unfocusedLabelColor = Color(0xFF94A3B8)
    )

    if (canManage) {
        Card(
            colors = CardDefaults.cardColors(containerColor = RflCardBg),
            border = BorderStroke(1.dp, RflBorder),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = RflCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Catat Laporan Orang Hilang / RFL / DVI",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showForm = !showForm }) {
                        Icon(
                            if (showForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showForm) "Ciutkan formulir" else "Buka formulir",
                            tint = RflCyan
                        )
                    }
                }

                AnimatedVisibility(visible = showForm) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Category Chips
                        Text("Kategori Kasus", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            MissingCaseCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = {
                                        selectedCategory = cat
                                        if (cat == MissingCaseCategory.PERLU_DVI_ANTEMORTEM) showAmFields = true
                                    },
                                    label = {
                                        Text(cat.shortLabel, fontSize = 10.sp, softWrap = false, maxLines = 1)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (cat == MissingCaseCategory.PERLU_DVI_ANTEMORTEM) {
                                            RflPink.copy(alpha = 0.22f)
                                        } else {
                                            RflCyan.copy(alpha = 0.22f)
                                        },
                                        selectedLabelColor = if (cat == MissingCaseCategory.PERLU_DVI_ANTEMORTEM) RflPink else RflCyan,
                                        labelColor = Color(0xFFCBD5E1)
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Nama Lengkap Korban / Keluarga") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().testTag("rfl_input_fullname")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = ageText,
                                onValueChange = { if (it.length <= 3) ageText = it.filter(Char::isDigit) },
                                label = { Text("Usia (th)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                modifier = Modifier.weight(0.4f).testTag("rfl_input_age")
                            )
                            Column(modifier = Modifier.weight(0.6f)) {
                                Text("Jenis Kelamin (Perban 9/2023)", color = Color(0xFF94A3B8), fontSize = 10.sp)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    GenderCategory.entries.forEach { g ->
                                        FilterChip(
                                            selected = selectedGender == g,
                                            onClick = { selectedGender = g },
                                            label = { Text(g.code, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                                            colors = HudFilterChipDefaults.colors(accent = RflPink),
                                            border = HudFilterChipDefaults.border(selected = selectedGender == g, accent = RflPink),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Dropdown Kecamatan Mukomuko
                        ExposedDropdownMenuBox(
                            expanded = districtMenuOpen,
                            onExpandedChange = { districtMenuOpen = it }
                        ) {
                            OutlinedTextField(
                                value = selectedDistrict,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Kecamatan (15 Kec. Mukomuko)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtMenuOpen) },
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = districtMenuOpen,
                                onDismissRequest = { districtMenuOpen = false }
                            ) {
                                districts.forEach { dist ->
                                    DropdownMenuItem(
                                        text = { Text(dist) },
                                        onClick = {
                                            selectedDistrict = dist
                                            districtMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = lastSeenLocation,
                            onValueChange = { lastSeenLocation = it },
                            label = { Text("Lokasi Terakhir Diketahui (RT/Desa/Titik)") },
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().testTag("rfl_input_last_seen")
                        )

                        OutlinedTextField(
                            value = villageOrPosko,
                            onValueChange = { villageOrPosko = it },
                            label = { Text("Desa Asal / Posko Asal (Opsional)") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = reporterName,
                                onValueChange = { reporterName = it },
                                label = { Text("Nama Pelapor / Wali") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f).testTag("rfl_input_reporter")
                            )
                            OutlinedTextField(
                                value = reporterRelation,
                                onValueChange = { reporterRelation = it },
                                label = { Text("Hubungan") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(0.8f)
                            )
                        }

                        OutlinedTextField(
                            value = reporterPhone,
                            onValueChange = { reporterPhone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == '-' } },
                            label = { Text("No. HP Pelapor (Dirahasiakan UU PDP)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Toggle Antemortem Awal
                        OutlinedButton(
                            onClick = { showAmFields = !showAmFields },
                            border = BorderStroke(1.dp, RflPink.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("rfl_toggle_am_form")
                        ) {
                            Icon(
                                if (showAmFields) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = RflPink,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Data Ante-Mortem Awal (Form Merah/Pink • Perkap 12/2011)",
                                color = RflPink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        AnimatedVisibility(visible = showAmFields) {
                            Surface(
                                color = RflPink.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, RflPink.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        "Indikator Primer (Min. 1 untuk Identifikasi Positif DVI)",
                                        color = RflPink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    RflCheckRow("Sidik Jari Tersedia (e-KTP / Ijazah)", amFingerprint) { amFingerprint = it }
                                    RflCheckRow("Rekam Odontologi / Gigi Tersedia", amDental) { amDental = it }
                                    RflCheckRow("Sampel Pembanding DNA Keluarga Tersedia", amDna) { amDna = it }

                                    Text("Golongan Darah", color = Color(0xFF94A3B8), fontSize = 10.sp)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf("A", "B", "AB", "O", "TIDAK_TAHU").forEach { bt ->
                                            FilterChip(
                                                selected = amBloodType == bt,
                                                onClick = { amBloodType = bt },
                                                label = { Text(if (bt == "TIDAK_TAHU") "?" else bt, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                                                colors = HudFilterChipDefaults.colors(accent = RflPink),
                                                border = HudFilterChipDefaults.border(selected = amBloodType == bt, accent = RflPink),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = amPhysicalMarks,
                                        onValueChange = { amPhysicalMarks = it },
                                        label = { Text("Ciri Fisik / Tinggi / Tato / Bekas Luka (Sekunder)") },
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = amClothing,
                                        onValueChange = { amClothing = it },
                                        label = { Text("Pakaian & Properti Terakhir (Sekunder)") },
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = amMedical,
                                        onValueChange = { amMedical = it },
                                        label = { Text("Riwayat Medis / Obat / Alergi (Data Spesifik UU PDP)") },
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Catatan Tambahan Posko") },
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Persetujuan UU PDP Pasal 4(2)
                        Surface(
                            color = RflGreen.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, RflGreen.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = pdpConsent,
                                    onCheckedChange = { pdpConsent = it },
                                    colors = CheckboxDefaults.colors(checkedColor = RflGreen),
                                    modifier = Modifier.testTag("rfl_pdp_consent_checkbox")
                                )
                                Text(
                                    text = "Persetujuan Pelapor/Wali dicatat untuk pemrosesan data spesifik (anak/kesehatan/biometrik) semata-mata guna pencarian & kemanusiaan (UU PDP No. 27/2022 Ps. 4 ayat 2).",
                                    color = Color(0xFFD1FAE5),
                                    fontSize = 10.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (saving) return@Button
                                saving = true
                                scope.launch {
                                    val age = ageText.toIntOrNull() ?: -1
                                    val res = manager.saveNewCase(
                                        incidentId = incidentId,
                                        input = RflReportInput(
                                            fullName = fullName,
                                            ageYears = age,
                                            gender = selectedGender,
                                            category = selectedCategory,
                                            district = selectedDistrict,
                                            villageOrPosko = villageOrPosko,
                                            lastSeenLocation = lastSeenLocation,
                                            lastSeenDateIso = RflDviEvaluator.todayIsoWib(),
                                            reporterName = reporterName,
                                            reporterRelation = reporterRelation,
                                            reporterPhone = reporterPhone,
                                            pdpConsentGranted = pdpConsent,
                                            officerRole = officerRole
                                        ),
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        amHasFingerprintRef = amFingerprint,
                                        amHasDentalRecord = amDental,
                                        amHasDnaFamilySample = amDna,
                                        amPhysicalMarks = amPhysicalMarks,
                                        amClothingAndProperty = amClothing,
                                        amMedicalNotes = amMedical,
                                        amBloodType = amBloodType,
                                        notes = notes,
                                        context = context
                                    )
                                    saving = false
                                    res.onSuccess { created ->
                                        Toast.makeText(context, "Tersimpan: ${created.caseId}", Toast.LENGTH_SHORT).show()
                                        fullName = ""
                                        ageText = ""
                                        villageOrPosko = ""
                                        lastSeenLocation = ""
                                        reporterName = ""
                                        reporterPhone = ""
                                        amFingerprint = false
                                        amDental = false
                                        amDna = false
                                        amPhysicalMarks = ""
                                        amClothing = ""
                                        amMedical = ""
                                        notes = ""
                                        pdpConsent = false
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Gagal menyimpan laporan.", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = !saving,
                            colors = ButtonDefaults.buttonColors(containerColor = RflCyan, contentColor = Color(0xFF04101D)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("rfl_submit_button")
                        ) {
                            Text(
                                text = if (saving) "Menyimpan..." else "Simpan Laporan (Offline-First)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // DAFTAR KASUS TERCATAT
    Text(
        text = "Daftar Kasus Tercatat (${cases.size})",
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp
    )
    if (cases.isEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = RflCardBg),
            border = BorderStroke(1.dp, RflBorder),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = RflCyan, modifier = Modifier.size(30.dp))
                Text("Belum ada laporan korban hilang / RFL / DVI.", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Gunakan formulir di atas saat ada laporan warga terpisah, hilang, atau membutuhkan pendataan Ante-Mortem DVI.", color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
        }
    } else {
        cases.forEach { rec ->
            RflCaseCard(
                rec = rec,
                canManage = canManage,
                availablePoskos = availablePoskos,
                onUpdateStatus = { newStatus, poskoId, poskoName, agency, stage ->
                    scope.launch {
                        manager.updateProgress(
                            caseId = rec.caseId,
                            officerRole = officerRole,
                            newStatus = newStatus,
                            currentPoskoId = poskoId,
                            currentPoskoName = poskoName,
                            referralAgency = agency,
                            dviStage = stage,
                            reunionNotes = if (newStatus == MissingCaseStatus.REUNI_SELESAI) "Terverifikasi oleh $officerName" else rec.reunionNotes,
                            context = context
                        ).onSuccess {
                            Toast.makeText(context, "Status ${rec.caseId} -> ${newStatus.shortLabel}", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, it.message ?: "Gagal memperbarui status.", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onShareDvi = { onShareDvi(rec) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RflCaseCard(
    rec: MissingPersonRflDviEntity,
    canManage: Boolean,
    availablePoskos: List<Pair<String, String>>,
    onUpdateStatus: (MissingCaseStatus, String, String, ReferralAgency, DviReconciliationStage) -> Unit,
    onShareDvi: () -> Unit
) {
    val category = MissingCaseCategory.fromCode(rec.caseCategory)
    val status = MissingCaseStatus.fromCode(rec.status)
    val sarDaysRemaining = RflDviEvaluator.computeSarDaysRemaining(rec.createdAt)
    val readiness = RflDviEvaluator.assessAntemortemReadiness(
        hasFingerprintRef = rec.amHasFingerprintRef,
        hasDentalRecord = rec.amHasDentalRecord,
        hasDnaFamilySample = rec.amHasDnaFamilySample,
        physicalMarks = rec.amPhysicalMarks,
        clothingAndProperty = rec.amClothingAndProperty,
        medicalNotes = rec.amMedicalNotes
    )
    val statusColor = when (status) {
        MissingCaseStatus.REUNI_SELESAI -> RflGreen
        MissingCaseStatus.TERIDENTIFIKASI_POSKO -> RflCyan
        MissingCaseStatus.RUJUK_DVI_POLRI -> RflPink
        MissingCaseStatus.MENINGGAL_TERIDENTIFIKASI -> Color(0xFF94A3B8)
        MissingCaseStatus.RUJUK_BASARNAS_SAR -> RflOrange
        MissingCaseStatus.PENCARIAN_AKTIF -> RflRed
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = RflCardBg),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (canManage) rec.fullName else RflDviEvaluator.maskNameForPublicSearch(rec.fullName),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${rec.caseId} • ${rec.ageYears} th (${GenderCategory.fromCode(rec.gender).label}) • Kec. ${rec.district}",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Surface(
                    color = statusColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = status.shortLabel,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RflMiniBadge(category.shortLabel, RflCyan)
                if (rec.isChildUnder18) RflMiniBadge("Anak • UU 35/2014", RflAmber, Icons.Default.ChildCare)
                if (status == MissingCaseStatus.PENCARIAN_AKTIF || status == MissingCaseStatus.RUJUK_BASARNAS_SAR) {
                    val sarColor = if (sarDaysRemaining <= 2) RflRed else RflOrange
                    RflMiniBadge(RflDviEvaluator.sarStatusLabel(sarDaysRemaining), sarColor, Icons.Default.Warning)
                }
                val amColor = when (readiness.level) {
                    AntemortemReadinessLevel.PRIMARY_READY -> RflGreen
                    AntemortemReadinessLevel.SECONDARY_READY -> RflAmber
                    AntemortemReadinessLevel.NEEDS_MORE_DATA -> Color(0xFF94A3B8)
                }
                RflMiniBadge("AM: ${readiness.level.label}", amColor)
                RflMiniBadge(if (rec.syncStatus == MissingPersonRflDviManager.STATUS_SENT_CLOUD) "CLOUD" else "OFFLINE", if (rec.syncStatus == MissingPersonRflDviManager.STATUS_SENT_CLOUD) RflGreen else RflAmber)
            }

            Text(
                text = "Terakhir: ${rec.lastSeenLocation} (${rec.lastSeenDateIso}) • Rujukan: ${ReferralAgency.fromCode(rec.referralAgency).label}",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
            if (canManage) {
                Text(
                    text = "Pelapor: ${rec.reporterName} (${rec.reporterRelation}) • HP: ${rec.reporterPhone.ifBlank { "-" }}",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp
                )
            }
            if (rec.currentPoskoName.isNotBlank()) {
                Text(
                    text = "Terdeteksi di: ${rec.currentPoskoName}",
                    color = RflGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (canManage) {
                HorizontalDivider(color = RflBorder.copy(alpha = 0.6f))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val firstPosko = availablePoskos.firstOrNull()
                            onUpdateStatus(
                                MissingCaseStatus.TERIDENTIFIKASI_POSKO,
                                firstPosko?.first ?: "POSKO-UTAMA",
                                firstPosko?.second ?: "Posko Utama BPBD Mukomuko",
                                ReferralAgency.PMI_RFL,
                                DviReconciliationStage.FASE_1_TKP
                            )
                        },
                        modifier = Modifier.testTag("rfl_btn_detected_${rec.caseId}")
                    ) {
                        Text("Deteksi Posko", fontSize = 10.sp, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateStatus(
                                MissingCaseStatus.RUJUK_BASARNAS_SAR,
                                rec.currentPoskoId,
                                rec.currentPoskoName,
                                ReferralAgency.BASARNAS_SAR,
                                DviReconciliationStage.FASE_1_TKP
                            )
                        }
                    ) {
                        Text("Rujuk Basarnas", fontSize = 10.sp, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateStatus(
                                MissingCaseStatus.RUJUK_DVI_POLRI,
                                rec.currentPoskoId,
                                rec.currentPoskoName,
                                ReferralAgency.DVI_POLRI,
                                DviReconciliationStage.FASE_3_ANTEMORTEM
                            )
                        }
                    ) {
                        Text("Rujuk DVI", fontSize = 10.sp, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateStatus(
                                MissingCaseStatus.REUNI_SELESAI,
                                rec.currentPoskoId,
                                rec.currentPoskoName,
                                ReferralAgency.PMI_RFL,
                                DviReconciliationStage.FASE_5_DEBRIEFING
                            )
                        },
                        border = BorderStroke(1.dp, RflGreen.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = RflGreen, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reuni Selesai", color = RflGreen, fontSize = 10.sp, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = onShareDvi,
                        border = BorderStroke(1.dp, RflPink.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = RflPink, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Form AM-DVI", color = RflPink, fontSize = 10.sp, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun RflPublicSafeSearchSection(cases: List<MissingPersonRflDviEntity>) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(cases, query) {
        MissingPersonRflDviManager.buildSafePublicMatches(cases, query)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = RflCardBg),
        border = BorderStroke(1.dp, RflGreen.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Badge, contentDescription = null, tint = RflGreen, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Pencarian Keluarga Antarposko (Aman UU PDP)",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            Text(
                "Nama disamarkan (mis. B*** S***); nomor telepon, riwayat medis, & data biometrik disembunyikan sesuai UU PDP No. 27/2022. Untuk verifikasi akhir hubungi Meja Layanan RFL PMI / Posko Utama.",
                color = Color(0xFFBBF7D0),
                fontSize = 11.sp
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Cari nama, kode kasus, kecamatan, atau posko...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RflCyan) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RflCyan,
                    unfocusedBorderColor = RflBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().testTag("rfl_public_search_input")
            )
            if (matches.isEmpty()) {
                Text("Tidak ditemukan kecocokan pencarian.", color = Color(0xFF94A3B8), fontSize = 12.sp)
            } else {
                matches.forEach { m ->
                    Surface(
                        color = Color(0xFF0B1626),
                        border = BorderStroke(1.dp, RflBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = m.maskedName,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f)
                                )
                                RflMiniBadge(m.statusLabel, RflCyan)
                            }
                            Text(
                                text = "${m.caseId} • ${m.ageGroupLabel} • ${m.genderLabel} • Kec. ${m.district}",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                            Text(
                                text = "Posko: ${m.poskoDetectedLabel} • Rujukan: ${m.referralLabel}",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RflAntemortemDviSection(
    cases: List<MissingPersonRflDviEntity>,
    canManage: Boolean,
    onShareDvi: (MissingPersonRflDviEntity) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RflCardBg),
        border = BorderStroke(1.dp, RflPink.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "5 Fase Operasi DVI Indonesia (Perkap No. 12 Tahun 2011)",
                color = RflPink,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DviReconciliationStage.entries.forEach { st ->
                    RflMiniBadge(st.shortLabel, if (st == DviReconciliationStage.FASE_3_ANTEMORTEM) RflPink else RflCyan)
                }
            }
            Text(
                "Standar rekonsiliasi positif: minimal 1 (satu) metode PRIMER (sidik jari, odontologi/gigi, atau DNA) ATAU minimal 2 (dua) metode SEKUNDER (ciri fisik/bekas luka/tato, pakaian/properti, riwayat medis).",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
        }
    }

    if (cases.isEmpty()) {
        Text("Belum ada berkas Ante-Mortem untuk dievaluasi.", color = Color(0xFF94A3B8), fontSize = 12.sp)
    } else {
        cases.forEach { rec ->
            val readiness = RflDviEvaluator.assessAntemortemReadiness(
                hasFingerprintRef = rec.amHasFingerprintRef,
                hasDentalRecord = rec.amHasDentalRecord,
                hasDnaFamilySample = rec.amHasDnaFamilySample,
                physicalMarks = rec.amPhysicalMarks,
                clothingAndProperty = rec.amClothingAndProperty,
                medicalNotes = rec.amMedicalNotes
            )
            val color = when (readiness.level) {
                AntemortemReadinessLevel.PRIMARY_READY -> RflGreen
                AntemortemReadinessLevel.SECONDARY_READY -> RflAmber
                AntemortemReadinessLevel.NEEDS_MORE_DATA -> RflRed
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = RflCardBg),
                border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (canManage) rec.fullName else RflDviEvaluator.maskNameForPublicSearch(rec.fullName),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        RflMiniBadge(readiness.level.label, color)
                    }
                    Text(
                        text = "Fase: ${DviReconciliationStage.fromCode(rec.dviStage).displayLabel}",
                        color = RflPink,
                        fontSize = 11.sp
                    )
                    Text(readiness.summary, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    Text(
                        text = "Primer: Sidik Jari=${if (rec.amHasFingerprintRef) "✓" else "✗"} • Gigi=${if (rec.amHasDentalRecord) "✓" else "✗"} • DNA=${if (rec.amHasDnaFamilySample) "✓" else "✗"}",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    if (canManage) {
                        OutlinedButton(
                            onClick = { onShareDvi(rec) },
                            border = BorderStroke(1.dp, RflPink.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = RflPink, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Bagikan Draf Form Ante-Mortem (Merah/Pink)", color = RflPink, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RflLegalBasisSection() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RflDviLegalBasisCatalog.ALL_REGULATIONS.forEach { reg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = RflCardBg),
                border = BorderStroke(1.dp, RflCyan.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Gavel, contentDescription = null, tint = RflCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = reg.regulationNumber,
                            color = RflCyan,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(reg.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(reg.keyProvision, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    Text("Penerapan di Sistem: ${reg.operationalImpact}", color = RflAmber, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun RflCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = RflPink)
        )
        Text(label, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun RflMiniBadge(
    text: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = text,
                color = accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                softWrap = false,
                maxLines = 1
            )
        }
    }
}
