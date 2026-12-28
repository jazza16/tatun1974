package com.example.ui.components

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.EOfficeOfficerOption
import com.example.security.UserRole
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.api.BmkgNowcastingCapSyncResult
import com.example.data.api.HydrometeorologyAnomalySnapshot
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.EOfficeRepository
import com.example.data.repository.TmaObservationRecord
import com.example.model.ArchiveClassification
import com.example.model.BmkgEarthquake
import com.example.model.District
import com.example.model.OfficialDocumentNumbering
import com.example.util.HierarchicalReportingTier
import com.example.util.OfficialBpbdReleaseReportPayload
import com.example.util.OfficialBpbdReleaseReportPdfGenerator
import com.example.util.OfficialReleaseDocumentMode
import com.example.util.PreparednessFrameworkOption
import com.example.util.PreparednessLanguageMode
import kotlinx.coroutines.launch

/**
 * Kartu Akses & Gerbang Keamanan RBAC (Khusus Petugas Resmi BPBD) untuk:
 * **Template / Form dengan Kop Resmi BPBD untuk Pemberitahuan/Rilis & Laporan kepada Pimpinan secara berjenjang**.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficialBpbdReleaseAccessCard(
    currentDistrict: District,
    capSyncResult: BmkgNowcastingCapSyncResult?,
    hydroAnomalySnapshot: HydrometeorologyAnomalySnapshot?,
    tmaObservations: List<TmaObservationRecord>,
    latestEarthquake: BmkgEarthquake?,
    onRequestOfficerLogin: () -> Unit,
    onOpenEOfficeWorkspace: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val officerAuth = remember { OfficerAuthManager(context) }
    val isOfficerLoggedIn = officerAuth.isOfficerLoggedIn()
    val officerRole = remember(isOfficerLoggedIn) {
        if (isOfficerLoggedIn) officerAuth.getRawStoredRoleFromPrefs() else ""
    }
    val hasAuthorizedReleaseRole = remember(isOfficerLoggedIn, officerRole) {
        isOfficerLoggedIn && UserRole.canAccessOfficialReleaseAndLeadershipReport(officerRole)
    }
    val officerTitle = remember(isOfficerLoggedIn) {
        if (isOfficerLoggedIn) officerAuth.getOfficerFormattedTitle() else ""
    }

    var activeDialogMode by remember { mutableStateOf<OfficialReleaseDocumentMode?>(null) }

    val borderColor = if (hasAuthorizedReleaseRole) Color(0xFF1E40AF) else Color(0xFFB45309)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("official_bpbd_release_access_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(borderColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasAuthorizedReleaseRole) Icons.Default.AccountTree else Icons.Default.Lock,
                        contentDescription = "Template Kop Resmi BPBD & Laporan Berjenjang",
                        tint = borderColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Form Kop Resmi BPBD: Rilis & Laporan Berjenjang Pimpinan",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tata Naskah Dinas Resmi (${OfficialDocumentNumbering.LEGAL_BASIS_SHORT}) • 100% Data Nyata",
                        fontSize = 11.sp,
                        color = borderColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!isOfficerLoggedIn) {
                // Status Terkunci: Hanya bisa diakses oleh 5 jabatan resmi BPBD terverifikasi
                Surface(
                    color = Color(0xFFFEF3C7),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("official_bpbd_release_locked_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "FITUR KHUSUS PETUGAS RESMI BPBD (AKSES TERKUNCI)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Form Pemberitahuan/Rilis Resmi & Laporan Berjenjang Pimpinan hanya dapat diakses oleh Tier 1 (Manajer), Tier 2 (Kalaksa/Pengawas, Sekretaris, Kabid, Supervisor, Koord. Administrasi), serta Tier 3 khusus Operator Pusdalops.",
                            fontSize = 11.sp,
                            color = Color(0xFF78350F),
                            lineHeight = 15.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRequestOfficerLogin,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_login_for_official_bpbd_release")
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Login Petugas Resmi BPBD untuk Mengakses Form",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else if (!hasAuthorizedReleaseRole) {
                // Login sebagai petugas, namun jabatannya tidak termasuk 5 jabatan yang diizinkan
                Surface(
                    color = Color(0xFFFEF3C7),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("official_bpbd_release_role_restricted_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "AKSES DIBATASI BERDASARKAN JABATAN",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Petugas Aktif: $officerTitle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF78350F)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tombol Pemberitahuan & Rilis Resmi serta Laporan & Saran Tindak Pimpinan hanya dapat diakses oleh Tier 1 (Manajer), Tier 2 (Kalaksa/Pengawas, Sekretaris, Kabid, Supervisor, Koord. Administrasi), serta Tier 3 khusus Operator Pusdalops.",
                            fontSize = 11.sp,
                            color = Color(0xFF78350F),
                            lineHeight = 15.sp
                        )
                    }
                }
            } else {
                // Status Terbuka: Sesi Petugas Resmi Terverifikasi (Salah satu dari 5 Jabatan Berwenang)
                Surface(
                    color = Color(0xFF1E40AF).copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF1E40AF).copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("official_bpbd_release_verified_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = Color(0xFF1E40AF),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "AKSES PETUGAS RESMI TERVERIFIKASI",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E40AF)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Petugas Aktif: $officerTitle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Formulir otomatis menarik 100% data nyata (CAP XML BMKG, anomali 30 hari & TMA nyata) serta mengintegrasikan 7 Langkah Penguatan Lokal Mukomuko sebagai opsi utama (selaras Pedoman Nasional 8 Langkah 2026/2027) dalam 2 mode bahasa resmi.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                            lineHeight = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            activeDialogMode = OfficialReleaseDocumentMode.PEMBERITAHUAN_RILIS_RESMI
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 52.dp)
                            .testTag("btn_open_official_bpbd_release_form")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pemberitahuan &\nRilis Resmi",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            activeDialogMode = OfficialReleaseDocumentMode.LAPORAN_BERJENJANG_PIMPINAN
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 52.dp)
                            .testTag("btn_open_hierarchical_leadership_report_form")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountTree,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Laporan & Saran\nTindak Pimpinan",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (hasAuthorizedReleaseRole) {
        activeDialogMode?.let { initialMode ->
            OfficialBpbdReleaseReportFormDialog(
                initialMode = initialMode,
                currentDistrict = currentDistrict,
                capSyncResult = capSyncResult,
                hydroAnomalySnapshot = hydroAnomalySnapshot,
                tmaObservations = tmaObservations,
                latestEarthquake = latestEarthquake,
                onSavedToEOffice = {
                    onOpenEOfficeWorkspace?.invoke()
                },
                onDismiss = { activeDialogMode = null }
            )
        }
    }
}

/**
 * Dialog Formulir Lengkap dengan Pratinjau **Kop Resmi BPBD Kabupaten Mukomuko**
 * untuk penyusunan **Surat Pemberitahuan / Rilis Resmi** dan **Laporan Berjenjang kepada Pimpinan**.
 *
 * Defense-in-Depth RBAC:
 * - Memeriksa ulang `OfficerAuthManager(context).isOfficerLoggedIn()` dan jabatan resmi
 *   (hanya Manajer, Koord. Administrasi, Supervisor, Kalaksa, dan Operator Pusdalops).
 * - Bila tidak memenuhi syarat, merender `InternalModuleLockedScreen`.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OfficialBpbdReleaseReportFormDialog(
    initialMode: OfficialReleaseDocumentMode = OfficialReleaseDocumentMode.LAPORAN_BERJENJANG_PIMPINAN,
    currentDistrict: District,
    capSyncResult: BmkgNowcastingCapSyncResult?,
    hydroAnomalySnapshot: HydrometeorologyAnomalySnapshot?,
    tmaObservations: List<TmaObservationRecord>,
    latestEarthquake: BmkgEarthquake?,
    onSavedToEOffice: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hasAuthorizedAccess = remember {
        val auth = OfficerAuthManager(context)
        auth.isOfficerLoggedIn() &&
            UserRole.canAccessOfficialReleaseAndLeadershipReport(auth.getRawStoredRoleFromPrefs())
    }
    val canRequestTte = remember {
        val auth = OfficerAuthManager(context)
        val rawRole = auth.getRawStoredRoleFromPrefs().ifBlank { auth.getOfficerRole() }
        auth.isOfficerLoggedIn() &&
            UserRole.canRequestTteForDocument(
                role = rawRole,
                category = com.example.model.TteDocumentCategory.OUTGOING_MAIL,
                isAdminSessionActive = auth.isAdministratorSessionActive(),
                isMasterAdminLoggedIn = auth.isAdminLoggedIn()
            )
    }

    StandardFullScreenModalDialog(
        onDismissRequest = onDismiss
    ) { adaptiveInsets ->
        if (!hasAuthorizedAccess) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(
                        start = adaptiveInsets.leftSafeInset,
                        end = adaptiveInsets.rightSafeInset,
                        top = adaptiveInsets.topBarInset,
                        bottom = adaptiveInsets.effectiveBottomInset
                    )
            ) {
                InternalModuleLockedScreen(
                    moduleTitle = "Form Kop Resmi BPBD (Rilis & Laporan Berjenjang Pimpinan)",
                    testTag = "official_bpbd_release_dialog_locked",
                    onClose = onDismiss
                )
            }
            return@StandardFullScreenModalDialog
        }

        val scope = rememberCoroutineScope()
        val initialTier = remember(initialMode) {
            if (initialMode == OfficialReleaseDocumentMode.PEMBERITAHUAN_RILIS_RESMI) {
                HierarchicalReportingTier.JENJANG_4_RILIS_LINTAS_OPD_CAMAT
            } else {
                HierarchicalReportingTier.JENJANG_2_MANAJER_KE_KALAKSA
            }
        }
        val initialDraft = remember(initialMode, initialTier, currentDistrict, capSyncResult, hydroAnomalySnapshot, tmaObservations) {
            OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
                context = context,
                mode = initialMode,
                tier = initialTier,
                currentDistrict = currentDistrict,
                capSyncResult = capSyncResult,
                hydroSnapshot = hydroAnomalySnapshot,
                tmaObservations = tmaObservations,
                latestEarthquake = latestEarthquake
            )
        }

        var selectedMode by remember { mutableStateOf(initialDraft.documentMode) }
        var selectedTier by remember { mutableStateOf(initialDraft.hierarchyTier) }
        var selectedClassification by remember { mutableStateOf(initialDraft.archiveClassification) }
        var selectedLanguageMode by remember { mutableStateOf(initialDraft.preparednessLanguageMode) }
        var selectedFrameworkOption by remember { mutableStateOf(initialDraft.preparednessFrameworkOption) }
        var selectedLocalSteps by remember { mutableStateOf((1..7).toSet()) }
        var selectedPreparednessSteps by remember { mutableStateOf((1..8).toSet()) }
        var useAutoNumber by remember { mutableStateOf(true) }

        var nomorSurat by remember { mutableStateOf(initialDraft.nomorSurat) }
        var sifatSurat by remember { mutableStateOf(initialDraft.sifatSurat) }
        var lampiranSurat by remember { mutableStateOf(initialDraft.lampiranSurat) }
        var tanggalSuratDisplay by remember { mutableStateOf(initialDraft.tanggalSuratDisplay) }
        var tanggalIso by remember { mutableStateOf(initialDraft.tanggalIso) }
        var kepadaYth by remember { mutableStateOf(initialDraft.kepadaYth) }
        var dariPengirim by remember { mutableStateOf(initialDraft.dariPengirim) }
        var perihal by remember { mutableStateOf(initialDraft.perihal) }
        var section1 by remember { mutableStateOf(initialDraft.section1DasarDanRingkasan) }
        var section2 by remember { mutableStateOf(initialDraft.section2DataFaktualNyata) }
        var section3 by remember { mutableStateOf(initialDraft.section3ArahanDanTindakLanjut) }
        var section4 by remember { mutableStateOf(initialDraft.section4Penutup) }
        var tembusanText by remember { mutableStateOf(initialDraft.tembusanText) }
        var pelaporJabatan by remember { mutableStateOf(initialDraft.pelaporJabatan) }
        var pelaporNama by remember { mutableStateOf(initialDraft.pelaporNama) }
        var pelaporNip by remember { mutableStateOf(initialDraft.pelaporNip) }
        var penandatanganJabatan by remember { mutableStateOf(initialDraft.penandatanganJabatan) }
        var penandatanganNama by remember { mutableStateOf(initialDraft.penandatanganNama) }
        var penandatanganNip by remember { mutableStateOf(initialDraft.penandatanganNip) }

        var isSavingEOffice by remember { mutableStateOf(false) }
        var autoSubmitTteOnArchive by remember(canRequestTte) { mutableStateOf(canRequestTte) }
        var includeLeftSignatureColumn by remember {
            mutableStateOf(initialDraft.includeLeftSignatureColumn)
        }
        var submitDualTteSignatories by remember {
            mutableStateOf(initialDraft.includeLeftSignatureColumn)
        }
        var hasArchivedAndSubmittedInSession by remember { mutableStateOf(false) }

        val eOfficeRepo = remember { EOfficeRepository.getInstance(context) }
        val officerOptions by eOfficeRepo.officers.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) {
            eOfficeRepo.startRealtimeListeners()
        }
        val authorizedSignatories = remember(officerOptions) {
            val filtered = officerOptions.filter { UserRole.canSignTte(it.role) }
            if (filtered.isNotEmpty()) {
                filtered
            } else {
                listOf(
                    EOfficeOfficerOption(
                        id = "SIG_KALAKSA",
                        nip = "197906072006041011",
                        fullName = "RURI IRWANDI, ST, MT",
                        role = "Pengawas",
                        unit = "Kepala Pelaksana BPBD Kab. Mukomuko"
                    ),
                    EOfficeOfficerOption(
                        id = "SIG_MANAJER",
                        nip = "197401282006041006",
                        fullName = "HITATUN ARAZAK",
                        role = "Manajer Pusdalops-PB",
                        unit = "Pusdalops-PB BPBD Kab. Mukomuko"
                    ),
                    EOfficeOfficerOption(
                        id = "SIG_KOORD",
                        nip = "197903122006041007",
                        fullName = "AAN FITRADINATA, SE",
                        role = "Koord. Administrasi",
                        unit = "Sekretariat BPBD Kab. Mukomuko"
                    )
                )
            }
        }
        var pelaporDropdownExpanded by remember { mutableStateOf(false) }
        var penandatanganDropdownExpanded by remember { mutableStateOf(false) }

        fun applyPreparednessSelection(
            newFramework: PreparednessFrameworkOption = selectedFrameworkOption,
            newLanguageMode: PreparednessLanguageMode = selectedLanguageMode,
            newLocalSteps: Set<Int> = selectedLocalSteps,
            newNationalSteps: Set<Int> = selectedPreparednessSteps
        ) {
            selectedFrameworkOption = newFramework
            selectedLanguageMode = newLanguageMode
            selectedLocalSteps = newLocalSteps
            selectedPreparednessSteps = newNationalSteps
            section3 = OfficialBpbdReleaseReportPdfGenerator.buildSection3WithPreparednessFramework(
                frameworkOption = newFramework,
                languageMode = newLanguageMode,
                tier = selectedTier,
                currentDistrictName = currentDistrict.name,
                hydroSnapshot = hydroAnomalySnapshot,
                selectedLocalStepNumbers = newLocalSteps,
                selectedNationalStepNumbers = newNationalSteps
            )
            section4 = when (newLanguageMode) {
                PreparednessLanguageMode.RILIS_RESMI ->
                    "Demikian Surat Pemberitahuan, Rilis Resmi, dan Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027 Kabupaten Mukomuko ini disampaikan untuk menjadi pedoman kewaspadaan dini bersama. Atas perhatian dan sinergi seluruh pihak, diucapkan terima kasih."
                PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN ->
                    "Demikian Laporan Situasi, Permohonan Arahan, dan Saran Tindak Berjenjang ini kami sampaikan dengan data sebenarnya sebagai bahan pertimbangan serta pengambilan keputusan Pimpinan. Atas arahan dan petunjuk Bapak/Ibu Pimpinan, kami ucapkan terima kasih."
            }
        }

        fun applyFreshRealDataDraft(
            newMode: OfficialReleaseDocumentMode,
            newTier: HierarchicalReportingTier,
            newLanguageMode: PreparednessLanguageMode = newMode.defaultPreparednessLanguageMode(),
            newFramework: PreparednessFrameworkOption = selectedFrameworkOption,
            newLocalSteps: Set<Int> = selectedLocalSteps,
            newSelectedSteps: Set<Int> = selectedPreparednessSteps
        ) {
            val fresh = OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
                context = context,
                mode = newMode,
                tier = newTier,
                currentDistrict = currentDistrict,
                capSyncResult = capSyncResult,
                hydroSnapshot = hydroAnomalySnapshot,
                tmaObservations = tmaObservations,
                latestEarthquake = latestEarthquake,
                languageMode = newLanguageMode,
                frameworkOption = newFramework,
                selectedLocalSteps = newLocalSteps,
                selectedPreparednessSteps = newSelectedSteps
            )
            selectedMode = fresh.documentMode
            selectedTier = fresh.hierarchyTier
            selectedClassification = fresh.archiveClassification
            selectedLanguageMode = fresh.preparednessLanguageMode
            selectedFrameworkOption = fresh.preparednessFrameworkOption
            selectedLocalSteps = newLocalSteps
            selectedPreparednessSteps = newSelectedSteps
            if (useAutoNumber) {
                nomorSurat = fresh.nomorSurat
            }
            sifatSurat = fresh.sifatSurat
            lampiranSurat = fresh.lampiranSurat
            tanggalSuratDisplay = fresh.tanggalSuratDisplay
            tanggalIso = fresh.tanggalIso
            kepadaYth = fresh.kepadaYth
            dariPengirim = fresh.dariPengirim
            perihal = fresh.perihal
            section1 = fresh.section1DasarDanRingkasan
            section2 = fresh.section2DataFaktualNyata
            section3 = fresh.section3ArahanDanTindakLanjut
            section4 = fresh.section4Penutup
            tembusanText = fresh.tembusanText
            pelaporJabatan = fresh.pelaporJabatan
            pelaporNama = fresh.pelaporNama
            pelaporNip = fresh.pelaporNip
            penandatanganJabatan = fresh.penandatanganJabatan
            penandatanganNama = fresh.penandatanganNama
            penandatanganNip = fresh.penandatanganNip
            includeLeftSignatureColumn = fresh.includeLeftSignatureColumn
            submitDualTteSignatories = fresh.includeLeftSignatureColumn
            if (!fresh.includeLeftSignatureColumn) {
                pelaporDropdownExpanded = false
            }
        }

        fun buildCurrentPayload(): OfficialBpbdReleaseReportPayload {
            return OfficialBpbdReleaseReportPayload(
                documentMode = selectedMode,
                hierarchyTier = selectedTier,
                archiveClassification = selectedClassification,
                nomorSurat = nomorSurat.trim(),
                sifatSurat = sifatSurat.trim(),
                lampiranSurat = lampiranSurat.trim(),
                tanggalSuratDisplay = tanggalSuratDisplay.trim(),
                tanggalIso = tanggalIso.trim(),
                tempatSurat = "Mukomuko",
                kepadaYth = kepadaYth.trim(),
                dariPengirim = dariPengirim.trim(),
                perihal = perihal.trim(),
                section1DasarDanRingkasan = section1.trim(),
                section2DataFaktualNyata = section2.trim(),
                section3ArahanDanTindakLanjut = section3.trim(),
                section4Penutup = section4.trim(),
                tembusanText = tembusanText.trim(),
                pelaporJabatan = if (includeLeftSignatureColumn) pelaporJabatan.trim() else "",
                pelaporNama = if (includeLeftSignatureColumn) pelaporNama.trim() else "",
                pelaporNip = if (includeLeftSignatureColumn) pelaporNip.trim() else "",
                penandatanganJabatan = penandatanganJabatan.trim(),
                penandatanganNama = penandatanganNama.trim(),
                penandatanganNip = penandatanganNip.trim(),
                preparednessLanguageMode = selectedLanguageMode,
                preparednessFrameworkOption = selectedFrameworkOption,
                includeLeftSignatureColumn = includeLeftSignatureColumn
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("official_bpbd_release_form_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar Resmi Petugas (aman terhadap status bar)
                Surface(
                    color = Color(0xFF0F172A),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = adaptiveInsets.leftSafeInset + 16.dp,
                                end = adaptiveInsets.rightSafeInset + 16.dp,
                                top = adaptiveInsets.topBarInset + 12.dp,
                                bottom = 12.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Form Kop Resmi BPBD • Rilis & Laporan Berjenjang",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Khusus Petugas Resmi • ${OfficialDocumentNumbering.LEGAL_BASIS_SHORT}",
                                fontSize = 11.sp,
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("btn_close_official_bpbd_release_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Formulir",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Body Form Scrollable
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = adaptiveInsets.leftSafeInset + 16.dp,
                            end = adaptiveInsets.rightSafeInset + 16.dp,
                            top = 16.dp,
                            bottom = 16.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Pratinjau Lembar Kop Surat Resmi BPBD Kabupaten Mukomuko (Putih Bersih Standar Cetak A4)
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, Color(0xFFCBD5E1)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("official_bpbd_kop_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            StandardKopSuratHeader()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = selectedMode.documentHeaderTitle,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = Color.Black,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Nomor: $nomorSurat • ${selectedTier.shortBadge}",
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = Color(0xFF1E3A8A),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // 2. Pilih Mode Naskah Dinas (Pemberitahuan/Rilis vs Laporan Berjenjang Pimpinan)
                    Text(
                        text = "1. Jenis Naskah Dinas Resmi BPBD:",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OfficialReleaseDocumentMode.entries.forEach { mode ->
                            FilterChip(
                                selected = (selectedMode == mode),
                                onClick = {
                                    val defaultTierForMode = if (mode == OfficialReleaseDocumentMode.PEMBERITAHUAN_RILIS_RESMI) {
                                        HierarchicalReportingTier.JENJANG_4_RILIS_LINTAS_OPD_CAMAT
                                    } else {
                                        HierarchicalReportingTier.JENJANG_2_MANAJER_KE_KALAKSA
                                    }
                                    applyFreshRealDataDraft(mode, defaultTierForMode)
                                },
                                label = { Text(mode.titleLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("chip_doc_mode_${mode.id}")
                            )
                        }
                    }

                    // 3. Pilih Jenjang Pelaporan Berjenjang kepada Pimpinan
                    Text(
                        text = "2. Jenjang Pelaporan / Tujuan Berjenjang:",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HierarchicalReportingTier.entries.forEach { tier ->
                            val isSelected = (selectedTier == tier)
                            Surface(
                                onClick = {
                                    applyFreshRealDataDraft(
                                        newMode = selectedMode,
                                        newTier = tier,
                                        newLanguageMode = selectedLanguageMode,
                                        newSelectedSteps = selectedPreparednessSteps
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Color(0xFF1E40AF).copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) Color(0xFF1E40AF) else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tier_option_${tier.levelNumber}")
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = tier.titleLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color(0xFF1E40AF) else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Dari: ${tier.defaultSenderFrom} -> Kepada Yth.: ${tier.defaultRecipientYth.replace("\n", " ")}",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                                    )
                                }
                            }
                        }
                    }

                    // Tombol Tarik Ulang Data Nyata
                    OutlinedButton(
                        onClick = {
                            applyFreshRealDataDraft(
                                newMode = selectedMode,
                                newTier = selectedTier,
                                newLanguageMode = selectedLanguageMode,
                                newSelectedSteps = selectedPreparednessSteps
                            )
                            Toast.makeText(
                                context,
                                "Isi formulir & 8 Langkah Kesiapsiagaan diperbarui dari data nyata.",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_reload_real_data_into_template")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Muat Ulang Data Nyata (CAP BMKG + Anomali 30 Hari + TMA Nyata)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    HorizontalDivider()

                    // 4. Penomoran Naskah Dinas Resmi (Permendagri No. 1/2023 & No. 83/2022)
                    Text(
                        text = "3. Penomoran Naskah Dinas & Klasifikasi Arsip Resmi:",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = useAutoNumber,
                            onClick = {
                                useAutoNumber = true
                                nomorSurat = OfficialBpbdReleaseReportPdfGenerator.buildOfficialNumber(
                                    context = context,
                                    mode = selectedMode,
                                    tier = selectedTier,
                                    classification = selectedClassification
                                )
                            },
                            label = { Text("Nomor Otomatis (Permendagri 1/2023)", fontSize = 11.sp, maxLines = 1) }
                        )
                        FilterChip(
                            selected = !useAutoNumber,
                            onClick = { useAutoNumber = false },
                            label = { Text("Input Nomor Manual", fontSize = 11.sp, maxLines = 1) }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            ArchiveClassification.PENCEGAHAN_KESIAPSIAGAAN,
                            ArchiveClassification.LAPORAN_HARIAN,
                            ArchiveClassification.LAYANAN_INFORMASI,
                            ArchiveClassification.OPERASI_DARURAT,
                            ArchiveClassification.KEBENCANAAN_UMUM
                        ).forEach { cls ->
                            FilterChip(
                                selected = (selectedClassification == cls),
                                onClick = {
                                    selectedClassification = cls
                                    if (useAutoNumber) {
                                        nomorSurat = OfficialBpbdReleaseReportPdfGenerator.buildOfficialNumber(
                                            context = context,
                                            mode = selectedMode,
                                            tier = selectedTier,
                                            classification = cls
                                        )
                                    }
                                },
                                label = { Text(cls.shortLabel, fontSize = 10.5.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = nomorSurat,
                        onValueChange = { if (!useAutoNumber) nomorSurat = it },
                        readOnly = useAutoNumber,
                        label = { Text("Nomor Surat Resmi *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_release_nomor_surat")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = sifatSurat,
                            onValueChange = { sifatSurat = it },
                            label = { Text("Sifat Surat") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tanggalSuratDisplay,
                            onValueChange = { tanggalSuratDisplay = it },
                            label = { Text("Tanggal Surat") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = dariPengirim,
                        onValueChange = { dariPengirim = it },
                        label = { Text("Dari (Unit / Pejabat Pelapor Berjenjang)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = kepadaYth,
                        onValueChange = { kepadaYth = it },
                        label = { Text("Kepada Yth. (Tujuan Pimpinan / Lintas-OPD) *") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_release_kepada_yth")
                    )

                    OutlinedTextField(
                        value = perihal,
                        onValueChange = { perihal = it },
                        label = { Text("Perihal Naskah Dinas *") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_release_perihal")
                    )

                    // 5. Isi Terstruktur Berbasis Data Nyata
                    OutlinedTextField(
                        value = section1,
                        onValueChange = { section1 = it },
                        label = { Text("I. Dasar Hukum & Ringkasan Eksekutif") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = section2,
                        onValueChange = { section2 = it },
                        label = { Text("II. Data Faktual Pemantauan Nyata (CAP BMKG, Anomali 30 Hari & TMA)") },
                        minLines = 6,
                        maxLines = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_release_data_faktual")
                    )

                    // Panel Integrasi Penguatan Lokal Mukomuko (Opsi Utama) & Pedoman Nasional 8 Langkah (2 Mode Bahasa)
                    Surface(
                        color = Color(0xFF0F766E).copy(alpha = 0.08f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF0F766E).copy(alpha = 0.30f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panel_eight_preparedness_steps_selector")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Kerangka Langkah Kesiapsiagaan & Penguatan Lokal Mukomuko",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F766E)
                            )

                            // A. Pilihan Kerangka Aksi (Opsi 1 = Penguatan Lokal Mukomuko sebagai pilihan pertama)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PreparednessFrameworkOption.entries.forEach { option ->
                                    val isOptionSelected = (selectedFrameworkOption == option)
                                    val optionAccent = when (option) {
                                        PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA -> Color(0xFF0F766E)
                                        PreparednessFrameworkOption.TERPADU_MUKOMUKO_DAN_NASIONAL -> Color(0xFF1E40AF)
                                        PreparednessFrameworkOption.PEDOMAN_NASIONAL_8_LANGKAH -> Color(0xFF475569)
                                    }
                                    Surface(
                                        onClick = {
                                            applyPreparednessSelection(newFramework = option)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isOptionSelected) optionAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (isOptionSelected) 1.5.dp else 1.dp,
                                            color = if (isOptionSelected) optionAccent else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("option_framework_${option.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = option.shortTitle,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isOptionSelected) optionAccent else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = optionAccent.copy(alpha = if (isOptionSelected) 0.22f else 0.10f)
                                                ) {
                                                    Text(
                                                        text = option.badgeLabel,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = optionAccent,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = option.description,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                                lineHeight = 13.5.sp
                                            )
                                        }
                                    }
                                }
                            }

                            // B. Pilihan Mode Bahasa Resmi (1. Rilis Resmi vs 2. Permohonan & Saran Tindak Pimpinan)
                            Text(
                                text = "Mode Bahasa Naskah (otomatis menyelaraskan Bagian III & Penutup):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PreparednessLanguageMode.entries.forEach { langMode ->
                                    val isLangSelected = (selectedLanguageMode == langMode)
                                    val accent = if (langMode == PreparednessLanguageMode.RILIS_RESMI) {
                                        Color(0xFF1E40AF)
                                    } else {
                                        Color(0xFF0F766E)
                                    }
                                    Surface(
                                        onClick = {
                                            applyPreparednessSelection(newLanguageMode = langMode)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isLangSelected) accent else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (isLangSelected) 1.5.dp else 1.dp,
                                            color = if (isLangSelected) accent else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_preparedness_lang_${langMode.id}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = langMode.shortLabel,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                color = if (isLangSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = selectedLanguageMode.description,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                lineHeight = 13.5.sp
                            )

                            // C1. Filter Butir 7 Langkah Penguatan Lokal Kabupaten Mukomuko (tampil pada Opsi 1 & Opsi 2)
                            if (selectedFrameworkOption == PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA ||
                                selectedFrameworkOption == PreparednessFrameworkOption.TERPADU_MUKOMUKO_DAN_NASIONAL
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Butir Penguatan Lokal Mukomuko (${selectedLocalSteps.size}/7):",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F766E),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selectedLocalSteps.size < 7) {
                                        TextButton(
                                            onClick = { applyPreparednessSelection(newLocalSteps = (1..7).toSet()) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.testTag("btn_select_all_local_steps")
                                        ) {
                                            Text("Pilih Semua (7/7)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OfficialBpbdReleaseReportPdfGenerator.MUKOMUKO_LOCAL_PREPAREDNESS_STEPS.forEach { step ->
                                        val isStepSelected = step.number in selectedLocalSteps
                                        FilterChip(
                                            selected = isStepSelected,
                                            onClick = {
                                                val updated = if (isStepSelected) {
                                                    if (selectedLocalSteps.size > 1) selectedLocalSteps - step.number else selectedLocalSteps
                                                } else {
                                                    selectedLocalSteps + step.number
                                                }
                                                applyPreparednessSelection(newLocalSteps = updated)
                                            },
                                            label = {
                                                Text(
                                                    text = step.shortChipLabel,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = if (isStepSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            modifier = Modifier.testTag("chip_local_mukomuko_step_${step.number}")
                                        )
                                    }
                                }
                            }

                            // C2. Filter Butir Pedoman Nasional 8 Langkah (tampil pada Opsi 2 & Opsi 3)
                            if (selectedFrameworkOption == PreparednessFrameworkOption.TERPADU_MUKOMUKO_DAN_NASIONAL ||
                                selectedFrameworkOption == PreparednessFrameworkOption.PEDOMAN_NASIONAL_8_LANGKAH
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Butir Pedoman Nasional 2026/2027 (${selectedPreparednessSteps.size}/8):",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E40AF),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selectedPreparednessSteps.size < 8) {
                                        TextButton(
                                            onClick = { applyPreparednessSelection(newNationalSteps = (1..8).toSet()) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.testTag("btn_select_all_eight_steps")
                                        ) {
                                            Text("Pilih Semua (8/8)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OfficialBpbdReleaseReportPdfGenerator.EIGHT_PREPAREDNESS_STEPS_2026_2027.forEach { step ->
                                        val isStepSelected = step.number in selectedPreparednessSteps
                                        FilterChip(
                                            selected = isStepSelected,
                                            onClick = {
                                                val updated = if (isStepSelected) {
                                                    if (selectedPreparednessSteps.size > 1) selectedPreparednessSteps - step.number else selectedPreparednessSteps
                                                } else {
                                                    selectedPreparednessSteps + step.number
                                                }
                                                applyPreparednessSelection(newNationalSteps = updated)
                                            },
                                            label = {
                                                Text(
                                                    text = step.shortChipLabel,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = if (isStepSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            modifier = Modifier.testTag("chip_preparedness_step_${step.number}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = section3,
                        onValueChange = { section3 = it },
                        label = {
                            Text(
                                text = when (selectedFrameworkOption) {
                                    PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA ->
                                        if (selectedLanguageMode == PreparednessLanguageMode.RILIS_RESMI) {
                                            "III. 7 Langkah Penguatan Lokal Mukomuko (Rilis Resmi)"
                                        } else {
                                            "III. Permohonan & Saran Tindak Lokal Mukomuko (7 Langkah)"
                                        }
                                    PreparednessFrameworkOption.TERPADU_MUKOMUKO_DAN_NASIONAL ->
                                        if (selectedLanguageMode == PreparednessLanguageMode.RILIS_RESMI) {
                                            "III. Rilis Terpadu: Lokal Mukomuko + Pedoman Nasional"
                                        } else {
                                            "III. Saran Tindak Terpadu: Lokal + Pedoman Nasional"
                                        }
                                    PreparednessFrameworkOption.PEDOMAN_NASIONAL_8_LANGKAH ->
                                        if (selectedLanguageMode == PreparednessLanguageMode.RILIS_RESMI) {
                                            "III. Pedoman Nasional 8 Langkah (Rilis Resmi)"
                                        } else {
                                            "III. Permohonan & Saran Pimpinan (Pedoman Nasional)"
                                        }
                                }
                            )
                        },
                        minLines = 6,
                        maxLines = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_release_section3_eight_steps")
                    )

                    OutlinedTextField(
                        value = section4,
                        onValueChange = { section4 = it },
                        label = { Text("IV. Kalimat Penutup") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = tembusanText,
                        onValueChange = { tembusanText = it },
                        label = { Text("Tembusan Berjenjang") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

                    // 6. Blok Pejabat Pelapor & Penandatangan Berjenjang + Auto-Request TTE 1-Klik
                    Text(
                        text = "4. Blok Pejabat Pelapor, Penandatangan & Auto-Request TTE:",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kolom Kiri (Pejabat / Petugas Penyusun & Pelapor):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (includeLeftSignatureColumn) Color(0xFF0F766E) else Color(0xFF64748B)
                            )
                            Text(
                                text = if (includeLeftSignatureColumn) {
                                    "ON • Blok TTE sebelah kiri ditampilkan pada PDF & Cetak A4"
                                } else {
                                    "OFF • Kolom TTE sebelah kiri dikosongkan (hanya Kolom Kanan)"
                                },
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                lineHeight = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = includeLeftSignatureColumn,
                            onCheckedChange = { enabled ->
                                includeLeftSignatureColumn = enabled
                                submitDualTteSignatories = enabled
                                if (!enabled) {
                                    pelaporDropdownExpanded = false
                                }
                            },
                            modifier = Modifier.testTag("switch_release_left_tte_column")
                        )
                    }

                    AnimatedVisibility(visible = includeLeftSignatureColumn) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = pelaporDropdownExpanded,
                                onExpandedChange = { pelaporDropdownExpanded = !pelaporDropdownExpanded },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = "${pelaporNama.ifBlank { "Pilih Pejabat Pelapor" }} (NIP. ${pelaporNip.ifBlank { "-" }})",
                                    onValueChange = {},
                                    readOnly = true,
                                    singleLine = true,
                                    label = { Text("Pilih Akun Pejabat / Petugas Pelapor (Kolom Kiri)") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = pelaporDropdownExpanded)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .testTag("dropdown_release_pelapor_signatory")
                                )
                                ExposedDropdownMenu(
                                    expanded = pelaporDropdownExpanded,
                                    onDismissRequest = { pelaporDropdownExpanded = false }
                                ) {
                                    authorizedSignatories.forEach { officer ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(officer.fullName, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    Text("${officer.role} • NIP. ${officer.nip}", fontSize = 10.sp)
                                                }
                                            },
                                            onClick = {
                                                pelaporNama = officer.fullName
                                                pelaporNip = officer.nip
                                                pelaporJabatan = com.example.data.local.OfficialAsnBpbdPersonnel.resolveOfficialNaskahJabatan(
                                                    rawRole = officer.role,
                                                    rawNip = officer.nip,
                                                    rawName = officer.fullName,
                                                    uppercase = false
                                                )
                                                pelaporDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = pelaporJabatan,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Jabatan Pelapor (Otomatis Sesuai Kewenangan ASN)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_release_pelapor_jabatan")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = pelaporNama,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Nama Lengkap Pelapor") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_release_pelapor_nama")
                                )
                                OutlinedTextField(
                                    value = pelaporNip,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("NIP Pelapor") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_release_pelapor_nip")
                                )
                            }
                        }
                    }

                    if (!includeLeftSignatureColumn) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_release_left_tte_empty")
                        ) {
                            Text(
                                text = "Kolom TTE sebelah kiri dikosongkan. Geser tombol ke ON kapan saja bila ingin menampilkan Pejabat Pelapor di sisi kiri dokumen.",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 14.5.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Text(
                        text = if (includeLeftSignatureColumn) {
                            "Kolom Kanan (Mengetahui / Atasan Penerima Laporan):"
                        } else {
                            "Kolom Kanan — Pejabat Penandatangan Utama (Kolom Kiri Kosong):"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E40AF)
                    )
                    ExposedDropdownMenuBox(
                        expanded = penandatanganDropdownExpanded,
                        onExpandedChange = { penandatanganDropdownExpanded = !penandatanganDropdownExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = "${penandatanganNama.ifBlank { "Pilih Pejabat Penandatangan" }} (NIP. ${penandatanganNip.ifBlank { "-" }})",
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = {
                                Text(
                                    if (includeLeftSignatureColumn) {
                                        "Pilih Akun Pejabat Mengetahui (Kolom Kanan)"
                                    } else {
                                        "Pilih Akun Pejabat Penandatangan TTE (Kolom Kanan)"
                                    }
                                )
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = penandatanganDropdownExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("dropdown_release_penandatangan_signatory")
                        )
                        ExposedDropdownMenu(
                            expanded = penandatanganDropdownExpanded,
                            onDismissRequest = { penandatanganDropdownExpanded = false }
                        ) {
                            authorizedSignatories.forEach { officer ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(officer.fullName, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("${officer.role} • NIP. ${officer.nip}", fontSize = 10.sp)
                                        }
                                    },
                                    onClick = {
                                        penandatanganNama = officer.fullName
                                        penandatanganNip = officer.nip
                                        penandatanganJabatan = com.example.data.local.OfficialAsnBpbdPersonnel.resolveOfficialNaskahJabatan(
                                            rawRole = officer.role,
                                            rawNip = officer.nip,
                                            rawName = officer.fullName,
                                            uppercase = true
                                        )
                                        penandatanganDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = penandatanganJabatan,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Jabatan Pejabat Penandatangan (Otomatis Sesuai Kewenangan ASN)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_release_penandatangan_jabatan")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = penandatanganNama,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Nama Pejabat Penandatangan") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_release_penandatangan_nama")
                        )
                        OutlinedTextField(
                            value = penandatanganNip,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("NIP Pejabat") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_release_penandatangan_nip")
                        )
                    }

                    // Panel Mini Auto-Request TTE 1-Klik (tersedia bagi seluruh Petugas Resmi BPBD)
                    if (canRequestTte) {
                        Surface(
                            color = Color(0xFF15803D).copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF15803D).copy(alpha = 0.40f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("panel_release_auto_tte_toggle")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Draw,
                                            contentDescription = null,
                                            tint = Color(0xFF15803D),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "Sekaligus Ajukan TTE ke Kotak Masuk Pejabat (1-Klik)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF15803D)
                                            )
                                            Text(
                                                text = if (autoSubmitTteOnArchive) {
                                                    "Aktif: Saat Arsip/Unduh/Cetak ditekan, permohonan TTE langsung terkirim tanpa perlu buka E-Office lagi."
                                                } else {
                                                    "Nonaktif: Hanya menyimpan sebagai Draf Surat Keluar tanpa mengirim permohonan TTE."
                                                },
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                                lineHeight = 13.5.sp
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = autoSubmitTteOnArchive,
                                        onCheckedChange = { autoSubmitTteOnArchive = it },
                                        modifier = Modifier.testTag("switch_release_auto_submit_tte")
                                    )
                                }

                                if (autoSubmitTteOnArchive && includeLeftSignatureColumn) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilterChip(
                                            selected = submitDualTteSignatories,
                                            onClick = { submitDualTteSignatories = true },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = {
                                                Text(
                                                    text = "Auto-Request 2 Kolom (Kiri: Pelapor + Kanan: Mengetahui)",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                        )
                                        FilterChip(
                                            selected = !submitDualTteSignatories,
                                            onClick = { submitDualTteSignatories = false },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = {
                                                Text(
                                                    text = "1 Kolom Utama Saja (Kolom Kanan: Pejabat Mengetahui)",
                                                    fontSize = 10.5.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = Color(0xFFB45309).copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("panel_release_tte_operator_only_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Pengajuan QR TTE hanya tersedia untuk akun Petugas Resmi BPBD. Anda tetap dapat menyusun draf, mengarsipkan ke E-Office, mengunduh, dan mencetak PDF.",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Bottom Action Bar dengan Safe Area Adaptif (aman terhadap gestur & navigasi 3 tombol + keyboard)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val effectiveAutoSubmitTte = canRequestTte && autoSubmitTteOnArchive
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = adaptiveInsets.leftSafeInset + 12.dp,
                                end = adaptiveInsets.rightSafeInset + 12.dp,
                                top = 10.dp,
                                bottom = adaptiveInsets.effectiveBottomInset + 10.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val payload = buildCurrentPayload()
                                if (payload.nomorSurat.isBlank() || payload.kepadaYth.isBlank() || payload.perihal.isBlank()) {
                                    Toast.makeText(
                                        context,
                                        "Nomor Surat, Kepada Yth., dan Perihal wajib diisi.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                isSavingEOffice = true
                                scope.launch {
                                    val repo = EOfficeRepository.getInstance(context)
                                    val res = repo.registerOfficialReleaseOrLeadershipReportToOutgoing(
                                        payload = payload,
                                        autoSubmitTte = effectiveAutoSubmitTte,
                                        submitDualHierarchicalSignatories = includeLeftSignatureColumn && submitDualTteSignatories
                                    )
                                    isSavingEOffice = false
                                    res.onSuccess { record ->
                                        hasArchivedAndSubmittedInSession = true
                                        val msg = if (effectiveAutoSubmitTte) {
                                            "Tersimpan di E-Office (${record.nomorSurat}) & Pengajuan TTE otomatis terkirim ke ${record.tteTargetSignatoryName.ifBlank { payload.penandatanganNama }}."
                                        } else {
                                            "Draf tersimpan di E-Office Surat Keluar (${record.nomorSurat})."
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        onSavedToEOffice()
                                    }.onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.localizedMessage ?: "Gagal menyimpan ke E-Office.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            enabled = !isSavingEOffice,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (effectiveAutoSubmitTte) Color(0xFF15803D) else Color(0xFF1E40AF)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_save_eoffice_and_export_pdf")
                        ) {
                            if (isSavingEOffice) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(
                                    imageVector = if (effectiveAutoSubmitTte) Icons.Default.Draw else Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (effectiveAutoSubmitTte) {
                                    "Arsipkan E-Office & Ajukan TTE Pejabat (1-Klik)"
                                } else {
                                    "Arsipkan ke E-Office (Draf)"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        StandardSymmetricActionRow {
                            OutlinedButton(
                                onClick = {
                                    val payload = buildCurrentPayload()
                                    if (effectiveAutoSubmitTte && !hasArchivedAndSubmittedInSession &&
                                        payload.nomorSurat.isNotBlank() && payload.kepadaYth.isNotBlank() && payload.perihal.isNotBlank()
                                    ) {
                                        hasArchivedAndSubmittedInSession = true
                                        scope.launch {
                                            EOfficeRepository.getInstance(context)
                                                .registerOfficialReleaseOrLeadershipReportToOutgoing(
                                                    payload = payload,
                                                    autoSubmitTte = true,
                                                    submitDualHierarchicalSignatories = includeLeftSignatureColumn && submitDualTteSignatories
                                                )
                                        }
                                    }
                                    runCatching {
                                        OfficialBpbdReleaseReportPdfGenerator.generateAndShareOfficialPdf(
                                            context = context,
                                            payload = payload,
                                            launchShareIntent = true
                                        )
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.localizedMessage, Toast.LENGTH_LONG).show()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_export_official_bpbd_pdf")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (effectiveAutoSubmitTte) "Unduh PDF + TTE" else "Unduh / Bagikan PDF",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val payload = buildCurrentPayload()
                                    if (effectiveAutoSubmitTte && !hasArchivedAndSubmittedInSession &&
                                        payload.nomorSurat.isNotBlank() && payload.kepadaYth.isNotBlank() && payload.perihal.isNotBlank()
                                    ) {
                                        hasArchivedAndSubmittedInSession = true
                                        scope.launch {
                                            EOfficeRepository.getInstance(context)
                                                .registerOfficialReleaseOrLeadershipReportToOutgoing(
                                                    payload = payload,
                                                    autoSubmitTte = true,
                                                    submitDualHierarchicalSignatories = includeLeftSignatureColumn && submitDualTteSignatories
                                                )
                                        }
                                    }
                                    runCatching {
                                        OfficialBpbdReleaseReportPdfGenerator.printOfficialPdf(
                                            context = context,
                                            payload = payload
                                        )
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.localizedMessage, Toast.LENGTH_LONG).show()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_print_official_bpbd_pdf")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Print,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (effectiveAutoSubmitTte) "Cetak A4 + TTE" else "Cetak A4 (Kop BPBD)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
