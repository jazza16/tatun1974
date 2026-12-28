package com.example.data.fielddoc

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.example.data.local.AppDatabase
import com.example.data.local.LaporanHarianEntity
import com.example.model.DocumentSettings
import com.example.util.ReportExporter
import kotlinx.coroutines.flow.first
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Helper pembuat halaman lampiran Dokumentasi Lapangan pada PDF Laporan Harian Pusdalops.
 * Setiap dokumentasi yang ditautkan dirender sebagai 1 halaman tersendiri lengkap dengan
 * foto ber-watermark ukuran besar, metadata, dan footer standar ber-Logo BPBD.
 */
object FieldDocPdfAppendixHelper {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun resolveReportKey(reportId: Int, tanggalLaporan: String): String {
        return if (reportId > 0) {
            "LH-$reportId"
        } else {
            val cleanDate = tanggalLaporan.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "TODAY" }
            "LH-DRAFT-$cleanDate"
        }
    }

    suspend fun loadAttachedDocs(
        context: Context,
        laporan: LaporanHarianEntity
    ): List<FieldDocumentationEntity> {
        val dao = AppDatabase.getDatabase(context).fieldDocDao()
        val keysToCheck = buildList {
            if (laporan.id > 0) add("LH-${laporan.id}")
            add(resolveReportKey(0, laporan.tanggalLaporan))
        }.distinct()

        val result = linkedMapOf<String, FieldDocumentationEntity>()
        for (key in keysToCheck) {
            val docs = runCatching { dao.getDocsByReportFlow(key).first() }.getOrDefault(emptyList())
            docs.forEach { result[it.docId] = it }
        }
        return result.values.toList()
    }

    fun drawAppendixPages(
        pdfDocument: PdfDocument,
        context: Context,
        startPageNum: Int,
        docs: List<FieldDocumentationEntity>,
        settings: DocumentSettings,
        setActivePage: (PdfDocument.Page?) -> Unit
    ): Int {
        if (docs.isEmpty()) return startPageNum

        var pageNum = startPageNum
        val contentWidth = PAGE_WIDTH - (MARGIN * 2f)
        val totalDocs = docs.size

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.FILL
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(249, 115, 22)
            style = Paint.Style.FILL
        }
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val valueBoldPaint = TextPaint(valuePaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 6.8f
            typeface = Typeface.MONOSPACE
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val logoBmp = runCatching {
            ReportExporter.getCleanTransparentLogo(context, isMukomukoShield = false)
        }.getOrNull()

        docs.forEachIndexed { idx, doc ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
            val page = pdfDocument.startPage(pageInfo)
            setActivePage(page)
            val canvas = page.canvas

            // Header lampiran
            val headerRect = RectF(MARGIN, MARGIN, MARGIN + contentWidth, MARGIN + 42f)
            canvas.drawRect(headerRect, headerBgPaint)
            canvas.drawRect(MARGIN, headerRect.bottom - 3f, MARGIN + contentWidth, headerRect.bottom, accentPaint)
            canvas.drawText(
                "LAMPIRAN DOKUMENTASI LAPANGAN",
                MARGIN + 12f,
                MARGIN + 19f,
                titlePaint
            )
            canvas.drawText(
                "Lampiran ${idx + 1} dari $totalDocs • Kegiatan: ${doc.kegiatan} • Insiden: ${doc.incidentId}",
                MARGIN + 12f,
                MARGIN + 32f,
                subtitlePaint
            )

            // Foto watermark besar
            val photoTop = headerRect.bottom + 12f
            val metaBoxHeight = 148f
            val footerReserved = 42f
            val photoBottom = PAGE_HEIGHT - footerReserved - metaBoxHeight - 12f
            val photoFrame = RectF(MARGIN, photoTop, MARGIN + contentWidth, photoBottom)
            canvas.drawRect(photoFrame, cardBgPaint)
            canvas.drawRect(photoFrame, borderPaint)

            val photoBmp = decodeDocBitmap(doc.fotoPath, 1400)
            if (photoBmp != null) {
                try {
                    val innerPad = 6f
                    val availW = max(1f, photoFrame.width() - innerPad * 2f)
                    val availH = max(1f, photoFrame.height() - innerPad * 2f)
                    val srcW = max(1f, photoBmp.width.toFloat())
                    val srcH = max(1f, photoBmp.height.toFloat())
                    val scale = minOf(availW / srcW, availH / srcH)
                    val drawW = srcW * scale
                    val drawH = srcH * scale
                    val left = photoFrame.left + (photoFrame.width() - drawW) / 2f
                    val top = photoFrame.top + (photoFrame.height() - drawH) / 2f
                    canvas.drawBitmap(photoBmp, null, RectF(left, top, left + drawW, top + drawH), bitmapPaint)
                } finally {
                    if (!photoBmp.isRecycled) photoBmp.recycle()
                }
            } else {
                val missingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(100, 116, 139)
                    textSize = 10f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(
                    "Berkas foto lokal tidak ditemukan (${File(doc.fotoPath).name})",
                    photoFrame.centerX(),
                    photoFrame.centerY(),
                    missingPaint
                )
            }

            // Panel keterangan metadata
            val metaTop = photoBottom + 10f
            val metaRect = RectF(MARGIN, metaTop, MARGIN + contentWidth, metaTop + metaBoxHeight)
            canvas.drawRect(metaRect, cardBgPaint)
            canvas.drawRect(metaRect, borderPaint)

            var y = metaTop + 16f
            val xLabel = MARGIN + 10f
            val xValue = MARGIN + 108f
            val maxValW = contentWidth - 118f

            fun drawRow(label: String, value: String, paint: TextPaint = valuePaint) {
                canvas.drawText(label, xLabel, y, labelPaint)
                val ellipsized = TextUtils.ellipsize(value, paint, maxValW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(ellipsized, xValue, y, paint)
                y += 16f
            }

            drawRow("JUDUL", doc.judul, valueBoldPaint)
            drawRow("KEGIATAN", doc.kegiatan)
            drawRow("DESKRIPSI", doc.deskripsi?.takeIf { it.isNotBlank() } ?: "-")
            drawRow("PETUGAS", "${doc.petugasName} (${doc.petugasNip}) • ${doc.petugasRole}")
            drawRow("WAKTU", formatWib(doc.timestamp))
            drawRow("KOORDINAT GPS", formatGps(doc.latitude, doc.longitude, doc.akurasiGps))
            drawRow("STATUS SYNC", if (doc.syncStatus == FieldDocSyncManager.SYNC_SENT_CLOUD) "Tersinkron Cloud" else "Offline Lokal (PENDING_RELAY)")
            drawRow("SHA-256 HASH", doc.fotoHash, monoPaint)

            // Footer standar ber-Logo BPBD + nomor halaman
            drawStandardFooterWithLogo(
                canvas = canvas,
                logoBmp = logoBmp,
                pageNum = pageNum,
                footerText = settings.footerText
            )

            pdfDocument.finishPage(page)
            setActivePage(null)
            pageNum += 1
        }

        return pageNum
    }

    private fun drawStandardFooterWithLogo(
        canvas: Canvas,
        logoBmp: Bitmap?,
        pageNum: Int,
        footerText: String
    ) {
        val lineY = PAGE_HEIGHT - 30f
        val logoW = ReportExporter.drawFooterBpbdLogoOnly(
            canvas = canvas,
            pageHeight = PAGE_HEIGHT,
            margin = MARGIN,
            logoBitmap = logoBmp,
            maxLogoPt = ReportExporter.STANDARD_FOOTER_LOGO_PT,
            bottomPaddingPt = 10f
        )
        val startX = if (logoW > 0f) MARGIN + logoW + 6f else MARGIN
        val endX = PAGE_WIDTH - MARGIN

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.6f
        }
        canvas.drawLine(MARGIN, lineY, endX, lineY, linePaint)

        val identityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 6.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 6.2f
        }
        val pageNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText("BADAN PENANGGULANGAN BENCANA DAERAH — Kabupaten Mukomuko", startX, PAGE_HEIGHT - 19f, identityPaint)
        canvas.drawText(footerText.ifBlank { "Telp. 117 • Pusdalops-PB BPBD Mukomuko" }, startX, PAGE_HEIGHT - 10f, subPaint)
        canvas.drawText("Hal. $pageNum", endX, PAGE_HEIGHT - 15f, pageNumPaint)
    }

    private fun decodeDocBitmap(path: String, maxSidePx: Int): Bitmap? = runCatching {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / sample > maxSidePx) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }.getOrNull()

    private fun formatWib(epochMs: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return sdf.format(Date(epochMs))
    }

    private fun formatGps(lat: Double?, lon: Double?, acc: Float?): String {
        val localeId = Locale.forLanguageTag("id-ID")
        return if (lat != null && lon != null) {
            val accText = acc?.takeIf { it > 0f }?.let { " (±${it.roundToInt()} m)" } ?: ""
            "Lat ${String.format(localeId, "%.5f", lat)}, Lon ${String.format(localeId, "%.5f", lon)}$accText"
        } else {
            "Tidak tersedia"
        }
    }
}
