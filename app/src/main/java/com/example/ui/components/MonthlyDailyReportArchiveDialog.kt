package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import java.io.File
import java.io.FileOutputStream

private data class MonthlyPdfVisualPreviewState(
    val title: String,
    val subtitle: String,
    val jobName: String,
    val pdfBytes: ByteArray,
    val pageBitmaps: List<Bitmap>,
    val folder: MonthlyDailyReportFolder? = null,
    val isBundleMode: Boolean = false,
    val isSampleFolder: Boolean = false
)

private suspend fun renderPdfBytesToBitmaps(
    cacheDir: File,
    pdfBytes: ByteArray
): List<Bitmap> = withContext(Dispatchers.IO) {
    if (pdfBytes.isEmpty()) return@withContext emptyList()
    var tempFile: File? = null
    val bitmaps = mutableListOf<Bitmap>()
    try {
        tempFile = File.createTempFile("preview_monthly_archive_", ".pdf", cacheDir)
        FileOutputStream(tempFile).use { it.write(pdfBytes) }
        ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val w = (page.width * 2).coerceIn(595, 1400)
                        val h = (page.height * 2).coerceIn(842, 1980)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bmp)
                    }
                }
            }
        }
    } catch (_: Throwable) {
    } finally {
        runCatching { tempFile?.delete() }
    }
    bitmaps
}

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
    var visualPreviewState by remember { mutableStateOf<MonthlyPdfVisualPreviewState?>(null) }
    val expandedFolderKeys = remember { mutableStateMapOf<String, Boolean>() }

    fun openFolderVisualPreview(
        targetFolder: MonthlyDailyReportFolder,
        bundleMode: Boolean,
        isSample: Boolean = false
    ) {
        scope.launch {
            busyMessage = if (bundleMode) {
                "Merender Pratinjau Visual A4 Bundel Audit Fisik ${targetFolder.yearMonth.displayLabel}..."
            } else {
                "Merender Pratinjau Visual A4 Sampul (Cover) ${targetFolder.yearMonth.displayLabel}..."
            }
            val res = runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    if (bundleMode) {
                        MonthlyDailyReportArchiveManager.generateMonthlyAuditBundlePdfBytes(context, targetFolder)
                    } else {
                        MonthlyDailyReportArchiveManager.generateMonthlyCoverPdfBytes(context, targetFolder)
                    }
                }
                val pages = renderPdfBytesToBitmaps(context.cacheDir, bytes)
                MonthlyPdfVisualPreviewState(
                    title = if (bundleMode) {
                        "Pratinjau Bundel Cetak Fisik Audit (${targetFolder.yearMonth.displayLabel})"
                    } else {
                        "Pratinjau Sampul / Cover Bulanan (${targetFolder.yearMonth.displayLabel})"
                    },
                    subtitle = if (isSample) {
                        "Simulasi Pemeriksaan Layout A4 (Sampul Rekapitulasi + Checklist Audit + Lampiran TTE)"
                    } else {
                        "Folder: ${targetFolder.yearMonth.folderName} • ${targetFolder.tteSignedReports.size} Dokumen TTE Sah"
                    },
                    jobName = if (bundleMode) {
                        "Bundel_Audit_Laporan_Harian_${targetFolder.yearMonth.formattedKey}"
                    } else {
                        "Cover_Arsip_Laporan_Harian_${targetFolder.yearMonth.formattedKey}"
                    },
                    pdfBytes = bytes,
                    pageBitmaps = pages,
                    folder = targetFolder,
                    isBundleMode = bundleMode,
                    isSampleFolder = isSample
                )
            }
            busyMessage = null
            res.onSuccess { state ->
                visualPreviewState = state
            }.onFailure {
                Toast.makeText(context, "Gagal merender pratinjau A4: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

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
        if (visualPreviewState != null) {
            visualPreviewState = null
        } else if (busyMessage == null) {
            onDismiss()
        }
    }

    BalancedModalDialog(
        onDismissRequest = {
            if (visualPreviewState != null) {
                visualPreviewState = null
            } else if (busyMessage == null) {
                onDismiss()
            }
        },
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
                            onClick = {
                                if (visualPreviewState != null) {
                                    visualPreviewState = null
                                } else if (busyMessage == null) {
                                    onDismiss()
                                }
                            },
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

                val activePreview = visualPreviewState
                if (activePreview != null) {
                    MonthlyPdfVisualPreviewPanel(
                        preview = activePreview,
                        isBusy = busyMessage != null,
                        onClosePreview = { visualPreviewState = null },
                        onSwitchMode = { wantBundle ->
                            val targetFolder = activePreview.folder ?: return@MonthlyPdfVisualPreviewPanel
                            openFolderVisualPreview(
                                targetFolder = targetFolder,
                                bundleMode = wantBundle,
                                isSample = activePreview.isSampleFolder
                            )
                        },
                        onSwitchToSampleFolder = {
                            val sampleFolder = MonthlyDailyReportArchiveManager.buildSampleInspectionFolder(
                                context = context,
                                referenceMonth = snapshot?.referenceMonth
                                    ?: MonthlyDailyReportArchiveManager.yearMonthFromMillis(System.currentTimeMillis())
                            )
                            openFolderVisualPreview(
                                targetFolder = sampleFolder,
                                bundleMode = activePreview.isBundleMode,
                                isSample = true
                            )
                        },
                        onPrintActivePdf = {
                            scope.launch {
                                busyMessage = "Menyiapkan dialog Cetak Fisik A4 (300 DPI)..."
                                val res = runCatching {
                                    PdfGenerator.printPdfBytesWithSystemDialog(
                                        context = context,
                                        jobName = activePreview.jobName,
                                        pdfBytes = activePreview.pdfBytes
                                    )
                                }
                                busyMessage = null
                                res.onFailure {
                                    Toast.makeText(context, "Gagal mencetak: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onShareExternalPdf = {
                            scope.launch {
                                val res = runCatching {
                                    PdfGenerator.openOrSharePdfFallback(
                                        context = context,
                                        jobName = activePreview.jobName,
                                        pdfBytes = activePreview.pdfBytes
                                    )
                                }
                                res.onFailure {
                                    Toast.makeText(context, "Gagal membuka PDF eksternal: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                    return@Surface
                }

                val currentSnap = snapshot
                val archivedFolders = remember(currentSnap, searchQuery) {
                    filterFolders(currentSnap?.archivedPreviousMonthFolders.orEmpty(), searchQuery)
                }
                val currentFolderList = remember(currentSnap, searchQuery) {
                    listOfNotNull(currentSnap?.currentMonthFolder).let { filterFolders(it, searchQuery) }
                }

                fun resolveBestInspectionFolder(): Pair<MonthlyDailyReportFolder, Boolean> {
                    val archivedWithTte = currentSnap?.archivedPreviousMonthFolders?.firstOrNull {
                        it.tteSignedReports.isNotEmpty()
                    }
                    if (archivedWithTte != null) return archivedWithTte to false
                    val currentWithTte = currentSnap?.currentMonthFolder?.takeIf {
                        it.tteSignedReports.isNotEmpty()
                    }
                    if (currentWithTte != null) return currentWithTte to false
                    val sample = MonthlyDailyReportArchiveManager.buildSampleInspectionFolder(
                        context = context,
                        referenceMonth = currentSnap?.referenceMonth
                            ?: MonthlyDailyReportArchiveManager.yearMonthFromMillis(System.currentTimeMillis())
                    )
                    return sample to true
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
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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

                                // Tombol 1-Klik Pratinjau Visual A4 Sampul & Bundel Cetak Fisik Audit
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = {
                                            val (folder, isSample) = resolveBestInspectionFolder()
                                            openFolderVisualPreview(
                                                targetFolder = folder,
                                                bundleMode = false,
                                                isSample = isSample
                                            )
                                        },
                                        enabled = busyMessage == null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF0284C7),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_preview_monthly_cover_banner")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Visibility,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Lihat Sampul (Cover) A4",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            val (folder, isSample) = resolveBestInspectionFolder()
                                            openFolderVisualPreview(
                                                targetFolder = folder,
                                                bundleMode = true,
                                                isSample = isSample
                                            )
                                        },
                                        enabled = busyMessage == null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF15803D),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_preview_monthly_audit_bundle_banner")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Print,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Lihat & Cetak Fisik Audit",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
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
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Belum ada arsip Laporan Harian dari bulan-bulan sebelumnya pada perangkat ini. Laporan bulan berjalan akan otomatis dipisahkan ke folder bulan ini tepat saat memasuki tanggal 1 bulan berikutnya.",
                                            fontSize = 12.sp,
                                            color = Color(0xFF94A3B8)
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val sampleFolder = MonthlyDailyReportArchiveManager.buildSampleInspectionFolder(
                                                    context = context,
                                                    referenceMonth = currentSnap?.referenceMonth
                                                        ?: MonthlyDailyReportArchiveManager.yearMonthFromMillis(System.currentTimeMillis())
                                                )
                                                openFolderVisualPreview(
                                                    targetFolder = sampleFolder,
                                                    bundleMode = true,
                                                    isSample = true
                                                )
                                            },
                                            enabled = busyMessage == null,
                                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = Color(0xFF0F172A),
                                                contentColor = Color(0xFF38BDF8)
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_preview_sample_previous_month_folder")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Visibility,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Periksa Contoh Sampul & Bundel Audit Bulan Lalu (A4)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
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
                                        openFolderVisualPreview(
                                            targetFolder = folder,
                                            bundleMode = false,
                                            isSample = false
                                        )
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
                                        openFolderVisualPreview(
                                            targetFolder = folder,
                                            bundleMode = true,
                                            isSample = false
                                        )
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
                                            busyMessage = "Merender Pratinjau PDF ${item.nomorSurat}..."
                                            val res = runCatching {
                                                val bytes = MonthlyDailyReportArchiveManager.resolveDailyReportPdfBytes(context, item)
                                                val pages = renderPdfBytesToBitmaps(context.cacheDir, bytes)
                                                MonthlyPdfVisualPreviewState(
                                                    title = item.title,
                                                    subtitle = "${item.nomorSurat} • ID TTE: ${item.primaryDocId.ifBlank { "-" }}",
                                                    jobName = "Laporan_${item.safeFileStem}",
                                                    pdfBytes = bytes,
                                                    pageBitmaps = pages,
                                                    folder = null,
                                                    isBundleMode = false,
                                                    isSampleFolder = false
                                                )
                                            }
                                            busyMessage = null
                                            res.onSuccess { state ->
                                                visualPreviewState = state
                                            }.onFailure {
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
                                        openFolderVisualPreview(
                                            targetFolder = folder,
                                            bundleMode = false,
                                            isSample = false
                                        )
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
                                        openFolderVisualPreview(
                                            targetFolder = folder,
                                            bundleMode = true,
                                            isSample = false
                                        )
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
                                            busyMessage = "Merender Pratinjau PDF ${item.nomorSurat}..."
                                            val res = runCatching {
                                                val bytes = MonthlyDailyReportArchiveManager.resolveDailyReportPdfBytes(context, item)
                                                val pages = renderPdfBytesToBitmaps(context.cacheDir, bytes)
                                                MonthlyPdfVisualPreviewState(
                                                    title = item.title,
                                                    subtitle = "${item.nomorSurat} • ID TTE: ${item.primaryDocId.ifBlank { "-" }}",
                                                    jobName = "Laporan_${item.safeFileStem}",
                                                    pdfBytes = bytes,
                                                    pageBitmaps = pages,
                                                    folder = null,
                                                    isBundleMode = false,
                                                    isSampleFolder = false
                                                )
                                            }
                                            busyMessage = null
                                            res.onSuccess { state ->
                                                visualPreviewState = state
                                            }.onFailure {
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

@Composable
private fun MonthlyPdfVisualPreviewPanel(
    preview: MonthlyPdfVisualPreviewState,
    isBusy: Boolean,
    onClosePreview: () -> Unit,
    onSwitchMode: (Boolean) -> Unit,
    onSwitchToSampleFolder: () -> Unit,
    onPrintActivePdf: () -> Unit,
    onShareExternalPdf: () -> Unit
) {
    var currentPageIndex by remember(preview) { mutableIntStateOf(0) }
    val pageCount = preview.pageBitmaps.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF141E2B),
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("panel_monthly_pdf_visual_preview")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = preview.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 17.sp
                        )
                        Text(
                            text = preview.subtitle,
                            fontSize = 10.5.sp,
                            color = Color(0xFF7DD3FC),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp
                        )
                    }
                    OutlinedButton(
                        onClick = onClosePreview,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF475569)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("btn_back_from_monthly_pdf_preview")
                    ) {
                        Text(
                            text = "Kembali",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE2E8F0),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (preview.folder != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = !preview.isBundleMode,
                            onClick = { if (preview.isBundleMode) onSwitchMode(false) },
                            label = {
                                Text(
                                    text = "1. Sampul Bulanan",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF0284C7),
                                selectedLabelColor = Color.White,
                                containerColor = Color(0xFF1E293B),
                                labelColor = Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .testTag("chip_preview_mode_cover")
                        )

                        FilterChip(
                            selected = preview.isBundleMode,
                            onClick = { if (!preview.isBundleMode) onSwitchMode(true) },
                            label = {
                                Text(
                                    text = "2. Bundel Audit",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF15803D),
                                selectedLabelColor = Color.White,
                                containerColor = Color(0xFF1E293B),
                                labelColor = Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .testTag("chip_preview_mode_audit_bundle")
                        )
                    }

                    if (!preview.isSampleFolder && preview.folder.tteSignedReports.isEmpty()) {
                        OutlinedButton(
                            onClick = onSwitchToSampleFolder,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                        ) {
                            Text(
                                text = "Folder ini belum memiliki dokumen TTE • Klik untuk lihat Contoh Simulasi 2 Dokumen TTE",
                                fontSize = 10.5.sp,
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Lembar Kertas A4 Visual (dibatasi proporsional agar tidak menumpuk header/tombol)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1E293B))
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            val activeBitmap = preview.pageBitmaps.getOrNull(currentPageIndex)
            if (activeBitmap != null) {
                val a4Ratio = 595f / 842f
                val maxW = maxWidth
                val maxH = maxHeight
                val paperWidth = if (maxH * a4Ratio <= maxW) maxH * a4Ratio else maxW
                val paperHeight = paperWidth / a4Ratio

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(width = paperWidth, height = paperHeight)
                ) {
                    Image(
                        bitmap = activeBitmap.asImageBitmap(),
                        contentDescription = "Halaman ${currentPageIndex + 1} dari $pageCount",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("img_monthly_pdf_preview_page")
                    )
                }
            } else {
                Text(
                    text = "Pratinjau halaman A4 siap dicetak (${preview.pdfBytes.size / 1024} KB).",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Navigasi Halaman + Tombol Cetak Fisik A4 & Buka Eksternal
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val canGoPrev = currentPageIndex > 0
                val canGoNext = currentPageIndex < pageCount - 1

                OutlinedButton(
                    onClick = { if (canGoPrev) currentPageIndex -= 1 },
                    enabled = canGoPrev,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color(0xFFE2E8F0),
                        disabledContainerColor = Color(0xFF0F172A),
                        disabledContentColor = Color(0xFF64748B)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (canGoPrev) Color(0xFF38BDF8) else Color(0xFF334155)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_monthly_preview_prev_page")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Halaman Sebelumnya",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "Sebelumnya",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (pageCount > 0) {
                                "Hal. ${currentPageIndex + 1} / $pageCount"
                            } else {
                                "PDF A4"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = { if (canGoNext) currentPageIndex += 1 },
                    enabled = canGoNext,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color(0xFF38BDF8),
                        disabledContainerColor = Color(0xFF0F172A),
                        disabledContentColor = Color(0xFF64748B)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (canGoNext) Color(0xFF38BDF8) else Color(0xFF334155)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_monthly_preview_next_page")
                ) {
                    Text(
                        text = "Berikutnya",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Halaman Berikutnya",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPrintActivePdf,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_print_from_monthly_preview")
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Cetak Fisik A4",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onShareExternalPdf,
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF0F172A),
                        contentColor = Color(0xFF38BDF8)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_share_from_monthly_preview")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Buka / Bagikan",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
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
