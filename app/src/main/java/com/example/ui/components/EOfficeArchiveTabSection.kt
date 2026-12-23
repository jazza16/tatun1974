package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.api.ArchiveUploader
import com.example.data.api.CitizenSuratStorageHelper
import com.example.data.local.AppDatabase
import com.example.data.local.CitizenDisasterReportEntity
import com.example.data.local.EofficeArchiveCategories
import com.example.data.local.EofficeArchiveEntity
import com.example.data.local.EofficeArchiveStatus
import com.example.data.local.EofficeArchiveSyncStatus
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReporterTypes
import com.example.util.ReportGeneratorArsip
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tab ke-4 E-Office: "Arsip Surat Laporan Warga" (Tactical Dark HUD).
 * Fitur: filter lengkap (Tahun, Bulan, Kecamatan, Jenis Pelapor, Kategori, Status, Search),
 * kompresi & pengarsipan dari Laporan Warga, verifikasi RBAC, serta cetak Laporan Bulanan/Tahunan PDF+CSV.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EOfficeArchiveTabSection(
    officerName: String,
    officerNip: String,
    officerRole: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val db = remember(context) { AppDatabase.getDatabase(context) }
    val archives by db.eofficeArchiveDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val citizenReports by db.weatherDao().getAllCitizenDisasterReports().collectAsStateWithLifecycle(initialValue = emptyList())

    val canWrite = remember(officerRole) { ArchiveUploader.canWriteArchive(officerRole) }
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val currentMonth = remember { Calendar.getInstance().get(Calendar.MONTH) + 1 }

    // Filter state
    var searchQuery by remember { mutableStateOf("") }
    var selectedYear by remember { mutableStateOf("Semua") }
    var selectedMonth by remember { mutableStateOf("Semua") }
    var selectedKecamatan by remember { mutableStateOf("Semua") }
    var selectedJenisPelapor by remember { mutableStateOf("Semua") }
    var selectedKategori by remember { mutableStateOf("Semua") }
    var selectedStatus by remember { mutableStateOf("Semua") }

    // Dialog & progress states
    var showImportDialog by remember { mutableStateOf(false) }
    var showMonthlyReportDialog by remember { mutableStateOf(false) }
    var showYearlyReportDialog by remember { mutableStateOf(false) }
    var previewOutput by remember { mutableStateOf<ReportGeneratorArsip.ArchiveReportOutput?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var processingLabel by remember { mutableStateOf("") }

    val availableYears = remember(archives, currentYear) {
        (listOf(currentYear, currentYear - 1) + archives.map { it.tahun })
            .distinct()
            .sortedDescending()
            .map { it.toString() }
    }
    val availableKecamatan = remember(archives) {
        archives.map { it.kecamatan }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredArchives = remember(
        archives, searchQuery, selectedYear, selectedMonth,
        selectedKecamatan, selectedJenisPelapor, selectedKategori, selectedStatus
    ) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        archives.filter { item ->
            (selectedYear == "Semua" || item.tahun.toString() == selectedYear) &&
                (selectedMonth == "Semua" || item.bulan.toString() == selectedMonth) &&
                (selectedKecamatan == "Semua" || item.kecamatan.equals(selectedKecamatan, ignoreCase = true)) &&
                (selectedJenisPelapor == "Semua" || item.jenisPelapor.equals(selectedJenisPelapor, ignoreCase = true)) &&
                (selectedKategori == "Semua" || item.kategoriArsip.equals(selectedKategori, ignoreCase = true)) &&
                (selectedStatus == "Semua" || item.status.equals(selectedStatus, ignoreCase = true)) &&
                (q.isBlank() ||
                    item.nomorSurat.lowercase(Locale.ROOT).contains(q) ||
                    item.perihalSurat.lowercase(Locale.ROOT).contains(q) ||
                    item.asalInstansi.lowercase(Locale.ROOT).contains(q) ||
                    item.kecamatan.lowercase(Locale.ROOT).contains(q) ||
                    item.reportId.lowercase(Locale.ROOT).contains(q))
        }
    }

    val eligibleReportsToArchive = remember(citizenReports, archives) {
        val archivedReportIds = archives.map { it.reportId }.toSet()
        citizenReports.filter { rep ->
            rep.id !in archivedReportIds &&
                (!rep.dokumenSuratNama.isNullOrBlank() || !rep.dokumenSuratUrl.isNullOrBlank())
        }
    }

    val totalSavedBytes = remember(archives) { archives.sumOf { it.savedBytes() } }
    val verifiedCount = remember(archives) {
        archives.count { it.status == EofficeArchiveStatus.DIVERIFIKASI || it.status == EofficeArchiveStatus.ARSIP_FINAL }
    }
    val pendingRelayCount = remember(archives) {
        archives.count { it.syncStatus == EofficeArchiveSyncStatus.PENDING_RELAY }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EOfficeBgDark)
    ) {
        // Header Ringkasan & Aksi Cetak / Arsipkan
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EOfficeCardDark,
                    border = BorderStroke(1.dp, EOfficeBorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Archive,
                                    contentDescription = "Arsip Surat Laporan Warga",
                                    tint = EOfficeAccentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ARSIP SURAT LAPORAN WARGA",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            if (pendingRelayCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = EOfficeAccentAmber.copy(alpha = 0.2f),
                                    border = BorderStroke(0.8.dp, EOfficeAccentAmber)
                                ) {
                                    Text(
                                        text = "$pendingRelayCount Pending Relay",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EOfficeAccentAmber,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArchiveMiniStat("Total", "${archives.size}", EOfficeAccentCyan, Modifier.weight(1f))
                            ArchiveMiniStat("Terverifikasi", "$verifiedCount", EOfficeAccentGreen, Modifier.weight(1f))
                            ArchiveMiniStat(
                                "Dihemat",
                                CitizenSuratStorageHelper.formatFileSize(totalSavedBytes),
                                EOfficeAccentAmber,
                                Modifier.weight(1f)
                            )
                        }

                        // Tombol Aksi Utama
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { showMonthlyReportDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_cetak_laporan_bulanan_arsip")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Cetak Laporan Bulanan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { showYearlyReportDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0D9488),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_cetak_laporan_tahunan_arsip")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Cetak Laporan Tahunan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            if (canWrite && eligibleReportsToArchive.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showImportDialog = true },
                                    border = BorderStroke(1.dp, EOfficeAccentAmber),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_arsipkan_dari_laporan_warga")
                                ) {
                                    Icon(
                                        Icons.Default.Archive,
                                        contentDescription = null,
                                        tint = EOfficeAccentAmber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        "Arsipkan Surat (${eligibleReportsToArchive.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EOfficeAccentAmber
                                    )
                                }
                            }
                        }

                        if (isProcessing) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CircularProgressIndicator(
                                    color = EOfficeAccentCyan,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = processingLabel.ifBlank { "Memproses arsip..." },
                                    fontSize = 11.sp,
                                    color = EOfficeAccentCyan
                                )
                            }
                        }
                    }
                }
            }

            // Search + Filter Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Cari nomor surat, perihal, instansi, kecamatan...",
                                fontSize = 12.sp,
                                color = Color(0xFF94A3B8)
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = EOfficeAccentCyan) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Hapus Pencarian", tint = Color(0xFF94A3B8))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EOfficeAccentCyan,
                            unfocusedBorderColor = EOfficeBorderDark,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = EOfficeCardDark,
                            unfocusedContainerColor = EOfficeCardDark
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_eoffice_archive_search")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArchiveFilterDropdown("Tahun", selectedYear, listOf("Semua") + availableYears) { selectedYear = it }
                        ArchiveFilterDropdown(
                            "Bulan",
                            if (selectedMonth == "Semua") "Semua" else ReportGeneratorArsip.monthName(selectedMonth.toIntOrNull() ?: 1),
                            listOf("Semua") + (1..12).map { "$it - ${ReportGeneratorArsip.monthName(it)}" }
                        ) { picked ->
                            selectedMonth = if (picked == "Semua") "Semua" else picked.substringBefore(" -").trim()
                        }
                        ArchiveFilterDropdown("Kecamatan", selectedKecamatan, listOf("Semua") + availableKecamatan) { selectedKecamatan = it }
                        ArchiveFilterDropdown("Pelapor", selectedJenisPelapor, listOf("Semua") + CitizenReporterTypes.ALL) { selectedJenisPelapor = it }
                        ArchiveFilterDropdown("Kategori", selectedKategori, listOf("Semua") + EofficeArchiveCategories.ALL) { selectedKategori = it }
                        ArchiveFilterDropdown("Status", selectedStatus, listOf("Semua") + EofficeArchiveStatus.ALL) { selectedStatus = it }
                    }
                }
            }

            if (filteredArchives.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EOfficeCardDark,
                        border = BorderStroke(1.dp, EOfficeBorderDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Archive, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(32.dp))
                            Text("Belum ada arsip surat ditemukan", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(
                                text = "Surat/proposal dari Laporan Warga dapat diarsipkan & dikompresi otomatis menggunakan tombol \"Arsipkan Surat\".",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            } else {
                items(filteredArchives, key = { it.archiveId }) { archive ->
                    EOfficeArchiveCard(
                        archive = archive,
                        canVerify = canWrite && archive.status != EofficeArchiveStatus.DIVERIFIKASI && archive.status != EofficeArchiveStatus.ARSIP_FINAL,
                        onView = { ArchiveUploader.openArchiveFile(context, archive) },
                        onDownload = { ArchiveUploader.downloadArchiveFile(context, archive) },
                        onVerify = {
                            coroutineScope.launch {
                                isProcessing = true
                                processingLabel = "Memverifikasi ${archive.nomorSurat}..."
                                when (
                                    val res = ArchiveUploader.verifyArchive(
                                        context = context,
                                        archiveId = archive.archiveId,
                                        officerName = officerName,
                                        officerRole = officerRole
                                    )
                                ) {
                                    is ArchiveUploader.ArchiveResult.Success -> {
                                        val note = if (res.syncedToCloud) "diverifikasi & tersinkron" else "diverifikasi lokal (PENDING_RELAY)"
                                        Toast.makeText(context, "Arsip ${archive.nomorSurat} $note.", Toast.LENGTH_SHORT).show()
                                    }
                                    is ArchiveUploader.ArchiveResult.Failure -> {
                                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                    }
                                }
                                isProcessing = false
                                processingLabel = ""
                            }
                        }
                    )
                }
            }
        }
    }

    // Dialog: Arsipkan dari Laporan Warga
    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { if (!isProcessing) showImportDialog = false },
            containerColor = EOfficeCardDark,
            title = {
                Text("Arsipkan Surat Laporan Warga", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pilih laporan warga dengan lampiran surat untuk dikompresi (maks 5 MB) dan disimpan ke Arsip E-Office:",
                        fontSize = 11.5.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    eligibleReportsToArchive.take(8).forEach { entity ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EOfficeBgDark,
                            border = BorderStroke(1.dp, EOfficeBorderDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isProcessing) {
                                    coroutineScope.launch {
                                        showImportDialog = false
                                        isProcessing = true
                                        processingLabel = "Mengompresi & mengarsipkan ${entity.nomorSurat ?: entity.id}..."
                                        val model = entityToMinimalModel(entity)
                                        when (
                                            val res = ArchiveUploader.archiveFromCitizenReport(
                                                context = context,
                                                report = model,
                                                officerName = officerName,
                                                officerRole = officerRole
                                            )
                                        ) {
                                            is ArchiveUploader.ArchiveResult.Success -> {
                                                val state = if (res.syncedToCloud) "tersinkron ke cloud" else "tersimpan lokal (PENDING_RELAY)"
                                                Toast.makeText(
                                                    context,
                                                    "Arsip berhasil dibuat ($state) • Hemat ${res.entity.savedPercent()}%.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                            is ArchiveUploader.ArchiveResult.Failure -> {
                                                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                        isProcessing = false
                                        processingLabel = ""
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = entity.nomorSurat?.takeIf { it.isNotBlank() } ?: entity.id,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EOfficeAccentCyan
                                )
                                Text(
                                    text = "${entity.asalInstansi ?: entity.reporterName} • Kec. ${entity.district}",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFE2E8F0)
                                )
                                Text(
                                    text = "File: ${entity.dokumenSuratNama ?: "Lampiran"} (${CitizenSuratStorageHelper.formatFileSize(entity.dokumenSuratSize)})",
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Tutup", color = EOfficeAccentCyan)
                }
            }
        )
    }

    // Dialog: Pilih Bulan & Tahun untuk Laporan Bulanan
    if (showMonthlyReportDialog) {
        var pickYear by remember { mutableIntStateOf(currentYear) }
        var pickMonth by remember { mutableIntStateOf(currentMonth) }
        AlertDialog(
            onDismissRequest = { showMonthlyReportDialog = false },
            containerColor = EOfficeCardDark,
            title = {
                Text("Cetak Laporan Bulanan Arsip", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pilih periode laporan bulanan (PDF Kop BPBD + CSV):", fontSize = 11.5.sp, color = Color(0xFFCBD5E1))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArchiveFilterDropdown("Tahun", "$pickYear", availableYears) { pickYear = it.toIntOrNull() ?: currentYear }
                        ArchiveFilterDropdown(
                            "Bulan",
                            ReportGeneratorArsip.monthName(pickMonth),
                            (1..12).map { "$it - ${ReportGeneratorArsip.monthName(it)}" }
                        ) { picked ->
                            pickMonth = picked.substringBefore(" -").trim().toIntOrNull() ?: currentMonth
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMonthlyReportDialog = false
                        coroutineScope.launch {
                            isProcessing = true
                            processingLabel = "Menyusun Laporan Bulanan PDF & CSV..."
                            runCatching {
                                ReportGeneratorArsip.generateMonthlyReport(
                                    context = context,
                                    tahun = pickYear,
                                    bulan = pickMonth,
                                    printedByName = officerName,
                                    printedByNip = officerNip,
                                    printedByRole = officerRole
                                )
                            }.onSuccess { out ->
                                previewOutput = out
                            }.onFailure { err ->
                                Toast.makeText(context, "Gagal membuat laporan: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                            isProcessing = false
                            processingLabel = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                ) {
                    Text("Generate", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMonthlyReportDialog = false }) {
                    Text("Batal", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // Dialog: Pilih Tahun untuk Laporan Tahunan
    if (showYearlyReportDialog) {
        var pickYear by remember { mutableIntStateOf(currentYear) }
        AlertDialog(
            onDismissRequest = { showYearlyReportDialog = false },
            containerColor = EOfficeCardDark,
            title = {
                Text("Cetak Laporan Tahunan Arsip", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pilih tahun laporan (grafik batang, pie chart, Top 5 instansi, kompresi PDF + CSV):", fontSize = 11.5.sp, color = Color(0xFFCBD5E1))
                    ArchiveFilterDropdown("Tahun", "$pickYear", availableYears) { pickYear = it.toIntOrNull() ?: currentYear }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showYearlyReportDialog = false
                        coroutineScope.launch {
                            isProcessing = true
                            processingLabel = "Menyusun Laporan Tahunan PDF & CSV..."
                            runCatching {
                                ReportGeneratorArsip.generateYearlyReport(
                                    context = context,
                                    tahun = pickYear,
                                    printedByName = officerName,
                                    printedByNip = officerNip,
                                    printedByRole = officerRole
                                )
                            }.onSuccess { out ->
                                previewOutput = out
                            }.onFailure { err ->
                                Toast.makeText(context, "Gagal membuat laporan: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                            isProcessing = false
                            processingLabel = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488))
                ) {
                    Text("Generate", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showYearlyReportDialog = false }) {
                    Text("Batal", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // Dialog Preview & Share/Simpan hasil generate PDF/CSV
    previewOutput?.let { out ->
        AlertDialog(
            onDismissRequest = { previewOutput = null },
            containerColor = EOfficeCardDark,
            title = {
                Text("Laporan Siap Dibuka / Dibagikan", color = EOfficeAccentGreen, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(out.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    out.summaryLines.forEach { line ->
                        Text("• $line", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { ReportGeneratorArsip.openReportFile(context, out.pdfFile, "application/pdf") },
                            border = BorderStroke(1.dp, EOfficeAccentCyan),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = EOfficeAccentCyan, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Buka PDF", color = EOfficeAccentCyan, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { ReportGeneratorArsip.shareReportFile(context, out.pdfFile, "application/pdf", out.title) },
                            border = BorderStroke(1.dp, EOfficeAccentGreen),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = EOfficeAccentGreen, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Bagikan PDF", color = EOfficeAccentGreen, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { ReportGeneratorArsip.shareReportFile(context, out.csvFile, "text/csv", "${out.title} (CSV)") },
                            border = BorderStroke(1.dp, EOfficeAccentAmber),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, tint = EOfficeAccentAmber, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ekspor CSV", color = EOfficeAccentAmber, fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewOutput = null }) {
                    Text("Selesai", color = Color.White)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EOfficeArchiveCard(
    archive: EofficeArchiveEntity,
    canVerify: Boolean,
    onView: () -> Unit,
    onDownload: () -> Unit,
    onVerify: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")) }
    val statusColor = when (EofficeArchiveStatus.normalize(archive.status)) {
        EofficeArchiveStatus.DIVERIFIKASI -> EOfficeAccentGreen
        EofficeArchiveStatus.ARSIP_FINAL -> Color(0xFF94A3B8)
        else -> EOfficeAccentAmber
    }
    val thumbModel: Any? = remember(archive.thumbnailUrl) {
        val raw = archive.thumbnailUrl.trim()
        when {
            raw.startsWith("/") -> File(raw).takeIf { it.exists() }
            raw.startsWith("http") -> raw
            else -> null
        }
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = EOfficeCardDark),
        border = BorderStroke(1.dp, EOfficeBorderDark),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("eoffice_archive_card_${archive.archiveId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Thumbnail 60dp
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F172A))
                ) {
                    if (thumbModel != null) {
                        AsyncImage(
                            model = thumbModel,
                            contentDescription = "Thumbnail ${archive.nomorSurat}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "Dokumen Arsip",
                            tint = EOfficeAccentCyan,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = archive.nomorSurat,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusColor.copy(alpha = 0.2f),
                            border = BorderStroke(0.8.dp, statusColor)
                        ) {
                            Text(
                                text = EofficeArchiveStatus.displayLabel(archive.status),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = archive.perihalSurat.ifBlank { "-" },
                        fontSize = 11.sp,
                        color = Color(0xFFE2E8F0),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${archive.asalInstansi} (${archive.jenisPelapor}) • Kec. ${archive.kecamatan}",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateFmt.format(Date(archive.tanggalSurat.takeIf { it > 0L } ?: archive.createdAt)),
                            fontSize = 9.8.sp,
                            color = EOfficeAccentCyan
                        )
                        Text(
                            text = "${CitizenSuratStorageHelper.formatFileSize(archive.fileSize)} vs ${CitizenSuratStorageHelper.formatFileSize(archive.fileSizeOriginal)} (-${archive.savedPercent()}%)",
                            fontSize = 9.8.sp,
                            color = EOfficeAccentGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (archive.syncStatus == EofficeArchiveSyncStatus.SYNCED) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = archive.syncStatus,
                            tint = if (archive.syncStatus == EofficeArchiveSyncStatus.SYNCED) EOfficeAccentGreen else EOfficeAccentAmber,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onView,
                    border = BorderStroke(1.dp, EOfficeAccentCyan),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = EOfficeAccentCyan, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lihat", fontSize = 11.sp, color = EOfficeAccentCyan, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onDownload,
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Unduh", fontSize = 11.sp, color = Color(0xFFBAE6FD), fontWeight = FontWeight.Bold)
                }

                if (canVerify) {
                    Button(
                        onClick = onVerify,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF15803D),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_verify_archive_${archive.archiveId}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tandai Diverifikasi", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveMiniStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = EOfficeBgDark,
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, fontSize = 9.5.sp, color = Color(0xFF94A3B8))
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ArchiveFilterDropdown(
    label: String,
    selectedText: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = EOfficeCardDark,
            border = BorderStroke(1.dp, EOfficeBorderDark),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$label: $selectedText", fontSize = 11.sp, color = Color.White, maxLines = 1)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Pilih $label", tint = EOfficeAccentCyan, modifier = Modifier.size(16.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt, fontSize = 12.sp) },
                    onClick = {
                        onSelect(opt)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun entityToMinimalModel(entity: CitizenDisasterReportEntity): CitizenDisasterReport = CitizenDisasterReport(
    id = entity.id,
    disasterType = entity.disasterType,
    incidentTime = entity.incidentTime,
    incidentLocation = entity.incidentLocation,
    district = entity.district,
    village = entity.village,
    latitude = entity.latitude,
    longitude = entity.longitude,
    gpsAccuracyMeters = entity.gpsAccuracyMeters,
    isGpsVerified = entity.isGpsVerified,
    casualtiesDead = entity.casualtiesDead,
    casualtiesInjured = entity.casualtiesInjured,
    casualtiesMissing = entity.casualtiesMissing,
    photoUri = entity.photoUri,
    proofPhotoUri = entity.proofPhotoUri,
    reporterName = entity.reporterName,
    reporterPhone = entity.reporterPhone,
    additionalNotes = entity.additionalNotes,
    timestamp = entity.timestamp,
    status = entity.status,
    updatedAt = entity.effectiveUpdatedAt(),
    handledByOfficerName = entity.handledByOfficerName,
    handledByOfficerNip = entity.handledByOfficerNip,
    handledByOfficerRole = entity.handledByOfficerRole,
    isSyncedToCloud = entity.isSyncedToCloud,
    receivedByOfficerAt = entity.receivedByOfficerAt,
    sptIssuedAt = entity.sptIssuedAt,
    slaExceededAt = entity.slaExceededAt,
    kalaksaReason = entity.kalaksaReason,
    kalaksaReasonAt = entity.kalaksaReasonAt,
    kalaksaNip = entity.kalaksaNip,
    slaActedByNip = entity.slaActedByNip,
    slaDelegationId = entity.slaDelegationId,
    jenisPelapor = entity.jenisPelapor,
    asalInstansi = entity.asalInstansi,
    nomorSurat = entity.nomorSurat,
    tanggalSurat = entity.tanggalSurat,
    perihalSurat = entity.perihalSurat,
    dokumenSuratUrl = entity.dokumenSuratUrl,
    dokumenSuratNama = entity.dokumenSuratNama,
    dokumenSuratSize = entity.dokumenSuratSize,
    dokumenSuratMime = entity.dokumenSuratMime,
    archiveId = entity.archiveId,
    archivedAt = entity.archivedAt
)
