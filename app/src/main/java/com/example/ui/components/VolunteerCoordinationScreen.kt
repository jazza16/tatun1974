package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.VolunteerDeviceBindingHelper
import com.example.data.local.VolunteerEntity
import com.example.data.local.VolunteerPrivacyHelper
import com.example.data.local.VolunteerStatus
import com.example.data.repository.VolunteerRegistrationResult
import com.example.data.repository.VolunteerRepository
import com.example.util.VolunteerAssignmentPdfGenerator
import com.example.util.VolunteerDirectoryExporter
import kotlinx.coroutines.launch

/**
 * Modul "Pendataan & Koordinasi Relawan" Pusdalops-PB BPBD Kabupaten Mukomuko.
 *
 * Fitur Lengkap:
 * 1. Tab "Dashboard Relawan" (Untuk Pusdalops & Publik):
 *    - 4 Kartu Statistik: Total Terdaftar, Terverifikasi, Sedang Bertugas, Butuh Bantuan.
 *    - Peta Sebaran Relawan & Posko (mirip Peta Karhutla) di 15 Kecamatan Kabupaten Mukomuko.
 *    - Filter Dropdown Keahlian & Status.
 *    - Klik item relawan untuk membuka Halaman Detail Relawan (lengkap dengan tombol
 *      [ CHECK-IN POSKO ], [ CHECK-OUT POSKO ], status kehadiran real-time, dan "Unduh Surat Tugas").
 * 2. Tab "Registrasi Relawan" (Form Input Offline-First SQLite -> Auto-Sync Firestore):
 *    - Validasi NIK (Anti Data Ganda - Primary Key 16 digit): Jika NIK sudah terdaftar di database/dummy data,
 *      menampilkan alert error: "NIK sudah terdaftar, silakan hubungi admin."
 * 3. Tab "Verifikasi & Penugasan" (Khusus Admin/Pusdalops):
 *    - Tombol Aksi per Item: "Verifikasi", "Tolak", "Tugaskan".
 *    - Modal Penugasan: Saat admin memilih lokasi posko & shift lalu menekan "Simpan Penugasan",
 *      sistem otomatis membuat file PDF "SURAT TUGAS RELAWAN" dan menyediakan tombol "Unduh Surat Tugas".
 *
 * Implementasi tab dipecah ke file terpisah di package [com.example.ui.components]:
 * - [VolunteerDashboardTabContent] (`VolunteerDashboardTabSection.kt`)
 * - [VolunteerRegistrationTabContent] (`VolunteerRegistrationTabSection.kt`)
 * - [VolunteerVerificationTabContent] (`VolunteerVerificationTabSection.kt`)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolunteerCoordinationScreen(
    isOfficerLoggedIn: Boolean,
    officerName: String,
    officerNip: String,
    officerRole: String,
    onClose: () -> Unit,
    onRequestOfficerLogin: (() -> Unit)? = null,
    initialTab: Int = 0
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val adaptiveInsets = rememberAdaptiveSystemBarInsets()
    val safeBottomContentPadding = adaptiveInsets.effectiveBottomInset + 32.dp
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { VolunteerRepository.getInstance(context) }

    val volunteers by repository.allVolunteers.collectAsStateWithLifecycle(initialValue = emptyList())
    val isOnline by repository.isOnline.collectAsStateWithLifecycle()
    val isSyncing by repository.isSyncing.collectAsStateWithLifecycle()
    val lastSyncStatus by repository.lastSyncStatus.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    // Jika Admin sudah login, default tampilan membuka NIK/No. HP penuh.
    var simulatePublicPrivacyMask by rememberSaveable { mutableStateOf(false) }
    val isEffectiveAdminView = isOfficerLoggedIn && !simulatePublicPrivacyMask
    val currentDeviceId = remember { repository.getCurrentDeviceBindingId() }

    // State Modal Penugasan Relawan
    var assigningVolunteer by remember { mutableStateOf<VolunteerEntity?>(null) }

    // State Halaman / Modal Detail Relawan (untuk Check-in / Check-out Posko & Unduh Surat Tugas)
    var selectedDetailVolunteerNik by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedDetailVolunteer = remember(volunteers, selectedDetailVolunteerNik) {
        volunteers.firstOrNull { it.nik == selectedDetailVolunteerNik || it.id == selectedDetailVolunteerNik }
    }

    // State Dialog Pratinjau & Unduh Surat Tugas Digital (PDF)
    var previewSuratTugasVolunteer by remember { mutableStateOf<VolunteerEntity?>(null) }

    // State Alert Error NIK Ganda ("NIK sudah terdaftar, silakan hubungi admin.")
    var duplicateNikAlertMessage by remember { mutableStateOf<String?>(null) }

    // Statistik Utama (4 Kartu KPI)
    val totalTerdaftar = volunteers.size
    val totalTerverifikasi = volunteers.count {
        val st = it.statusEnum()
        st == VolunteerStatus.VERIFIED || st == VolunteerStatus.ASSIGNED || st == VolunteerStatus.DONE
    }
    val totalSedangBertugas = volunteers.count {
        it.statusEnum() == VolunteerStatus.ASSIGNED && it.isActive
    }
    val totalButuhBantuan = volunteers.count { it.needsAssistance }
    val pendingVerificationCount = volunteers.count { it.statusEnum() == VolunteerStatus.PENDING }
    val unsyncedLocalCount = volunteers.count { !it.isSyncedToCloud }

    val handleCheckInPosko: (VolunteerEntity) -> Unit = { volunteer ->
        if (!VolunteerDeviceBindingHelper.canAccessPrivateSpt(volunteer, isEffectiveAdminView, currentDeviceId)) {
            Toast.makeText(
                context,
                "Akses Ditolak: Check-in Posko hanya dapat dilakukan dari perangkat relawan pendaftar atau Admin Pusdalops.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            coroutineScope.launch {
                val now = System.currentTimeMillis()
                val updated = repository.checkInPosko(volunteer.nik, now)
                val timeStr = VolunteerPrivacyHelper.formatWibTimeOnly(now)
                Toast.makeText(
                    context,
                    "CHECK-IN POSKO Berhasil: ${volunteer.fullName} sedang bertugas di ${updated?.effectivePoskoName() ?: volunteer.effectivePoskoName()} sejak $timeStr",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val handleCheckOutPosko: (VolunteerEntity) -> Unit = { volunteer ->
        if (!VolunteerDeviceBindingHelper.canAccessPrivateSpt(volunteer, isEffectiveAdminView, currentDeviceId)) {
            Toast.makeText(
                context,
                "Akses Ditolak: Check-out Posko hanya dapat dilakukan dari perangkat relawan pendaftar atau Admin Pusdalops.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            coroutineScope.launch {
                val now = System.currentTimeMillis()
                val updated = repository.checkOutPosko(volunteer.nik, now)
                val timeStr = VolunteerPrivacyHelper.formatWibTimeOnly(now)
                Toast.makeText(
                    context,
                    "CHECK-OUT POSKO Tercatat: ${volunteer.fullName} keluar dari ${updated?.effectivePoskoName() ?: volunteer.effectivePoskoName()} pada $timeStr",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val handleDownloadSuratTugas: (VolunteerEntity) -> Unit = { volunteer ->
        if (!VolunteerDeviceBindingHelper.canAccessPrivateSpt(volunteer, isEffectiveAdminView, currentDeviceId)) {
            Toast.makeText(
                context,
                "Akses SPT Ditolak: Dokumen SPT pribadi hanya dapat diakses oleh perangkat (ID Device) saat registrasi relawan atau Admin Pusdalops.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            coroutineScope.launch {
                repository.ensureAndGetSuratTugasPdf(
                    nikOrId = volunteer.nik,
                    officerName = officerName.ifBlank { volunteer.verifiedByOfficer.ifBlank { "HITATUN ARAZAK" } }
                )
                VolunteerAssignmentPdfGenerator.downloadAndShareAssignmentPdf(
                    context = context,
                    volunteer = volunteer,
                    officerName = officerName.ifBlank { volunteer.verifiedByOfficer.ifBlank { "HITATUN ARAZAK" } }
                )
                previewSuratTugasVolunteer = volunteer
            }
        }
    }

    val handleExportAllVolunteersPdf: (String) -> Unit = { purpose ->
        coroutineScope.launch {
            VolunteerDirectoryExporter.exportVolunteersToPdf(
                context = context,
                volunteers = volunteers,
                officerName = officerName.ifBlank { "Petugas Sesi Aktif" },
                officerNip = officerNip,
                officerRole = officerRole,
                documentPurpose = purpose
            )
        }
    }

    val handleExportAllVolunteersCsv: (String) -> Unit = { purpose ->
        coroutineScope.launch {
            VolunteerDirectoryExporter.exportVolunteersToCsv(
                context = context,
                volunteers = volunteers,
                officerName = officerName.ifBlank { "Petugas Sesi Aktif" },
                officerNip = officerNip,
                officerRole = officerRole,
                documentPurpose = purpose
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .testTag("volunteer_coordination_screen"),
        containerColor = Color(0xFFF1F5F9),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                        )
                    )
                    .padding(top = adaptiveInsets.topBarInset)
            ) {
                // Baris Judul Command Center (Ringkas & Efisien)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("btn_close_volunteer_module")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Tutup Modul Relawan",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PENDATAAN & KOORDINASI RELAWAN",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = if (isOfficerLoggedIn) {
                                "Pusdalops-PB • Admin: ${officerName.ifBlank { "Petugas" }} (Akses Penuh)"
                            } else {
                                "Pusdalops-PB • Mode Publik (NIK Disamarkan 1234********)"
                            },
                            fontSize = 10.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    if (isOfficerLoggedIn) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (simulatePublicPrivacyMask) Color(0xFFF59E0B) else Color(0xFF334155),
                            modifier = Modifier
                                .clickable { simulatePublicPrivacyMask = !simulatePublicPrivacyMask }
                                .testTag("btn_toggle_privacy_mask_preview")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (simulatePublicPrivacyMask) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Uji Samaran NIK",
                                    tint = if (simulatePublicPrivacyMask) Color.Black else Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (simulatePublicPrivacyMask) "Publik" else "Admin",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (simulatePublicPrivacyMask) Color.Black else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    // Tombol Sinkronisasi Offline SQLite <-> Cloud Firestore
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isOnline) Color(0xFF065F46) else Color(0xFF78350F),
                        border = BorderStroke(
                            1.dp,
                            if (isOnline) Color(0xFF10B981) else Color(0xFFF59E0B)
                        ),
                        modifier = Modifier
                            .clickable(enabled = !isSyncing) {
                                coroutineScope.launch {
                                    val count = repository.syncPendingOfflineVolunteersToFirestore()
                                    Toast.makeText(
                                        context,
                                        if (count > 0) "Berhasil menyinkronkan $count data relawan lokal ke Cloud Firestore"
                                        else "Database SQLite & Cloud Firestore sudah sinkron",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .testTag("btn_sync_volunteers_cloud")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                    contentDescription = "Status Sinkronisasi",
                                    tint = if (isOnline) Color(0xFF34D399) else Color(0xFFFBBF24),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (unsyncedLocalCount > 0) "SQLite ($unsyncedLocalCount)" else "Sinkron",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    ContextualSopInfoButton(
                        moduleKey = com.example.model.SopModuleKey.RELAWAN,
                        iconTint = Color.White,
                        buttonSize = 36.dp,
                        iconSize = 20.dp,
                        isDark = true
                    )
                }

                // Strip Status Offline-First SQLite + Kontrol Privasi NIK (1 Baris Ramping)
                Surface(
                    color = Color(0xFF0F172A).copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isEffectiveAdminView) Icons.Default.VerifiedUser else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isEffectiveAdminView) Color(0xFF38BDF8) else Color(0xFFFBBF24),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isEffectiveAdminView) {
                                "Primary Key: NIK 16 Digit • Admin Login (NIK & No. HP Utuh) • $lastSyncStatus"
                            } else {
                                "Primary Key: NIK 16 Digit • Mode Publik (NIK Disamarkan 1234********) • $lastSyncStatus"
                            },
                            fontSize = 9.5.sp,
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // TabBar Utama (3 Tab Tunggal yang Rapi Tanpa Duplikasi Bottom Navigation)
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color(0xFF1E293B),
                    contentColor = Color.White,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                height = 3.dp,
                                color = Color(0xFFF97316)
                            )
                        }
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("tab_volunteer_dashboard"),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Dashboard,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (selectedTab == 0) Color(0xFFF97316) else Color(0xFF94A3B8)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Dashboard",
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTab == 0) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (selectedTab == 0) Color.White else Color(0xFF94A3B8),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )

                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("tab_volunteer_registration"),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (selectedTab == 1) Color(0xFFF97316) else Color(0xFF94A3B8)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Registrasi",
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTab == 1) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (selectedTab == 1) Color.White else Color(0xFF94A3B8),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )

                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("tab_volunteer_verification"),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.HowToReg,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (selectedTab == 2) Color(0xFFF97316) else Color(0xFF94A3B8)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Verifikasi",
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTab == 2) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (selectedTab == 2) Color.White else Color(0xFF94A3B8),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (pendingVerificationCount > 0) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Badge(
                                        containerColor = Color(0xFFEF4444),
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = "$pendingVerificationCount",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> VolunteerDashboardTabContent(
                    volunteers = volunteers,
                    totalTerdaftar = totalTerdaftar,
                    totalTerverifikasi = totalTerverifikasi,
                    totalSedangBertugas = totalSedangBertugas,
                    totalButuhBantuan = totalButuhBantuan,
                    isOfficerLoggedIn = isOfficerLoggedIn,
                    isAdminView = isEffectiveAdminView,
                    currentDeviceId = currentDeviceId,
                    officerName = officerName,
                    onExportAllVolunteersPdf = handleExportAllVolunteersPdf,
                    onExportAllVolunteersCsv = handleExportAllVolunteersCsv,
                    onNavigateToRegister = { selectedTab = 1 },
                    onNavigateToVerification = { selectedTab = 2 },
                    onOpenDetailVolunteer = { volunteer ->
                        selectedDetailVolunteerNik = volunteer.nik
                    },
                    onCheckInPosko = handleCheckInPosko,
                    onCheckOutPosko = handleCheckOutPosko,
                    onDownloadSuratTugas = handleDownloadSuratTugas,
                    bottomContentPadding = safeBottomContentPadding
                )

                1 -> VolunteerRegistrationTabContent(
                    context = context,
                    existingVolunteers = volunteers,
                    isOnline = isOnline,
                    unsyncedLocalCount = unsyncedLocalCount,
                    onDuplicateNikDetected = { alertMsg ->
                        duplicateNikAlertMessage = alertMsg
                    },
                    onSubmitRegistration = { fullName, nik, phone, org, skills, district, selfieUri, certUri ->
                        coroutineScope.launch {
                            when (
                                val result = repository.registerVolunteerValidated(
                                    fullName = fullName,
                                    nik = nik,
                                    phoneNumber = phone,
                                    organization = org,
                                    selectedSkills = skills,
                                    homeDistrict = district,
                                    selfiePhotoUri = selfieUri,
                                    certificatePhotoUri = certUri
                                )
                            ) {
                                is VolunteerRegistrationResult.Success -> {
                                    Toast.makeText(
                                        context,
                                        "Pendaftaran ${result.volunteer.fullName} (NIK PK: ${result.volunteer.nik}) berhasil disimpan di SQLite!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    selectedTab = 0
                                }
                                is VolunteerRegistrationResult.DuplicateNik -> {
                                    duplicateNikAlertMessage = result.message
                                }
                                is VolunteerRegistrationResult.ValidationError -> {
                                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    bottomContentPadding = safeBottomContentPadding
                )

                2 -> VolunteerVerificationTabContent(
                    volunteers = volunteers,
                    isOfficerLoggedIn = isOfficerLoggedIn,
                    isEffectiveAdminView = isEffectiveAdminView,
                    officerName = officerName,
                    onExportAllVolunteersPdf = handleExportAllVolunteersPdf,
                    onExportAllVolunteersCsv = handleExportAllVolunteersCsv,
                    onRequestOfficerLogin = onRequestOfficerLogin,
                    onDisablePublicSimulation = { simulatePublicPrivacyMask = false },
                    onVerifyVolunteer = { volunteer ->
                        coroutineScope.launch {
                            repository.verifyVolunteer(volunteer.nik, officerName)
                            Toast.makeText(
                                context,
                                "Relawan ${volunteer.fullName} berhasil diverifikasi (Verified)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onRejectVolunteer = { volunteer ->
                        coroutineScope.launch {
                            repository.rejectVolunteer(volunteer.nik, officerName)
                            Toast.makeText(
                                context,
                                "Pendaftaran ${volunteer.fullName} ditolak / dinonaktifkan",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onOpenAssignModal = { volunteer ->
                        assigningVolunteer = volunteer
                    },
                    onOpenDetailVolunteer = { volunteer ->
                        selectedDetailVolunteerNik = volunteer.nik
                    },
                    onDownloadSuratTugas = handleDownloadSuratTugas,
                    onCheckInPosko = handleCheckInPosko,
                    onCheckOutPosko = handleCheckOutPosko,
                    onMarkAssignmentDone = { volunteer ->
                        coroutineScope.launch {
                            repository.markAssignmentDone(volunteer.nik, officerName)
                            Toast.makeText(
                                context,
                                "Penugasan ${volunteer.fullName} ditandai Selesai (Done)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onToggleNeedsAssistance = { volunteer ->
                        coroutineScope.launch {
                            val nextFlag = !volunteer.needsAssistance
                            repository.toggleNeedsAssistance(
                                nikOrId = volunteer.nik,
                                needsAssistance = nextFlag,
                                note = if (nextFlag) {
                                    "Darurat Posko ${volunteer.effectivePoskoDistrict()}: Butuh dukungan logistik/evakuasi segera"
                                } else {
                                    ""
                                }
                            )
                            Toast.makeText(
                                context,
                                if (nextFlag) "Status BUTUH BANTUAN diaktifkan untuk ${volunteer.fullName}"
                                else "Status darurat ${volunteer.fullName} telah diselesaikan",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    bottomContentPadding = safeBottomContentPadding
                )
            }
        }
    }

    // 1. Alert Error Validasi NIK Ganda ("NIK sudah terdaftar, silakan hubungi admin.")
    if (duplicateNikAlertMessage != null) {
        AlertDialog(
            onDismissRequest = { duplicateNikAlertMessage = null },
            modifier = Modifier.testTag("alert_duplicate_nik"),
            icon = {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Validasi NIK (Anti Data Ganda)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF991B1B)
                )
            },
            text = {
                Text(
                    text = duplicateNikAlertMessage ?: VolunteerPrivacyHelper.DUPLICATE_NIK_ALERT_MESSAGE,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
            },
            confirmButton = {
                Button(
                    onClick = { duplicateNikAlertMessage = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("btn_dismiss_duplicate_nik_alert")
                ) {
                    Text("Mengerti", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // 2. Modal Penugasan Relawan ("Simpan Penugasan" otomatis men-generate PDF Surat Tugas Digital)
    if (assigningVolunteer != null) {
        val targetVolunteer = assigningVolunteer!!
        VolunteerAssignmentModalDialog(
            volunteer = targetVolunteer,
            onDismiss = { assigningVolunteer = null },
            onConfirmAssign = { selectedDistrict, selectedPoskoName, selectedShift ->
                coroutineScope.launch {
                    val pdfFile = repository.assignVolunteerToPosko(
                        volunteerId = targetVolunteer.nik,
                        district = selectedDistrict,
                        poskoName = selectedPoskoName,
                        shift = selectedShift,
                        officerName = officerName
                    )
                    val letterNo = VolunteerAssignmentPdfGenerator.buildLetterNumber(targetVolunteer.nik)
                    val updatedVolunteer = targetVolunteer.copy(
                        assignedDistrict = selectedDistrict,
                        assignedPoskoName = selectedPoskoName,
                        assignedShift = selectedShift,
                        status = VolunteerStatus.ASSIGNED.code,
                        suratTugasNumber = letterNo,
                        suratTugasPdfPath = pdfFile?.absolutePath,
                        verifiedByOfficer = officerName.ifBlank { "HITATUN ARAZAK" }
                    )
                    Toast.makeText(
                        context,
                        "Penugasan disimpan & PDF SURAT TUGAS RELAWAN otomatis dibuat!",
                        Toast.LENGTH_LONG
                    ).show()
                    assigningVolunteer = null
                    previewSuratTugasVolunteer = updatedVolunteer
                }
            }
        )
    }

    // 3. Halaman / Modal Detail Relawan (Akses SPT & Absensi dikunci ketat ke Device ID pendaftar / Admin Pusdalops)
    if (selectedDetailVolunteer != null) {
        VolunteerDetailModalDialog(
            volunteer = selectedDetailVolunteer,
            isAdminView = isEffectiveAdminView,
            currentDeviceId = currentDeviceId,
            onDismiss = { selectedDetailVolunteerNik = null },
            onCheckInPosko = { handleCheckInPosko(selectedDetailVolunteer) },
            onCheckOutPosko = { handleCheckOutPosko(selectedDetailVolunteer) },
            onDownloadSuratTugas = { handleDownloadSuratTugas(selectedDetailVolunteer) }
        )
    }

    // 4. Dialog Pratinjau & Unduh Surat Tugas Digital (PDF) — hanya tampil jika Device ID cocok atau Admin Pusdalops
    if (previewSuratTugasVolunteer != null) {
        val target = previewSuratTugasVolunteer!!
        if (VolunteerDeviceBindingHelper.canAccessPrivateSpt(target, isEffectiveAdminView, currentDeviceId)) {
            SuratTugasDigitalPreviewDialog(
                volunteer = target,
                officerName = officerName.ifBlank { target.verifiedByOfficer.ifBlank { "HITATUN ARAZAK" } },
                onDismiss = { previewSuratTugasVolunteer = null },
                onDownloadPdfFile = {
                    VolunteerAssignmentPdfGenerator.downloadAndShareAssignmentPdf(
                        context = context,
                        volunteer = target,
                        officerName = officerName.ifBlank { target.verifiedByOfficer.ifBlank { "HITATUN ARAZAK" } }
                    )
                }
            )
        } else {
            previewSuratTugasVolunteer = null
        }
    }
}
