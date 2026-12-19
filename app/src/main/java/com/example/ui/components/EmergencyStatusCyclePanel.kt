package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.example.data.local.EmergencyStatusCycleLogEntity
import com.example.data.repository.EmergencyStatusCycleManager
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.IncidentCommandRepository
import com.example.model.EmergencyCycleActionType
import com.example.model.EmergencyCycleAlertSeverity
import com.example.model.EmergencyCycleDecisionRequest
import com.example.model.EmergencyLifecyclePhase
import com.example.model.EmergencyStatusCycleEvaluator
import com.example.model.EmergencyStatusLegalBasisCatalog
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private val CycleBg = Color(0xFF0B1626)
private val CycleCardBg = Color(0xFF152236)
private val CycleBorder = Color(0xFF334155)
private val CycleCyan = Color(0xFF38BDF8)
private val CycleAmber = Color(0xFFFBBF24)
private val CycleOrange = Color(0xFFEA580C)
private val CycleGreen = Color(0xFF16A34A)
private val CycleRed = Color(0xFFDC2626)

/**
 * Panel Tactical/Dark HUD untuk mengelola **Siklus Waktu Resmi Status Keadaan Darurat Bencana**:
 * `Normal -> Siaga Darurat -> Tanggap Darurat -> Transisi Darurat ke Pemulihan -> Normal`
 *
 * Seluruh parameter & dasar hukum mengacu pada regulasi riil Indonesia:
 * - UU No. 24 Tahun 2007 (Pasal 48, Pasal 50 ayat 1, Pasal 51 ayat 2)
 * - PP No. 21 Tahun 2008 (Pasal 23 ayat 1–2 & Penjelasan Pasal 26)
 * - PP No. 22 Tahun 2008 (Pendanaan & Pengelolaan Bantuan Bencana)
 * - Perka BNPB No. 3 Tahun 2016 (SKPDB)
 * - Peraturan BNPB No. 4 Tahun 2020 (Dana Siap Pakai & Definisi Transisi Darurat)
 * - Peraturan BNPB No. 3 Tahun 2022 (Pemulihan Segera Prasarana & Sarana Vital)
 * - Permendagri No. 77 Tahun 2020 (Belanja Tidak Terduga / BTT Daerah)
 * - Permendagri No. 83/2022 & Perbup Mukomuko No. 16/2024 (Penomoran & Tata Naskah)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmergencyStatusCyclePanel(
    commandRecord: IncidentCommandRecord,
    icsRepo: IncidentCommandRepository,
    officerName: String,
    officerNip: String,
    officerRole: String,
    canEditIcAndSk: Boolean,
    onOpenStatusStatementDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { EmergencyStatusCycleManager.createDefault(context) }

    DisposableEffect(context, manager) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    val cycleLogs by manager.observeCycleLogs(commandRecord.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val extensionCount = remember(cycleLogs) {
        cycleLogs.count { it.actionType == EmergencyCycleActionType.PERPANJANGAN.code }
    }
    val pendingRelayCount = remember(cycleLogs) {
        cycleLogs.count { it.syncStatus == EmergencyStatusCycleManager.STATUS_PENDING_RELAY }
    }

    val snapshot = remember(commandRecord, extensionCount) {
        EmergencyStatusCycleEvaluator.evaluate(
            commandRecord = commandRecord,
            extensionCount = extensionCount
        )
    }

    val severityColor = when (snapshot.severity) {
        EmergencyCycleAlertSeverity.NORMAL -> Color(0xFF94A3B8)
        EmergencyCycleAlertSeverity.AMAN -> CycleGreen
        EmergencyCycleAlertSeverity.PERINGATAN_H3 -> CycleAmber
        EmergencyCycleAlertSeverity.KRITIS_H1 -> CycleOrange
        EmergencyCycleAlertSeverity.KEDALUWARSA -> CycleRed
    }

    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Aksi SK, 1 = Dasar Hukum, 2 = Riwayat
    var actionType by rememberSaveable { mutableStateOf(EmergencyCycleActionType.PERPANJANGAN) }
    var targetPhase by rememberSaveable(commandRecord.status) {
        mutableStateOf(
            when (snapshot.phase) {
                EmergencyLifecyclePhase.NORMAL -> EmergencyLifecyclePhase.SIAGA_DARURAT
                else -> snapshot.phase
            }
        )
    }
    var skNumberInput by rememberSaveable(commandRecord.skSkpdbNumber) {
        mutableStateOf(commandRecord.skSkpdbNumber)
    }
    var skDateInput by rememberSaveable { mutableStateOf(EmergencyStatusCycleEvaluator.todayIsoWib()) }
    var startDateInput by rememberSaveable(commandRecord.skpdbActivatedAt) {
        mutableStateOf(
            commandRecord.skpdbActivatedAt.takeIf { EmergencyStatusCycleEvaluator.isValidIsoDate(it) }
                ?: EmergencyStatusCycleEvaluator.todayIsoWib()
        )
    }
    var durationDaysInput by rememberSaveable(commandRecord.skSkpdbActiveDurationDays) {
        mutableIntStateOf(commandRecord.skSkpdbActiveDurationDays.coerceIn(1, 365))
    }
    var extensionNoInput by rememberSaveable(extensionCount) {
        mutableIntStateOf((extensionCount + 1).coerceAtLeast(1))
    }
    var rationaleInput by rememberSaveable { mutableStateOf("") }
    var sarEvaluated by rememberSaveable { mutableStateOf(false) }
    var showSkDatePicker by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }

    if (showSkDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = parseCycleIsoToMillis(skDateInput)
        )
        DatePickerDialog(
            onDismissRequest = { showSkDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            skDateInput = formatCycleMillisToIso(it)
                        }
                        showSkDatePicker = false
                    }
                ) { Text("PILIH TANGGAL", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSkDatePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = pickerState) }
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = parseCycleIsoToMillis(startDateInput)
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            startDateInput = formatCycleMillisToIso(it)
                        }
                        showStartDatePicker = false
                    }
                ) { Text("PILIH TANGGAL", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = pickerState) }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CycleCardBg),
        border = BorderStroke(1.5.dp, severityColor.copy(alpha = 0.85f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_emergency_status_cycle")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header & Status Alert Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = "Siklus Waktu Status Darurat",
                        tint = severityColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "1B. SIKLUS RESMI STATUS & MASA SK DARURAT",
                            fontSize = 11.2.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CycleCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "UU 24/2007 • PP 21/2008 • Perka 3/2016 • Perban 4/2020 • Permendagri 77/2020",
                            fontSize = 9.sp,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                                    if (synced > 0) "Tersinkron $synced log SK ke Firestore." else "Seluruh log SK sudah mutakhir / offline.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.testTag("btn_cycle_manual_sync")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = "Sinkronkan log siklus darurat",
                        tint = if (pendingRelayCount > 0) CycleAmber else Color(0xFF86EFAC),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Status Badges Row (anti-overflow / softWrap = false)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CycleBadge(
                    text = snapshot.severity.badgeLabel,
                    bg = severityColor.copy(alpha = 0.22f),
                    fg = if (snapshot.severity == EmergencyCycleAlertSeverity.AMAN) Color(0xFF86EFAC) else severityColor,
                    border = severityColor
                )
                CycleBadge(
                    text = snapshot.phase.shortLabel,
                    bg = Color(0xFF0C1A2E),
                    fg = CycleCyan,
                    border = CycleCyan.copy(alpha = 0.6f)
                )
                if (extensionCount > 0) {
                    CycleBadge(
                        text = "Perpanjangan ke-$extensionCount",
                        bg = Color(0xFF1E293B),
                        fg = CycleAmber,
                        border = CycleAmber.copy(alpha = 0.55f)
                    )
                }
                if (EmergencyStatusCycleEvaluator.isPerluPerpanjangan(snapshot)) {
                    CycleBadge(
                        text = EmergencyStatusCycleEvaluator.FLAG_PERLU_PERPANJANGAN,
                        bg = CycleRed.copy(alpha = 0.24f),
                        fg = Color(0xFFFCA5A5),
                        border = CycleRed
                    )
                }
                if (pendingRelayCount > 0) {
                    CycleBadge(
                        text = "PENDING_RELAY: $pendingRelayCount",
                        bg = CycleOrange.copy(alpha = 0.22f),
                        fg = Color(0xFFFDBA74),
                        border = CycleOrange
                    )
                }
            }

            // 2. Countdown Card & SAR 7-Day Monitor
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CycleBg,
                border = BorderStroke(1.dp, CycleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = snapshot.headline,
                        fontSize = 11.8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = if (snapshot.severity == EmergencyCycleAlertSeverity.KEDALUWARSA) {
                            Color(0xFFFCA5A5)
                        } else {
                            Color.White
                        }
                    )
                    if (snapshot.phase != EmergencyLifecyclePhase.NORMAL) {
                        LinearProgressIndicator(
                            progress = { snapshot.progressRatio },
                            color = severityColor,
                            trackColor = Color(0xFF1E293B),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Mulai: ${EmergencyStatusCycleEvaluator.formatIndoDate(snapshot.startDateIso)}",
                                fontSize = 9.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = "Berakhir: ${EmergencyStatusCycleEvaluator.formatIndoDate(snapshot.endDateIso)}",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                        Text(
                            text = "SK Aktif: ${snapshot.skNumber}",
                            fontSize = 10.sp,
                            color = CycleCyan
                        )
                    }

                    // Khusus Tanggap Darurat: Indikator Evaluasi SAR Optimal 7 Hari (PP 21/2008)
                    snapshot.sarOptimalRemainingDays?.let { sarRem ->
                        val sarExceeded = sarRem < 0
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (sarExceeded) CycleRed.copy(alpha = 0.18f) else Color(0xFF0F2537),
                            border = BorderStroke(
                                1.dp,
                                if (sarExceeded) CycleRed else CycleCyan.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (sarExceeded) Icons.Default.Warning else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (sarExceeded) Color(0xFFFCA5A5) else CycleCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (sarExceeded) {
                                        "Evaluasi SAR 7 Hari (PP 21/2008): Melewati batas optimal ${abs(sarRem)} hari — wajib rapat evaluasi Basarnas/BPBD."
                                    } else {
                                        "Operasi SAR Optimal (PP 21/2008): Sisa $sarRem hari dari jendela 7 hari pertama."
                                    },
                                    fontSize = 9.6.sp,
                                    color = if (sarExceeded) Color(0xFFFECACA) else Color(0xFFBAE6FD),
                                    lineHeight = 13.sp
                                )
                            }
                        }
                    }

                    Text(
                        text = snapshot.recommendation,
                        fontSize = 10.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 14.sp
                    )
                    Text(
                        text = "BTT/DSP: ${snapshot.phase.bttDspEligibility}",
                        fontSize = 9.5.sp,
                        color = Color(0xFF86EFAC),
                        lineHeight = 13.sp
                    )
                    val activeModules = listOf(
                        "EWS/KRB" to "ews",
                        "Posko/WASH" to "posko",
                        "RFL/DVI" to "rfl_dvi",
                        "BTT/DSP" to "btt_dsp",
                        "JITUPASNA/R3P" to "jitupasna"
                    ).filter { (_, key) -> EmergencyStatusCycleEvaluator.isModulAktif(snapshot.phase, key) }
                        .joinToString(" • ") { it.first }
                    Text(
                        text = "Modul Prioritas Fase (Advisory): $activeModules",
                        fontSize = 9.sp,
                        color = CycleCyan.copy(alpha = 0.9f),
                        lineHeight = 12.5.sp
                    )
                }
            }

            // Quick Actions: Cetak SK Bupati & Share Ringkasan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenStatusStatementDialog,
                    border = BorderStroke(1.dp, CycleCyan.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_cycle_open_statement_pdf")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, tint = CycleCyan, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Draft SK Bupati",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CycleCyan,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        val text = EmergencyStatusCycleEvaluator.buildExecutiveShareText(
                            incidentName = commandRecord.incidentName,
                            location = commandRecord.location,
                            icName = commandRecord.icName,
                            snapshot = snapshot
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Siklus Status Keadaan Darurat - BPBD Mukomuko")
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Kirim Ringkasan ke Setda / Pusdalops"))
                    },
                    border = BorderStroke(1.dp, CycleAmber.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_cycle_share_summary")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = CycleAmber, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Share Ringkasan",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CycleAmber,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3. Sub-Tab Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CycleSubTabChip("Aksi SK & Fase", selectedSubTab == 0, Icons.Default.Schedule, "tab_cycle_action") {
                    selectedSubTab = 0
                }
                CycleSubTabChip("Dasar Hukum Riil (${EmergencyStatusLegalBasisCatalog.PRIMARY_REGULATIONS.size})", selectedSubTab == 1, Icons.Default.Balance, "tab_cycle_legal") {
                    selectedSubTab = 1
                }
                CycleSubTabChip("Riwayat SK (${cycleLogs.size})", selectedSubTab == 2, Icons.Default.History, "tab_cycle_history") {
                    selectedSubTab = 2
                }
            }

            HorizontalDivider(color = CycleBorder)

            when (selectedSubTab) {
                0 -> {
                    // Form Penetapan / Perpanjangan / Transisi / Pengakhiran SK
                    if (!canEditIcAndSk) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CycleRed.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CycleRed.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Mode baca saja. Hanya Manajer, Pusdalops, IC, atau Tim SKPDB yang dapat menetapkan/memperpanjang SK Status Darurat.",
                                    fontSize = 10.sp,
                                    color = Color(0xFFFCA5A5),
                                    lineHeight = 13.5.sp
                                )
                            }
                        }
                    }

                    Text("Jenis Tindakan Hukum:", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EmergencyCycleActionType.entries.forEach { type ->
                            FilterChip(
                                selected = actionType == type,
                                onClick = {
                                    actionType = type
                                    when (type) {
                                        EmergencyCycleActionType.PENUTUPAN -> targetPhase = EmergencyLifecyclePhase.NORMAL
                                        EmergencyCycleActionType.TRANSISI_FASE -> {
                                            if (targetPhase == EmergencyLifecyclePhase.NORMAL || targetPhase == snapshot.phase) {
                                                targetPhase = EmergencyLifecyclePhase.TRANSISI_DARURAT
                                            }
                                            durationDaysInput = targetPhase.defaultDurationDays.coerceAtLeast(14)
                                        }
                                        EmergencyCycleActionType.PERPANJANGAN -> {
                                            if (targetPhase == EmergencyLifecyclePhase.NORMAL) {
                                                targetPhase = EmergencyLifecyclePhase.TANGGAP_DARURAT
                                            }
                                            extensionNoInput = (extensionCount + 1).coerceAtLeast(1)
                                            // Default mulai besok setelah akhir SK lama bila masih relevan
                                            val nextDay = EmergencyStatusCycleEvaluator.addDaysToIso(snapshot.endDateIso, 1)
                                            if (EmergencyStatusCycleEvaluator.isValidIsoDate(nextDay) && snapshot.phase != EmergencyLifecyclePhase.NORMAL) {
                                                startDateInput = nextDay
                                            }
                                        }
                                        EmergencyCycleActionType.PENETAPAN -> {
                                            if (targetPhase == EmergencyLifecyclePhase.NORMAL) {
                                                targetPhase = EmergencyLifecyclePhase.SIAGA_DARURAT
                                            }
                                            startDateInput = EmergencyStatusCycleEvaluator.todayIsoWib()
                                        }
                                    }
                                },
                                label = { Text(type.label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CycleBg,
                                    labelColor = Color(0xFFCBD5E1),
                                    selectedContainerColor = CycleCyan,
                                    selectedLabelColor = Color(0xFF0F172A)
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    if (actionType != EmergencyCycleActionType.PENUTUPAN) {
                        Text("Fase Status Tujuan:", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                EmergencyLifecyclePhase.SIAGA_DARURAT,
                                EmergencyLifecyclePhase.TANGGAP_DARURAT,
                                EmergencyLifecyclePhase.TRANSISI_DARURAT
                            ).forEach { phase ->
                                val selected = targetPhase == phase
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        targetPhase = phase
                                        durationDaysInput = phase.defaultDurationDays
                                    },
                                    label = { Text(phase.displayLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = CycleBg,
                                        labelColor = Color(0xFFCBD5E1),
                                        selectedContainerColor = when (phase) {
                                            EmergencyLifecyclePhase.TANGGAP_DARURAT -> CycleRed
                                            EmergencyLifecyclePhase.SIAGA_DARURAT -> CycleOrange
                                            else -> CycleGreen
                                        },
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = skNumberInput,
                        onValueChange = { skNumberInput = it },
                        label = { Text("Nomor SK Bupati (Kode 300.2.6 / 100.3.3)") },
                        singleLine = true,
                        colors = cycleInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_cycle_sk_number")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = skDateInput,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tanggal SK") },
                            trailingIcon = {
                                IconButton(onClick = { showSkDatePicker = true }) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = "Pilih tanggal SK", tint = CycleCyan)
                                }
                            },
                            colors = cycleInputColors(),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showSkDatePicker = true }
                        )
                        if (actionType != EmergencyCycleActionType.PENUTUPAN) {
                            OutlinedTextField(
                                value = startDateInput,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Mulai Berlaku") },
                                trailingIcon = {
                                    IconButton(onClick = { showStartDatePicker = true }) {
                                        Icon(Icons.Default.CalendarMonth, contentDescription = "Pilih tanggal mulai", tint = CycleAmber)
                                    }
                                },
                                colors = cycleInputColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showStartDatePicker = true }
                            )
                        }
                    }

                    if (actionType != EmergencyCycleActionType.PENUTUPAN) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = durationDaysInput.toString(),
                                onValueChange = { v ->
                                    durationDaysInput = v.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 365) ?: 1
                                },
                                label = { Text("Durasi (Hari)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = cycleInputColors(),
                                modifier = Modifier.weight(1f)
                            )
                            if (actionType == EmergencyCycleActionType.PERPANJANGAN) {
                                OutlinedTextField(
                                    value = extensionNoInput.toString(),
                                    onValueChange = { v ->
                                        extensionNoInput = v.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 50) ?: 1
                                    },
                                    label = { Text("Perpanjangan Ke-") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    colors = cycleInputColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            targetPhase.durationPresetsDays.forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (durationDaysInput == preset) CycleCyan.copy(alpha = 0.25f) else CycleBg,
                                    border = BorderStroke(1.dp, if (durationDaysInput == preset) CycleCyan else CycleBorder),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { durationDaysInput = preset }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "$preset hari",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (durationDaysInput == preset) CycleCyan else Color(0xFFCBD5E1),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        val previewEnd = EmergencyStatusCycleEvaluator.addDaysToIso(startDateInput, (durationDaysInput - 1).coerceAtLeast(0))
                        Text(
                            text = "Periode SK Baru: ${EmergencyStatusCycleEvaluator.formatIndoDate(startDateInput)} s.d. ${EmergencyStatusCycleEvaluator.formatIndoDate(previewEnd)}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF86EFAC)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { sarEvaluated = !sarEvaluated }
                    ) {
                        Checkbox(
                            checked = sarEvaluated,
                            onCheckedChange = { sarEvaluated = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = CycleGreen,
                                uncheckedColor = Color(0xFF94A3B8)
                            )
                        )
                        Text(
                            text = "Telah dievaluasi bersama unsur TRC / Basarnas / PMI & Kaji Cepat terbaru (PP 21/2008).",
                            fontSize = 10.sp,
                            color = Color(0xFFCBD5E1),
                            lineHeight = 13.5.sp
                        )
                    }

                    OutlinedTextField(
                        value = rationaleInput,
                        onValueChange = { rationaleInput = it },
                        label = { Text("Dasar Pertimbangan / Ringkasan Evaluasi Lapangan (min. 10 huruf)") },
                        minLines = 2,
                        maxLines = 4,
                        colors = cycleInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_cycle_rationale")
                    )

                    Button(
                        enabled = canEditIcAndSk && !isSaving,
                        onClick = {
                            isSaving = true
                            scope.launch {
                                val res = manager.recordDecisionAndApply(
                                    request = EmergencyCycleDecisionRequest(
                                        actionType = actionType,
                                        targetPhase = if (actionType == EmergencyCycleActionType.PENUTUPAN) EmergencyLifecyclePhase.NORMAL else targetPhase,
                                        skNumber = skNumberInput,
                                        skDateIso = skDateInput,
                                        startDateIso = startDateInput,
                                        durationDays = durationDaysInput,
                                        extensionNumber = extensionNoInput,
                                        rationale = rationaleInput,
                                        sarEvaluated = sarEvaluated,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole
                                    ),
                                    icsRepo = icsRepo,
                                    context = context
                                )
                                isSaving = false
                                res.onSuccess {
                                    rationaleInput = ""
                                    Toast.makeText(
                                        context,
                                        "Keputusan SK ${it.phaseLabel} berhasil dicatat & disinkronkan.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Gagal menyimpan keputusan siklus darurat.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CycleGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_save_cycle_decision")
                    ) {
                        Text(
                            text = if (isSaving) "Menyimpan..." else "SIMPAN & TERAPKAN KEPUTUSAN SK",
                            fontSize = 11.2.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                1 -> {
                    // Dasar Hukum Riil Terverifikasi
                    Text(
                        text = "PAYUNG HUKUM STATUS KEADAAN DARURAT BENCANA",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CycleAmber
                    )
                    EmergencyStatusLegalBasisCatalog.PRIMARY_REGULATIONS.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = CycleBg,
                            border = BorderStroke(1.dp, CycleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${item.regulationNumber} — ${item.title}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CycleCyan
                                )
                                Text(
                                    text = "Fokus: ${item.articleFocus}",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CycleAmber
                                )
                                Text(
                                    text = item.keyProvision,
                                    fontSize = 9.8.sp,
                                    color = Color(0xFFCBD5E1),
                                    lineHeight = 13.5.sp
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = Color(0xFF0C1A2E),
                        border = BorderStroke(1.dp, CycleGreen.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "9 KEMUDAHAN AKSES (UU NO. 24/2007 PASAL 50 AYAT 1)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF86EFAC)
                            )
                            EmergencyStatusLegalBasisCatalog.EASE_OF_ACCESS_PASAL_50.forEach { line ->
                                Text(line, fontSize = 9.5.sp, color = Color(0xFFE2E8F0))
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = Color(0xFF0C1A2E),
                        border = BorderStroke(1.dp, CycleAmber.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "CAKUPAN PENGGUNAAN BTT (PERMENDAGRI NO. 77/2020)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CycleAmber
                            )
                            EmergencyStatusLegalBasisCatalog.BTT_ELIGIBLE_ACTIVITIES_PERMENDAGRI_77.forEach { line ->
                                Text("• $line", fontSize = 9.5.sp, color = Color(0xFFE2E8F0))
                            }
                        }
                    }
                }

                else -> {
                    // Riwayat SK / Audit Log Kronologis
                    if (cycleLogs.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CycleBg,
                            border = BorderStroke(1.dp, CycleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada riwayat penetapan/perpanjangan SK tercatat secara lokal. Setiap keputusan baru pada tab 'Aksi SK & Fase' akan diarsipkan sebagai jejak audit permanen.",
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier.padding(12.dp),
                                lineHeight = 14.sp
                            )
                        }
                    } else {
                        cycleLogs.forEach { log ->
                            CycleHistoryRowCard(log = log)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleHistoryRowCard(log: EmergencyStatusCycleLogEntity) {
    val actionLabel = EmergencyCycleActionType.fromCode(log.actionType).label
    val isSynced = log.syncStatus == EmergencyStatusCycleManager.STATUS_SENT_CLOUD
    val timeText = remember(log.createdAt) {
        SimpleDateFormat("dd MMM yyyy HH:mm 'WIB'", Locale("id", "ID"))
            .apply { timeZone = TimeZone.getTimeZone("Asia/Jakarta") }
            .format(Date(log.createdAt))
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CycleBg,
        border = BorderStroke(1.dp, if (isSynced) CycleGreen.copy(alpha = 0.5f) else CycleOrange.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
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
                    text = if (log.extensionNumber > 0) "$actionLabel #${log.extensionNumber}" else actionLabel,
                    fontSize = 10.8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CycleCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                )
                CycleBadge(
                    text = if (isSynced) "SENT_CLOUD" else "PENDING_RELAY",
                    bg = (if (isSynced) CycleGreen else CycleOrange).copy(alpha = 0.2f),
                    fg = if (isSynced) Color(0xFF86EFAC) else Color(0xFFFDBA74),
                    border = if (isSynced) CycleGreen else CycleOrange
                )
            }
            Text(
                text = "${log.phaseLabel} • SK: ${log.skNumber}",
                fontSize = 10.2.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (log.durationDays > 0) {
                Text(
                    text = "Berlaku: ${EmergencyStatusCycleEvaluator.formatIndoDate(log.startDateIso)} s.d. ${EmergencyStatusCycleEvaluator.formatIndoDate(log.endDateIso)} (${log.durationDays} hari)",
                    fontSize = 9.6.sp,
                    fontFamily = FontFamily.Monospace,
                    color = CycleAmber
                )
            }
            Text(
                text = log.rationale,
                fontSize = 9.8.sp,
                color = Color(0xFFCBD5E1),
                lineHeight = 13.5.sp
            )
            Text(
                text = "Dasar: ${log.legalBasisSummary}",
                fontSize = 9.2.sp,
                color = Color(0xFF94A3B8)
            )
            Text(
                text = "Oleh: ${log.decidedByName} (${log.decidedByRole}) • $timeText",
                fontSize = 9.2.sp,
                color = Color(0xFF94A3B8)
            )
        }
    }
}

@Composable
private fun CycleSubTabChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) CycleCyan else CycleBg,
        border = BorderStroke(1.dp, if (selected) CycleCyan else CycleBorder),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CycleBadge(
    text: String,
    bg: Color,
    fg: Color,
    border: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun cycleInputColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CycleCyan,
    unfocusedBorderColor = CycleBorder,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color(0xFFE2E8F0),
    focusedLabelColor = CycleCyan,
    unfocusedLabelColor = Color(0xFF94A3B8),
    cursorColor = CycleCyan,
    focusedContainerColor = CycleBg,
    unfocusedContainerColor = CycleBg
)

private fun parseCycleIsoToMillis(iso: String): Long {
    return runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        sdf.parse(iso.trim())?.time ?: System.currentTimeMillis()
    }.getOrDefault(System.currentTimeMillis())
}

private fun formatCycleMillisToIso(millis: Long): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))
}
