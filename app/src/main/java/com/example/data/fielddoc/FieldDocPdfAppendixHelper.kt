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
 * Setiap halaman A4 memuat hingga 4 foto dokumentasi dalam tata letak grid 2×2 lengkap dengan
 * foto ber-watermark, metadata ringkas, hash SHA-256, dan footer standar ber-Logo BPBD
 * guna menghemat kertas dan efisiensi anggaran cetak.
 */
object FieldDocPdfAppendixHelper {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    internal const val MAX_PHOTOS_PER_PAGE = 4
    private const val GRID_COLUMNS = 2
    private const val GRID_ROWS = 2
    private const val GRID_COL_GAP = 10f
    private const val GRID_ROW_GAP = 10f
    private const val HEADER_HEIGHT = 42f
    private const val FOOTER_RESERVED = 42f
    private const val PHOTO_DECODE_MAX_PX = 900

    internal fun calculateAppendixPageCount(totalDocs: Int): Int {
        if (totalDocs <= 0) return 0
        return (totalDocs + MAX_PHOTOS_PER_PAGE - 1) / MAX_PHOTOS_PER_PAGE
    }

    internal fun computeCardRect(
        slotIndex: Int,
        gridTop: Float = MARGIN + HEADER_HEIGHT + 10f,
        gridBottom: Float = PAGE_HEIGHT - FOOTER_RESERVED
    ): RectF {
        require(slotIndex in 0 until MAX_PHOTOS_PER_PAGE) {
            "slotIndex harus di rentang 0..${MAX_PHOTOS_PER_PAGE - 1}"
        }
        val contentWidth = PAGE_WIDTH - (MARGIN * 2f)
        val gridHeight = gridBottom - gridTop
        val cardWidth = (contentWidth - GRID_COL_GAP) / GRID_COLUMNS
        val cardHeight = (gridHeight - GRID_ROW_GAP) / GRID_ROWS
        val col = slotIndex % GRID_COLUMNS
        val row = slotIndex / GRID_COLUMNS
        val left = MARGIN + col * (cardWidth + GRID_COL_GAP)
        val top = gridTop + row * (cardHeight + GRID_ROW_GAP)
        return RectF(left, top, left + cardWidth, top + cardHeight)
    }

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
        val pages = docs.chunked(MAX_PHOTOS_PER_PAGE)
        val totalAppendixPages = pages.size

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
        val metaBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val cardHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.0f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val syncCloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(52, 211, 153)
            textSize = 6.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val syncLocalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(251, 191, 36)
            textSize = 6.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 5.9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 6.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val valueBoldPaint = TextPaint(valuePaint).apply {
            textSize = 6.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 5.2f
            typeface = Typeface.MONOSPACE
        }
        val missingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.2f
            textAlign = Paint.Align.CENTER
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val logoBmp = runCatching {
            ReportExporter.getCleanTransparentLogo(context, isMukomukoShield = false)
        }.getOrNull()

        pages.forEachIndexed { pageIdx, pageDocs ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
            val page = pdfDocument.startPage(pageInfo)
            setActivePage(page)
            val canvas = page.canvas

            val firstDocNumber = pageIdx * MAX_PHOTOS_PER_PAGE + 1
            val lastDocNumber = firstDocNumber + pageDocs.size - 1

            // Header lampiran
            val headerRect = RectF(MARGIN, MARGIN, MARGIN + contentWidth, MARGIN + HEADER_HEIGHT)
            canvas.drawRect(headerRect, headerBgPaint)
            canvas.drawRect(MARGIN, headerRect.bottom - 3f, MARGIN + contentWidth, headerRect.bottom, accentPaint)
            canvas.drawText(
                "LAMPIRAN DOKUMENTASI LAPANGAN",
                MARGIN + 12f,
                MARGIN + 19f,
                titlePaint
            )
            val rangeLabel = if (firstDocNumber == lastDocNumber) {
                "Foto #$firstDocNumber dari $totalDocs"
            } else {
                "Foto #$firstDocNumber–#$lastDocNumber dari $totalDocs"
            }
            canvas.drawText(
                "Halaman Lampiran ${pageIdx + 1}/$totalAppendixPages • $rangeLabel • Format Hemat Kertas (4 Foto/Halaman)",
                MARGIN + 12f,
                MARGIN + 32f,
                subtitlePaint
            )

            // Render grid 2×2 (maks. 4 kartu per halaman)
            val gridTop = headerRect.bottom + 10f
            val gridBottom = PAGE_HEIGHT - FOOTER_RESERVED

            pageDocs.forEachIndexed { slotIdx, doc ->
                val globalNumber = firstDocNumber + slotIdx
                val cardRect = computeCardRect(slotIdx, gridTop, gridBottom)
                drawPhotoCard(
                    canvas = canvas,
                    cardRect = cardRect,
                    globalNumber = globalNumber,
                    doc = doc,
                    cardBgPaint = cardBgPaint,
                    metaBgPaint = metaBgPaint,
                    headerBgPaint = headerBgPaint,
                    accentPaint = accentPaint,
                    borderPaint = borderPaint,
                    innerBorderPaint = innerBorderPaint,
                    cardHeaderPaint = cardHeaderPaint,
                    syncCloudPaint = syncCloudPaint,
                    syncLocalPaint = syncLocalPaint,
                    labelPaint = labelPaint,
                    valuePaint = valuePaint,
                    valueBoldPaint = valueBoldPaint,
                    monoPaint = monoPaint,
                    missingPaint = missingPaint,
                    bitmapPaint = bitmapPaint
                )
            }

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

    private fun drawPhotoCard(
        canvas: Canvas,
        cardRect: RectF,
        globalNumber: Int,
        doc: FieldDocumentationEntity,
        cardBgPaint: Paint,
        metaBgPaint: Paint,
        headerBgPaint: Paint,
        accentPaint: Paint,
        borderPaint: Paint,
        innerBorderPaint: Paint,
        cardHeaderPaint: TextPaint,
        syncCloudPaint: Paint,
        syncLocalPaint: Paint,
        labelPaint: Paint,
        valuePaint: TextPaint,
        valueBoldPaint: TextPaint,
        monoPaint: TextPaint,
        missingPaint: TextPaint,
        bitmapPaint: Paint
    ) {
        canvas.drawRect(cardRect, cardBgPaint)
        canvas.drawRect(cardRect, borderPaint)

        // Header strip kartu
        val stripHeight = 20f
        val stripRect = RectF(cardRect.left, cardRect.top, cardRect.right, cardRect.top + stripHeight)
        canvas.drawRect(stripRect, headerBgPaint)
        canvas.drawRect(cardRect.left, stripRect.bottom - 1.8f, cardRect.right, stripRect.bottom, accentPaint)

        val isSynced = doc.syncStatus == FieldDocSyncManager.SYNC_SENT_CLOUD
        val syncText = if (isSynced) "Cloud" else "Lokal"
        val syncPaint = if (isSynced) syncCloudPaint else syncLocalPaint
        canvas.drawText(syncText, stripRect.right - 6f, stripRect.top + 12.6f, syncPaint)

        val headerMaxW = max(1f, stripRect.width() - 42f)
        val headerLabel = TextUtils.ellipsize(
            "#$globalNumber • ${doc.kegiatan}",
            cardHeaderPaint,
            headerMaxW,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(headerLabel, stripRect.left + 6f, stripRect.top + 12.8f, cardHeaderPaint)

        // Area foto ber-watermark
        val pad = 5f
        val metaHeight = 98f
        val photoFrame = RectF(
            cardRect.left + pad,
            stripRect.bottom + pad,
            cardRect.right - pad,
            cardRect.bottom - pad - metaHeight - pad
        )
        canvas.drawRect(photoFrame, metaBgPaint)
        canvas.drawRect(photoFrame, innerBorderPaint)

        val photoBmp = decodeDocBitmap(doc.fotoPath, PHOTO_DECODE_MAX_PX)
        if (photoBmp != null) {
            try {
                val innerPad = 3f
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
            val missingText = TextUtils.ellipsize(
                "Foto tidak ditemukan (${File(doc.fotoPath).name})",
                missingPaint,
                max(1f, photoFrame.width() - 12f),
                TextUtils.TruncateAt.MIDDLE
            ).toString()
            canvas.drawText(missingText, photoFrame.centerX(), photoFrame.centerY() + 2f, missingPaint)
        }

        // Panel metadata ringkas
        val metaRect = RectF(
            cardRect.left + pad,
            photoFrame.bottom + pad,
            cardRect.right - pad,
            cardRect.bottom - pad
        )
        canvas.drawRect(metaRect, metaBgPaint)
        canvas.drawRect(metaRect, innerBorderPaint)

        val xLabel = metaRect.left + 6f
        val xValue = metaRect.left + 48f
        val maxValW = max(1f, metaRect.right - xValue - 6f)
        var y = metaRect.top + 12f
        val rowStep = 13.0f

        fun drawRow(label: String, value: String, paint: TextPaint = valuePaint) {
            canvas.drawText(label, xLabel, y, labelPaint)
            val ellipsized = TextUtils.ellipsize(value, paint, maxValW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipsized, xValue, y, paint)
            y += rowStep
        }

        drawRow("JUDUL", doc.judul, valueBoldPaint)
        drawRow("INSIDEN", doc.incidentId)
        drawRow("CATATAN", doc.deskripsi?.takeIf { it.isNotBlank() } ?: "-")
        drawRow("PETUGAS", "${doc.petugasName} (${doc.petugasNip})")
        drawRow("WAKTU", formatWib(doc.timestamp))
        drawRow("GPS", formatGps(doc.latitude, doc.longitude, doc.akurasiGps))

        // SHA-256 penuh pada baris monospace lebar agar utuh dan tetap terbaca
        canvas.drawText("SHA:", xLabel, y, labelPaint)
        val hashX = metaRect.left + 26f
        val hashMaxW = max(1f, metaRect.right - hashX - 5f)
        val hashText = TextUtils.ellipsize(doc.fotoHash, monoPaint, hashMaxW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(hashText, hashX, y, monoPaint)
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
