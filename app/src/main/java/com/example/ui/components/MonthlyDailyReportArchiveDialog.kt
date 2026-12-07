package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.OfficerAuthManager
import com.example.util.MonthlyDailyReportArchiveManager
import com.example.util.MonthlyDailyReportArchiveManager.MonthlyArchiveSnapshot
import com.example.util.MonthlyDailyReportArchiveManager.MonthlyArchivedDailyReportItem
import com.example.util.MonthlyDailyReportArchiveManager.MonthlyDailyReportFolder
import com.example.util.PdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dialog Arsip Bulanan Otomatis Laporan Harian Pusdalops-PB & Cetak Fisik Audit.
 */
@Composable
fun MonthlyDailyReportArchiveDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val officerAuth = remember { OfficerAuthManager(context) }
    val isOfficerSession = officerAuth.isOfficerLoggedIn()

    var snapshot by remember { mutableStateOf<MonthlyArchiveSnapshot?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var busyMessage by remember { mutableStateOf<String?>(null) }
    var lastExportNotice by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(0) } // 0 = Semua, 1 = Folder Arsip Bulan Lalu, 2 = Bulan Berjalan
    val expandedFolderKeys = remember { mutableStateMapOf<String, Boolean>() }

    fun reloadArchive() {
        scope.launch {
            isLoading = true
            val result = runCatching {
                MonthlyDailyReportArchiveManager.runAutoRolloverIfNeeded(context)
            }.getOrNull()
            snapshot = result
            result?.newlyRolledOverFolder?.let { newest ->
                if (!expandedFolderKeys.containsKey(newest.yearMonth.formattedKey)) {
                    expandedFolderKeys[newest.yearMonth.formattedKey] = true
                }
            }
            result?.archivedPreviousMonthFolders?.firstOrNull()?.let { firstArchived ->
                if (!expandedFolderKeys.containsKey(firstArchived.yearMonth.formattedKey)) {
                    expandedFolderKeys[firstArchived.yearMonth.formattedKey] = true
                }
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        if (isOfficerSession) {
            reloadArchive()
        } else {
            isLoading = false
        }
    }

    BackHandler(enabled = true) {
        if (busyMessage == null) onDismiss()
    }

    BalancedModalDialog(
        onDismissRequest = { if (busyMessage == null) onDismiss() },
        horizontalMargin = 10.dp,
        extraVerticalMargin = 8.dp,
        maxWidth = 680.dp
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F141A),
            border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
            modifier = Modifier
                .fillMaxSize()
                .testTag("monthly_daily_report_archive_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF14181F))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0C4A6E),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.FolderCopy,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Arsip Folder Bulanan Laporan Harian",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pisah Otomatis Tgl 1 Bulan Berikutnya • Cover & Cetak Audit",
                                fontSize = 11.sp,
                                color = Color(0xFF7DD3FC),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (busyMessage == null) reloadArchive() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_refresh_monthly_archive")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Perbarui Arsip Bulanan",
                                tint = Color(0xFF38BDF8)
                            )
                        }
                        IconButton(
                            onClick = { if (busyMessage == null) onDismiss() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_close_monthly_archive")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Arsip Bulanan",
                                tint = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }

                if (isLoading || busyMessage != null) {
                    LinearProgressIndicator(
                        color = Color(0xFF38BDF8),
                        trackColor = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (busyMessage != null) {
                    Surface(
                        color = Color(0xFF0C4A6E),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = busyMessage!!,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                if (!lastExportNotice.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFF064E3B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_monthly_archive_export_notice")
                    ) {
                        Text(
                            text = lastExportNotice!!,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFA7F3D0),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                if (!isOfficerSession) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Fitur Folder Arsip Bulanan & Cetak Audit Fisik Laporan Harian hanya tersedia pada sesi login petugas resmi BPBD.",
                            color = Color(0xFFE2E8F0),
                            fontSize = 13.sp
                        )
                    }
                    return@Surface
                }

                val currentSnap = snapshot
                val archivedFolders = remember(currentSnap, searchQuery) {
                    filterFolders(currentSnap?.archivedPreviousMonthFolders.orEmpty(), searchQuery)
                }
                val currentFolderList = remember(currentSnap, searchQuery) {
                    listOfNotNull(currentSnap?.currentMonthFolder).let { filterFolders(it, searchQuery) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF141E2B),
                            border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Pemisahan Otomatis Tanggal 1 • Periode Aktif: ${currentSnap?.referenceMonth?.displayLabel ?: "-"}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFE0F2FE)
                                    )
                                }
                                Text(
                                    text = "Setiap tanggal 1 bulan berikutnya, Laporan Harian bulan lalu yang sudah dibuat & ber-TTE Sah otomatis dipisah ke folder bulan masing-masing lengkap dengan Cover PDF Bulanan dan siap dicetak fisik untuk audit.",
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = Color(0xFF94A3B8)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    ArchiveSummaryPill(
                                        label = "Folder Bulan Lalu",
                                        value = "${currentSnap?.archivedPreviousMonthFolders?.size ?: 0} Folder",
                                        accent = Color(0xFF4ADE80),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ArchiveSummaryPill(
                                        label = "Total Dok. TTE Arsip",
                                        value = "${currentSnap?.totalArchivedTteReports ?: 0} Dokumen",
                                        accent = Color(0xFF38BDF8),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        text = "Cari bulan, nomor dokumen, bencana, kecamatan, ID TTE...",
                                        fontSize = 12.sp,
                                        color = Color(0xFF64748B)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Cari Arsip",
                                        tint = Color(0xFF38BDF8)
                                    )
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFF38BDF8),
                                    unfocusedBorderColor = Color(0xFF334155),
                                    focusedContainerColor = Color(0xFF14181F),
                                    unfocusedContainerColor = Color(0xFF14181F)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_search_monthly_archive")
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(
                                    0 to "Semua",
                                    1 to "Folder Bulan Lalu (${archivedFolders.size})",
                                    2 to "Bulan Berjalan (${currentFolderList.sumOf { it.reports.size }})"
                                ).forEach { (idx, title) ->
                                    FilterChip(
                                        selected = filterMode == idx,
                                        onClick = { filterMode = idx },
                                        label = {
                                            Text(
                                                text = title,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF0369A1),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color(0xFF1E293B),
                                            labelColor = Color(0xFFCBD5E1)
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("chip_monthly_archive_filter_$idx")
                                    )
                                }
                            }
                        }
                    }

                    if (filterMode == 0 || filterMode == 1) {
                        item {
                            Text(
                                text = "FOLDER ARSIP BULAN LALU (OTOMATIS TERPISAH PER TGL 1)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF4ADE80),
                                letterSpacing = 0.6.sp
                            )
                        }
                        if (archivedFolders.isEmpty() && !isLoading) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF14181F),
                                    border = BorderStroke(1.dp, Color(0xFF2D3748)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Belum ada arsip Laporan Harian dari bulan-bulan sebelumnya. Laporan bulan berjalan akan otomatis dipisahkan ke folder bulan ini tepat saat memasuki tanggal 1 bulan berikutnya.",
                                        fontSize = 12.sp,
                                        color = Color(0xFF94A3B8),
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            items(archivedFolders, key = { "arch_${it.yearMonth.formattedKey}" }) { folder ->
                                val key = folder.yearMonth.formattedKey
                                val isExpanded = expandedFolderKeys[key] == true
                                MonthlyFolderCard(
                                    folder = folder,
                                    isExpanded = isExpanded,
                                    isBusy = busyMessage != null,
                                    onToggleExpand = {
                                        expandedFolderKeys[key] = !isExpanded
                                    },
                                    onOpenCoverPdf = {
                                        scope.launch {
                                            busyMessage = "Menyusun Sampul (Cover) PDF ${folder.yearMonth.displayLabel}..."
                                            val result = runCatching {
                                                val bytes = withContext(Dispatchers.IO) {
                                                    MonthlyDailyReportArchiveManager.generateMonthlyCoverPdfBytes(context, folder)
                                                }
                                                PdfGenerator.openOrSharePdfFallback(
                                                    context = context,
                                                    jobName = "Cover_Arsip_Laporan_Harian_${folder.yearMonth.formattedKey}",
                                                    pdfBytes = bytes
                                                )
                                            }
                                            busyMessage = null
                                            result.onFailure {
                                                Toast.makeText(context, "Gagal membuka Cover PDF: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onPrintCover = {
                                        scope.launch {
                                            busyMessage = "Menyiapkan Cetak Fisik Cover ${folder.yearMonth.displayLabel}..."
                                            val res = runCatching {
                                                MonthlyDailyReportArchiveManager.printMonthlyCoverForAudit(context, folder)
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal mencetak Cover: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onPrintAuditBundle = {
                                        scope.launch {
                                            busyMessage = "Mengompilasi Cover + ${folder.tteSignedReports.size} Laporan TTE untuk Cetak Audit Fisik..."
                                            val res = runCatching {
                                                MonthlyDailyReportArchiveManager.printMonthlyAuditBundle(context, folder)
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal mencetak Bundel Audit: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onSaveFolderAndBundle = {
                                        scope.launch {
                                            busyMessage = "Menyimpan Folder, Cover & Bundel Audit ${folder.yearMonth.displayLabel}..."
                                            val res = runCatching {
                                                MonthlyDailyReportArchiveManager.materializeMonthlyFolder(
                                                    context = context,
                                                    folder = folder,
                                                    includeAuditBundle = true,
                                                    alsoExportToPublicDownloads = true
                                                )
                                            }
                                            busyMessage = null
                                            res.onSuccess { mat ->
                                                lastExportNotice = "Tersimpan ${mat.reportFiles.size + 1} berkas PDF + Bundel Audit di Download/SIPAGAR_KITA/Arsip_Laporan_Harian/${folder.yearMonth.folderName}"
                                                reloadArchive()
                                            }.onFailure {
                                                Toast.makeText(context, "Gagal menyimpan folder: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onOpenReportPdf = { item ->
                                        scope.launch {
                                            busyMessage = "Membuka PDF ${item.nomorSurat}..."
                                            val res = runCatching {
                                                val bytes = MonthlyDailyReportArchiveManager.resolveDailyReportPdfBytes(context, item)
                                                PdfGenerator.openOrSharePdfFallback(
                                                    context = context,
                                                    jobName = "Laporan_${item.safeFileStem}",
                                                    pdfBytes = bytes
                                                )
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal membuka PDF: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onPrintSingleReport = { item ->
                                        scope.launch {
                                            busyMessage = "Menyiapkan Cetak Fisik ${item.nomorSurat}..."
                                            val res = runCatching {
                                                MonthlyDailyReportArchiveManager.printArchivedDailyReport(context, item)
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal mencetak laporan: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    if (filterMode == 0 || filterMode == 2) {
                        item {
                            Spacer(modifier = Modifier.heightIn(min = 4.dp))
                            Text(
                                text = "BULAN BERJALAN (OTOMATIS DIPISAH MULAI ${currentSnap?.referenceMonth?.rolloverCutoffLabel?.uppercase() ?: "TGL 1"})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFBBF24),
                                letterSpacing = 0.6.sp
                            )
                        }
                        if (currentFolderList.isEmpty() && !isLoading) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF14181F),
                                    border = BorderStroke(1.dp, Color(0xFF2D3748)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Belum ada Laporan Harian yang tercatat pada bulan berjalan.",
                                        fontSize = 12.sp,
                                        color = Color(0xFF94A3B8),
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            items(currentFolderList, key = { "curr_${it.yearMonth.formattedKey}" }) { folder ->
                                val key = "curr_${folder.yearMonth.formattedKey}"
                                val isExpanded = expandedFolderKeys[key] ?: true
                                MonthlyFolderCard(
                                    folder = folder,
                                    isExpanded = isExpanded,
                                    isBusy = busyMessage != null,
                                    onToggleExpand = { expandedFolderKeys[key] = !isExpanded },
                                    onOpenCoverPdf = {
                                        scope.launch {
                                            busyMessage = "Menyusun Sampul (Cover) Sementara ${folder.yearMonth.displayLabel}..."
                                            val res = runCatching {
                                                val bytes = withContext(Dispatchers.IO) {
                                                    MonthlyDailyReportArchiveManager.generateMonthlyCoverPdfBytes(context, folder)
                                                }
                                                PdfGenerator.openOrSharePdfFallback(
                                                    context = context,
                                                    jobName = "Cover_Arsip_Laporan_Harian_${folder.yearMonth.formattedKey}",
                                                    pdfBytes = bytes
                                                )
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal membuka Cover PDF: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onPrintCover = {
                                        scope.launch {
                                            busyMessage = "Menyiapkan Cetak Cover ${folder.yearMonth.displayLabel}..."
                                            val res = runCatching {
                                                MonthlyDailyReportArchiveManager.printMonthlyCoverForAudit(context, folder)
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal mencetak Cover: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onPrintAuditBundle = {
                                        scope.launch {
                                            busyMessage = "Menyiapkan Cetak Bundel Audit Bulan Berjalan..."
                                            val res = runCatching {
                                                MonthlyDailyReportArchiveManager.printMonthlyAuditBundle(context, folder)
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal mencetak Bundel: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onSaveFolderAndBundle = {
                                        scope.launch {
                                            busyMessage = "Menyimpan Folder Sementara ${folder.yearMonth.displayLabel}..."
                                            val res = runCatching {
                                                MonthlyDailyReportArchiveManager.materializeMonthlyFolder(
                                                    context = context,
                                                    folder = folder,
                                                    includeAuditBundle = true,
                                                    alsoExportToPublicDownloads = true
                                                )
                                            }
                                            busyMessage = null
                                            res.onSuccess { mat ->
                                                lastExportNotice = "Tersimpan ${mat.reportFiles.size + 1} berkas PDF di Download/SIPAGAR_KITA/Arsip_Laporan_Harian/${folder.yearMonth.folderName}"
                                                reloadArchive()
                                            }.onFailure {
                                                Toast.makeText(context, "Gagal menyimpan folder: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onOpenReportPdf = { item ->
                                        scope.launch {
                                            busyMessage = "Membuka PDF ${item.nomorSurat}..."
                                            val res = runCatching {
                                                val bytes = MonthlyDailyReportArchiveManager.resolveDailyReportPdfBytes(context, item)
                                                PdfGenerator.openOrSharePdfFallback(
                                                    context = context,
                                                    jobName = "Laporan_${item.safeFileStem}",
                                                    pdfBytes = bytes
                                                )
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal membuka PDF: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onPrintSingleReport = { item ->
                                        scope.launch {
                                            busyMessage = "Menyiapkan Cetak Fisik ${item.nomorSurat}..."
                                            val res = runCatching {
                                                MonthlyDailyReportArchiveManager.printArchivedDailyReport(context, item)
                                            }
                                            busyMessage = null
                                            res.onFailure {
                                                Toast.makeText(context, "Gagal mencetak laporan: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun filterFolders(
    folders: List<MonthlyDailyReportFolder>,
    query: String
): List<MonthlyDailyReportFolder> {
    val q = query.trim()
    if (q.isBlank()) return folders
    return folders.mapNotNull { folder ->
        val monthMatches = folder.yearMonth.displayLabel.contains(q, ignoreCase = true) ||
            folder.yearMonth.folderName.contains(q, ignoreCase = true)
        if (monthMatches) {
            folder
        } else {
            val matchingReports = folder.reports.filter { item ->
                item.title.contains(q, ignoreCase = true) ||
                    item.nomorSurat.contains(q, ignoreCase = true) ||
                    item.jenisBencana.contains(q, ignoreCase = true) ||
                    item.lokasi.contains(q, ignoreCase = true) ||
                    item.tanggalLabel.contains(q, ignoreCase = true) ||
                    item.primaryDocId.contains(q, ignoreCase = true)
            }
            if (matchingReports.isNotEmpty()) folder.copy(reports = matchingReports) else null
        }
    }
}

@Composable
private fun ArchiveSummaryPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(text = label, fontSize = 10.sp, color = Color(0xFF94A3B8))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
        }
    }
}

@Composable
private fun MonthlyFolderCard(
    folder: MonthlyDailyReportFolder,
    isExpanded: Boolean,
    isBusy: Boolean,
    onToggleExpand: () -> Unit,
    onOpenCoverPdf: () -> Unit,
    onPrintCover: () -> Unit,
    onPrintAuditBundle: () -> Unit,
    onSaveFolderAndBundle: () -> Unit,
    onOpenReportPdf: (MonthlyArchivedDailyReportItem) -> Unit,
    onPrintSingleReport: (MonthlyArchivedDailyReportItem) -> Unit
) {
    val tteCount = folder.tteSignedReports.size
    val borderAccent = if (folder.isPreviousMonthArchived) Color(0xFF22C55E) else Color(0xFFF59E0B)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF14181F)),
        border = BorderStroke(1.2.dp, borderAccent.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_monthly_folder_${folder.yearMonth.formattedKey}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = borderAccent.copy(alpha = 0.16f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = borderAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = folder.yearMonth.displayLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Folder: ${folder.yearMonth.folderName}",
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (tteCount > 0) Color(0xFF064E3B) else Color(0xFF334155)
                    ) {
                        Text(
                            text = "$tteCount TTE Sah",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (tteCount > 0) Color(0xFF6EE7B7) else Color(0xFFCBD5E1),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Tutup Folder" else "Buka Folder",
                        tint = Color(0xFFCBD5E1)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (folder.isPreviousMonthArchived) Color(0xFF052E16) else Color(0xFF451A03)
                ) {
                    Text(
                        text = if (folder.isPreviousMonthArchived) {
                            "Terpisah Otomatis (${folder.yearMonth.rolloverCutoffLabel})"
                        } else {
                            "Aktif Bulan Berjalan"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (folder.isPreviousMonthArchived) Color(0xFF86EFAC) else Color(0xFFFDE68A),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                if (folder.coverPdfExists) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF0C4A6E)
                    ) {
                        Text(
                            text = "Cover Tersimpan",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF7DD3FC),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                if (folder.pendingOrUnsignedCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF3F2E12)
                    ) {
                        Text(
                            text = "${folder.pendingOrUnsignedCount} Belum TTE",
                            fontSize = 10.sp,
                            color = Color(0xFFFBBF24),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPrintAuditBundle,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_print_audit_bundle_${folder.yearMonth.formattedKey}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Cetak Fisik Audit",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onSaveFolderAndBundle,
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF0F172A),
                        contentColor = Color(0xFF38BDF8)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_monthly_folder_${folder.yearMonth.formattedKey}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Simpan Folder",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenCoverPdf,
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color(0xFFE2E8F0)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF475569)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_monthly_cover_${folder.yearMonth.formattedKey}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = Color(0xFF7DD3FC),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Buka Cover Bulan",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onPrintCover,
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color(0xFFE2E8F0)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF475569)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_print_monthly_cover_${folder.yearMonth.formattedKey}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Cetak Cover Saja",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HorizontalDivider(color = Color(0xFF2D3748))

                    if (folder.tteSignedReports.isEmpty()) {
                        Text(
                            text = "Belum ada dokumen Laporan Harian berstatus TTE Sah di folder ini.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        folder.tteSignedReports.forEachIndexed { idx, item ->
                            ArchivedReportRow(
                                index = idx + 1,
                                item = item,
                                isBusy = isBusy,
                                onOpenPdf = { onOpenReportPdf(item) },
                                onPrint = { onPrintSingleReport(item) }
                            )
                        }
                    }

                    if (folder.unsignedReports.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF231B0E),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Catatan: ${folder.unsignedReports.size} draf laporan pada bulan ini belum memiliki TTE Sah sehingga belum dimasukkan ke bundel arsip TTE.",
                                fontSize = 10.5.sp,
                                color = Color(0xFFFCD34D),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchivedReportRow(
    index: Int,
    item: MonthlyArchivedDailyReportItem,
    isBusy: Boolean,
    onOpenPdf: () -> Unit,
    onPrint: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, Color(0xFF1E293B)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$index. ${item.nomorSurat}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF7DD3FC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF064E3B)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "TTE Sah",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6EE7B7)
                        )
                    }
                }
            }

            Text(
                text = "${item.jenisBencana} • ${item.lokasi}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Text(
                text = "Tanggal: ${item.tanggalLabel} • ID TTE: ${item.primaryDocId.ifBlank { "-" }}",
                fontSize = 10.5.sp,
                color = Color(0xFF94A3B8)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenPdf,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_archived_daily_${item.archiveKey.take(24)}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Lihat PDF",
                        fontSize = 11.sp,
                        color = Color(0xFFE0F2FE),
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onPrint,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_print_archived_daily_${item.archiveKey.take(24)}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Cetak Fisik",
                        fontSize = 11.sp,
                        color = Color(0xFFDCFCE7),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
