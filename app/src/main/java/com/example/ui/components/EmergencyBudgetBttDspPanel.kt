package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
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
import com.example.data.local.EmergencyBudgetExpenseEntity
import com.example.data.local.EmergencyBudgetPlanEntity
import com.example.data.repository.EmergencyBudgetManager
import com.example.model.BttDspLegalBasisCatalog
import com.example.model.BudgetPlanStatus
import com.example.model.DisbursementChannel
import com.example.model.EmergencyBudgetCategory
import com.example.model.EmergencyBudgetEvaluator
import com.example.model.EmergencyFundingSource
import com.example.model.ProcurementMethod
import com.example.model.SpjVerificationStatus
import kotlinx.coroutines.launch

private val BudBg = Color(0xFF09111E)
private val BudCardBg = Color(0xFF132033)
private val BudBorder = Color(0xFF334155)
private val BudGold = Color(0xFFFBBF24)
private val BudCyan = Color(0xFF38BDF8)
private val BudGreen = Color(0xFF16A34A)
private val BudRed = Color(0xFFDC2626)

/**
 * Panel Tactical Dark HUD untuk Tahap 3 Master PRD:
 * **Operasional Realisasi Anggaran Belanja Tidak Terduga (BTT) & Dana Siap Pakai (DSP)**.
 *
 * Dasar hukum:
 * - PP No. 12 Tahun 2019 (Pasal 68 & 69 — BTT keadaan darurat & keperluan mendesak)
 * - Permendagri No. 77 Tahun 2020 (RKB, pencairan TU/LS, BKU tersendiri, LPJ)
 * - PP No. 22 Tahun 2008 (Pasal 6 ayat 2–4 — Dana Siap Pakai)
 * - Peraturan BNPB No. 4 Tahun 2020 (7 syarat pengajuan DSP & pengembalian sisa dana)
 * - Perpres No. 16/2018 jo. Perpres No. 12/2021 & Peraturan LKPP No. 6/2024 (mencabut 13/2018)
 * - UU No. 24 Tahun 2007 (Pasal 60 & 61) & Permendagri No. 83/2022 (Arsip 300.2 / 900)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmergencyBudgetBttDspPanel(
    officerName: String,
    officerNip: String,
    officerRole: String,
    incidentId: String,
    incidentName: String,
    activeSkNumber: String,
    activeDisasterStatus: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { EmergencyBudgetManager.createDefault(context) }

    val plans by manager.observePlans().collectAsStateWithLifecycle(initialValue = emptyList())
    val expenses by manager.observeExpenses().collectAsStateWithLifecycle(initialValue = emptyList())

    val canRecord = remember(officerRole) { EmergencyBudgetEvaluator.canRecordBudgetAndExpense(officerRole) }
    val canVerifySpj = remember(officerRole) { EmergencyBudgetEvaluator.canApprovePlanOrVerifySpj(officerRole) }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    val summary = remember(plans, expenses) {
        EmergencyBudgetEvaluator.computeSummary(
            planPagus = plans.map { it.planId to it.totalPaguRupiah },
            expenses = expenses.map { Triple(it.planId, it.amountRupiah, it.spjStatus) }
        )
    }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: RKB & Pagu, 1: Serapan Harian, 2: Verifikasi SPJ, 3: Dasar Hukum
    var isSyncing by remember { mutableStateOf(false) }

    val isStatusEmergencyActive = activeDisasterStatus.contains("Siaga", ignoreCase = true) ||
        activeDisasterStatus.contains("Tanggap", ignoreCase = true) ||
        activeDisasterStatus.contains("Pemulihan", ignoreCase = true)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BudBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 104.dp)
            .testTag("panel_btt_dsp_scrollable"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // HEADER
        Card(
            colors = CardDefaults.cardColors(containerColor = BudCardBg),
            border = BorderStroke(1.dp, BudGold.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = BudGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "Operasional Anggaran BTT & DSP",
                                tint = BudGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "REALISASI ANGGARAN BTT & DSP",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "PP 12/2019 • Permendagri 77/2020 • Perban 4/2020 • PerLKPP 6/2024",
                            color = BudGold,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    IconButton(
                        onClick = {
                            if (!isSyncing) {
                                isSyncing = true
                                scope.launch {
                                    val synced = manager.syncPendingToFirestore()
                                    isSyncing = false
                                    Toast.makeText(
                                        context,
                                        if (synced > 0) "$synced dokumen BTT/DSP tersinkron." else "Tidak ada antrean / offline aman.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.testTag("budget_sync_button")
                    ) {
                        Icon(
                            Icons.Default.Sync,
                            contentDescription = "Sinkronkan BTT & DSP",
                            tint = if (isSyncing) BudGold else BudGreen
                        )
                    }
                }

                // Kebijakan Pemisahan: BTT & DSP dikecualikan dari Laporan Harian Pusdalops
                Surface(
                    color = BudGold.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, BudGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().testTag("badge_btt_excluded_daily_report")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = BudGold, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Dikecualikan dari Laporan Harian Pusdalops (tanggung jawab keuangan spesifik BTT/DSP).",
                            color = Color(0xFFFDE68A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Active SK Status Darurat Reminder
                Surface(
                    color = if (isStatusEmergencyActive) BudGreen.copy(alpha = 0.14f) else BudRed.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, if (isStatusEmergencyActive) BudGreen.copy(alpha = 0.5f) else BudRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (isStatusEmergencyActive) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isStatusEmergencyActive) BudGreen else BudRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isStatusEmergencyActive) {
                                "Landasan SK Aktif ($activeDisasterStatus) • SK: ${activeSkNumber.ifBlank { "-" }}"
                            } else {
                                "Status masih '$activeDisasterStatus' — pencairan BTT/DSP wajib SK Penetapan Status Darurat!"
                            },
                            color = if (isStatusEmergencyActive) Color(0xFFBBF7D0) else Color(0xFFFECACA),
                            fontSize = 10.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Progress bar + Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Serapan: ${summary.absorptionPercent}% • SPJ Sah: ${summary.spjVerifiedPercent}%",
                            color = Color(0xFFCBD5E1),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        LinearProgressIndicator(
                            progress = { (summary.absorptionPercent / 100f).coerceIn(0f, 1f) },
                            color = if (summary.absorptionPercent > 100) BudRed else BudGold,
                            trackColor = Color(0xFF1E293B),
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val txt = EmergencyBudgetEvaluator.buildExecutiveShareText(
                                incidentName = incidentName,
                                skStatusRef = activeSkNumber,
                                summary = summary,
                                planCount = plans.size
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Ringkasan Realisasi BTT & DSP BPBD Mukomuko")
                                putExtra(Intent.EXTRA_TEXT, txt)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(intent, "Bagikan Ringkasan BTT/DSP"))
                            }
                        },
                        border = BorderStroke(1.dp, BudCyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("budget_share_summary_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = BudCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", color = BudCyan, fontSize = 11.sp, softWrap = false, maxLines = 1)
                    }
                }
            }
        }

        // KPI STRIP (Monospace Rupiah)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BudgetKpiBox("TOTAL PAGU", EmergencyBudgetEvaluator.formatRupiah(summary.totalPaguRupiah), BudCyan, Modifier.weight(1f).fillMaxHeight())
            BudgetKpiBox("REALISASI", EmergencyBudgetEvaluator.formatRupiah(summary.totalRealisasiRupiah), BudGold, Modifier.weight(1f).fillMaxHeight())
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BudgetKpiBox("SISA DANA", EmergencyBudgetEvaluator.formatRupiah(summary.remainingRupiah), if (summary.remainingRupiah < 0) BudRed else BudGreen, Modifier.weight(1f).fillMaxHeight())
            BudgetKpiBox("SPJ SAH", "${EmergencyBudgetEvaluator.formatRupiah(summary.totalSpjVerifiedRupiah)} (${summary.spjVerifiedPercent}%)", BudGreen, Modifier.weight(1f).fillMaxHeight())
        }

        // SUB-TABS
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(0, "RKB & Pagu", "budget_tab_rkb"),
                Triple(1, "Serapan Harian", "budget_tab_expense"),
                Triple(2, "Verifikasi SPJ", "budget_tab_spj"),
                Triple(3, "Dasar Hukum", "budget_tab_legal")
            ).forEach { (idx, label, tag) ->
                val selected = activeSubTab == idx
                FilterChip(
                    selected = selected,
                    onClick = { activeSubTab = idx },
                    label = {
                        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, softWrap = false, maxLines = 1)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BudGold.copy(alpha = 0.22f),
                        selectedLabelColor = BudGold,
                        labelColor = Color(0xFFCBD5E1)
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = BudBorder,
                        selectedBorderColor = BudGold
                    ),
                    modifier = Modifier.testTag(tag)
                )
            }
        }

        if (!canRecord) {
            Surface(
                color = BudGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, BudGold.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = BudGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Mode baca saja: Pencatatan RKB & belanja BTT/DSP khusus petugas resmi BPBD/Administrasi/Keuangan/Logistik.", color = Color(0xFFFEF3C7), fontSize = 11.sp)
                }
            }
        }

        when (activeSubTab) {
            0 -> BudgetRkbSection(
                plans = plans,
                expenses = expenses,
                canRecord = canRecord,
                canApprove = canVerifySpj,
                incidentId = incidentId,
                activeSkNumber = activeSkNumber,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole,
                manager = manager
            )
            1 -> BudgetExpenseSection(
                plans = plans,
                expenses = expenses,
                canRecord = canRecord,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole,
                manager = manager
            )
            2 -> BudgetSpjVerificationSection(
                expenses = expenses,
                canVerify = canVerifySpj,
                officerName = officerName,
                officerRole = officerRole,
                manager = manager
            )
            3 -> BudgetLegalBasisSection()
        }
    }
}

@Composable
private fun BudgetKpiBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = BudCardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
            Text(
                text = value,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetRkbSection(
    plans: List<EmergencyBudgetPlanEntity>,
    expenses: List<EmergencyBudgetExpenseEntity>,
    canRecord: Boolean,
    canApprove: Boolean,
    incidentId: String,
    activeSkNumber: String,
    officerName: String,
    officerNip: String,
    officerRole: String,
    manager: EmergencyBudgetManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showForm by rememberSaveable { mutableStateOf(true) }
    var fundingSource by rememberSaveable { mutableStateOf(EmergencyFundingSource.BTT_APBD) }
    var channel by rememberSaveable { mutableStateOf(DisbursementChannel.TU) }
    var title by rememberSaveable { mutableStateOf("") }
    var skStatusRef by rememberSaveable { mutableStateOf(activeSkNumber) }
    var skBttRef by rememberSaveable { mutableStateOf("") }
    var paguText by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    var reqSurat by rememberSaveable { mutableStateOf(false) }
    var reqSkDarurat by rememberSaveable { mutableStateOf(activeSkNumber.isNotBlank()) }
    var reqRkb by rememberSaveable { mutableStateOf(true) }
    var reqRab by rememberSaveable { mutableStateOf(false) }
    var reqKajiCepat by rememberSaveable { mutableStateOf(false) }
    var reqSkPosko by rememberSaveable { mutableStateOf(false) }
    var reqLaporan by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BudGold,
        unfocusedBorderColor = BudBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = BudGold,
        unfocusedLabelColor = Color(0xFF94A3B8)
    )

    if (canRecord) {
        Card(
            colors = CardDefaults.cardColors(containerColor = BudCardBg),
            border = BorderStroke(1.dp, BudBorder),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = BudGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Susun RKB / Pagu BTT atau DSP", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showForm = !showForm }) {
                        Icon(if (showForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = BudGold)
                    }
                }
                AnimatedVisibility(visible = showForm) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            EmergencyFundingSource.entries.forEach { src ->
                                FilterChip(
                                    selected = fundingSource == src,
                                    onClick = {
                                        fundingSource = src
                                        if (src == EmergencyFundingSource.DSP_BNPB) channel = DisbursementChannel.HIBAH_DSP
                                    },
                                    label = { Text(src.shortLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                                    colors = HudFilterChipDefaults.colors(accent = BudGold),
                                    border = HudFilterChipDefaults.border(selected = fundingSource == src, accent = BudGold),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul RKB (mis. Operasional Dapur & BBM Banjir)") }, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("budget_input_title"))
                        OutlinedTextField(value = paguText, onValueChange = { paguText = it.filter(Char::isDigit) }, label = { Text("Nilai Pagu (Rupiah)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("budget_input_pagu"))
                        OutlinedTextField(value = skStatusRef, onValueChange = { skStatusRef = it }, label = { Text("No. SK Status Keadaan Darurat (Wajib)") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("budget_input_sk"))
                        OutlinedTextField(value = skBttRef, onValueChange = { skBttRef = it }, label = { Text("No. SK Penggunaan BTT / Surat Permohonan DSP") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DisbursementChannel.entries.forEach { ch ->
                                FilterChip(
                                    selected = channel == ch,
                                    onClick = { channel = ch },
                                    label = { Text(ch.shortLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                                    colors = HudFilterChipDefaults.colors(accent = BudGold),
                                    border = HudFilterChipDefaults.border(selected = channel == ch, accent = BudGold),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Surface(
                            color = BudCyan.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, BudCyan.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("Checklist 7 Syarat Dokumen (Perban BNPB 4/2020 & Permendagri 77/2020)", color = BudCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                BudCheckRow("1. Surat Permohonan Resmi Kepala Daerah", reqSurat) { reqSurat = it }
                                BudCheckRow("2. SK Penetapan Status Keadaan Darurat", reqSkDarurat) { reqSkDarurat = it }
                                BudCheckRow("3. RKB / Rencana Operasi & Batas Waktu", reqRkb) { reqRkb = it }
                                BudCheckRow("4. Rincian Anggaran Biaya (RAB)", reqRab) { reqRab = it }
                                BudCheckRow("5. Hasil Kaji Cepat / Rekomendasi Teknis", reqKajiCepat) { reqKajiCepat = it }
                                BudCheckRow("6. SK Pembentukan Posko PDB", reqSkPosko) { reqSkPosko = it }
                                BudCheckRow("7. Laporan Awal Kejadian Bencana", reqLaporan) { reqLaporan = it }
                            }
                        }
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan RKB") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                if (saving) return@Button
                                saving = true
                                scope.launch {
                                    val pagu = paguText.toLongOrNull() ?: 0L
                                    manager.createPlan(
                                        incidentId = incidentId,
                                        fundingSource = fundingSource,
                                        planTitle = title,
                                        skStatusRef = skStatusRef,
                                        skBttRef = skBttRef,
                                        disbursementChannel = channel,
                                        totalPaguRupiah = pagu,
                                        startDateIso = EmergencyBudgetEvaluator.todayIsoWib(),
                                        endDateIso = EmergencyBudgetEvaluator.todayIsoWib(),
                                        reqSuratPermohonan = reqSurat,
                                        reqSkStatusDarurat = reqSkDarurat,
                                        reqRkbOperasi = reqRkb,
                                        reqRabDetail = reqRab,
                                        reqKajiCepatTeknis = reqKajiCepat,
                                        reqSkPosko = reqSkPosko,
                                        reqLaporanKejadian = reqLaporan,
                                        notes = notes,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole,
                                        context = context
                                    ).onSuccess {
                                        Toast.makeText(context, "RKB tersimpan: ${it.planId}", Toast.LENGTH_SHORT).show()
                                        title = ""; paguText = ""; skBttRef = ""; notes = ""
                                    }.onFailure {
                                        Toast.makeText(context, it.message ?: "Gagal menyimpan RKB.", Toast.LENGTH_LONG).show()
                                    }
                                    saving = false
                                }
                            },
                            enabled = !saving,
                            colors = ButtonDefaults.buttonColors(containerColor = BudGold, contentColor = Color(0xFF0A0F1A)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("budget_save_rkb_button")
                        ) {
                            Text(if (saving) "Menyimpan..." else "Simpan RKB / Pagu (Offline-First)", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    Text("Daftar RKB / Pagu (${plans.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    if (plans.isEmpty()) {
        Text("Belum ada RKB BTT/DSP tercatat.", color = Color(0xFF94A3B8), fontSize = 12.sp)
    } else {
        plans.forEach { p ->
            val spent = expenses.filter { it.planId == p.planId }.sumOf { it.amountRupiah }
            val (reqDone, reqTotal) = EmergencyBudgetEvaluator.computeDspChecklistScore(
                p.reqSuratPermohonan, p.reqSkStatusDarurat, p.reqRkbOperasi,
                p.reqRabDetail, p.reqKajiCepatTeknis, p.reqSkPosko, p.reqLaporanKejadian
            )
            val src = EmergencyFundingSource.fromCode(p.fundingSource)
            val st = BudgetPlanStatus.fromCode(p.status)
            val stColor = when (st) {
                BudgetPlanStatus.DISETUJUI, BudgetPlanStatus.SELESAI_LPJ -> BudGreen
                BudgetPlanStatus.DITOLAK -> BudRed
                else -> BudGold
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = BudCardBg),
                border = BorderStroke(1.dp, if (spent > p.totalPaguRupiah) BudRed else BudBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.planTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        BudBadge(st.shortLabel, stColor)
                    }
                    Text("${p.planId} • ${src.shortLabel} (${DisbursementChannel.fromCode(p.disbursementChannel).shortLabel}) • Syarat: $reqDone/$reqTotal", color = Color(0xFF94A3B8), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Text("Pagu: ${EmergencyBudgetEvaluator.formatRupiah(p.totalPaguRupiah)} • Serapan: ${EmergencyBudgetEvaluator.formatRupiah(spent)}", color = BudCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    Text("SK Status: ${p.skStatusRef} • ${src.refundTargetLabel}", color = Color(0xFFCBD5E1), fontSize = 10.sp)
                    if (p.approvedByName.isNotBlank()) {
                        val tteNip = if (p.approvedByNip.isNotBlank()) " (NIP ${p.approvedByNip})" else ""
                        val tteTime = if (p.approvedAt > 0L) " • ${EmergencyBudgetEvaluator.formatTimestampWib(p.approvedAt)}" else ""
                        val tteLabel = if (st == BudgetPlanStatus.DITOLAK) "Ditolak" else "Disetujui TTE"
                        Text(
                            text = "$tteLabel: ${p.approvedByName}$tteNip$tteTime",
                            color = if (st == BudgetPlanStatus.DITOLAK) BudRed else BudGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (canRecord) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (st == BudgetPlanStatus.DRAFT_RKB) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            manager.advancePlanStatus(
                                                planId = p.planId,
                                                newStatus = BudgetPlanStatus.DIAJUKAN,
                                                officerRole = officerRole,
                                                context = context,
                                                officerName = officerName,
                                                officerNip = officerNip
                                            ).onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Ajukan", fontSize = 10.sp)
                                }
                            }
                            if (canApprove && st == BudgetPlanStatus.DIAJUKAN) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            manager.advancePlanStatus(
                                                planId = p.planId,
                                                newStatus = BudgetPlanStatus.DISETUJUI,
                                                officerRole = officerRole,
                                                context = context,
                                                officerName = officerName,
                                                officerNip = officerNip
                                            ).onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                        }
                                    },
                                    border = BorderStroke(1.dp, BudGreen.copy(alpha = 0.7f)),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Setujui Pagu", color = BudGreen, fontSize = 10.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            manager.advancePlanStatus(
                                                planId = p.planId,
                                                newStatus = BudgetPlanStatus.DITOLAK,
                                                officerRole = officerRole,
                                                context = context,
                                                officerName = officerName,
                                                officerNip = officerNip
                                            ).onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                        }
                                    },
                                    border = BorderStroke(1.dp, BudRed.copy(alpha = 0.7f)),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Tolak", color = BudRed, fontSize = 10.sp)
                                }
                            }
                            if (canApprove && st == BudgetPlanStatus.DISETUJUI) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            manager.advancePlanStatus(
                                                planId = p.planId,
                                                newStatus = BudgetPlanStatus.SELESAI_LPJ,
                                                officerRole = officerRole,
                                                context = context,
                                                officerName = officerName,
                                                officerNip = officerNip
                                            ).onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Tandai Selesai LPJ", fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BudgetExpenseSection(
    plans: List<EmergencyBudgetPlanEntity>,
    expenses: List<EmergencyBudgetExpenseEntity>,
    canRecord: Boolean,
    officerName: String,
    officerNip: String,
    officerRole: String,
    manager: EmergencyBudgetManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedPlanId by rememberSaveable { mutableStateOf(plans.firstOrNull()?.planId.orEmpty()) }
    var planMenuOpen by remember { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf(EmergencyBudgetCategory.LOGISTIK_DAPUR_UMUM) }
    var method by rememberSaveable { mutableStateOf(ProcurementMethod.SWAKELOLA) }
    var description by rememberSaveable { mutableStateOf("") }
    var vendor by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var evidenceNo by rememberSaveable { mutableStateOf("") }
    var evidenceUri by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            evidenceUri = uri.toString()
            Toast.makeText(context, "Lampiran foto bukti SPJ terpilih.", Toast.LENGTH_SHORT).show()
        }
    }

    val selectedPlan = plans.firstOrNull { it.planId == selectedPlanId } ?: plans.firstOrNull()
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BudGold,
        unfocusedBorderColor = BudBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = BudGold,
        unfocusedLabelColor = Color(0xFF94A3B8)
    )

    if (canRecord) {
        if (plans.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = BudCardBg), border = BorderStroke(1.dp, BudGold.copy(alpha = 0.5f)), shape = RoundedCornerShape(12.dp)) {
                Text("Buat terlebih dahulu minimal 1 dokumen RKB / Pagu di tab 'RKB & Pagu' sebelum mencatat serapan harian.", color = BudGold, fontSize = 12.sp, modifier = Modifier.padding(14.dp))
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = BudCardBg), border = BorderStroke(1.dp, BudBorder), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Catat Realisasi Harian (BKU BTT/DSP)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    ExposedDropdownMenuBox(expanded = planMenuOpen, onExpandedChange = { planMenuOpen = it }) {
                        OutlinedTextField(
                            value = selectedPlan?.let { "${it.planTitle} (${EmergencyFundingSource.fromCode(it.fundingSource).shortLabel})" } ?: "Pilih RKB",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Pilih RKB / Pagu Induk") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = planMenuOpen) },
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = planMenuOpen, onDismissRequest = { planMenuOpen = false }) {
                            plans.forEach { p ->
                                DropdownMenuItem(text = { Text("${p.planTitle} (${p.planId})") }, onClick = { selectedPlanId = p.planId; planMenuOpen = false })
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EmergencyBudgetCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.shortLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                                colors = HudFilterChipDefaults.colors(accent = BudGold),
                                border = HudFilterChipDefaults.border(selected = category == cat, accent = BudGold),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProcurementMethod.entries.forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.shortLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                                colors = HudFilterChipDefaults.colors(accent = BudCyan),
                                border = HudFilterChipDefaults.border(selected = method == m, accent = BudCyan),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Uraian Belanja (mis. BBM Solar Excavator 200 L)") }, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("budget_input_desc"))
                    OutlinedTextField(value = vendor, onValueChange = { vendor = it }, label = { Text("Penyedia / Penerima") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("budget_input_vendor"))
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it.filter(Char::isDigit) }, label = { Text("Nominal Realisasi (Rupiah)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("budget_input_amount"))
                    OutlinedTextField(value = evidenceNo, onValueChange = { evidenceNo = it }, label = { Text("No. Nota / Kuitansi / BA Serah Terima") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("budget_input_evidence"))
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        border = BorderStroke(1.dp, BudCyan.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, tint = BudCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (evidenceUri.isNotBlank()) "Foto Bukti Terlampir ✓" else "Lampirkan Foto Nota/SPJ (Photo Picker)", color = BudCyan, fontSize = 11.sp)
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan Transaksi") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val plan = selectedPlan ?: return@Button
                            if (saving) return@Button
                            saving = true
                            scope.launch {
                                val amt = amountText.toLongOrNull() ?: 0L
                                manager.recordExpense(
                                    plan = plan,
                                    category = category,
                                    procurementMethod = method,
                                    description = description,
                                    vendorOrReceiver = vendor,
                                    amountRupiah = amt,
                                    expenseDateIso = EmergencyBudgetEvaluator.todayIsoWib(),
                                    evidenceNumber = evidenceNo,
                                    evidenceUri = evidenceUri,
                                    notes = notes,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Realisasi tercatat: ${it.expenseId}", Toast.LENGTH_SHORT).show()
                                    description = ""; vendor = ""; amountText = ""; evidenceNo = ""; evidenceUri = ""; notes = ""
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "Gagal menyimpan transaksi.", Toast.LENGTH_LONG).show()
                                }
                                saving = false
                            }
                        },
                        enabled = !saving,
                        colors = ButtonDefaults.buttonColors(containerColor = BudGold, contentColor = Color(0xFF0A0F1A)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("budget_save_expense_button")
                    ) {
                        Text(if (saving) "Menyimpan..." else "Simpan Realisasi Harian", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    Text("Riwayat Belanja Harian (${expenses.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    expenses.forEach { e ->
        BudgetExpenseCard(e, showVerifyActions = false, canVerify = false, onVerify = {})
    }
}

@Composable
private fun BudgetSpjVerificationSection(
    expenses: List<EmergencyBudgetExpenseEntity>,
    canVerify: Boolean,
    officerName: String,
    officerRole: String,
    manager: EmergencyBudgetManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Card(colors = CardDefaults.cardColors(containerColor = BudCardBg), border = BorderStroke(1.dp, BudCyan.copy(alpha = 0.4f)), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = BudCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Verifikasi SPJ & Pemisahan Fungsi (BKU)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Text(
                if (canVerify) "Anda memiliki otoritas verifikasi SPJ Sah / Perlu Revisi (Manajer / Kalaksa / Sekretaris / Pengawas / Koord. Administrasi / Bendahara)."
                else "Pemisahan fungsi aktif: Operator / TRC / Logistik mencatat belanja, sedangkan pengesahan SPJ dilakukan pejabat verifikator.",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
        }
    }
    if (expenses.isEmpty()) {
        Text("Belum ada transaksi untuk diverifikasi.", color = Color(0xFF94A3B8), fontSize = 12.sp)
    } else {
        expenses.forEach { e ->
            BudgetExpenseCard(
                e = e,
                showVerifyActions = true,
                canVerify = canVerify,
                onVerify = { target ->
                    scope.launch {
                        manager.verifyExpenseSpj(e, target, officerName, officerRole, context)
                            .onSuccess { Toast.makeText(context, "${e.expenseId} -> ${target.shortLabel}", Toast.LENGTH_SHORT).show() }
                            .onFailure { Toast.makeText(context, it.message ?: "Gagal memverifikasi SPJ.", Toast.LENGTH_LONG).show() }
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetExpenseCard(
    e: EmergencyBudgetExpenseEntity,
    showVerifyActions: Boolean,
    canVerify: Boolean,
    onVerify: (SpjVerificationStatus) -> Unit
) {
    val st = SpjVerificationStatus.fromCode(e.spjStatus)
    val stColor = when (st) {
        SpjVerificationStatus.TERVERIFIKASI_SAH -> BudGreen
        SpjVerificationStatus.MENUNGGU_VERIFIKASI -> BudGold
        SpjVerificationStatus.PERLU_REVISI -> BudRed
        SpjVerificationStatus.BELUM_SPJ -> Color(0xFF94A3B8)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = BudCardBg),
        border = BorderStroke(1.dp, stColor.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(e.description, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                BudBadge(st.shortLabel, stColor)
            }
            Text(
                "${EmergencyBudgetEvaluator.formatRupiah(e.amountRupiah)} • ${EmergencyBudgetCategory.fromCode(e.category).shortLabel} • ${ProcurementMethod.fromCode(e.procurementMethod).shortLabel}",
                color = BudGold,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Text("Penyedia: ${e.vendorOrReceiver} • Bukti: ${e.evidenceNumber.ifBlank { "Belum ada" }} • ${e.expenseDateIso}", color = Color(0xFFCBD5E1), fontSize = 10.sp)
            if (e.verifiedByName.isNotBlank()) {
                Text("Diverifikasi oleh: ${e.verifiedByName}", color = BudGreen, fontSize = 10.sp)
            }
            if (showVerifyActions && canVerify && st != SpjVerificationStatus.TERVERIFIKASI_SAH) {
                HorizontalDivider(color = BudBorder.copy(alpha = 0.5f))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onVerify(SpjVerificationStatus.TERVERIFIKASI_SAH) }, border = BorderStroke(1.dp, BudGreen.copy(alpha = 0.7f))) {
                        Text("Verifikasi SPJ Sah", color = BudGreen, fontSize = 10.sp)
                    }
                    OutlinedButton(onClick = { onVerify(SpjVerificationStatus.PERLU_REVISI) }, border = BorderStroke(1.dp, BudRed.copy(alpha = 0.7f))) {
                        Text("Perlu Revisi", color = BudRed, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetLegalBasisSection() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BttDspLegalBasisCatalog.ALL_REGULATIONS.forEach { reg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = BudCardBg),
                border = BorderStroke(1.dp, BudGold.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Gavel, contentDescription = null, tint = BudGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(reg.regulationNumber, color = BudGold, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    }
                    Text(reg.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(reg.keyProvision, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    Text("Penerapan: ${reg.operationalImpact}", color = BudCyan, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun BudCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, colors = CheckboxDefaults.colors(checkedColor = BudCyan))
        Text(label, color = Color.White, fontSize = 10.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun BudBadge(text: String, accent: Color) {
    Surface(color = accent.copy(alpha = 0.16f), border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)), shape = RoundedCornerShape(6.dp)) {
        Text(text, color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
    }
}
