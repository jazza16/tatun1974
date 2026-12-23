package com.example.ui.components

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.OfficerAuthManager
import com.example.data.local.VolunteerEntity
import com.example.data.local.VolunteerPrivacyHelper
import com.example.data.local.VolunteerStatus
import com.example.util.VolunteerDirectoryExporter

/**
 * TAB 3: VERIFIKASI & PENUGASAN (Khusus Admin / Pusdalops)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VolunteerVerificationTabContent(
    volunteers: List<VolunteerEntity>,
    isOfficerLoggedIn: Boolean,
    isEffectiveAdminView: Boolean,
    officerName: String,
    onExportAllVolunteersPdf: (String) -> Unit,
    onExportAllVolunteersCsv: (String) -> Unit,
    onRequestOfficerLogin: (() -> Unit)?,
    onDisablePublicSimulation: () -> Unit,
    onVerifyVolunteer: (VolunteerEntity) -> Unit,
    onRejectVolunteer: (VolunteerEntity) -> Unit,
    onOpenAssignModal: (VolunteerEntity) -> Unit,
    onOpenDetailVolunteer: (VolunteerEntity) -> Unit,
    onDownloadSuratTugas: (VolunteerEntity) -> Unit,
    onCheckInPosko: (VolunteerEntity) -> Unit,
    onCheckOutPosko: (VolunteerEntity) -> Unit,
    onMarkAssignmentDone: (VolunteerEntity) -> Unit,
    onToggleNeedsAssistance: (VolunteerEntity) -> Unit,
    bottomContentPadding: Dp = 64.dp
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("volunteer_verification_list"),
        contentPadding = PaddingValues(start = 12.dp, top = 10.dp, end = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Banner Status Otorisasi Admin Pusdalops
        item {
            if (!isOfficerLoggedIn) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Akses Terbatas: Khusus Admin / Operator Pusdalops-PB",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF991B1B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Sesuai ketentuan keamanan Data Privacy, NIK penuh, No. HP, serta tombol aksi Verifikasi, Tolak, dan Tugaskan hanya aktif bagi Admin Pusdalops yang sudah login di Ruang Kerja.",
                            fontSize = 10.5.sp,
                            color = Color(0xFF7F1D1D),
                            lineHeight = 14.sp
                        )
                        if (onRequestOfficerLogin != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onRequestOfficerLogin,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Login Petugas Pusdalops Sekarang", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (!isEffectiveAdminView) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Simulasi Tampilan Publik Sedang Aktif",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "NIK disamarkan menjadi 1706********. Kembalikan ke Mode Admin untuk melihat NIK utuh.",
                                fontSize = 10.sp,
                                color = Color(0xFFB45309)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onDisablePublicSimulation,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Buka NIK Admin",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = Color(0xFF059669),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Konsol Verifikasi, Penugasan & Surat Tugas PDF (${officerName.ifBlank { "Petugas Resmi" }})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF065F46)
                            )
                            Text(
                                text = "Alur State Management: Pending ➔ Verified ➔ Assigned (Surat Tugas PDF + Check-in/Out Posko) ➔ Done.",
                                fontSize = 10.sp,
                                color = Color(0xFF047857)
                            )
                        }
                    }
                }
            }
        }

        // Panel Unduh Data Seluruh Relawan dalam Sesi Aktif pada Tab Verifikasi & Penugasan
        if (isOfficerLoggedIn) {
            item(key = "verify_tab_volunteer_archive_export_card") {
                val dirContext = LocalContext.current
                val dirAuth = remember { OfficerAuthManager(dirContext) }
                VolunteerActiveSessionArchiveExportCard(
                    totalVolunteers = volunteers.size,
                    officerName = officerName,
                    onExportPdf = onExportAllVolunteersPdf,
                    onExportCsv = onExportAllVolunteersCsv,
                    onBuildDirectoryTteSpec = { purpose ->
                        val monthTag = java.text.SimpleDateFormat("yyyyMM", java.util.Locale.US).format(java.util.Date())
                        val purposeSlug = purpose.replace(Regex("[^A-Za-z0-9]"), "_").take(20)
                        com.example.model.TteDocumentDraftSpec(
                            documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                                com.example.model.TteDocumentCategory.DIREKTORI_RELAWAN,
                                "${monthTag}_${volunteers.size}_$purposeSlug"
                            ),
                            category = com.example.model.TteDocumentCategory.DIREKTORI_RELAWAN,
                            nomorSurat = com.example.model.OfficialDocumentNumbering.buildVolunteerDirectoryNumber(),
                            docTitle = "Direktori Relawan BPBD (${volunteers.size} Personel)",
                            perihal = purpose,
                            pengirimTujuan = "Kepala Pelaksana BPBD Kab. Mukomuko & Pihak Berkompeten",
                            generateDraftPdfFile = {
                                VolunteerDirectoryExporter.generateDraftPdfFile(
                                    context = dirContext,
                                    volunteers = volunteers,
                                    officerName = officerName.ifBlank { dirAuth.getOfficerName().ifBlank { "Petugas Sesi Aktif" } },
                                    officerNip = dirAuth.getOfficerBadgeId(),
                                    officerRole = dirAuth.getOfficerRole(),
                                    documentPurpose = purpose
                                )
                            }
                        )
                    }
                )
            }
        }

        // Daftar Pendaftar Masuk & Penugasan
        items(volunteers, key = { "verify_${it.nik}" }) { volunteer ->
            val statusEnum = volunteer.statusEnum()
            val displayedNik = VolunteerPrivacyHelper.maskNik(volunteer.nik, isEffectiveAdminView)
            val displayedPhone = VolunteerPrivacyHelper.maskPhone(volunteer.phoneNumber, isEffectiveAdminView)

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(
                    1.dp,
                    when (statusEnum) {
                        VolunteerStatus.PENDING -> Color(0xFFF59E0B)
                        VolunteerStatus.VERIFIED -> Color(0xFF38BDF8)
                        VolunteerStatus.ASSIGNED -> Color(0xFF22C55E)
                        VolunteerStatus.DONE -> Color(0xFF818CF8)
                        VolunteerStatus.REJECTED -> Color(0xFFF87171)
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDetailVolunteer(volunteer) }
                    .testTag("verify_item_${volunteer.nik}")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = volunteer.fullName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "${volunteer.organization} • Domisili: Kec. ${volunteer.homeDistrict}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF475569)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        VolunteerStatusPipelineBadge(statusEnum = statusEnum)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Box Data Privasi NIK (Primary Key) & No. HP
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isEffectiveAdminView) Color(0xFFF0F9FF) else Color(0xFFF8FAFC),
                        border = BorderStroke(
                            1.dp,
                            if (isEffectiveAdminView) Color(0xFFBAE6FD) else Color(0xFFE2E8F0)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Badge,
                                    contentDescription = null,
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "NIK KTP (Primary Key): $displayedNik",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = Color(0xFF15803D),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "No. HP/WA: $displayedPhone",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Keahlian & Sertifikat
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        volunteer.skillsList().forEach { skill ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFFFF7ED),
                                border = BorderStroke(1.dp, Color(0xFFFDBA74))
                            ) {
                                Text(
                                    text = skill,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF9A3412),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                )
                            }
                        }

                        if (!volunteer.certificatePhotoUri.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFECFDF5),
                                border = BorderStroke(1.dp, Color(0xFF6EE7B7))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = null,
                                        tint = Color(0xFF059669),
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Sertifikat Terlampir",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF065F46),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Informasi Penugasan Aktif & Kehadiran Real-time (Jika Sudah Ditugaskan)
                    if (statusEnum == VolunteerStatus.ASSIGNED) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF0FDF4),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = volunteer.realtimeAttendanceStatusText(),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF166534)
                                )
                                Text(
                                    text = "Lokasi: ${volunteer.effectivePoskoName()} (Kec. ${volunteer.effectivePoskoDistrict()}) • ${volunteer.assignedShift}",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF15803D),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onCheckInPosko(volunteer) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "CHECK-IN POSKO",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Button(
                                        onClick = { onCheckOutPosko(volunteer) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "CHECK-OUT POSKO",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color(0xFFE2E8F0))
                    Spacer(modifier = Modifier.height(8.dp))

                    // Tombol Aksi per Item: "Verifikasi", "Tolak", "Tugaskan", "Unduh Surat Tugas", "Selesai", & "Butuh Bantuan"
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 1. Tombol "Verifikasi"
                        Button(
                            onClick = { onVerifyVolunteer(volunteer) },
                            enabled = isOfficerLoggedIn && statusEnum != VolunteerStatus.VERIFIED && statusEnum != VolunteerStatus.ASSIGNED,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("btn_verify_${volunteer.nik}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Verifikasi",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // 2. Tombol "Tolak"
                        OutlinedButton(
                            onClick = { onRejectVolunteer(volunteer) },
                            enabled = isOfficerLoggedIn && statusEnum != VolunteerStatus.REJECTED,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFDC2626)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("btn_reject_${volunteer.nik}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Tolak",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // 3. Tombol "Tugaskan"
                        Button(
                            onClick = { onOpenAssignModal(volunteer) },
                            enabled = isOfficerLoggedIn && statusEnum != VolunteerStatus.REJECTED,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("btn_assign_${volunteer.nik}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Assignment,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Tugaskan",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // 4. Tombol "Unduh Surat Tugas" (PDF) untuk relawan yang sudah ditugaskan
                        if (statusEnum == VolunteerStatus.ASSIGNED || volunteer.suratTugasNumber.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onDownloadSuratTugas(volunteer) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFF0284C7)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .testTag("btn_verify_download_pdf_${volunteer.nik}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Unduh Surat Tugas",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0284C7),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // 5. Tombol "Selesai" (Assigned -> Done)
                        if (statusEnum == VolunteerStatus.ASSIGNED) {
                            Button(
                                onClick = { onMarkAssignmentDone(volunteer) },
                                enabled = isOfficerLoggedIn,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .testTag("btn_done_${volunteer.nik}")
                            ) {
                                Text(
                                    text = "Selesai (Done)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // 6. Toggle Darurat "Butuh Bantuan"
                        OutlinedButton(
                            onClick = { onToggleNeedsAssistance(volunteer) },
                            enabled = isOfficerLoggedIn,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (volunteer.needsAssistance) Color(0xFF15803D) else Color(0xFFB91C1C)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("btn_assistance_${volunteer.nik}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (volunteer.needsAssistance) Color(0xFF15803D) else Color(0xFFB91C1C),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (volunteer.needsAssistance) "Bantuan Terpenuhi" else "Butuh Bantuan",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (volunteer.needsAssistance) Color(0xFF15803D) else Color(0xFFB91C1C),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (statusEnum == VolunteerStatus.ASSIGNED || volunteer.suratTugasNumber.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val verifyCardContext = LocalContext.current
                        val verifyLetterNo = volunteer.suratTugasNumber.ifBlank {
                            com.example.util.VolunteerAssignmentPdfGenerator.buildLetterNumber(volunteer.nik)
                        }
                        val verifySuratTugasSpec = com.example.model.TteDocumentDraftSpec(
                            documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                                com.example.model.TteDocumentCategory.SURAT_TUGAS_RELAWAN,
                                "${volunteer.nik}_$verifyLetterNo"
                            ),
                            category = com.example.model.TteDocumentCategory.SURAT_TUGAS_RELAWAN,
                            nomorSurat = verifyLetterNo,
                            docTitle = "Surat Tugas Relawan • ${volunteer.fullName}",
                            perihal = "Penugasan Relawan ${volunteer.fullName} (NIK ${volunteer.nik}) di ${volunteer.effectivePoskoName()}",
                            pengirimTujuan = "${volunteer.fullName} (${volunteer.organization.ifBlank { "Relawan TRC BPBD" }})",
                            generateDraftPdfFile = {
                                com.example.util.VolunteerAssignmentPdfGenerator.generateAssignmentPdfFile(
                                    context = verifyCardContext,
                                    volunteer = volunteer,
                                    assignedDistrict = volunteer.effectivePoskoDistrict(),
                                    assignedPoskoName = volunteer.effectivePoskoName(),
                                    assignedShift = volunteer.assignedShift.ifBlank { "Shift Pagi (08:00 - 16:00 WIB)" },
                                    letterNumber = verifyLetterNo,
                                    officerName = "Petugas Pusdalops-PB"
                                )
                            }
                        )
                        UniversalTteActionBar(
                            spec = verifySuratTugasSpec,
                            darkSurface = false,
                            compact = true
                        )
                    }
                }
            }
        }
    }
}
