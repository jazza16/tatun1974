package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.api.CitizenSuratStorageHelper
import com.example.data.local.AppDatabase
import com.example.data.local.EofficeArchiveEntity
import com.example.data.local.EofficeArchiveStatus
import com.example.data.local.PersonnelAuditLogEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generator Laporan Arsip Surat Laporan Warga (Bulanan & Tahunan) dalam format PDF Resmi
 * (Kop BPBD Mukomuko + statistik + grafik + thumbnail + footer TTE internal) dan CSV.
 *
 * Setiap pencetakan dicatat ke log audit lokal (`personnel_audit_logs`) & Firestore
 * (`admin_access_audit_logs` best-effort).
 */
object ReportGeneratorArsip {

    private const val PAGE_WIDTH = 595 // A4 pt
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val EXPORT_DIR = "exported_reports"

    private val MONTH_NAMES = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    data class ArchiveReportOutput(
        val pdfFile: File,
        val csvFile: File,
        val totalRecords: Int,
        val verifiedCount: Int,
        val totalOriginalBytes: Long,
        val totalCompressedBytes: Long,
        val title: String,
        val summaryLines: List<String>
    ) {
        val savedBytes: Long get() = (totalOriginalBytes - totalCompressedBytes).coerceAtLeast(0L)
        val savedPercent: Int get() = if (totalOriginalBytes <= 0L) 0 else {
            ((savedBytes.toDouble() / totalOriginalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        }
    }

    fun monthName(bulan: Int): String = MONTH_NAMES.getOrElse((bulan - 1).coerceIn(0, 11)) { "Januari" }

    private fun ensureExportDir(context: Context): File {
        return File(context.applicationContext.filesDir, EXPORT_DIR).apply { mkdirs() }
    }

    private fun formatMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.2f MB", mb)
    }

    /**
     * Membuat Laporan Arsip Bulanan (PDF Kop BPBD + ringkasan + tabel daftar arsip +
     * thumbnail utama + footer TTE internal) sekaligus file CSV pendamping.
     */
    suspend fun generateMonthlyReport(
        context: Context,
        tahun: Int,
        bulan: Int,
        printedByName: String,
        printedByNip: String,
        printedByRole: String
    ): ArchiveReportOutput = withContext(Dispatchers.IO) {
        val dao = AppDatabase.getDatabase(context).eofficeArchiveDao()
        val items = dao.getByYearMonth(tahun, bulan)
        val bulanNama = monthName(bulan)
        val title = "LAPORAN BULANAN ARSIP SURAT LAPORAN WARGA ($bulanNama $tahun)"

        val totalOrig = items.sumOf { it.fileSizeOriginal.coerceAtLeast(0L) }
        val totalComp = items.sumOf { it.fileSize.coerceAtLeast(0L) }
        val verifiedCount = items.count { it.status == EofficeArchiveStatus.DIVERIFIKASI || it.status == EofficeArchiveStatus.ARSIP_FINAL }
        val savedBytes = (totalOrig - totalComp).coerceAtLeast(0L)
        val savedPct = if (totalOrig <= 0L) 0 else ((savedBytes.toDouble() / totalOrig) * 100).toInt()

        val pdfFile = File(ensureExportDir(context), "Arsip_Surat_Bulanan_${tahun}_${String.format(Locale.US, "%02d", bulan)}.pdf")
        val csvFile = File(ensureExportDir(context), "Arsip_Surat_Bulanan_${tahun}_${String.format(Locale.US, "%02d", bulan)}.csv")

        writeCsv(csvFile, items)
        renderMonthlyPdf(
            context = context,
            outFile = pdfFile,
            title = title,
            tahun = tahun,
            bulanNama = bulanNama,
            items = items,
            verifiedCount = verifiedCount,
            totalOrig = totalOrig,
            totalComp = totalComp,
            savedBytes = savedBytes,
            savedPct = savedPct,
            printedByName = printedByName,
            printedByNip = printedByNip,
            printedByRole = printedByRole
        )

        recordPrintAudit(
            context = context,
            reportType = "CETAK_LAPORAN_BULANAN_ARSIP",
            detail = "Cetak Laporan Bulanan Arsip $bulanNama $tahun (${items.size} dokumen, hemat ${formatMb(savedBytes)}).",
            officerName = printedByName,
            officerNip = printedByNip,
            officerRole = printedByRole
        )

        ArchiveReportOutput(
            pdfFile = pdfFile,
            csvFile = csvFile,
            totalRecords = items.size,
            verifiedCount = verifiedCount,
            totalOriginalBytes = totalOrig,
            totalCompressedBytes = totalComp,
            title = title,
            summaryLines = listOf(
                "Total Arsip: ${items.size} dokumen ($verifiedCount terverifikasi)",
                "Ukuran Asli: ${formatMb(totalOrig)} → Terkompresi: ${formatMb(totalComp)}",
                "Penghematan: ${formatMb(savedBytes)} ($savedPct%)"
            )
        )
    }

    /**
     * Membuat Laporan Arsip Tahunan (PDF Kop BPBD + grafik batang per bulan + pie chart per
     * jenis pelapor + top 5 instansi + statistik kompresi + footer TTE internal) sekaligus CSV.
     */
    suspend fun generateYearlyReport(
        context: Context,
        tahun: Int,
        printedByName: String,
        printedByNip: String,
        printedByRole: String
    ): ArchiveReportOutput = withContext(Dispatchers.IO) {
        val dao = AppDatabase.getDatabase(context).eofficeArchiveDao()
        val items = dao.getByYear(tahun)
        val title = "LAPORAN TAHUNAN ARSIP SURAT LAPORAN WARGA (TAHUN $tahun)"

        val totalOrig = items.sumOf { it.fileSizeOriginal.coerceAtLeast(0L) }
        val totalComp = items.sumOf { it.fileSize.coerceAtLeast(0L) }
        val verifiedCount = items.count { it.status == EofficeArchiveStatus.DIVERIFIKASI || it.status == EofficeArchiveStatus.ARSIP_FINAL }
        val savedBytes = (totalOrig - totalComp).coerceAtLeast(0L)
        val savedPct = if (totalOrig <= 0L) 0 else ((savedBytes.toDouble() / totalOrig) * 100).toInt()

        val pdfFile = File(ensureExportDir(context), "Arsip_Surat_Tahunan_${tahun}.pdf")
        val csvFile = File(ensureExportDir(context), "Arsip_Surat_Tahunan_${tahun}.csv")

        writeCsv(csvFile, items)
        renderYearlyPdf(
            context = context,
            outFile = pdfFile,
            title = title,
            tahun = tahun,
            items = items,
            verifiedCount = verifiedCount,
            totalOrig = totalOrig,
            totalComp = totalComp,
            savedBytes = savedBytes,
            savedPct = savedPct,
            printedByName = printedByName,
            printedByNip = printedByNip,
            printedByRole = printedByRole
        )

        recordPrintAudit(
            context = context,
            reportType = "CETAK_LAPORAN_TAHUNAN_ARSIP",
            detail = "Cetak Laporan Tahunan Arsip $tahun (${items.size} dokumen, hemat ${formatMb(savedBytes)}).",
            officerName = printedByName,
            officerNip = printedByNip,
            officerRole = printedByRole
        )

        ArchiveReportOutput(
            pdfFile = pdfFile,
            csvFile = csvFile,
            totalRecords = items.size,
            verifiedCount = verifiedCount,
            totalOriginalBytes = totalOrig,
            totalCompressedBytes = totalComp,
            title = title,
            summaryLines = listOf(
                "Total Arsip Tahunan: ${items.size} dokumen ($verifiedCount terverifikasi)",
                "Ukuran Asli: ${formatMb(totalOrig)} → Terkompresi: ${formatMb(totalComp)}",
                "Total Dihemat: ${formatMb(savedBytes)} ($savedPct%)"
            )
        )
    }

    private fun renderMonthlyPdf(
        context: Context,
        outFile: File,
        title: String,
        tahun: Int,
        bulanNama: String,
        items: List<EofficeArchiveEntity>,
        verifiedCount: Int,
        totalOrig: Long,
        totalComp: Long,
        savedBytes: Long,
        savedPct: Int,
        printedByName: String,
        printedByNip: String,
        printedByRole: String
    ) {
        val doc = PdfDocument()
        val contentWidth = PAGE_WIDTH - MARGIN * 2
        val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("id-ID"))

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 7.4f
        }
        val headerBg = Paint().apply { color = Color.parseColor("#0F172A") }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boxBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.6f
        }
        val zebraBg = Paint().apply { color = Color.parseColor("#F8FAFC") }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        var y = ReportExporter.drawKopSuratResmi(context, canvas, PAGE_WIDTH, MARGIN, pageNum)

        canvas.drawText(title, PAGE_WIDTH / 2f, y + 6f, titlePaint)
        y += 18f
        canvas.drawText("Rekapitulasi Arsip Surat Terkompresi E-Office • Periode $bulanNama $tahun", PAGE_WIDTH / 2f, y, subtitlePaint)
        y += 14f

        // Ringkasan Statistik Box
        val statRect = RectF(MARGIN, y, MARGIN + contentWidth, y + 44f)
        canvas.drawRoundRect(statRect, 6f, 6f, boxBg)
        val colW = contentWidth / 4f
        val statLabels = listOf("TOTAL ARSIP", "TERVERIFIKASI", "UKURAN KOMPRESI", "DIHEMAT")
        val statValues = listOf(
            "${items.size} Dok.",
            "$verifiedCount Dok.",
            formatMb(totalComp),
            "${formatMb(savedBytes)} ($savedPct%)"
        )
        val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val statLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 6.8f
            textAlign = Paint.Align.CENTER
        }
        for (i in 0..3) {
            val cx = MARGIN + colW * i + colW / 2f
            canvas.drawText(statLabels[i], cx, y + 16f, statLblPaint)
            canvas.drawText(statValues[i], cx, y + 32f, statValPaint)
        }
        y += 56f

        // Tabel Daftar Arsip
        canvas.drawText("DAFTAR ARSIP SURAT & PROPOSAL", MARGIN, y, sectionPaint)
        y += 8f

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            c.drawRect(MARGIN, topY, MARGIN + contentWidth, topY + 18f, headerBg)
            c.drawText("No", MARGIN + 4f, topY + 12f, headerText)
            c.drawText("Nomor / Perihal", MARGIN + 24f, topY + 12f, headerText)
            c.drawText("Instansi / Kec.", MARGIN + 186f, topY + 12f, headerText)
            c.drawText("Tgl", MARGIN + 306f, topY + 12f, headerText)
            c.drawText("Ukuran", MARGIN + 362f, topY + 12f, headerText)
            c.drawText("Status", MARGIN + 455f, topY + 12f, headerText)
            return topY + 18f
        }

        y = drawTableHeader(canvas, y)
        if (items.isEmpty()) {
            canvas.drawText("Belum ada arsip surat tercatat pada periode $bulanNama $tahun.", MARGIN + 8f, y + 16f, bodyPaint)
            y += 28f
        } else {
            items.forEachIndexed { idx, item ->
                if (y > PAGE_HEIGHT - 130f) {
                    drawInternalFooter(canvas, pageNum, printedByName, printedByNip, printedByRole)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = MARGIN
                    y = drawTableHeader(canvas, y)
                }
                val rowH = 26f
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, zebraBg)
                }
                canvas.drawLine(MARGIN, y + rowH, MARGIN + contentWidth, y + rowH, linePaint)
                canvas.drawText("${idx + 1}", MARGIN + 4f, y + 12f, bodyPaint)
                canvas.drawText(item.nomorSurat.take(28), MARGIN + 24f, y + 10f, bodyPaint)
                canvas.drawText(item.perihalSurat.take(32), MARGIN + 24f, y + 20f, bodyPaint)
                canvas.drawText(item.asalInstansi.take(22), MARGIN + 186f, y + 10f, bodyPaint)
                canvas.drawText("Kec. ${item.kecamatan.take(18)}", MARGIN + 186f, y + 20f, bodyPaint)
                canvas.drawText(dateFmt.format(Date(item.tanggalSurat.takeIf { it > 0L } ?: item.createdAt)), MARGIN + 306f, y + 14f, bodyPaint)
                val sizeLabel = "${CitizenSuratStorageHelper.formatFileSize(item.fileSize)} / ${CitizenSuratStorageHelper.formatFileSize(item.fileSizeOriginal)}"
                canvas.drawText(sizeLabel.take(20), MARGIN + 362f, y + 14f, bodyPaint)
                canvas.drawText(EofficeArchiveStatus.displayLabel(item.status), MARGIN + 455f, y + 14f, bodyPaint)
                y += rowH
            }
        }

        // Thumbnail Utama (hingga 4 file thumbnail lokal tersedia)
        val localThumbs = items.filter { it.thumbnailUrl.startsWith("/") && File(it.thumbnailUrl).exists() }.take(4)
        if (localThumbs.isNotEmpty() && y < PAGE_HEIGHT - 165f) {
            y += 14f
            canvas.drawText("PRATINJAU THUMBNAIL ARSIP UTAMA", MARGIN, y, sectionPaint)
            y += 8f
            val thumbSize = 68f
            localThumbs.forEachIndexed { idx, arch ->
                val tx = MARGIN + idx * (thumbSize + 14f)
                val bmp = runCatching { BitmapFactory.decodeFile(arch.thumbnailUrl) }.getOrNull()
                if (bmp != null) {
                    canvas.drawRect(tx, y, tx + thumbSize, y + thumbSize, linePaint)
                    canvas.drawBitmap(bmp, null, RectF(tx, y, tx + thumbSize, y + thumbSize), null)
                    bmp.recycle()
                }
                canvas.drawText(arch.nomorSurat.take(14), tx, y + thumbSize + 10f, bodyPaint)
            }
        }

        drawInternalFooter(canvas, pageNum, printedByName, printedByNip, printedByRole)
        doc.finishPage(page)

        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
    }

    private fun renderYearlyPdf(
        context: Context,
        outFile: File,
        title: String,
        tahun: Int,
        items: List<EofficeArchiveEntity>,
        verifiedCount: Int,
        totalOrig: Long,
        totalComp: Long,
        savedBytes: Long,
        savedPct: Int,
        printedByName: String,
        printedByNip: String,
        printedByRole: String
    ) {
        val doc = PdfDocument()
        val contentWidth = PAGE_WIDTH - MARGIN * 2
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas
        var y = ReportExporter.drawKopSuratResmi(context, canvas, PAGE_WIDTH, MARGIN, 1)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 7.8f
        }
        val smallLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 6.8f
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText(title, PAGE_WIDTH / 2f, y + 6f, titlePaint)
        y += 22f

        // 1. Statistik Kompresi Box
        val compBg = Paint().apply { color = Color.parseColor("#ECFEFF") }
        val compBorder = Paint().apply {
            color = Color.parseColor("#0891B2")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val statRect = RectF(MARGIN, y, MARGIN + contentWidth, y + 48f)
        canvas.drawRoundRect(statRect, 6f, 6f, compBg)
        canvas.drawRoundRect(statRect, 6f, 6f, compBorder)
        canvas.drawText("STATISTIK KOMPRESI & EFEKTIVITAS PENYIMPANAN ($tahun)", MARGIN + 12f, y + 15f, sectionPaint)
        canvas.drawText(
            "Total Dokumen: ${items.size} (Terverifikasi: $verifiedCount)  •  Ukuran Asli: ${formatMb(totalOrig)}  •  Ukuran Terkompresi: ${formatMb(totalComp)}  •  Dihemat: ${formatMb(savedBytes)} ($savedPct%)",
            MARGIN + 12f,
            y + 33f,
            bodyPaint
        )
        y += 62f

        // 2. Grafik Batang per Bulan
        canvas.drawText("GRAFIK BATANG JUMLAH ARSIP PER BULAN ($tahun)", MARGIN, y, sectionPaint)
        y += 10f
        val chartTop = y
        val chartH = 140f
        val chartBottom = chartTop + chartH
        val monthlyCounts = IntArray(12) { idx -> items.count { it.bulan == idx + 1 } }
        val maxMonthly = (monthlyCounts.maxOrNull() ?: 1).coerceAtLeast(1)

        val axisPaint = Paint().apply { color = Color.parseColor("#94A3B8"); strokeWidth = 0.8f }
        val barPaint = Paint().apply { color = Color.parseColor("#0EA5E9") }
        canvas.drawLine(MARGIN, chartBottom, MARGIN + contentWidth, chartBottom, axisPaint)
        val slotW = contentWidth / 12f
        val barW = slotW * 0.56f
        val shortMonths = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
        for (m in 0 until 12) {
            val count = monthlyCounts[m]
            val h = if (count == 0) 2f else (count.toFloat() / maxMonthly.toFloat()) * (chartH - 22f)
            val cx = MARGIN + m * slotW + slotW / 2f
            canvas.drawRect(cx - barW / 2f, chartBottom - h, cx + barW / 2f, chartBottom, barPaint)
            canvas.drawText("$count", cx, chartBottom - h - 4f, smallLabel)
            canvas.drawText(shortMonths[m], cx, chartBottom + 10f, smallLabel)
        }
        y = chartBottom + 28f

        // 3. Pie Chart per Jenis Pelapor & Top 5 Instansi (bersebelahan)
        canvas.drawText("DISTRIBUSI JENIS PELAPOR (PIE)", MARGIN, y, sectionPaint)
        canvas.drawText("TOP 5 ASAL INSTANSI / PELAPOR", MARGIN + contentWidth * 0.52f, y, sectionPaint)
        y += 14f

        val byType = items.groupingBy { it.jenisPelapor.ifBlank { "WARGA" } }.eachCount()
            .entries.sortedByDescending { it.value }
        val pieColors = listOf(
            Color.parseColor("#0EA5E9"),
            Color.parseColor("#10B981"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#8B5CF6"),
            Color.parseColor("#EF4444"),
            Color.parseColor("#06B6D4"),
            Color.parseColor("#64748B")
        )
        val pieRect = RectF(MARGIN + 10f, y, MARGIN + 130f, y + 120f)
        if (items.isEmpty()) {
            val emptyPie = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1") }
            canvas.drawArc(pieRect, 0f, 360f, true, emptyPie)
            canvas.drawText("Belum ada data", MARGIN + 144f, y + 58f, bodyPaint)
        } else {
            var startAngle = -90f
            val totalF = items.size.toFloat()
            byType.forEachIndexed { idx, entry ->
                val sweep = (entry.value.toFloat() / totalF) * 360f
                val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pieColors[idx % pieColors.size]
                }
                canvas.drawArc(pieRect, startAngle, sweep, true, slicePaint)
                startAngle += sweep

                // Legenda di kanan pie
                val ly = y + 12f + idx * 15f
                canvas.drawRect(MARGIN + 142f, ly - 8f, MARGIN + 150f, ly, slicePaint)
                val pct = ((entry.value.toFloat() / totalF) * 100f).toInt()
                canvas.drawText("${entry.key}: ${entry.value} ($pct%)", MARGIN + 156f, ly, bodyPaint)
            }
        }

        // Top 5 Instansi
        val topInstansi = items.groupingBy { it.asalInstansi.ifBlank { "Warga / Individu" } }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
        val rightX = MARGIN + contentWidth * 0.52f
        if (topInstansi.isEmpty()) {
            canvas.drawText("Belum ada data instansi.", rightX, y + 20f, bodyPaint)
        } else {
            topInstansi.forEachIndexed { idx, entry ->
                val ry = y + 18f + idx * 22f
                val bg = Paint().apply { color = Color.parseColor("#F8FAFC") }
                canvas.drawRoundRect(RectF(rightX, ry - 12f, MARGIN + contentWidth, ry + 6f), 4f, 4f, bg)
                canvas.drawText("${idx + 1}. ${entry.key.take(28)}", rightX + 6f, ry, bodyPaint)
                canvas.drawText("${entry.value} surat", MARGIN + contentWidth - 46f, ry, bodyPaint)
            }
        }

        drawInternalFooter(canvas, 1, printedByName, printedByNip, printedByRole)
        doc.finishPage(page)

        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
    }

    private fun drawInternalFooter(
        canvas: Canvas,
        pageNumber: Int,
        printedByName: String,
        printedByNip: String,
        printedByRole: String
    ) {
        val nowStr = SimpleDateFormat("dd MMM yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 0.5f }
        val footY = PAGE_HEIGHT - 84f
        canvas.drawLine(MARGIN, footY, PAGE_WIDTH - MARGIN, footY, linePaint)

        val logoW = ReportExporter.drawFooterBpbdLogoOnly(
            canvas = canvas,
            pageHeight = (footY + 42f).toInt(),
            margin = MARGIN
        )
        val textStartX = if (logoW > 0f) MARGIN + logoW + 8f else MARGIN

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 7.2f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        canvas.drawText("Dicetak dari SIPAGAR KITA — Modul Arsip E-Office BPBD Kab. Mukomuko", textStartX, footY + 14f, boldPaint)
        canvas.drawText("Pencetak: $printedByName ($printedByRole) • NIP: ${printedByNip.ifBlank { "-" }}", textStartX, footY + 26f, paint)
        canvas.drawText("Waktu Cetak: $nowStr • Halaman $pageNumber", textStartX, footY + 38f, paint)

        // Kolom TTE Internal di kanan
        val tteX = PAGE_WIDTH - MARGIN - 165f
        canvas.drawText("Pengesahan TTE Internal:", tteX, footY + 14f, boldPaint)
        canvas.drawText("[Tercatat Elektronik dalam Audit Log]", tteX, footY + 28f, paint)
        canvas.drawText(printedByName.take(28), tteX, footY + 46f, boldPaint)
    }

    private fun writeCsv(csvFile: File, items: List<EofficeArchiveEntity>) {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("archiveId,reportId,tahun,bulan,jenisPelapor,asalInstansi,kecamatan,nomorSurat,tanggalSurat,perihalSurat,kategoriArsip,fileSizeOriginalBytes,fileSizeCompressedBytes,savedPercent,mimeType,petugasVerifikasi,status,syncStatus,fileUrl")
        for (it in items) {
            sb.append(csvCell(it.archiveId)).append(',')
            sb.append(csvCell(it.reportId)).append(',')
            sb.append(it.tahun).append(',')
            sb.append(it.bulan).append(',')
            sb.append(csvCell(it.jenisPelapor)).append(',')
            sb.append(csvCell(it.asalInstansi)).append(',')
            sb.append(csvCell(it.kecamatan)).append(',')
            sb.append(csvCell(it.nomorSurat)).append(',')
            sb.append(csvCell(dateFmt.format(Date(it.tanggalSurat.takeIf { d -> d > 0L } ?: it.createdAt)))).append(',')
            sb.append(csvCell(it.perihalSurat)).append(',')
            sb.append(csvCell(it.kategoriArsip)).append(',')
            sb.append(it.fileSizeOriginal).append(',')
            sb.append(it.fileSize).append(',')
            sb.append(it.savedPercent()).append(',')
            sb.append(csvCell(it.mimeType)).append(',')
            sb.append(csvCell(it.petugasVerifikasi)).append(',')
            sb.append(csvCell(it.status)).append(',')
            sb.append(csvCell(it.syncStatus)).append(',')
            sb.appendLine(csvCell(it.fileUrl))
        }
        csvFile.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ")
        return "\"$escaped\""
    }

    /**
     * Audit: catat siapa mencetak, kapan, dan jenis laporan ke Room & Firestore (best-effort).
     */
    private suspend fun recordPrintAudit(
        context: Context,
        reportType: String,
        detail: String,
        officerName: String,
        officerNip: String,
        officerRole: String
    ) {
        val now = System.currentTimeMillis()
        runCatching {
            AppDatabase.getDatabase(context).auditLogDao().insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = officerNip.ifBlank { "PETUGAS" },
                    name = officerName.ifBlank { "Petugas BPBD" },
                    role = officerRole.ifBlank { "Operator" },
                    shift = "-",
                    action = "$reportType | $detail",
                    timestamp = now,
                    deviceInfo = android.os.Build.MODEL ?: "Android"
                )
            )
        }
        runCatching {
            val auditId = "ARS_PRINT_${now}_${(100..999).random()}"
            com.example.data.local.SipagarFirestore.get()
                .collection("admin_access_audit_logs")
                .document(auditId)
                .set(
                    mapOf(
                        "officerNip" to officerNip.ifBlank { "UNKNOWN" }.take(64),
                        "officerName" to officerName.ifBlank { "Petugas BPBD" }.take(150),
                        "officerRole" to officerRole.ifBlank { "Operator" }.take(80),
                        "actionCode" to reportType.take(80),
                        "actionTitle" to "Cetak Laporan Arsip E-Office",
                        "success" to true,
                        "detail" to detail.take(500),
                        "timestamp" to now,
                        "deviceModel" to (android.os.Build.MODEL ?: "Android").take(120)
                    ),
                    SetOptions.merge()
                )
        }
    }

    fun openReportFile(context: Context, file: File, mimeType: String) {
        if (!file.exists()) {
            Toast.makeText(context, "File laporan tidak ditemukan.", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Tidak ada aplikasi penampil untuk membuka ${file.name}.", Toast.LENGTH_LONG).show()
        }
    }

    fun shareReportFile(context: Context, file: File, mimeType: String, subject: String) {
        if (!file.exists()) {
            Toast.makeText(context, "File laporan tidak ditemukan.", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                clipData = ClipData.newUri(context.contentResolver, subject, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Bagikan Laporan Arsip").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(context, "Gagal membagikan file: ${it.message}", Toast.LENGTH_LONG).show()
        }
    }
}
