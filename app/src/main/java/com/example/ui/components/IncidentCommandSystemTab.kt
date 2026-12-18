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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.IcInstructionEntry
import com.example.data.repository.IcsOfficerOption
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.IncidentCommandRepository
import com.example.data.repository.TrcRapidAssessmentState
import com.example.security.UserRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val IcsNavy = Color(0xFF0F172A)
private val IcsCard = Color(0xFF1E293B)
private val IcsBorder = Color(0xFF334155)
private val IcsCyan = Color(0xFF38BDF8)
private val IcsAmber = Color(0xFFFBBF24)
private val IcsOrange = Color(0xFFEA580C)
private val IcsGreen = Color(0xFF16A34A)
private val IcsRed = Color(0xFFDC2626)

/**
 * UI & Logika Fitur "Insiden Komando" (Incident Command System / ICS) BPBD Kabupaten Mukomuko.
 *
 * Struktur Bagian:
 * 1. Bagian Header & Status Bencana: Nama Insiden, Lokasi, dan Badge Status (Siaga / Tanggap Darurat / Pemulihan).
 * 2. Bagian Penunjukan Incident Commander (IC):
 *    - Kotak khusus "Incident Commander (IC)"
 *    - Nama IC (Text Field manual, bukan dropdown ASN BPBD, karena IC bisa dari luar instansi seperti Bupati/TNI/Polri)
 *    - Jabatan/Instansi IC (Contoh: Kepala BPBD, Bupati, Kapolres)
 *    - Nomor SK Penunjukan (Input Teks legalitas dasar penunjukan)
 *    - Tanggal SK (Date Picker)
 *    - Hak Akses (RBAC): Hanya user dengan role Manajer atau pemegang akun Pusdalops yang bisa mengedit data IC dan Nomor SK ini.
 * 3. Bagian Struktur Seksi (Dapat ditunjuk dari Database `officers`):
 *    - Seksi Operasi (TRC): Dropdown nama petugas
 *    - Seksi Perencanaan (DALA): Dropdown nama petugas
 *    - Seksi Logistik: Dropdown nama petugas
 *    - Seksi Administrasi: Dropdown nama petugas
 * 4. Bagian Papan Status & Log Komunikasi:
 *    - Ringkasan korban, relawan, logistik
 *    - Timeline instruksi dari IC
 * 5. Penyimpanan Cloud: Koleksi `incident_commands` di Firestore.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IncidentCommandSystemTab(
    assessment: TrcRapidAssessmentState,
    activePoskoCount: Int,
    criticalStockCount: Int,
    totalAsnCount: Int,
    officerName: String,
    officerNip: String,
    officerRole: String,
    highlightIcInstructionId: String? = null
) {
    val context = LocalContext.current
    val icsRepo = remember(context) { IncidentCommandRepository.getInstance(context) }

    val commandRecord by icsRepo.incidentCommand.collectAsStateWithLifecycle()
    val officersDirectory by icsRepo.officersDirectory.collectAsStateWithLifecycle()
    val cloudSyncStatus by icsRepo.lastCloudSyncStatus.collectAsStateWithLifecycle()

    val canEditIcAndSk = remember(officerRole) {
        UserRole.canEditIncidentCommanderAndSk(officerRole)
    }

    // 1. State Header & Status Bencana
    var incidentName by rememberSaveable(commandRecord.id) { mutableStateOf(commandRecord.incidentName) }
    var location by rememberSaveable(commandRecord.id) { mutableStateOf(commandRecord.location) }
    var status by rememberSaveable(commandRecord.id) { mutableStateOf(commandRecord.status) }

    LaunchedEffect(commandRecord.status, commandRecord.incidentName, commandRecord.location) {
        status = commandRecord.status
        incidentName = commandRecord.incidentName
        location = commandRecord.location
    }

    // 2. State Penunjukan Incident Commander (IC) - Input Manual & Date Picker Tanggal SK
    var icName by rememberSaveable(commandRecord.icName) { mutableStateOf(commandRecord.icName) }
    var icTitleAgency by rememberSaveable(commandRecord.icTitleAgency) { mutableStateOf(commandRecord.icTitleAgency) }
    var skNumber by rememberSaveable(commandRecord.skNumber) { mutableStateOf(commandRecord.skNumber) }
    var skDate by rememberSaveable(commandRecord.skDate) { mutableStateOf(commandRecord.skDate) }
    var showSkDatePicker by remember { mutableStateOf(false) }
    var showStatusStatementDialog by remember { mutableStateOf(false) }

    // 3. State Struktur Seksi Komando (Kredensial Resmi Personil BPBD)
    var sectionOps by rememberSaveable(commandRecord.sectionOperationsOfficer) {
        mutableStateOf(
            IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                commandRecord.sectionOperationsOfficer,
                IncidentCommandRecord.DEFAULT_SECTION_OPERATIONS_OFFICER
            )
        )
    }
    var sectionPlan by rememberSaveable(commandRecord.sectionPlanningOfficer) {
        mutableStateOf(
            IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                commandRecord.sectionPlanningOfficer,
                IncidentCommandRecord.DEFAULT_SECTION_PLANNING_OFFICER
            )
        )
    }
    var sectionLog by rememberSaveable(commandRecord.sectionLogisticsOfficer) {
        mutableStateOf(
            IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                commandRecord.sectionLogisticsOfficer,
                IncidentCommandRecord.DEFAULT_SECTION_LOGISTICS_OFFICER
            )
        )
    }
    var sectionAdm by rememberSaveable(commandRecord.sectionAdminOfficer) {
        mutableStateOf(
            IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                commandRecord.sectionAdminOfficer,
                IncidentCommandRecord.DEFAULT_SECTION_ADMIN_OFFICER
            )
        )
    }

    // 4. State Input Instruksi IC Baru
    var newInstructionText by rememberSaveable { mutableStateOf("") }
    var selectedPriority by rememberSaveable { mutableStateOf("MANDAT IC") }

    // Live ringkasan korban, relawan, dan logistik yang tersinkron dari Kaji Cepat TRC & Posko
    val liveCasualtiesSummary = remember(
        assessment.totalEvacuees,
        assessment.dead,
        assessment.missing,
        assessment.heavyInjured,
        assessment.lightInjured,
        assessment.totalVulnerable
    ) {
        "${assessment.totalEvacuees} Pengungsi (Rentan: ${assessment.totalVulnerable}) • " +
            "${assessment.dead} MD • ${assessment.missing} Hilang • ${assessment.heavyInjured} LB • ${assessment.lightInjured} LR"
    }
    val liveVolunteersSummary = remember(activePoskoCount, totalAsnCount, assessment.crossSectorPartners) {
        "$activePoskoCount Posko Aktif • $totalAsnCount Personil ASN TRC • ${assessment.crossSectorPartners.size} Unsur Relawan/Lintas Sektor"
    }
    val liveLogisticsSummary = remember(assessment.totalHousesDamaged, assessment.urgentNeeds, criticalStockCount) {
        "${assessment.totalHousesDamaged} Rumah Terdampak • ${assessment.urgentNeeds.size} Kebutuhan Mendesak • $criticalStockCount Komoditas Kritis"
    }

    LaunchedEffect(Unit) {
        icsRepo.refreshOfficersDirectory()
    }

    LaunchedEffect(liveCasualtiesSummary, liveVolunteersSummary, liveLogisticsSummary) {
        icsRepo.refreshStatusBoardSummaries(
            casualtiesSummary = liveCasualtiesSummary,
            volunteersSummary = liveVolunteersSummary,
            logisticsSummary = liveLogisticsSummary
        )
    }

    if (showSkDatePicker) {
        val initialMillis = remember(skDate) { parseIsoDateToMillis(skDate) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showSkDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            skDate = formatMillisToIsoDate(selectedMillis)
                        }
                        showSkDatePicker = false
                    },
                    modifier = Modifier.testTag("btn_confirm_sk_date")
                ) {
                    Text("PILIH TANGGAL SK", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSkDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showStatusStatementDialog) {
        DisasterStatusStatementDialog(
            commandRecord = commandRecord,
            assessment = assessment,
            onDismiss = { showStatusStatementDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_incident_command_system"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // =========================================================================================
        // 1. BAGIAN HEADER & STATUS BENCANA
        // =========================================================================================
        item {
            val statusBadgeColor = when (status) {
                IncidentCommandRecord.STATUS_TANGGAP_DARURAT -> IcsRed
                IncidentCommandRecord.STATUS_SIAGA -> IcsOrange
                else -> IcsGreen
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = IcsCard),
                border = BorderStroke(1.5.dp, statusBadgeColor.copy(alpha = 0.8f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_ics_header_status")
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
                        Text(
                            text = "1. HEADER & STATUS BENCANA (ICS)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = IcsAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = statusBadgeColor,
                            modifier = Modifier.testTag("badge_ics_disaster_status")
                        ) {
                            Text(
                                text = status.uppercase(Locale.ROOT),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    OperationalLegalBasisBadge(
                        moduleCode = "MODUL ICS",
                        isDark = true
                    )

                    OutlinedTextField(
                        value = incidentName,
                        onValueChange = { incidentName = it },
                        label = { Text("Nama Insiden Komando") },
                        minLines = 1,
                        maxLines = 2,
                        colors = icsInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_ics_incident_name")
                    )

                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Lokasi / Cakupan Wilayah Insiden") },
                        minLines = 1,
                        maxLines = 2,
                        colors = icsInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_ics_location")
                    )

                    Text(
                        text = "Pilih Badge Status Komando Bencana:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCBD5E1)
                    )
                    Text(
                        text = "Penetapan status bencana (Siaga / Tanggap Darurat) wajib didasarkan pada hasil Kaji Cepat (Rapid Assessment) TRC.",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8),
                        lineHeight = 13.5.sp
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IncidentCommandRecord.VALID_STATUSES.forEach { optionStatus ->
                            val isSelected = status == optionStatus
                            val chipColor = when (optionStatus) {
                                IncidentCommandRecord.STATUS_TANGGAP_DARURAT -> IcsRed
                                IncidentCommandRecord.STATUS_SIAGA -> IcsOrange
                                else -> IcsGreen
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val res = icsRepo.updateIncidentHeaderAndStatus(
                                        incidentName = incidentName,
                                        location = location,
                                        status = optionStatus,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole
                                    )
                                    res.onSuccess { updated ->
                                        status = updated.status
                                        Toast.makeText(
                                            context,
                                            "Status Komando diperbarui ke ${updated.status}.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }.onFailure { err ->
                                        status = commandRecord.status
                                        Toast.makeText(
                                            context,
                                            err.message ?: "Perubahan status ditolak oleh Aturan Mutlak SKPDB.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                label = {
                                    Text(
                                        text = optionStatus,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (optionStatus == IncidentCommandRecord.STATUS_TANGGAP_DARURAT) {
                                            Icons.Default.Warning
                                        } else {
                                            Icons.Default.CheckCircle
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = IcsNavy,
                                    labelColor = Color(0xFFCBD5E1),
                                    selectedContainerColor = chipColor,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White
                                ),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .testTag("chip_ics_status_${optionStatus.replace(" ", "_")}")
                            )
                        }
                    }

                    if (!canEditIcAndSk) {
                        Text(
                            text = "🔒 Perubahan Status Darurat Bencana terkunci khusus Manajer, Pusdalops, IC, atau Tim SKPDB.",
                            fontSize = 9.8.sp,
                            color = Color(0xFFFCA5A5),
                            lineHeight = 13.5.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = Color(0xFF86EFAC),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = cloudSyncStatus,
                            fontSize = 10.sp,
                            color = Color(0xFF86EFAC)
                        )
                    }

                    OutlinedButton(
                        onClick = { showStatusStatementDialog = true },
                        border = BorderStroke(1.dp, IcsCyan.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_ics_open_status_statement")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = IcsCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SURAT PERNYATAAN STATUS BENCANA (BUPATI)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = IcsCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // =========================================================================================
        // 1B. SIKLUS WAKTU RESMI STATUS & MASA BERLAKU SK DARURAT (UU 24/2007 • PP 21/2008 • PERBAN 4/2020)
        // =========================================================================================
        item {
            EmergencyStatusCyclePanel(
                commandRecord = commandRecord,
                icsRepo = icsRepo,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole,
                canEditIcAndSk = canEditIcAndSk,
                onOpenStatusStatementDialog = { showStatusStatementDialog = true }
            )
        }

        // =========================================================================================
        // 2. BAGIAN PENUNJUKAN INCIDENT COMMANDER (IC) — INPUT MANUAL & LEGALITAS SK
        // =========================================================================================
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1A2E)),
                border = BorderStroke(1.5.dp, if (canEditIcAndSk) IcsAmber else IcsBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("box_incident_commander_ic")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    imageVector = Icons.Default.MilitaryTech,
                                    contentDescription = null,
                                    tint = IcsAmber,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Incident Commander (IC)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = IcsAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (canEditIcAndSk) IcsGreen.copy(alpha = 0.2f) else IcsRed.copy(alpha = 0.25f),
                                border = BorderStroke(
                                    1.dp,
                                    if (canEditIcAndSk) Color(0xFF4ADE80) else Color(0xFFF87171)
                                )
                            ) {
                                Text(
                                    text = if (canEditIcAndSk) "AKSES EDIT: KOMANDO" else "TERKUNCI (READ-ONLY)",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (canEditIcAndSk) Color(0xFF86EFAC) else Color(0xFFFCA5A5),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "Kewenangan Mutlak Kepala Daerah • Kalaksa Mengusulkan",
                            fontSize = 10.5.sp,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Keterangan Kebijakan Penunjukan IC Lintas Instansi
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IcsNavy,
                        border = BorderStroke(1.dp, IcsCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "MEKANISME PENUNJUKAN IC (KEWENANGAN MUTLAK KEPALA DAERAH):",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = IcsCyan
                            )
                            Text(
                                text = "Penunjukan Incident Commander (IC) mutlak merupakan kewenangan Kepala Daerah (Bupati), sedangkan Kalaksa BPBD hanya mengusulkan. Nama IC diinput manual sesuai SK Kepala Daerah (dapat berasal dari unsur Bupati/Wakil Bupati, Dandim/TNI, Kapolres/Polri, atau Kalaksa BPBD) setelah penetapan status berdasarkan hasil Kaji Cepat TRC.",
                                fontSize = 10.sp,
                                color = Color(0xFFCBD5E1),
                                lineHeight = 14.sp
                            )
                        }
                    }

                    if (!canEditIcAndSk) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF450A0A),
                            border = BorderStroke(1.dp, Color(0xFFF87171)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_ics_ic_rbac_locked")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Terkunci RBAC",
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Hak Akses Terbatas: Pencatatan/pembaruan data Incident Commander (IC) sesuai SK Kepala Daerah dan Nomor SK hanya terbuka bagi user dengan role Manajer atau pemegang akun Pusdalops. Role Anda saat ini: ${officerRole.ifBlank { "Petugas Lapangan" }}.",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFECACA),
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }

                    // Input 1: Nama IC (Manual Text Field - BUKAN Dropdown ASN BPBD)
                    OutlinedTextField(
                        value = icName,
                        onValueChange = { if (canEditIcAndSk) icName = it },
                        enabled = canEditIcAndSk,
                        label = { Text("Nama IC (Bupati / TNI / Polri / Kalaksa)") },
                        placeholder = { Text("Contoh: CHOIRUL HUDA / Letkol Inf ... / AKBP ...") },
                        minLines = 1,
                        maxLines = 2,
                        colors = icsInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_ics_ic_name")
                    )

                    // Input 2: Jabatan/Instansi IC (Manual Text Field)
                    OutlinedTextField(
                        value = icTitleAgency,
                        onValueChange = { if (canEditIcAndSk) icTitleAgency = it },
                        enabled = canEditIcAndSk,
                        label = { Text("Jabatan / Instansi IC (Contoh: Kepala BPBD, Bupati, Kapolres)") },
                        placeholder = { Text("Contoh: Kepala BPBD / Bupati Mukomuko / Kapolres / Dandim 0428") },
                        minLines = 1,
                        maxLines = 2,
                        colors = icsInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_ics_ic_title_agency")
                    )

                    // Input 3: Nomor SK Penunjukan
                    OutlinedTextField(
                        value = skNumber,
                        onValueChange = { if (canEditIcAndSk) skNumber = it },
                        enabled = canEditIcAndSk,
                        label = { Text("Nomor SK Penunjukan (Legalitas Dasar Penunjukan IC • Klasifikasi 100.3.3)") },
                        placeholder = { Text("Contoh: ${com.example.model.OfficialDocumentNumbering.DEFAULT_IC_SK_NUMBER}") },
                        minLines = 1,
                        maxLines = 2,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Gavel,
                                contentDescription = null,
                                tint = IcsAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = icsInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_ics_sk_number")
                    )

                    // Input 4: Tanggal SK (Date Picker)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = canEditIcAndSk) { showSkDatePicker = true }
                        ) {
                            OutlinedTextField(
                                value = skDate,
                                onValueChange = { if (canEditIcAndSk) skDate = it },
                                enabled = canEditIcAndSk,
                                readOnly = true,
                                label = { Text("Tanggal SK Penunjukan") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = "Pilih Tanggal SK",
                                        tint = IcsCyan
                                    )
                                },
                                colors = icsInputColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_ics_sk_date")
                            )
                        }
                        OutlinedButton(
                            onClick = { if (canEditIcAndSk) showSkDatePicker = true },
                            enabled = canEditIcAndSk,
                            border = BorderStroke(1.dp, if (canEditIcAndSk) IcsCyan else IcsBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("btn_ics_sk_date_picker")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Buka Date Picker Tanggal SK",
                                tint = if (canEditIcAndSk) IcsCyan else Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pilih Tanggal",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (canEditIcAndSk) IcsCyan else Color(0xFF64748B)
                            )
                        }
                    }

                    if (canEditIcAndSk) {
                        Button(
                            onClick = {
                                val res = icsRepo.updateIncidentCommanderAndSk(
                                    icName = icName,
                                    icTitleAgency = icTitleAgency,
                                    skNumber = skNumber,
                                    skDate = skDate,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole
                                )
                                res.onSuccess {
                                    val headerRes = icsRepo.updateIncidentHeaderAndStatus(
                                        incidentName = incidentName,
                                        location = location,
                                        status = status,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole
                                    )
                                    headerRes.onSuccess {
                                        Toast.makeText(
                                            context,
                                            "Data Incident Commander (IC) & Nomor SK Kepala Daerah berhasil disimpan ke Firestore incident_commands!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }.onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.message ?: "IC tersimpan, namun header/status belum valid.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Gagal menyimpan data IC & SK",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IcsOrange),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_ics_save_ic_sk")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SIMPAN DATA IC & NOMOR SK",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================================
        // 2B. SKEMA KHUSUS SKPDB — POSKO UTAMA, POS LAPANGAN, WADAN, STAF KOMANDO & SK AKTIVASI
        // =========================================================================================
        item {
            SkpdbPoskoAndCommandStaffCard(
                commandRecord = commandRecord,
                officersDirectory = officersDirectory,
                icsRepo = icsRepo,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole,
                canEditIcAndSk = canEditIcAndSk
            )
        }

        // =========================================================================================
        // 3. BAGIAN STRUKTUR SEKSI KOMANDO (STAF UMUM SKPDB — KREDENSIAL RESMI PERSONIL BPBD)
        // =========================================================================================
        item {
            val emergencyAssignedCount = remember(officersDirectory) {
                officersDirectory.count { it.isEmergencyCommandAssigned }
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = IcsCard),
                border = BorderStroke(1.dp, IcsCyan.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_ics_section_structure")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccountTree,
                                contentDescription = null,
                                tint = IcsCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "3. STRUKTUR SEKSI KOMANDO (STAF UMUM SKPDB)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = IcsCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (emergencyAssignedCount > 0) {
                                "${officersDirectory.size} personil terhubung • $emergencyAssignedCount berstatus IC/SKPDB otomatis diprioritaskan paling atas"
                            } else {
                                "Terhubung dengan ${officersDirectory.size} personil kredensial resmi BPBD Kab. Mukomuko"
                            },
                            fontSize = 10.sp,
                            color = if (emergencyAssignedCount > 0) Color(0xFF86EFAC) else Color(0xFF94A3B8)
                        )
                    }

                    // Dropdown 1: Seksi Operasi (TRC)
                    IcsOfficerDropdownField(
                        label = "Seksi Operasi (TRC)",
                        selectedOfficer = sectionOps,
                        officers = officersDirectory,
                        testTag = "dropdown_ics_section_operations",
                        onSelectOfficer = { selected ->
                            sectionOps = selected
                        }
                    )

                    // Dropdown 2: Seksi Perencanaan (DALA)
                    IcsOfficerDropdownField(
                        label = "Seksi Perencanaan (DALA)",
                        selectedOfficer = sectionPlan,
                        officers = officersDirectory,
                        testTag = "dropdown_ics_section_planning",
                        onSelectOfficer = { selected ->
                            sectionPlan = selected
                        }
                    )

                    // Dropdown 3: Seksi Logistik
                    IcsOfficerDropdownField(
                        label = "Seksi Logistik",
                        selectedOfficer = sectionLog,
                        officers = officersDirectory,
                        testTag = "dropdown_ics_section_logistics",
                        onSelectOfficer = { selected ->
                            sectionLog = selected
                        }
                    )

                    // Dropdown 4: Seksi Administrasi
                    IcsOfficerDropdownField(
                        label = "Seksi Administrasi",
                        selectedOfficer = sectionAdm,
                        officers = officersDirectory,
                        testTag = "dropdown_ics_section_admin",
                        onSelectOfficer = { selected ->
                            sectionAdm = selected
                        }
                    )

                    Button(
                        onClick = {
                            val secRes = icsRepo.updateSectionOfficers(
                                sectionOperationsOfficer = sectionOps,
                                sectionPlanningOfficer = sectionPlan,
                                sectionLogisticsOfficer = sectionLog,
                                sectionAdminOfficer = sectionAdm,
                                officerName = officerName,
                                officerNip = officerNip,
                                officerRole = officerRole
                            )
                            secRes.onSuccess {
                                val headerRes = icsRepo.updateIncidentHeaderAndStatus(
                                    incidentName = incidentName,
                                    location = location,
                                    status = status,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole
                                )
                                headerRes.onSuccess {
                                    Toast.makeText(
                                        context,
                                        "Struktur 4 Seksi Komando & status berhasil disimpan ke koleksi incident_commands!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Seksi tersimpan, namun status/header ditolak.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Gagal menyimpan Struktur 4 Seksi Komando.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IcsGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_ics_save_sections")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SIMPAN STRUKTUR SEKSI & STATUS KOMANDO",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // =========================================================================================
        // 4. BAGIAN PAPAN STATUS TERPADU (RINGKASAN KORBAN, RELAWAN, LOGISTIK & TIMELINE IC)
        // =========================================================================================
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = IcsCard),
                border = BorderStroke(1.dp, IcsBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_ics_status_board")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "4. PAPAN STATUS TERPADU (KORBAN, RELAWAN & LOGISTIK)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = IcsAmber,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Baris 1: Ringkasan Korban & Pengungsi
                    IcsStatusBoardTile(
                        title = "RINGKASAN KORBAN & PENGUNGSI (KAJI CEPAT TRC)",
                        summaryText = commandRecord.casualtiesSummary.ifBlank { liveCasualtiesSummary },
                        accentColor = Color(0xFFF87171),
                        icon = Icons.Default.Warning,
                        testTag = "tile_ics_summary_casualties"
                    )

                    // Baris 2: Ringkasan Relawan & Personil Posko
                    IcsStatusBoardTile(
                        title = "RINGKASAN RELAWAN, POSKO & UNSUR GABUNGAN",
                        summaryText = commandRecord.volunteersSummary.ifBlank { liveVolunteersSummary },
                        accentColor = IcsCyan,
                        icon = Icons.Default.Groups,
                        testTag = "tile_ics_summary_volunteers"
                    )

                    // Baris 3: Ringkasan Logistik & Kerusakan
                    IcsStatusBoardTile(
                        title = "RINGKASAN LOGISTIK, DALA & KEBUTUHAN MENDESAK",
                        summaryText = commandRecord.logisticsSummary.ifBlank { liveLogisticsSummary },
                        accentColor = Color(0xFF4ADE80),
                        icon = Icons.Default.Inventory2,
                        testTag = "tile_ics_summary_logistics"
                    )
                }
            }
        }

        // Form Input & Timeline Instruksi dari Incident Commander (IC)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1A2E)),
                border = BorderStroke(1.2.dp, IcsAmber.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_ics_instruction_timeline")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = IcsAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "TIMELINE INSTRUKSI INCIDENT COMMANDER (IC)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = IcsAmber
                            )
                            Text(
                                text = "IC Aktif: ${commandRecord.icName} (${commandRecord.icTitleAgency}) • SK: ${commandRecord.skNumber}",
                                fontSize = 10.sp,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("MANDAT IC", "EVAKUASI & SAR", "OPERASI & LOGISTIK", "PEMULIHAN DALA").forEach { prio ->
                            FilterChip(
                                selected = selectedPriority == prio,
                                onClick = { selectedPriority = prio },
                                label = { Text(prio, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = IcsNavy,
                                    labelColor = Color(0xFFCBD5E1),
                                    selectedContainerColor = IcsOrange,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 36.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newInstructionText,
                        onValueChange = { newInstructionText = it },
                        label = { Text("Catat / Siarkan Instruksi Komando dari IC") },
                        placeholder = { Text("Contoh: Kerahkan 2 perahu karet TRC & distribusi 150 paket logistik ke Posko Utama...") },
                        minLines = 2,
                        maxLines = 4,
                        colors = icsInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_ics_new_instruction")
                    )

                    Button(
                        onClick = {
                            val res = icsRepo.addIcInstruction(
                                instructionText = newInstructionText,
                                priority = selectedPriority,
                                casualtiesSummary = liveCasualtiesSummary,
                                volunteersSummary = liveVolunteersSummary,
                                logisticsSummary = liveLogisticsSummary,
                                officerName = officerName,
                                officerNip = officerNip,
                                officerRole = officerRole
                            )
                            res.onSuccess { entry ->
                                newInstructionText = ""
                                com.example.util.IcCommandNotificationHelper.acknowledgePrimaryInstruction(
                                    context = context,
                                    instructionId = entry.id
                                )
                                Toast.makeText(
                                    context,
                                    "⚡ Notifikasi Primer IC disiarkan ke seluruh jajaran & disimpan ke timeline komando!",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Gagal menambahkan instruksi IC",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IcsOrange),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_ics_add_instruction")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SIARKAN INSTRUKSI IC KE TIMELINE KOMANDO",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // Daftar Timeline Instruksi dari IC
        items(commandRecord.icInstructions, key = { it.id }) { entry ->
            val isHighlightedPrimary = !highlightIcInstructionId.isNullOrBlank() &&
                entry.id == highlightIcInstructionId
            IcInstructionTimelineCard(
                entry = entry,
                isPrimaryHighlighted = isHighlightedPrimary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IcsOfficerDropdownField(
    label: String,
    selectedOfficer: String,
    officers: List<IcsOfficerOption>,
    testTag: String,
    onSelectOfficer: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        OutlinedTextField(
            value = selectedOfficer,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = icsInputColors(),
            minLines = 1,
            maxLines = 2,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            officers.forEach { officer ->
                val optionText = officer.dropdownDisplayLabel
                DropdownMenuItem(
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = officer.fullName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (officer.isEmergencyCommandAssigned) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (officer.isIcAssigned) Color(0xFFFCE7F3) else Color(0xFFDCFCE7),
                                        border = BorderStroke(
                                            0.8.dp,
                                            if (officer.isIcAssigned) Color(0xFFBE123C) else Color(0xFF166534)
                                        )
                                    ) {
                                        Text(
                                            text = if (officer.isIcAssigned) "IC DARURAT" else "TIM SKPDB",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (officer.isIcAssigned) Color(0xFFBE123C) else Color(0xFF166534),
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${officer.roleTitle} • NIP: ${officer.nip.ifBlank { "-" }}",
                                fontSize = 10.sp,
                                color = if (officer.isEmergencyCommandAssigned) Color(0xFF0F766E) else Color(0xFF64748B)
                            )
                        }
                    },
                    onClick = {
                        onSelectOfficer(optionText)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun IcsStatusBoardTile(
    title: String,
    summaryText: String,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = IcsNavy,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                Text(
                    text = summaryText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
private fun IcInstructionTimelineCard(
    entry: IcInstructionEntry,
    isPrimaryHighlighted: Boolean = false
) {
    val cardBg = if (isPrimaryHighlighted) Color(0xFF2B1218) else IcsCard
    val cardBorder = if (isPrimaryHighlighted) IcsRed else IcsAmber.copy(alpha = 0.45f)
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (isPrimaryHighlighted) 2.dp else 1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ic_instruction_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val cleanPriorityBadge = entry.priority.trim().let { raw ->
                if (raw.equals("KOMANDO UTAMA", ignoreCase = true) ||
                    raw.equals("OTORITAS PUNCAK", ignoreCase = true) ||
                    raw.isBlank()
                ) {
                    "MANDAT IC"
                } else {
                    raw
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isPrimaryHighlighted) IcsRed.copy(alpha = 0.28f) else IcsOrange.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, if (isPrimaryHighlighted) IcsRed else IcsOrange)
                    ) {
                        Text(
                            text = if (isPrimaryHighlighted) "⚡ PRIMER • $cleanPriorityBadge" else cleanPriorityBadge,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isPrimaryHighlighted) Color(0xFFFCA5A5) else IcsAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = entry.timestampWib,
                    fontSize = 10.sp,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    softWrap = false
                )
            }

            Text(
                text = entry.instructionText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                lineHeight = 16.sp
            )

            HorizontalDivider(color = IcsBorder, thickness = 0.7.dp)

            val displayIcName = IncidentCommandRecord.normalizeLegacyBupatiIcName(entry.icName)
            Text(
                text = "Komando IC: $displayIcName — ${entry.icTitleAgency}",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = IcsCyan,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
internal fun icsInputColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    disabledTextColor = Color(0xFF94A3B8),
    focusedContainerColor = IcsNavy,
    unfocusedContainerColor = IcsNavy,
    disabledContainerColor = Color(0xFF0B1120),
    focusedBorderColor = IcsCyan,
    unfocusedBorderColor = IcsBorder,
    disabledBorderColor = Color(0xFF1E293B),
    focusedLabelColor = IcsCyan,
    unfocusedLabelColor = Color(0xFF94A3B8),
    disabledLabelColor = Color(0xFF64748B)
)

private fun parseIsoDateToMillis(isoDate: String): Long {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        sdf.parse(isoDate.trim())?.time ?: System.currentTimeMillis()
    } catch (_: Exception) {
        System.currentTimeMillis()
    }
}

private fun formatMillisToIsoDate(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(millis))
}
