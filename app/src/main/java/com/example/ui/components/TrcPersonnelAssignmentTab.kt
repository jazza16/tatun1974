package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.CitizenDisasterReportEntity
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.IncidentCommandRepository
import com.example.data.repository.TrcAppointedVolunteer
import com.example.data.repository.TrcAsnMember
import com.example.data.repository.TrcAssignmentOrder
import com.example.data.repository.TrcRapidAssessmentState
import com.example.data.repository.TrcStandards
import com.example.data.repository.VolunteerRepository
import com.example.security.UserRole
import com.example.util.PersonnelAutoSyncResolver
import com.example.util.TrcAssignmentPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private val TrcCardBg = Color(0xFF1E293B)
private val TrcSurfaceDark = Color(0xFF0F172A)
private val TrcBorder = Color(0xFF334155)
private val TrcCyan = Color(0xFF38BDF8)
private val TrcAmber = Color(0xFFFBBF24)
private val TrcOrange = Color(0xFFEA580C)
private val TrcGreen = Color(0xFF16A34A)
private val TrcRed = Color(0xFFDC2626)

/**
 * Tab 4: Penugasan Personil TRC & Generate Surat Perintah Tugas (SPT) PDF Otorisasi Kalaksa BPBD.
 * Mendukung Opsi Pilihan:
 * - Surat Perintah Tugas Kaji Cepat TRC (Perka BNPB No. 9 Tahun 2008)
 * - Surat Perintah Tugas Pelaksanaan DALA / Jitupasna (Perka BNPB No. 15 Tahun 2011)
 * - Surat Perintah Tugas Gabungan TRC & Pelaksanaan DALA
 * Dapat diakses dan dicetak langsung dari satu tombol terpadu (`btn_generate_trc_spt_pdf`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrcPersonnelAssignmentTab(
    assessment: TrcRapidAssessmentState,
    allAsnRoster: List<TrcAsnMember>,
    issuedOrders: List<TrcAssignmentOrder>,
    officerName: String = "",
    officerRole: String = "",
    onOrderIssued: (TrcAssignmentOrder) -> Result<TrcAssignmentOrder>
) {
    val context = LocalContext.current
    val (kalaksaName, kalaksaNip) = remember(context) {
        TrcAssignmentPdfGenerator.resolveKalaksaIdentity(context)
    }
    val userTier = remember(officerRole) { UserRole.fromRoleString(officerRole) }
    val canGenerateSpt = remember(officerRole) { UserRole.canGenerateTrcAssignmentOrder(officerRole) }
    var verifyOrderDocId by remember { mutableStateOf<String?>(null) }

    val todayFormatted = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
    }

    val volunteerRepo = remember(context) { VolunteerRepository.getInstance(context) }
    val allVolunteers by volunteerRepo.allVolunteers.collectAsState(
        initial = PersonnelAutoSyncResolver.getCachedOrSeededVolunteers()
    )
    val icsRepo = remember(context) { IncidentCommandRepository.getInstance(context) }
    val commandRecord by icsRepo.incidentCommand.collectAsStateWithLifecycle()
    val icsOfficers by icsRepo.officersDirectory.collectAsStateWithLifecycle()
    val skpdbValidation = remember(commandRecord, icsOfficers) {
        commandRecord.validateMandatorySkpdbRules(icsOfficers)
    }
    LaunchedEffect(allVolunteers) {
        if (allVolunteers.isNotEmpty()) {
            PersonnelAutoSyncResolver.updateCachedVolunteers(allVolunteers)
        }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var authorityFilter by rememberSaveable { mutableStateOf("SEMUA") }
    var selectedSptType by rememberSaveable { mutableStateOf(TrcStandards.SPT_TYPE_TRC) }
    var citizenReports by remember { mutableStateOf<List<CitizenDisasterReportEntity>>(emptyList()) }
    var selectedCitizenReportId by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(context) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                AppDatabase.getInstance(context)
                    .weatherDao()
                    .getAllCitizenDisasterReportsSync()
                    .sortedByDescending { it.effectiveUpdatedAt() }
            }.getOrDefault(emptyList())
        }
        citizenReports = loaded
        if (selectedCitizenReportId.isBlank() && loaded.isNotEmpty()) {
            selectedCitizenReportId = loaded.first().id
        }
    }

    val activeCitizenReport = remember(citizenReports, selectedCitizenReportId) {
        citizenReports.firstOrNull { it.id == selectedCitizenReportId } ?: citizenReports.firstOrNull()
    }

    val initialRecommendation = remember(
        selectedSptType,
        assessment,
        activeCitizenReport,
        allAsnRoster,
        allVolunteers
    ) {
        val isCitizen = selectedSptType == TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP
        val targetDisaster = if (isCitizen && activeCitizenReport != null) activeCitizenReport.disasterType else assessment.disasterType
        val targetDistrict = if (isCitizen && activeCitizenReport != null) activeCitizenReport.district else assessment.district
        val extraNotes = if (isCitizen && activeCitizenReport != null) activeCitizenReport.additionalNotes else assessment.fieldFindingsNarrative
        PersonnelAutoSyncResolver.recommendSptDeployment(
            assignmentType = selectedSptType,
            disasterType = targetDisaster,
            district = targetDistrict,
            notes = extraNotes,
            urgentNeeds = if (isCitizen) emptyList() else assessment.urgentNeeds,
            allAsnRoster = allAsnRoster,
            volunteers = allVolunteers
        )
    }

    var selectedNips by remember {
        mutableStateOf(
            initialRecommendation.assignedPersonnel.map { it.nip }.toSet()
        )
    }
    var selectedVolunteerIds by remember {
        mutableStateOf(
            initialRecommendation.assignedVolunteers.map { it.volunteerId }.toSet()
        )
    }
    var hasManualVolunteerEdit by remember { mutableStateOf(false) }

    LaunchedEffect(selectedSptType, selectedCitizenReportId, allVolunteers) {
        if (!hasManualVolunteerEdit) {
            selectedVolunteerIds = initialRecommendation.assignedVolunteers.map { it.volunteerId }.toSet()
        }
    }

    fun applyAutoSyncSelection() {
        hasManualVolunteerEdit = false
        selectedNips = initialRecommendation.assignedPersonnel.map { it.nip }.toSet()
        selectedVolunteerIds = initialRecommendation.assignedVolunteers.map { it.volunteerId }.toSet()
    }

    val rankedVolunteers = remember(
        allVolunteers,
        selectedSptType,
        assessment,
        activeCitizenReport,
        initialRecommendation.requiredSkills
    ) {
        val isCitizen = selectedSptType == TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP
        val targetDistrict = if (isCitizen && activeCitizenReport != null) activeCitizenReport.district else assessment.district
        val targetPosko = if (isCitizen) "" else assessment.activatedPoskoName
        PersonnelAutoSyncResolver.rankVolunteersForDeployment(
            volunteers = allVolunteers,
            targetDistrict = targetDistrict,
            targetPoskoName = targetPosko,
            requiredSkills = initialRecommendation.requiredSkills
        )
    }

    val selectedAppointedVolunteers = remember(rankedVolunteers, selectedVolunteerIds, initialRecommendation) {
        val recById = initialRecommendation.assignedVolunteers.associateBy { it.volunteerId }
        rankedVolunteers
            .filter { it.volunteer.id in selectedVolunteerIds }
            .map { assess ->
                recById[assess.volunteer.id] ?: TrcAppointedVolunteer(
                    volunteerId = assess.volunteer.id,
                    fullName = assess.volunteer.fullName,
                    organization = assess.volunteer.organization,
                    skills = assess.volunteer.skillsList(),
                    assignedPosko = assess.volunteer.effectivePoskoName(),
                    district = assess.volunteer.effectivePoskoDistrict(),
                    assignmentRole = "Relawan Pendamping Lapangan",
                    appointmentReason = assess.reasons.joinToString(" • ").ifBlank {
                        "Ditunjuk petugas sesuai kebutuhan lapangan"
                    },
                    checkedInAtPosko = assess.volunteer.isCurrentlyCheckedInAtPosko()
                )
            }
    }

    fun defaultMissionForType(
        sptType: String,
        citizenRep: CitizenDisasterReportEntity? = activeCitizenReport
    ): String = when (sptType) {
        TrcStandards.SPT_TYPE_DALA ->
            "Melaksanakan Pengkajian Kerusakan, Kerugian, dan Kebutuhan Pasca Bencana (Pelaksanaan DALA / Jitupasna) meliputi pendataan kerusakan fisik, perhitungan kerugian ekonomi, dampak korban/pengungsi, dan kebutuhan pemulihan pada ${assessment.disasterType} di Kec. ${assessment.district}."
        TrcStandards.SPT_TYPE_TRC_AND_DALA ->
            "Melaksanakan Kaji Cepat TRC (Rapid Assessment) sekaligus Pengkajian Kerusakan & Kerugian Pasca Bencana (Pelaksanaan DALA), aktivasi Posko Lapangan, serta penanganan awal pada ${assessment.disasterType} di Kec. ${assessment.district}."
        TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> {
            if (citizenRep != null) {
                val coordText = String.format(Locale.US, "%.4f, %.4f", citizenRep.latitude, citizenRep.longitude)
                "Melaksanakan Tindak Lanjut Lapangan, Verifikasi Faktual, dan Penanganan Darurat atas Laporan Warga #${citizenRep.id.takeLast(7)} (Pelapor: ${citizenRep.reporterName.ifBlank { "Warga" }}) terkait kejadian ${citizenRep.disasterType} di Desa ${citizenRep.village}, Kec. ${citizenRep.district} (Koordinat GPS: $coordText), serta mengunggah Foto Bukti Tindak Lanjut (Proof of Work TRC)."
            } else {
                "Melaksanakan Tindak Lanjut Lapangan, Verifikasi Faktual, dan Penanganan Darurat atas Laporan Warga pada ${assessment.disasterType} di Kec. ${assessment.district}, serta mengunggah Foto Bukti Tindak Lanjut (Proof of Work TRC)."
            }
        }
        else ->
            "Melaksanakan Kaji Cepat (Rapid Assessment), Penilaian Dampak/DALA, Aktivasi Posko Lapangan, serta Penanganan Awal pada ${assessment.disasterType} di Kec. ${assessment.district}."
    }

    var letterNumberInput by rememberSaveable {
        mutableStateOf(
            TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
                sequenceTail = assessment.incidentCode,
                assignmentType = TrcStandards.SPT_TYPE_TRC
            )
        )
    }
    var startDateInput by rememberSaveable { mutableStateOf(todayFormatted) }
    var endDateInput by rememberSaveable { mutableStateOf("$todayFormatted (s.d. selesai)") }
    var missionNoteInput by rememberSaveable {
        mutableStateOf(defaultMissionForType(TrcStandards.SPT_TYPE_TRC))
    }

    val filteredAsn = remember(allAsnRoster, searchQuery, authorityFilter) {
        val q = searchQuery.trim().lowercase()
        allAsnRoster.filter { member ->
            val matchGroup = authorityFilter == "SEMUA" || member.authorityGroup.equals(authorityFilter, ignoreCase = true)
            val matchQuery = q.isEmpty() ||
                member.fullName.lowercase().contains(q) ||
                member.nip.lowercase().contains(q) ||
                member.officialRole.lowercase().contains(q) ||
                member.trcAuthorityTitle.lowercase().contains(q)
            matchGroup && matchQuery
        }
    }

    val selectedMembers = remember(allAsnRoster, selectedNips) {
        allAsnRoster.filter { it.nip in selectedNips }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_trc_personnel_assignment"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Kartu Otorisasi Kalaksa & Parameter Surat Perintah Tugas (SPT) TRC & DALA (KHUSUS TIER 1 & TIER 2)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = TrcCardBg),
                border = BorderStroke(
                    1.2.dp,
                    if (canGenerateSpt) TrcOrange.copy(alpha = 0.75f) else TrcRed.copy(alpha = 0.75f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_trc_spt_generator")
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
                                imageVector = if (canGenerateSpt) Icons.Default.VerifiedUser else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (canGenerateSpt) TrcAmber else Color(0xFFFCA5A5),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SURAT PERINTAH TUGAS (SPT) TRC & DALA",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (canGenerateSpt) TrcAmber else Color(0xFFFCA5A5),
                                lineHeight = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (canGenerateSpt) Color(0xFF052E16) else Color(0xFF450A0A),
                            border = BorderStroke(1.dp, if (canGenerateSpt) TrcGreen else TrcRed)
                        ) {
                            Text(
                                text = if (canGenerateSpt) "OTORITAS TIER ${userTier.tierNumber}" else "TERKUNCI (TIER 1 & 2)",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = if (canGenerateSpt) Color(0xFF86EFAC) else Color(0xFFFCA5A5),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Preview Pejabat Otorisator (Kalaksa BPBD) & Kop Standar
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TrcSurfaceDark,
                        border = BorderStroke(1.dp, TrcGreen.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "OTORISATOR RESMI: KEPALA PELAKSANA (KALAKSA) BPBD KAB. MUKOMUKO",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF86EFAC)
                            )
                            Text(
                                text = "$kalaksaName  •  NIP. $kalaksaNip",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Menggunakan KOP Surat Standar Resmi BPBD • Perka BNPB No. 9/2008 (TRC) & Perka BNPB No. 15/2011 (DALA).",
                                fontSize = 10.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    // Status Tautan Legalitas SKPDB (Perka BNPB No. 3/2016)
                    val sptNeedsSkpdbCheck = selectedSptType != TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP &&
                        (assessment.alertLevel.contains("TANGGAP DARURAT", ignoreCase = true) ||
                            commandRecord.status.equals(IncidentCommandRecord.STATUS_TANGGAP_DARURAT, ignoreCase = true))
                    val sptSkpdbBlocked = sptNeedsSkpdbCheck && !skpdbValidation.isCompliant
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (sptSkpdbBlocked) Color(0xFF450A0A) else TrcSurfaceDark,
                        border = BorderStroke(
                            1.dp,
                            if (sptSkpdbBlocked) TrcRed else TrcCyan.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_trc_spt_skpdb_anchor")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (sptSkpdbBlocked) {
                                    "⛔ ATURAN MUTLAK SKPDB: ${skpdbValidation.violations.first()}"
                                } else {
                                    "✓ TAUTAN SKPDB AKTIF (${commandRecord.status.uppercase()}): SK ${commandRecord.skSkpdbNumber}"
                                },
                                fontSize = 9.8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (sptSkpdbBlocked) Color(0xFFFCA5A5) else TrcCyan
                            )
                            Text(
                                text = "IC: ${commandRecord.icName} • Posko Utama: ${commandRecord.poskoUtamaName}",
                                fontSize = 9.8.sp,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    if (!canGenerateSpt) {
                        // Proteksi Ketat Tier 3: Hanya Tier 1 & Tier 2 yang dapat men-generate Surat Tugas TRC / DALA
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF450A0A),
                            border = BorderStroke(1.dp, TrcRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_trc_spt_tier_locked")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = Color(0xFFFCA5A5),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "PEMBATASAN KEWENANGAN PENERBITAN SURAT TUGAS (RBAC TIER 1 & 2)",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFCA5A5)
                                    )
                                }
                                Text(
                                    text = "Akun Anda saat ini (${officerName.ifBlank { "Petugas" }} • ${officerRole.ifBlank { "Tier 3 Operasional" }}) berstatus ${userTier.tierCode}. Fungsi Generate & Penerbitan Surat Perintah Tugas (SPT) TRC maupun Pelaksanaan DALA hanya dapat diakses oleh Pejabat Tier 1 (Manajer Pusdalops-PB) dan Tier 2 (Kalaksa/Pengawas, Sekretaris, Kabid, Supervisor, Koord. Administrasi) agar tidak disalahgunakan dalam tugas dan kewenangan.",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFFEE2E2),
                                    lineHeight = 14.5.sp
                                )
                            }
                        }
                    } else {
                        // Opsi Pilihan Jenis Surat Perintah Tugas (TRC / Pelaksanaan DALA / Gabungan TRC & DALA)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TrcSurfaceDark,
                            border = BorderStroke(1.dp, TrcCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("selector_trc_dala_spt_type")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "PILIH JENIS SURAT PERINTAH TUGAS (SPT) — CETAK DARI 1 TOMBOL:",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TrcCyan
                                )
                                TrcStandards.SPT_TYPE_OPTIONS.forEach { (typeKey, typeLabel) ->
                                    val isTypeSelected = selectedSptType == typeKey
                                    val optionAccent = when (typeKey) {
                                        TrcStandards.SPT_TYPE_DALA -> TrcCyan
                                        TrcStandards.SPT_TYPE_TRC_AND_DALA -> TrcGreen
                                        TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> TrcAmber
                                        else -> TrcOrange
                                    }
                                    val optionSubText = when (typeKey) {
                                        TrcStandards.SPT_TYPE_DALA ->
                                            "Waktu: Transisi Darurat ke Pemulihan • Data Final & Terverifikasi (By Name By Address) • Tim Lintas OPD/Ahli"
                                        TrcStandards.SPT_TYPE_TRC_AND_DALA ->
                                            "Penugasan Terpadu Kaji Cepat TRC Lapangan (1x24 Jam) sekaligus Persiapan Verifikasi DaLA"
                                        TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP ->
                                            "Tindak Lanjut & Verifikasi Faktual Laporan Warga ke Titik GPS • Dokumentasi Proof of Work TRC"
                                        else ->
                                            "Waktu: Segera 1x24 Jam Tanggap Darurat • Data Estimasi Awal & Dinamis • Pengamatan Visual/Drone TRC BPBD"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isTypeSelected) optionAccent.copy(alpha = 0.22f) else TrcCardBg,
                                        border = BorderStroke(
                                            width = if (isTypeSelected) 1.5.dp else 1.dp,
                                            color = if (isTypeSelected) optionAccent else TrcBorder
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedSptType = typeKey
                                                val seqRef = if (typeKey == TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP) {
                                                    activeCitizenReport?.id ?: assessment.incidentCode
                                                } else {
                                                    assessment.incidentCode
                                                }
                                                letterNumberInput = TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
                                                    sequenceTail = seqRef,
                                                    assignmentType = typeKey
                                                )
                                                missionNoteInput = defaultMissionForType(typeKey, activeCitizenReport)
                                            }
                                            .testTag("option_spt_type_$typeKey")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isTypeSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                                contentDescription = typeLabel,
                                                tint = if (isTypeSelected) optionAccent else Color(0xFF94A3B8),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = typeLabel,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isTypeSelected) Color.White else Color(0xFFE2E8F0)
                                                )
                                                Text(
                                                    text = optionSubText,
                                                    fontSize = 10.sp,
                                                    color = Color(0xFF94A3B8)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Jika memilih SPT Tindak Lanjut Laporan Warga, tampilkan pemilih Tiket Laporan Warga Masuk
                                if (selectedSptType == TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF0F172A),
                                        border = BorderStroke(1.dp, TrcAmber.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("box_spt_citizen_report_picker")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "PILIH TIKET LAPORAN WARGA YANG DITINDAKLANJUTI (${citizenReports.size} TIKET):",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TrcAmber
                                            )
                                            if (citizenReports.isEmpty()) {
                                                Text(
                                                    text = "Menggunakan lokasi & jenis bencana dari draf Kaji Cepat TRC saat ini (${assessment.disasterType} • Kec. ${assessment.district}).",
                                                    fontSize = 10.5.sp,
                                                    color = Color(0xFFCBD5E1)
                                                )
                                            } else {
                                                citizenReports.take(6).forEach { rep ->
                                                    val isRepSelected = activeCitizenReport?.id == rep.id
                                                    Surface(
                                                        shape = RoundedCornerShape(7.dp),
                                                        color = if (isRepSelected) Color(0xFF451A03) else TrcCardBg,
                                                        border = BorderStroke(
                                                            width = if (isRepSelected) 1.4.dp else 0.8.dp,
                                                            color = if (isRepSelected) TrcAmber else TrcBorder
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                selectedCitizenReportId = rep.id
                                                                letterNumberInput = TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
                                                                    sequenceTail = rep.id,
                                                                    assignmentType = TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP
                                                                )
                                                                missionNoteInput = defaultMissionForType(
                                                                    TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP,
                                                                    rep
                                                                )
                                                            }
                                                            .testTag("chip_spt_citizen_ticket_${rep.id}")
                                                    ) {
                                                        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                                                            Text(
                                                                text = "#${rep.id.takeLast(7)} • ${rep.disasterType} • Kec. ${rep.district}",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (isRepSelected) TrcAmber else Color.White,
                                                                lineHeight = 14.5.sp
                                                            )
                                                            Text(
                                                                text = "Pelapor: ${rep.reporterName.ifBlank { "Warga" }} • Desa ${rep.village} • Status: ${rep.status}",
                                                                fontSize = 10.sp,
                                                                color = Color(0xFFCBD5E1),
                                                                lineHeight = 13.5.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Ringkasan Mandat 4 Aspek Pedoman BNPB Sesuai Pilihan SPT Aktif
                                val activeMandateTitle = when (selectedSptType) {
                                    TrcStandards.SPT_TYPE_DALA -> "ACUAN KEBIJAKAN PENUGASAN: KAJI MENDALAM / DaLA (JITUPASNA)"
                                    TrcStandards.SPT_TYPE_TRC_AND_DALA -> "ACUAN KEBIJAKAN PENUGASAN: TERPADU TRC & PELAKSANAAN DaLA"
                                    TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> "ACUAN KEBIJAKAN PENUGASAN: TINDAK LANJUT & VERIFIKASI LAPORAN WARGA"
                                    else -> "ACUAN KEBIJAKAN PENUGASAN: KAJI CEPAT TIM REAKSI CEPAT (TRC)"
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF090E17),
                                    border = BorderStroke(1.dp, TrcAmber.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("box_active_spt_bnpb_mandate")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = activeMandateTitle,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = TrcAmber
                                        )
                                        TrcStandards.TRC_VS_DALA_COMPARISON_MATRIX.forEach { aspect ->
                                            val activeDetail = when (selectedSptType) {
                                                TrcStandards.SPT_TYPE_DALA -> aspect.dalaInDepthAssessment
                                                TrcStandards.SPT_TYPE_TRC_AND_DALA ->
                                                    "TRC: ${aspect.trcRapidAssessment} | DaLA: ${aspect.dalaInDepthAssessment}"
                                                else -> aspect.trcRapidAssessment
                                            }
                                            Text(
                                                text = "• ${aspect.aspectTitle}: $activeDetail",
                                                fontSize = 10.sp,
                                                color = Color(0xFFE2E8F0),
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = letterNumberInput,
                            onValueChange = { letterNumberInput = it },
                            label = { Text("Nomor Surat Perintah Tugas (SPT)") },
                            minLines = 1,
                            maxLines = 2,
                            colors = trcInputColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_trc_spt_number")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = startDateInput,
                                onValueChange = { startDateInput = it },
                                label = { Text("Tanggal Mulai") },
                                singleLine = true,
                                colors = trcInputColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endDateInput,
                                onValueChange = { endDateInput = it },
                                label = { Text("Tanggal Selesai") },
                                singleLine = true,
                                colors = trcInputColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = missionNoteInput,
                            onValueChange = { missionNoteInput = it },
                            label = {
                                Text(
                                    when (selectedSptType) {
                                        TrcStandards.SPT_TYPE_DALA -> "Instruksi / Fokus Tugas Pelaksanaan DALA"
                                        TrcStandards.SPT_TYPE_TRC_AND_DALA -> "Instruksi / Fokus Tugas Gabungan TRC & DALA"
                                        TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> "Instruksi / Fokus Tindak Lanjut Laporan Warga"
                                        else -> "Instruksi / Fokus Tugas Komando TRC"
                                    }
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            colors = trcInputColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        val volBadgeCount = if (selectedAppointedVolunteers.isNotEmpty()) {
                            " + ${selectedAppointedVolunteers.size} Relawan"
                        } else {
                            ""
                        }
                        val unifiedButtonLabel = when (selectedSptType) {
                            TrcStandards.SPT_TYPE_DALA ->
                                "GENERATE & CETAK SPT PELAKSANAAN DALA (${selectedMembers.size} ASN$volBadgeCount)"
                            TrcStandards.SPT_TYPE_TRC_AND_DALA ->
                                "GENERATE & CETAK SPT TRC & DALA (${selectedMembers.size} ASN$volBadgeCount)"
                            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP ->
                                "GENERATE & CETAK SPT TINDAK LANJUT LAPORAN WARGA (${selectedMembers.size} ASN$volBadgeCount)"
                            else ->
                                "GENERATE & CETAK SPT KAJI CEPAT TRC (${selectedMembers.size} ASN$volBadgeCount)"
                        }

                        Button(
                            onClick = {
                                if (!UserRole.canGenerateTrcAssignmentOrder(officerRole)) {
                                    Toast.makeText(
                                        context,
                                        "Akses Ditolak: Hanya Pejabat Tier 1 & Tier 2 yang berwenang menerbitkan Surat Tugas.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    return@Button
                                }
                                if (selectedMembers.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        "Pilih minimal 1 Personil ASN dari daftar di bawah terlebih dahulu.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                val nowWib = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).apply {
                                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                                }.format(Date()) + " WIB"

                                val isCitizenType = selectedSptType == TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP
                                val chosenCitizen = if (isCitizenType) activeCitizenReport else null
                                val effectiveIncidentCode = chosenCitizen?.let { "WARGA-${it.id.takeLast(7)}" } ?: assessment.incidentCode
                                val effectiveDisasterTitle = chosenCitizen?.disasterType?.ifBlank { assessment.disasterType } ?: assessment.disasterType
                                val effectiveDistrict = chosenCitizen?.district?.ifBlank { assessment.district } ?: assessment.district
                                val effectiveLocationDetail = chosenCitizen?.let {
                                    val coord = String.format(Locale.US, "%.4f, %.4f", it.latitude, it.longitude)
                                    "${it.incidentLocation.ifBlank { "Desa ${it.village}" }}, Desa ${it.village} (GPS: $coord)"
                                } ?: assessment.villageLocation

                                val basisText = buildString {
                                    append("Komposisi ${selectedMembers.size} ASN disinkronkan berdasarkan kewenangan ${TrcStandards.sptTypeShortBadge(selectedSptType)}")
                                    if (initialRecommendation.requiredSkills.isNotEmpty()) {
                                        append(" • Keahlian Acuan: ${initialRecommendation.requiredSkills.joinToString(", ")}")
                                    }
                                    if (selectedAppointedVolunteers.isNotEmpty()) {
                                        append(" • Menunjuk ${selectedAppointedVolunteers.size} Relawan (")
                                        append(selectedAppointedVolunteers.joinToString("; ") { "${it.fullName} [${it.volunteerId}]" })
                                        append(")")
                                    }
                                }

                                val order = TrcAssignmentOrder(
                                    orderId = "SPT-${System.currentTimeMillis().toString().takeLast(6)}",
                                    letterNumber = letterNumberInput.trim().ifBlank {
                                        TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
                                            sequenceTail = effectiveIncidentCode,
                                            assignmentType = selectedSptType
                                        )
                                    },
                                    incidentCode = effectiveIncidentCode,
                                    disasterTitle = effectiveDisasterTitle,
                                    locationDistrict = effectiveDistrict,
                                    locationDetail = effectiveLocationDetail,
                                    startDate = startDateInput.trim().ifBlank { todayFormatted },
                                    endDate = endDateInput.trim().ifBlank { todayFormatted },
                                    missionSummary = missionNoteInput.trim(),
                                    alertLevel = chosenCitizen?.status?.ifBlank { assessment.alertLevel } ?: assessment.alertLevel,
                                    assignedPersonnel = selectedMembers,
                                    kalaksaName = kalaksaName,
                                    kalaksaNip = kalaksaNip,
                                    issuedAtWib = nowWib,
                                    assignmentType = selectedSptType,
                                    assignedVolunteers = selectedAppointedVolunteers,
                                    assignmentBasisSummary = basisText,
                                    tteDocId = UUID.randomUUID().toString()
                                )
                                val authResult = onOrderIssued(order)
                                authResult.onSuccess { issuedOrder ->
                                    val pdfFile = TrcAssignmentPdfGenerator.generateAndDownloadAssignmentPdf(
                                        context = context,
                                        order = issuedOrder,
                                        launchShareIntent = true
                                    )
                                    onOrderIssued(issuedOrder.copy(pdfFilePath = pdfFile.absolutePath))
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Akses Ditolak: Khusus Tier 1 & Tier 2",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TrcRed),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("btn_generate_trc_spt_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = unifiedButtonLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                lineHeight = 15.sp
                            )
                        }

                        // Fitur Ajukan TTE QR Pejabat langsung di bawah tombol GENERATE & CETAK SPT
                        val isCitizenTypeForSpec = selectedSptType == TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP
                        val chosenCitizenForSpec = if (isCitizenTypeForSpec) activeCitizenReport else null
                        val effectiveIncidentCodeForSpec = chosenCitizenForSpec?.let { "WARGA-${it.id.takeLast(7)}" } ?: assessment.incidentCode
                        val effectiveDisasterTitleForSpec = chosenCitizenForSpec?.disasterType?.ifBlank { assessment.disasterType } ?: assessment.disasterType
                        val effectiveDistrictForSpec = chosenCitizenForSpec?.district?.ifBlank { assessment.district } ?: assessment.district
                        val effectiveLocationDetailForSpec = chosenCitizenForSpec?.let {
                            val coord = String.format(Locale.US, "%.4f, %.4f", it.latitude, it.longitude)
                            "${it.incidentLocation.ifBlank { "Desa ${it.village}" }}, Desa ${it.village} (GPS: $coord)"
                        } ?: assessment.villageLocation
                        val effectiveLetterNumberForSpec = letterNumberInput.trim().ifBlank {
                            TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
                                sequenceTail = effectiveIncidentCodeForSpec,
                                assignmentType = selectedSptType
                            )
                        }
                        val matchedIssuedOrder = issuedOrders.firstOrNull {
                            it.letterNumber.equals(effectiveLetterNumberForSpec, ignoreCase = true)
                        }
                        val activeGeneratorSptKey = com.example.model.TteDocumentCategory.buildStableKey(
                            com.example.model.TteDocumentCategory.SPT_TRC,
                            matchedIssuedOrder?.orderId?.ifBlank { effectiveLetterNumberForSpec } ?: effectiveLetterNumberForSpec
                        )
                        val activeGeneratorSptSpec = com.example.model.TteDocumentDraftSpec(
                            documentKey = activeGeneratorSptKey,
                            category = com.example.model.TteDocumentCategory.SPT_TRC,
                            nomorSurat = effectiveLetterNumberForSpec,
                            docTitle = "SPT ${TrcStandards.sptTypeShortBadge(selectedSptType)} • $effectiveLetterNumberForSpec",
                            perihal = "Penugasan ${selectedMembers.size} ASN${if (selectedAppointedVolunteers.isNotEmpty()) " + ${selectedAppointedVolunteers.size} Relawan" else ""} — $effectiveDisasterTitleForSpec di Kec. $effectiveDistrictForSpec",
                            pengirimTujuan = "Tim Reaksi Cepat (TRC) BPBD Kab. Mukomuko",
                            generateDraftPdfFile = {
                                val basisTextForSpec = buildString {
                                    append("Komposisi ${selectedMembers.size} ASN disinkronkan berdasarkan kewenangan ${TrcStandards.sptTypeShortBadge(selectedSptType)}")
                                    if (initialRecommendation.requiredSkills.isNotEmpty()) {
                                        append(" • Keahlian Acuan: ${initialRecommendation.requiredSkills.joinToString(", ")}")
                                    }
                                    if (selectedAppointedVolunteers.isNotEmpty()) {
                                        append(" • Menunjuk ${selectedAppointedVolunteers.size} Relawan (")
                                        append(selectedAppointedVolunteers.joinToString("; ") { "${it.fullName} [${it.volunteerId}]" })
                                        append(")")
                                    }
                                }
                                val nowWibForSpec = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).apply {
                                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                                }.format(Date()) + " WIB"
                                val draftOrder = matchedIssuedOrder ?: TrcAssignmentOrder(
                                    orderId = "SPT-${effectiveIncidentCodeForSpec.takeLast(6)}",
                                    letterNumber = effectiveLetterNumberForSpec,
                                    incidentCode = effectiveIncidentCodeForSpec,
                                    disasterTitle = effectiveDisasterTitleForSpec,
                                    locationDistrict = effectiveDistrictForSpec,
                                    locationDetail = effectiveLocationDetailForSpec,
                                    startDate = startDateInput.trim().ifBlank { todayFormatted },
                                    endDate = endDateInput.trim().ifBlank { todayFormatted },
                                    missionSummary = missionNoteInput.trim(),
                                    alertLevel = chosenCitizenForSpec?.status?.ifBlank { assessment.alertLevel } ?: assessment.alertLevel,
                                    assignedPersonnel = selectedMembers,
                                    kalaksaName = kalaksaName,
                                    kalaksaNip = kalaksaNip,
                                    issuedAtWib = nowWibForSpec,
                                    assignmentType = selectedSptType,
                                    assignedVolunteers = selectedAppointedVolunteers,
                                    assignmentBasisSummary = basisTextForSpec,
                                    tteDocId = UUID.randomUUID().toString()
                                )
                                if (matchedIssuedOrder == null && selectedMembers.isNotEmpty()) {
                                    onOrderIssued(draftOrder)
                                }
                                val bytes = TrcAssignmentPdfGenerator.buildAssignmentPdfBytes(
                                    context = context,
                                    order = draftOrder
                                )
                                com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                    context = context,
                                    safeFileName = "Draft_SPT_TRC_${draftOrder.orderId}.pdf",
                                    pdfBytes = bytes
                                )
                            }
                        )
                        UniversalTteActionBar(
                            spec = activeGeneratorSptSpec,
                            darkSurface = true,
                            compact = false
                        )
                    }
                }
            }
        }

        // 2. Daftar Kontak Seluruh ASN BPBD (Otomatis Terbaca & Dikelompokkan Sesuai Kewenangan)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = TrcCardBg),
                border = BorderStroke(1.dp, TrcCyan.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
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
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = TrcCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "DAFTAR KONTAK SELURUH ASN TRC (${allAsnRoster.size} ASN)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TrcCyan
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TrcGreen
                        ) {
                            Text(
                                text = "${selectedMembers.size} DIPILIH",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Otomatis membaca seluruh direktori ASN BPBD Kabupaten Mukomuko beserta pemetaan Kewenangan TRC (Perka BNPB No. 9/2008). Ketuk personil untuk menugaskan.",
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1)
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari Nama ASN, NIP, Jabatan, atau Kewenangan...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF94A3B8)) },
                        singleLine = true,
                        colors = trcInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_search_trc_asn")
                    )

                    val groups = listOf(
                        "SEMUA" to "Semua (${allAsnRoster.size})",
                        "Pimpinan" to "Pimpinan",
                        "Administrasi" to "Administrasi",
                        "Kaji Cepat" to "Kaji Cepat",
                        "TRC Lapangan" to "TRC Lapangan"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(groups) { (key, label) ->
                            FilterChip(
                                selected = authorityFilter == key,
                                onClick = { authorityFilter = key },
                                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = TrcSurfaceDark,
                                    labelColor = Color(0xFFCBD5E1),
                                    selectedContainerColor = TrcOrange,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 40.dp)
                            )
                        }
                    }

                    if (canGenerateSpt) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    applyAutoSyncSelection()
                                    Toast.makeText(
                                        context,
                                        "Tim ASN & Relawan disinkronkan sesuai keahlian (${initialRecommendation.requiredSkills.joinToString(", ")}) & kewenangan.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                border = BorderStroke(1.dp, TrcAmber),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("btn_auto_sync_trc_team")
                            ) {
                                Text("Auto-Sinkron Keahlian & Kewenangan", fontSize = 11.sp, color = TrcAmber, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { selectedNips = filteredAsn.map { it.nip }.toSet() },
                                border = BorderStroke(1.dp, TrcCyan),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text("Pilih Semua (${filteredAsn.size})", fontSize = 11.sp, color = TrcCyan, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    selectedNips = emptySet()
                                    hasManualVolunteerEdit = true
                                    selectedVolunteerIds = emptySet()
                                },
                                border = BorderStroke(1.dp, Color(0xFF64748B)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text("Kosongkan Pilihan", fontSize = 11.sp, color = Color(0xFFCBD5E1), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 3. Item Daftar Seluruh ASN
        items(filteredAsn, key = { it.nip }) { member ->
            val isSelected = member.nip in selectedNips
            val badgeColor = when (member.authorityGroup) {
                "Pimpinan" -> Color(0xFF7C3AED)
                "Administrasi" -> Color(0xFF0F766E)
                "Kaji Cepat" -> TrcOrange
                else -> Color(0xFF0284C7)
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) Color(0xFF064E3B) else TrcCardBg,
                border = BorderStroke(
                    width = if (isSelected) 1.6.dp else 1.dp,
                    color = if (isSelected) Color(0xFF34D399) else TrcBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canGenerateSpt) {
                        selectedNips = if (isSelected) selectedNips - member.nip else selectedNips + member.nip
                    }
                    .testTag("trc_asn_item_${member.nip}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Terpilih" else "Belum dipilih",
                        tint = if (isSelected) Color(0xFF34D399) else Color(0xFF94A3B8),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = member.fullName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(shape = RoundedCornerShape(6.dp), color = badgeColor) {
                                Text(
                                    text = member.authorityGroup.uppercase(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "NIP. ${member.nip} • ${member.officialRole}",
                            fontSize = 11.sp,
                            color = TrcCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Kewenangan: ${member.trcAuthorityTitle}",
                            fontSize = 10.5.sp,
                            color = TrcAmber
                        )
                        val contactLine = buildString {
                            append(member.unit)
                            if (member.phone.isNotBlank()) append(" • HP: ${member.phone}")
                        }
                        Text(
                            text = contactLine,
                            fontSize = 10.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }

        // 3B. Penunjukan Relawan Pendamping (Opsional — Auto-Sinkron ID Relawan, Keahlian & Pertimbangan Lapangan)
        if (rankedVolunteers.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1A2E)),
                    border = BorderStroke(1.dp, TrcAmber.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_trc_volunteer_appointment")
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
                            Text(
                                text = "PENUNJUKAN RELAWAN PENDAMPING (ID RELAWAN)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TrcAmber,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (selectedAppointedVolunteers.isNotEmpty()) TrcGreen else TrcBorder
                            ) {
                                Text(
                                    text = "${selectedAppointedVolunteers.size} DITUNJUK",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Keahlian prioritas: ${initialRecommendation.requiredSkills.joinToString(", ")}. Sistem menyaring relawan aktif, terverifikasi, & bebas status butuh-bantuan.",
                            fontSize = 10.5.sp,
                            color = Color(0xFFCBD5E1)
                        )
                        rankedVolunteers.forEach { assess ->
                            val v = assess.volunteer
                            val isSelected = v.id in selectedVolunteerIds
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Color(0xFF064E3B) else TrcSurfaceDark,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = when {
                                        isSelected -> Color(0xFF34D399)
                                        !assess.eligible -> TrcRed.copy(alpha = 0.55f)
                                        else -> TrcBorder
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = canGenerateSpt && assess.eligible) {
                                        hasManualVolunteerEdit = true
                                        selectedVolunteerIds = if (isSelected) {
                                            selectedVolunteerIds - v.id
                                        } else {
                                            selectedVolunteerIds + v.id
                                        }
                                    }
                                    .testTag("trc_volunteer_item_${v.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        contentDescription = if (isSelected) "Relawan Ditunjuk" else "Belum Ditunjuk",
                                        tint = if (isSelected) Color(0xFF34D399) else Color(0xFF94A3B8),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${v.fullName} • ID: ${v.id}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (assess.eligible) Color.White else Color(0xFF94A3B8)
                                        )
                                        Text(
                                            text = "Keahlian: ${v.skillsList().joinToString(", ")} • ${v.organization}",
                                            fontSize = 10.5.sp,
                                            color = TrcCyan
                                        )
                                        Text(
                                            text = if (assess.eligible) {
                                                "${v.effectivePoskoName()} (Kec. ${v.effectivePoskoDistrict()}) • ${assess.reasons.joinToString(" • ").ifBlank { "Siap Tugas" }}"
                                            } else {
                                                "Dikecualikan: ${assess.exclusionReason}"
                                            },
                                            fontSize = 10.sp,
                                            color = if (assess.eligible) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Riwayat Surat Penugasan TRC / Pelaksanaan DALA yang Diterbitkan
        if (issuedOrders.isNotEmpty()) {
            item {
                Text(
                    text = "RIWAYAT SURAT PENUGASAN TRC & DALA TERBIT (${issuedOrders.size})",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TrcCyan
                )
            }
            items(issuedOrders, key = { it.orderId }) { order ->
                val historyBadgeColor = when (order.assignmentType) {
                    TrcStandards.SPT_TYPE_DALA -> Color(0xFF0284C7)
                    TrcStandards.SPT_TYPE_TRC_AND_DALA -> TrcGreen
                    else -> TrcOrange
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = TrcSurfaceDark),
                    border = BorderStroke(1.dp, TrcBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = historyBadgeColor
                                ) {
                                    Text(
                                        text = order.assignmentTypeBadge,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = order.letterNumber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TrcAmber,
                                    lineHeight = 16.sp
                                )
                                Text(
                                    text = "${order.disasterTitle} • Kec. ${order.locationDistrict}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    lineHeight = 15.sp
                                )
                                Text(
                                    text = "${order.assignedPersonnel.size} ASN${if (order.assignedVolunteers.isNotEmpty()) " + ${order.assignedVolunteers.size} Relawan" else ""} • Otorisasi: ${order.kalaksaName}",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF94A3B8),
                                    lineHeight = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        TrcAssignmentPdfGenerator.generateAndDownloadAssignmentPdf(
                                            context = context,
                                            order = order,
                                            launchShareIntent = true
                                        )
                                    },
                                    border = BorderStroke(1.dp, TrcCyan),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = "Unduh Draft PDF SPT", tint = TrcCyan, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrcCyan)
                                }
                                OutlinedButton(
                                    onClick = {
                                        TrcAssignmentPdfGenerator.printAssignmentPdf(
                                            context = context,
                                            order = order
                                        )
                                    },
                                    border = BorderStroke(1.dp, TrcAmber),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = "Cetak Draft SPT", tint = TrcAmber, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Cetak", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrcAmber)
                                }
                            }
                        }

                        val sptTteSpec = com.example.model.TteDocumentDraftSpec(
                            documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                                com.example.model.TteDocumentCategory.SPT_TRC,
                                order.orderId.ifBlank { order.letterNumber }
                            ),
                            category = com.example.model.TteDocumentCategory.SPT_TRC,
                            nomorSurat = order.letterNumber,
                            docTitle = "SPT ${order.assignmentTypeBadge} • ${order.letterNumber}",
                            perihal = "Penugasan ${order.assignedPersonnel.size} ASN${if (order.assignedVolunteers.isNotEmpty()) " + ${order.assignedVolunteers.size} Relawan" else ""} — ${order.disasterTitle} di Kec. ${order.locationDistrict}",
                            pengirimTujuan = "Tim Reaksi Cepat (TRC) BPBD Kab. Mukomuko",
                            generateDraftPdfFile = {
                                val bytes = TrcAssignmentPdfGenerator.buildAssignmentPdfBytes(
                                    context = context,
                                    order = order
                                )
                                com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                    context = context,
                                    safeFileName = "Draft_SPT_TRC_${order.orderId}.pdf",
                                    pdfBytes = bytes
                                )
                            }
                        )
                        UniversalTteActionBar(
                            spec = sptTteSpec,
                            darkSurface = true,
                            compact = true
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
    }

    verifyOrderDocId?.let { docId ->
        Dialog(
            onDismissRequest = { verifyOrderDocId = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            DocumentVerificationScreen(
                initialDocIdOrUrl = docId,
                onClose = { verifyOrderDocId = null }
            )
        }
    }
}

@Composable
internal fun trcInputColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = TrcCyan,
    unfocusedLabelColor = Color(0xFF94A3B8),
    focusedBorderColor = TrcCyan,
    unfocusedBorderColor = TrcBorder
)

/**
 * Kartu Pedoman Resmi BNPB Bagi Pengambil Kebijakan BPBD:
 * Membandingkan secara detail Kaji Cepat (TRC — Perka BNPB No. 9/2008) vs
 * Kaji Mendalam / DaLA (Jitupasna — Perka BNPB No. 15/2011) pada 4 aspek:
 * 1. Waktu Pelaksanaan
 * 2. Tujuan Utama
 * 3. Sifat & Akurasi Data
 * 4. Metode & Pelaksana
 */
@Composable
fun TrcVsDalaBnpbPolicyGuideCard(
    activeMode: String = "TRC", // "TRC" atau "DALA"
    initiallyExpanded: Boolean = true,
    testTag: String = "card_trc_vs_dala_policy_guide"
) {
    var expanded by rememberSaveable(testTag) { mutableStateOf(initiallyExpanded) }
    val isDalaActive = activeMode.equals("DALA", ignoreCase = true)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0C1A2E)),
        border = BorderStroke(
            width = 1.2.dp,
            color = if (isDalaActive) TrcCyan.copy(alpha = 0.75f) else TrcAmber.copy(alpha = 0.75f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "PEDOMAN BNPB: PERBEDAAN KAJI CEPAT (TRC) VS KAJI MENDALAM / DaLA",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDalaActive) TrcCyan else TrcAmber
                    )
                    Text(
                        text = "Acuan Pengambil Kebijakan BPBD Agar Tidak Salah Mengartikan Penugasan & Sifat Data",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isDalaActive) Color(0xFF0284C7) else TrcOrange
                ) {
                    Text(
                        text = if (expanded) "TUTUP" else "DETAIL 4 ASPEK",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Ringkasan Eksekutif Pembeda Utama
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TrcSurfaceDark,
                border = BorderStroke(1.dp, TrcBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = TrcStandards.EXECUTIVE_POLICY_SUMMARY,
                        fontSize = 10.5.sp,
                        color = Color(0xFFE2E8F0),
                        lineHeight = 14.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (!isDalaActive) TrcOrange.copy(alpha = 0.25f) else TrcCardBg,
                            border = BorderStroke(1.dp, TrcOrange),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = "KAJI CEPAT (TRC)",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TrcAmber
                                )
                                Text(
                                    text = "Estimasi Awal & Dinamis (1x24 Jam Tanggap Darurat)",
                                    fontSize = 9.5.sp,
                                    color = Color.White,
                                    lineHeight = 13.sp
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDalaActive) TrcCyan.copy(alpha = 0.22f) else TrcCardBg,
                            border = BorderStroke(1.dp, TrcCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = "KAJI MENDALAM / DaLA",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TrcCyan
                                )
                                Text(
                                    text = "Data Final & Terverifikasi (By Name By Address • Pemulihan)",
                                    fontSize = 9.5.sp,
                                    color = Color.White,
                                    lineHeight = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            if (expanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TrcStandards.TRC_VS_DALA_COMPARISON_MATRIX.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TrcCardBg,
                            border = BorderStroke(1.dp, TrcBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${item.aspectNumber}. ASPEK ${item.aspectTitle.uppercase()}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TrcAmber
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Kolom Kiri: Kaji Cepat (TRC)
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TrcSurfaceDark,
                                        border = BorderStroke(
                                            width = if (!isDalaActive) 1.3.dp else 0.8.dp,
                                            color = if (!isDalaActive) TrcOrange else TrcBorder
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "TRC (Kaji Cepat)",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TrcOrange
                                            )
                                            Text(
                                                text = item.trcRapidAssessment,
                                                fontSize = 10.sp,
                                                color = Color(0xFFE2E8F0),
                                                lineHeight = 13.5.sp
                                            )
                                        }
                                    }
                                    // Kolom Kanan: Kaji Mendalam / DaLA (Jitupasna)
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TrcSurfaceDark,
                                        border = BorderStroke(
                                            width = if (isDalaActive) 1.3.dp else 0.8.dp,
                                            color = if (isDalaActive) TrcCyan else TrcBorder
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "DaLA (Kaji Mendalam)",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TrcCyan
                                            )
                                            Text(
                                                text = item.dalaInDepthAssessment,
                                                fontSize = 10.sp,
                                                color = Color(0xFFE2E8F0),
                                                lineHeight = 13.5.sp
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
    }
}
