package com.example.ui.components

import android.widget.Toast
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
    val officerTitle = remember(isOfficerLoggedIn) {
        if (isOfficerLoggedIn) officerAuth.getOfficerFormattedTitle() else ""
    }

    var activeDialogMode by remember { mutableStateOf<OfficialReleaseDocumentMode?>(null) }

    val borderColor = if (isOfficerLoggedIn) Color(0xFF1E40AF) else Color(0xFFB45309)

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
                        imageVector = if (isOfficerLoggedIn) Icons.Default.AccountTree else Icons.Default.Lock,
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
                // Status Terkunci: Hanya bisa diakses oleh Petugas Resmi BPBD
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
                            text = "Penyusunan, penomoran naskah dinas, dan pencetakan Surat Pemberitahuan/Rilis Resmi dengan Kop BPBD maupun Laporan Situasi Berjenjang kepada Pimpinan (Manajer Pusdalops -> Kalaksa BPBD -> Bupati/Sekda) hanya dapat diakses oleh Petugas Resmi yang telah terverifikasi.",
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
            } else {
                // Status Terbuka: Sesi Petugas Resmi Terverifikasi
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
                            text = "Formulir otomatis menarik data nyata dari umpan CAP XML BMKG, telemetri anomali hidrometeorologi 30 hari, serta catatan TMA nyata Bendung Manjunto & DAS Selagan ke dalam format Kop Resmi BPBD.",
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
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 50.dp)
                            .testTag("btn_open_official_bpbd_release_form")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Form Pemberitahuan / Rilis",
                            fontSize = 11.sp,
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
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 50.dp)
                            .testTag("btn_open_hierarchical_leadership_report_form")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountTree,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Laporan Berjenjang Pimpinan",
                            fontSize = 11.sp,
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

/**
 * Dialog Formulir Lengkap dengan Pratinjau **Kop Resmi BPBD Kabupaten Mukomuko**
 * untuk penyusunan **Surat Pemberitahuan / Rilis Resmi** dan **Laporan Berjenjang kepada Pimpinan**.
 *
 * Defense-in-Depth RBAC:
 * - Memeriksa ulang `OfficerAuthManager(context).isOfficerLoggedIn()`.
 * - Bila tidak login sebagai Petugas Resmi, merender `InternalModuleLockedScreen`.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    val isOfficerSessionActive = remember { OfficerAuthManager(context).isOfficerLoggedIn() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        com.example.util.ProvideStandardDisplayDensity {
            val adaptiveInsets = rememberAdaptiveSystemBarInsets()
            if (!isOfficerSessionActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(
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
                return@ProvideStandardDisplayDensity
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

        fun applyFreshRealDataDraft(newMode: OfficialReleaseDocumentMode, newTier: HierarchicalReportingTier) {
            val fresh = OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
                context = context,
                mode = newMode,
                tier = newTier,
                currentDistrict = currentDistrict,
                capSyncResult = capSyncResult,
                hydroSnapshot = hydroAnomalySnapshot,
                tmaObservations = tmaObservations,
                latestEarthquake = latestEarthquake
            )
            selectedMode = fresh.documentMode
            selectedTier = fresh.hierarchyTier
            selectedClassification = fresh.archiveClassification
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
                pelaporJabatan = pelaporJabatan.trim(),
                pelaporNama = pelaporNama.trim(),
                pelaporNip = pelaporNip.trim(),
                penandatanganJabatan = penandatanganJabatan.trim(),
                penandatanganNama = penandatanganNama.trim(),
                penandatanganNip = penandatanganNip.trim()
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
                            .padding(top = adaptiveInsets.topBarInset)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        .padding(16.dp),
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
                                onClick = { applyFreshRealDataDraft(selectedMode, tier) },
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
                            applyFreshRealDataDraft(selectedMode, selectedTier)
                            Toast.makeText(
                                context,
                                "Isi formulir diperbarui dari data nyata CAP BMKG, Anomali 30 Hari & TMA Sungai.",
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
                        modifier = Modifier.fillMaxWidth(),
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
                            label = { Text("Nomor Otomatis (Permendagri 1/2023)", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = !useAutoNumber,
                            onClick = { useAutoNumber = false },
                            label = { Text("Input Nomor Manual", fontSize = 11.sp) }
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

                    OutlinedTextField(
                        value = section3,
                        onValueChange = { section3 = it },
                        label = { Text("III. Analisis Risiko, Rekomendasi Lintas-OPD & Arahan Berjenjang") },
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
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

                    // 6. Blok Pejabat Pelapor & Penandatangan Berjenjang
                    Text(
                        text = "4. Blok Pejabat Pelapor & Penandatangan Berjenjang:",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    if (selectedTier.usesDualHierarchicalSignature) {
                        Text(
                            text = "Kolom Kanan (Pejabat / Petugas Penyusun & Pelapor):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F766E)
                        )
                        OutlinedTextField(
                            value = pelaporJabatan,
                            onValueChange = { pelaporJabatan = it },
                            label = { Text("Jabatan Pelapor") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = pelaporNama,
                                onValueChange = { pelaporNama = it },
                                label = { Text("Nama Lengkap Pelapor") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = pelaporNip,
                                onValueChange = { pelaporNip = it },
                                label = { Text("NIP Pelapor") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text(
                        text = if (selectedTier.usesDualHierarchicalSignature) {
                            "Kolom Kiri (Mengetahui / Atasan Penerima Laporan):"
                        } else {
                            "Pejabat Penandatangan Utama (Kepala Pelaksana BPBD):"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E40AF)
                    )
                    OutlinedTextField(
                        value = penandatanganJabatan,
                        onValueChange = { penandatanganJabatan = it },
                        label = { Text("Jabatan Pejabat Penandatangan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = penandatanganNama,
                            onValueChange = { penandatanganNama = it },
                            label = { Text("Nama Pejabat Penandatangan") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = penandatanganNip,
                            onValueChange = { penandatanganNip = it },
                            label = { Text("NIP Pejabat") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = adaptiveInsets.effectiveBottomInset)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                    val res = repo.registerOfficialReleaseOrLeadershipReportToOutgoing(payload)
                                    isSavingEOffice = false
                                    res.onSuccess { record ->
                                        OfficialBpbdReleaseReportPdfGenerator.generateAndShareOfficialPdf(
                                            context = context,
                                            payload = payload,
                                            launchShareIntent = true
                                        )
                                        Toast.makeText(
                                            context,
                                            "Tersimpan di E-Office Surat Keluar (${record.nomorSurat}) & PDF Resmi Kop BPBD berhasil dibuat.",
                                            Toast.LENGTH_LONG
                                        ).show()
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
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF)),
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
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = "Arsipkan ke E-Office & Unduh PDF Kop BPBD",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val payload = buildCurrentPayload()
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
                                    text = "Unduh / Bagikan PDF",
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
                                    text = "Cetak A4 (Kop BPBD)",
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
}
