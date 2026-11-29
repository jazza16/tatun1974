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
import com.example.data.repository.TrcAsnMember
import com.example.data.repository.TrcAssignmentOrder
import com.example.data.repository.TrcRapidAssessmentState
import com.example.security.UserRole
import com.example.util.TrcAssignmentPdfGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
 * Otomatis membaca daftar kontak seluruh ASN BPBD Kabupaten Mukomuko lengkap dengan pemetaan
 * Kewenangan TRC sesuai Perka BNPB No. 9 Tahun 2008.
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

    val todayFormatted = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var authorityFilter by rememberSaveable { mutableStateOf("SEMUA") }
    var selectedNips by remember {
        mutableStateOf(
            // Pre-pilih 4 personil inti siaga (Komandan/Manajer + Operator + 2 Staf TRC) agar siap pakai
            allAsnRoster.filter {
                it.authorityGroup == "Pimpinan" || it.authorityGroup == "Kaji Cepat" || it.authorityGroup == "TRC Lapangan"
            }.take(4).map { it.nip }.toSet()
        )
    }

    var letterNumberInput by rememberSaveable {
        mutableStateOf(TrcAssignmentPdfGenerator.buildOfficialLetterNumber(assessment.incidentCode))
    }
    var startDateInput by rememberSaveable { mutableStateOf(todayFormatted) }
    var endDateInput by rememberSaveable { mutableStateOf("$todayFormatted (s.d. selesai)") }
    var missionNoteInput by rememberSaveable {
        mutableStateOf(
            "Melaksanakan Kaji Cepat (Rapid Assessment), Penilaian Dampak/DALA, Aktivasi Posko Lapangan, serta Penanganan Awal pada ${assessment.disasterType} di Kec. ${assessment.district}."
        )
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
        // 1. Kartu Otorisasi Kalaksa & Parameter Surat Perintah Tugas (SPT) TRC (KHUSUS TIER 1 & TIER 2)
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
                                text = "SURAT PERINTAH TUGAS (SPT) TRC — OTORISASI KALAKSA",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (canGenerateSpt) TrcAmber else Color(0xFFFCA5A5),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                text = "Menggunakan KOP Surat Standar Resmi BPBD & Acuan Perka BNPB No. 9 Tahun 2008.",
                                fontSize = 10.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    if (!canGenerateSpt) {
                        // Proteksi Ketat Tier 3: Hanya Tier 1 & Tier 2 yang dapat men-generate Surat Tugas TRC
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
                                    text = "Akun Anda saat ini (${officerName.ifBlank { "Petugas" }} • ${officerRole.ifBlank { "Tier 3 Operasional" }}) berstatus ${userTier.tierCode}. Fungsi Generate & Penerbitan Surat Perintah Tugas (SPT) TRC hanya dapat diakses oleh Pejabat Tier 1 (Manajer Pusdalops-PB) dan Tier 2 (Kalaksa/Pengawas, Sekretaris, Kabid, Supervisor, Koord. Administrasi) agar tidak disalahgunakan dalam tugas dan kewenangan.",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFFEE2E2),
                                    lineHeight = 14.5.sp
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = letterNumberInput,
                            onValueChange = { letterNumberInput = it },
                            label = { Text("Nomor Surat Perintah Tugas (SPT)") },
                            singleLine = true,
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
                            label = { Text("Instruksi / Fokus Tugas Komando TRC") },
                            minLines = 2,
                            maxLines = 4,
                            colors = trcInputColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                if (!UserRole.canGenerateTrcAssignmentOrder(officerRole)) {
                                    Toast.makeText(
                                        context,
                                        "Akses Ditolak: Hanya Pejabat Tier 1 & Tier 2 yang berwenang menerbitkan Surat Tugas TRC.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    return@Button
                                }
                                if (selectedMembers.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        "Pilih minimal 1 Personil ASN TRC dari daftar di bawah terlebih dahulu.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                val nowWib = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).apply {
                                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                                }.format(Date()) + " WIB"

                                val order = TrcAssignmentOrder(
                                    orderId = "SPT-${System.currentTimeMillis().toString().takeLast(6)}",
                                    letterNumber = letterNumberInput.trim().ifBlank {
                                        TrcAssignmentPdfGenerator.buildOfficialLetterNumber(assessment.incidentCode)
                                    },
                                    incidentCode = assessment.incidentCode,
                                    disasterTitle = assessment.disasterType,
                                    locationDistrict = assessment.district,
                                    locationDetail = assessment.villageLocation,
                                    startDate = startDateInput.trim().ifBlank { todayFormatted },
                                    endDate = endDateInput.trim().ifBlank { todayFormatted },
                                    missionSummary = missionNoteInput.trim(),
                                    alertLevel = assessment.alertLevel,
                                    assignedPersonnel = selectedMembers,
                                    kalaksaName = kalaksaName,
                                    kalaksaNip = kalaksaNip,
                                    issuedAtWib = nowWib
                                )
                                val authResult = onOrderIssued(order)
                                authResult.onSuccess {
                                    val pdfFile = TrcAssignmentPdfGenerator.generateAndDownloadAssignmentPdf(
                                        context = context,
                                        order = order,
                                        launchShareIntent = true
                                    )
                                    onOrderIssued(order.copy(pdfFilePath = pdfFile.absolutePath))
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
                                text = "GENERATE & UNDUH SURAT PENUGASAN TRC (${selectedMembers.size} ASN)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TrcGreen
                        ) {
                            Text(
                                text = "${selectedMembers.size} DIPILIH",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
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
                                onClick = { selectedNips = filteredAsn.map { it.nip }.toSet() },
                                border = BorderStroke(1.dp, TrcCyan),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text("Pilih Semua (${filteredAsn.size})", fontSize = 11.sp, color = TrcCyan, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { selectedNips = emptySet() },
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

        // 4. Riwayat Surat Penugasan TRC yang Diterbitkan
        if (issuedOrders.isNotEmpty()) {
            item {
                Text(
                    text = "RIWAYAT SURAT PENUGASAN TRC TERBIT (${issuedOrders.size})",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TrcCyan
                )
            }
            items(issuedOrders, key = { it.orderId }) { order ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = TrcSurfaceDark),
                    border = BorderStroke(1.dp, TrcBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = order.letterNumber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TrcAmber
                            )
                            Text(
                                text = "${order.disasterTitle} • Kec. ${order.locationDistrict}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${order.assignedPersonnel.size} Personil ASN • Otorisasi: ${order.kalaksaName}",
                                fontSize = 10.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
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
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = TrcCyan, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrcCyan)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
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
