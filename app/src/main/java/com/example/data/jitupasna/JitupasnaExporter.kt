package com.example.data.jitupasna

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Log
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.PersonnelAuditLogEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Eksporter standar BNPB (Perka BNPB No. 15/2011) untuk modul
 * JITUPASNA 5 Sektor (`jitupasna_damage` & `jitupasna_loss`).
 *
 * Menggunakan Android `PdfDocument` (tanpa menambah dependency PDF baru)
 * dan CSV ber-BOM UTF-8 yang kompatibel langsung dengan Microsoft Excel.
 */
object JitupasnaExporter {

    private const val TAG = "JitupasnaExporter"
    private const val PAGE_WIDTH = 595 // A4 portrait (pt)
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_LEFT = 32f
    private const val MARGIN_RIGHT = 563f
    private const val FOOTER_Y = 812f
    private const val CONTENT_BOTTOM = 782f

    private val SECTOR_ORDER = JitupasnaManager.ALL_SECTORS
    private val SECTOR_LABELS = linkedMapOf(
        JitupasnaSektor.PERMUKIMAN to "Permukiman",
        JitupasnaSektor.INFRASTRUKTUR to "Infrastruktur",
        JitupasnaSektor.EKONOMI_PRODUKTIF to "Ekonomi Produktif",
        JitupasnaSektor.SOSIAL to "Sosial",
        JitupasnaSektor.LINTAS_SEKTOR to "Lintas Sektor"
    )

    suspend fun exportPdf(
        context: Context,
        incidentId: String,
        incidentName: String = incidentId,
        location: String = "Kabupaten Mukomuko",
        skNumber: String = "",
        officerName: String = "Petugas Pusdalops-PB",
        tteVerifyInfo: String = ""
    ): File = withContext(Dispatchers.IO) {
        val dao = AppDatabase.getDatabase(context).jitupasnaFiveSectorDao()
        val damages = dao.getDamageByIncidentFlow(incidentId).first()
        val losses = dao.getLossByIncidentFlow(incidentId).first()

        val printedAt = formatTimestamp(System.currentTimeMillis())
        val doc = PdfDocument()

        val kopBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val kopSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 8f
            textAlign = Paint.Align.CENTER
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 7.5f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            strokeWidth = 0.8f
        }
        val thickLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 1.6f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 7.5f
        }

        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_bpbd_adaptive_fg)
        }.getOrNull()

        var pageNum = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = currentPage.canvas
        var y = 36f

        fun drawFooter() {
            val bpbdLogo = com.example.util.ReportExporter.getCleanTransparentLogo(context, isMukomukoShield = false)
            val logoW = com.example.util.ReportExporter.drawFooterBpbdLogoOnly(
                canvas = canvas,
                pageHeight = PAGE_HEIGHT,
                margin = MARGIN_LEFT,
                logoBitmap = bpbdLogo
            )
            val textStartX = if (logoW > 0f) MARGIN_LEFT + logoW + 8f else MARGIN_LEFT
            linePaint.strokeWidth = 0.5f
            canvas.drawLine(textStartX, FOOTER_Y - 12f, MARGIN_RIGHT, FOOTER_Y - 12f, linePaint)
            val ttePart = if (tteVerifyInfo.isNotBlank()) " | TTE QR: $tteVerifyInfo" else ""
            val footerText = "BPBD Kab. Mukomuko | Telp. 117 | Dibuat: $officerName | Dicetak: $printedAt$ttePart | Hal. $pageNum"
            canvas.drawText(ellipsize(footerText, 108), textStartX, FOOTER_Y, footerPaint)
        }

        fun startNextPage() {
            drawFooter()
            doc.finishPage(currentPage)
            pageNum++
            currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = currentPage.canvas
            y = 38f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > CONTENT_BOTTOM) {
                startNextPage()
            }
        }

        // KOP BPBD Kabupaten Mukomuko
        val centerX = PAGE_WIDTH / 2f
        if (logoBitmap != null) {
            val dest = Rect(MARGIN_LEFT.toInt(), (y - 4).toInt(), (MARGIN_LEFT + 46).toInt(), (y + 42).toInt())
            canvas.drawBitmap(logoBitmap, null, dest, null)
        }
        canvas.drawText("PEMERINTAH KABUPATEN MUKOMUKO", centerX + 10f, y + 8f, kopBold)
        canvas.drawText("BADAN PENANGGULANGAN BENCANA DAERAH (BPBD)", centerX + 10f, y + 21f, kopBold)
        canvas.drawText("Komplek Perkantoran Pemda Kab. Mukomuko • Pusdalops-PB 24/7 • Bengkulu", centerX + 10f, y + 33f, kopSub)
        y += 46f
        canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, thickLinePaint)
        y += 2.5f
        canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
        y += 20f

        // Judul Dokumen
        canvas.drawText("LAPORAN JITUPASNA — PERKA BNPB NO. 15/2011", centerX, y, titlePaint)
        y += 18f

        // Info Insiden
        canvas.drawText("ID Insiden", MARGIN_LEFT, y, headerPaint)
        canvas.drawText(": $incidentId", MARGIN_LEFT + 82f, y, bodyPaint)
        canvas.drawText("Tanggal Cetak", 330f, y, headerPaint)
        canvas.drawText(": $printedAt", 405f, y, bodyPaint)
        y += 12f
        canvas.drawText("Nama Insiden", MARGIN_LEFT, y, headerPaint)
        canvas.drawText(": ${ellipsize(incidentName, 44)}", MARGIN_LEFT + 82f, y, bodyPaint)
        canvas.drawText("Lokasi", 330f, y, headerPaint)
        canvas.drawText(": ${ellipsize(location, 28)}", 405f, y, bodyPaint)
        y += 12f
        if (skNumber.isNotBlank()) {
            canvas.drawText("Nomor SK", MARGIN_LEFT, y, headerPaint)
            canvas.drawText(": $skNumber", MARGIN_LEFT + 82f, y, bodyPaint)
            y += 12f
        }
        y += 8f

        // TABEL 1: RINGKASAN PER SEKTOR
        canvas.drawText("TABEL 1. RINGKASAN PER SEKTOR", MARGIN_LEFT, y, sectionPaint)
        y += 12f
        canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
        y += 11f
        canvas.drawText("Sektor", MARGIN_LEFT, y, headerPaint)
        canvas.drawText("Total Damage (Rp)", 215f, y, headerPaint)
        canvas.drawText("Total Loss (Rp)", 340f, y, headerPaint)
        canvas.drawText("Total (Rp)", 458f, y, headerPaint)
        y += 5f
        canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
        y += 12f

        val damageBySector = damages.groupBy { it.sektor.trim().uppercase(Locale.ROOT) }
        val lossBySector = losses.groupBy { it.sektor.trim().uppercase(Locale.ROOT) }
        var totalAllDamage = 0L
        var totalAllLoss = 0L

        for (sectorKey in SECTOR_ORDER) {
            ensureSpace(16f)
            val dTotal = damageBySector[sectorKey]?.sumOf { it.nilaiKerusakan } ?: 0L
            val lTotal = lossBySector[sectorKey]?.sumOf { it.nilaiKerugianTotal } ?: 0L
            totalAllDamage += dTotal
            totalAllLoss += lTotal
            canvas.drawText(SECTOR_LABELS[sectorKey] ?: sectorKey, MARGIN_LEFT, y, bodyPaint)
            canvas.drawText(formatRupiah(dTotal), 215f, y, bodyPaint)
            canvas.drawText(formatRupiah(lTotal), 340f, y, bodyPaint)
            canvas.drawText(formatRupiah(dTotal + lTotal), 458f, y, headerPaint)
            y += 14f
        }
        canvas.drawLine(MARGIN_LEFT, y - 4f, MARGIN_RIGHT, y - 4f, linePaint)
        y += 8f
        canvas.drawText("GRAND TOTAL", MARGIN_LEFT, y, headerPaint)
        canvas.drawText(formatRupiah(totalAllDamage), 215f, y, headerPaint)
        canvas.drawText(formatRupiah(totalAllLoss), 340f, y, headerPaint)
        canvas.drawText(formatRupiah(totalAllDamage + totalAllLoss), 458f, y, headerPaint)
        y += 22f

        // TABEL 2: RINCIAN DAMAGE
        ensureSpace(44f)
        canvas.drawText("TABEL 2. RINCIAN DAMAGE (KERUSAKAN FISIK) — ${damages.size} ITEM", MARGIN_LEFT, y, sectionPaint)
        y += 12f
        fun drawDamageHeader() {
            canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
            y += 11f
            canvas.drawText("Sektor", MARGIN_LEFT, y, headerPaint)
            canvas.drawText("Sub Sektor", 118f, y, headerPaint)
            canvas.drawText("Lokasi", 210f, y, headerPaint)
            canvas.drawText("Volume", 355f, y, headerPaint)
            canvas.drawText("Satuan", 405f, y, headerPaint)
            canvas.drawText("Nilai (Rp)", 462f, y, headerPaint)
            y += 5f
            canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
            y += 12f
        }
        drawDamageHeader()
        if (damages.isEmpty()) {
            canvas.drawText("Tidak ada rincian damage untuk insiden ini.", MARGIN_LEFT, y, bodyPaint)
            y += 14f
        } else {
            for (d in damages) {
                if (y + 16f > CONTENT_BOTTOM) {
                    startNextPage()
                    drawDamageHeader()
                }
                canvas.drawText(ellipsize(SECTOR_LABELS[d.sektor] ?: d.sektor, 16), MARGIN_LEFT, y, bodyPaint)
                canvas.drawText(ellipsize(d.subSektor, 16), 118f, y, bodyPaint)
                canvas.drawText(ellipsize(d.lokasi, 26), 210f, y, bodyPaint)
                canvas.drawText(d.volume.toString(), 355f, y, bodyPaint)
                canvas.drawText(ellipsize(d.satuan, 10), 405f, y, bodyPaint)
                canvas.drawText(formatRupiah(d.nilaiKerusakan), 462f, y, bodyPaint)
                y += 13f
            }
        }
        y += 14f

        // TABEL 3: RINCIAN LOSS
        ensureSpace(44f)
        canvas.drawText("TABEL 3. RINCIAN LOSS (KERUGIAN EKONOMI) — ${losses.size} ITEM", MARGIN_LEFT, y, sectionPaint)
        y += 12f
        fun drawLossHeader() {
            canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
            y += 11f
            canvas.drawText("Sektor", MARGIN_LEFT, y, headerPaint)
            canvas.drawText("Jenis Kerugian", 122f, y, headerPaint)
            canvas.drawText("Terdampak", 275f, y, headerPaint)
            canvas.drawText("Durasi", 385f, y, headerPaint)
            canvas.drawText("Nilai (Rp)", 462f, y, headerPaint)
            y += 5f
            canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, linePaint)
            y += 12f
        }
        drawLossHeader()
        if (losses.isEmpty()) {
            canvas.drawText("Tidak ada rincian loss untuk insiden ini.", MARGIN_LEFT, y, bodyPaint)
            y += 14f
        } else {
            for (l in losses) {
                if (y + 16f > CONTENT_BOTTOM) {
                    startNextPage()
                    drawLossHeader()
                }
                canvas.drawText(ellipsize(SECTOR_LABELS[l.sektor] ?: l.sektor, 16), MARGIN_LEFT, y, bodyPaint)
                canvas.drawText(ellipsize(l.jenisKerugian, 26), 122f, y, bodyPaint)
                canvas.drawText(ellipsize("${l.jumlahTerdampak} ${l.subjekTerdampak}", 20), 275f, y, bodyPaint)
                canvas.drawText("${l.durasiHari} hari", 385f, y, bodyPaint)
                canvas.drawText(formatRupiah(l.nilaiKerugianTotal), 462f, y, bodyPaint)
                y += 13f
            }
        }

        // Box Grand Total akhir
        ensureSpace(46f)
        y += 10f
        canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, thickLinePaint)
        y += 16f
        canvas.drawText(
            "GRAND TOTAL KERUSAKAN & KERUGIAN (DAMAGE + LOSS): ${formatRupiah(totalAllDamage + totalAllLoss)}",
            MARGIN_LEFT,
            y,
            headerPaint
        )

        drawFooter()
        doc.finishPage(currentPage)

        val outDir = File(context.cacheDir, "exported_reports").apply { mkdirs() }
        val safeId = incidentId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(outDir, "JITUPASNA_BNPB_${safeId}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        logoBitmap?.let { if (!it.isRecycled) it.recycle() }
        outFile
    }

    suspend fun exportExcel(
        context: Context,
        incidentId: String,
        incidentName: String = incidentId,
        location: String = "Kabupaten Mukomuko",
        skNumber: String = "",
        officerName: String = "Petugas Pusdalops-PB"
    ): File = withContext(Dispatchers.IO) {
        val dao = AppDatabase.getDatabase(context).jitupasnaFiveSectorDao()
        val damages = dao.getDamageByIncidentFlow(incidentId).first()
        val losses = dao.getLossByIncidentFlow(incidentId).first()
        val damageBySector = damages.groupBy { it.sektor.trim().uppercase(Locale.ROOT) }
        val lossBySector = losses.groupBy { it.sektor.trim().uppercase(Locale.ROOT) }

        val sb = StringBuilder("\uFEFF") // UTF-8 BOM agar terbuka rapi di Microsoft Excel
        sb.appendLine("LAPORAN JITUPASNA - PERKA BNPB NO. 15/2011")
        sb.appendLine("ID Insiden,${csvCell(incidentId)}")
        sb.appendLine("Nama Insiden,${csvCell(incidentName)}")
        sb.appendLine("Lokasi,${csvCell(location)}")
        if (skNumber.isNotBlank()) sb.appendLine("Nomor SK,${csvCell(skNumber)}")
        sb.appendLine("Dibuat Oleh,${csvCell(officerName)}")
        sb.appendLine("Dicetak,${csvCell(formatTimestamp(System.currentTimeMillis()))}")
        sb.appendLine()

        // Tabel 1: Ringkasan per Sektor
        sb.appendLine("TABEL 1: RINGKASAN PER SEKTOR")
        sb.appendLine("Sektor,Total Damage (Rp),Total Loss (Rp),Total (Rp)")
        var totalAllDamage = 0L
        var totalAllLoss = 0L
        for (sectorKey in SECTOR_ORDER) {
            val dTotal = damageBySector[sectorKey]?.sumOf { it.nilaiKerusakan } ?: 0L
            val lTotal = lossBySector[sectorKey]?.sumOf { it.nilaiKerugianTotal } ?: 0L
            totalAllDamage += dTotal
            totalAllLoss += lTotal
            sb.appendLine("${csvCell(SECTOR_LABELS[sectorKey] ?: sectorKey)},$dTotal,$lTotal,${dTotal + lTotal}")
        }
        sb.appendLine("GRAND TOTAL,$totalAllDamage,$totalAllLoss,${totalAllDamage + totalAllLoss}")
        sb.appendLine()

        // Tabel 2: Rincian Damage
        sb.appendLine("TABEL 2: RINCIAN DAMAGE")
        sb.appendLine("Sektor,Sub Sektor,Lokasi,Volume,Satuan,Nilai (Rp)")
        for (d in damages) {
            sb.appendLine(
                "${csvCell(SECTOR_LABELS[d.sektor] ?: d.sektor)}," +
                    "${csvCell(d.subSektor)}," +
                    "${csvCell(d.lokasi)}," +
                    "${d.volume}," +
                    "${csvCell(d.satuan)}," +
                    "${d.nilaiKerusakan}"
            )
        }
        sb.appendLine()

        // Tabel 3: Rincian Loss
        sb.appendLine("TABEL 3: RINCIAN LOSS")
        sb.appendLine("Sektor,Jenis Kerugian,Terdampak,Durasi (hari),Nilai (Rp)")
        for (l in losses) {
            sb.appendLine(
                "${csvCell(SECTOR_LABELS[l.sektor] ?: l.sektor)}," +
                    "${csvCell(l.jenisKerugian)}," +
                    "${csvCell("${l.jumlahTerdampak} ${l.subjekTerdampak}")}," +
                    "${l.durasiHari}," +
                    "${l.nilaiKerugianTotal}"
            )
        }

        val outDir = File(context.cacheDir, "exported_reports").apply { mkdirs() }
        val safeId = incidentId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(outDir, "JITUPASNA_BNPB_${safeId}_${System.currentTimeMillis()}.csv")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        outFile
    }

    /**
     * Mencatat aksi modul JITUPASNA 5 Sektor ke tabel audit log eksisting (`personnel_audit_logs`).
     * Action resmi:
     * - `JITUPASNA_DAMAGE_ADD` (nip, damageId, sektor, nilaiKerusakan, timestamp)
     * - `JITUPASNA_LOSS_ADD` (nip, lossId, sektor, nilaiKerugianTotal, timestamp)
     * - `JITUPASNA_EXPORT` (nip, format: "PDF"|"EXCEL", timestamp)
     */
    suspend fun recordAuditLog(
        context: Context,
        nip: String,
        name: String,
        role: String,
        action: String,
        detail: String,
        timestamp: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        try {
            val auditDao = AppDatabase.getDatabase(context).auditLogDao()
            auditDao.insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = nip.ifBlank { "-" },
                    name = name.ifBlank { "Petugas BPBD" },
                    role = role.ifBlank { "Operator" },
                    shift = "JITUPASNA",
                    action = action,
                    timestamp = timestamp,
                    deviceInfo = detail
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mencatat audit log $action: ${e.message}")
        }
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun ellipsize(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"

    private fun formatTimestamp(epochMs: Long): String =
        SimpleDateFormat("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID")).format(Date(epochMs))

    private fun formatRupiah(amount: Long): String {
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("id-ID")).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        return "Rp ${DecimalFormat("#,##0", symbols).format(amount)}"
    }
}
